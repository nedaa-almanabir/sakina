package com.zad.almoslem;

import android.app.*;
import android.content.*;
import android.media.AudioManager;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import androidx.media3.common.MediaItem;
import androidx.media3.common.C;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;
import androidx.media3.session.MediaNotification;
import androidx.media3.session.CommandButton;
import com.google.common.collect.ImmutableList;
import androidx.core.app.NotificationCompat;
import androidx.core.graphics.drawable.IconCompat;
import android.net.Uri;
import android.os.*;
import java.io.IOException;
import java.io.File;
import java.util.HashSet;
import java.util.ArrayList;
import org.json.JSONArray;
import java.util.Set;
import java.util.HashMap;
import java.util.Map;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.DataSource;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.hls.HlsMediaSource;
import androidx.media3.common.MediaMetadata;
import androidx.media3.session.SessionResult;

public class RadioPlaybackService extends MediaSessionService {
    public static final String ACTION_PLAY="com.zad.almoslem.PLAY_RADIO";
    public static final String ACTION_STOP="com.zad.almoslem.STOP_RADIO";
    public static final String ACTION_TOGGLE="com.zad.almoslem.TOGGLE_RADIO";
    public static final String ACTION_PAUSE="com.zad.almoslem.PAUSE_RADIO";
    public static final String ACTION_RESUME="com.zad.almoslem.RESUME_RADIO";
    public static final String ACTION_PREVIOUS="com.zad.almoslem.PREVIOUS_TRACK";
    public static final String ACTION_NEXT="com.zad.almoslem.NEXT_TRACK";
    public static final String ACTION_PAUSE_FOR_ADHAN="com.zad.almoslem.PAUSE_FOR_ADHAN";
    public static final String ACTION_RESUME_AFTER_ADHAN="com.zad.almoslem.RESUME_AFTER_ADHAN";
    private boolean pausedForAdhan;
    private boolean adhanPauseRequested;
    private boolean resumeAfterAdhan;
    private boolean focusHeld;
    private long lastFocusRequestAt;
    private long positionBeforeAdhan;
    private static final String CHANNEL="zad_radio_playback";
    private static final int NOTIFICATION=7410;
    private ExoPlayer player;
    private MediaSession mediaSession;
    private boolean playerPrepared;
    private boolean listenerAttached;
    private int consecutiveSkips;
    private int playbackStartIndex;
    private String currentUrl;
    // Stations the notification and lock screen can move between with next/previous.
    private static final String[][] RADIO_STATIONS = new String[][]{
            {"https://service.webvideocore.net/CL1olYogIrDWvwqiIKK7eCxOS4PStqG9DuEjAr2ZjZQtvS3d4y9r0cvRhvS17SGN/a_7a4vuubc6mo8.m3u8", "إذاعة القرآن الكريم من القاهرة", "egypt"},
            {"https://live.kwikmotion.com/sbrksaquranradiolive/srpksaquranradio/playlist.m3u8", "إذاعة القرآن الكريم السعودية", "saudi"},
            {"https://qurango.net/radio/tarateel", "إذاعة الترتيل", "tarateel"},
            {"https://qurango.net/radio/mishary_alafasi", "إذاعة مشاري العفاسي", "mishary"},
            {"https://stream.radiojar.com/8s5u5tpdtwzuv", "إذاعة القرآن الكريم من نابلس", "palestine"}
    };
    private PowerManager.WakeLock playbackWakeLock;
    private AudioManager audioManager;
    private AudioFocusRequest audioFocusRequest;
    private boolean resumeOnAudioFocusGain;
    private final AudioManager.OnAudioFocusChangeListener audioFocusListener = this::handleAudioFocusChange;
    private final Handler playbackHandler = new Handler(Looper.getMainLooper());
    private Runnable startupTimeout;
    private ArrayList<String> duaQueueUrls = new ArrayList<>();
    private ArrayList<String> duaQueueTitles = new ArrayList<>();
    private ArrayList<String> duaQueueLocalPaths = new ArrayList<>();

    @Override public int onStartCommand(Intent intent,int flags,int startId) {
        // Let Media3 handle hardware and Bluetooth media-button intents first.
        super.onStartCommand(intent, flags, startId);
        // A newly selected stream must also remain paused if playback is started during adhan.
        android.content.SharedPreferences reminderPrefs = getSharedPreferences("zad_reminders", MODE_PRIVATE);
        if (reminderPrefs.getBoolean("adhan_active", false)) {
            // The adhan flag is a handshake with AdhanPlaybackService. If that service was
            // killed before it could clear the flag, trusting it forever would leave every
            // later stream silently paused. Only honour it while an adhan can still be running.
            long adhanStartedAt = reminderPrefs.getLong("adhan_started_at", 0L);
            boolean adhanStale = adhanStartedAt <= 0L || System.currentTimeMillis() - adhanStartedAt > 10L * 60L * 1000L;
            if (adhanStale) {
                reminderPrefs.edit().putBoolean("adhan_active", false).remove("adhan_started_at").apply();
                android.util.Log.i("ZadAlmoslem", "Cleared a stale adhan flag before starting playback");
            } else {
                adhanPauseRequested = true;
            }
        }
        if(intent!=null && ACTION_STOP.equals(intent.getAction())) { stopRadio(); return START_NOT_STICKY; }
        if(intent!=null && (ACTION_PREVIOUS.equals(intent.getAction()) || ACTION_NEXT.equals(intent.getAction()))) {
            if(player!=null){skipPlayback(ACTION_NEXT.equals(intent.getAction()));return START_STICKY;}
            return START_NOT_STICKY;
        }
        if (intent == null) {
            android.content.SharedPreferences saved = getSharedPreferences("zad_audio", MODE_PRIVATE);
            if (!saved.getBoolean("radio_playing", false) || saved.getBoolean("radio_paused", false)) return START_NOT_STICKY;
            intent = new Intent(this, RadioPlaybackService.class);
            intent.putExtra("url", saved.getString("stream_url", null));
            intent.putExtra("kind", saved.getString("active_kind", "radio"));
            intent.putExtra("label", saved.getString("radio_title", "نداء"));
            intent.putExtra("station", saved.getString("radio_station", ""));
            intent.putExtra("local_path", saved.getString("stream_local_path", null));
            restoreDuaQueueExtras(intent, saved);
        }
        if(intent!=null && (ACTION_TOGGLE.equals(intent.getAction()) || ACTION_PAUSE.equals(intent.getAction()) || ACTION_RESUME.equals(intent.getAction()))) {
            if (player != null) {
                boolean shouldPlay = ACTION_TOGGLE.equals(intent.getAction()) ? !(player.getPlayWhenReady() || resumeOnAudioFocusGain || (adhanPauseRequested && resumeAfterAdhan)) : ACTION_RESUME.equals(intent.getAction());
                if (adhanPauseRequested) {
                    // A deliberate pause during adhan cancels the automatic return.
                    // A deliberate resume keeps the user's request queued until dua ends.
                    if (shouldPlay) resumeAfterAdhan = true;
                    else resumeAfterAdhan = false;
                } else if (shouldPlay) {
                    if (player.getPlaybackState() == Player.STATE_ENDED) player.seekToDefaultPosition();
                    resumeOnAudioFocusGain = true;
                    if (requestAudioFocus()) {
                        resumeOnAudioFocusGain = false;
                        player.play();
                    } else {
                        player.pause();
                    }
                } else {
                    resumeOnAudioFocusGain = false;
                    player.pause();
                }
                getSharedPreferences("zad_audio", MODE_PRIVATE).edit().putBoolean("radio_paused", !shouldPlay).putBoolean("waiting_for_audio_focus", shouldPlay && !player.getPlayWhenReady() && !adhanPauseRequested).apply();
                updateRadioNotification(playbackTitle(), shouldPlay ? "يعمل الآن" : "متوقف مؤقتًا");
            } else {
                android.content.SharedPreferences saved = getSharedPreferences("zad_audio", MODE_PRIVATE);
                if (saved.getBoolean("radio_playing", false)) {
                    Intent restore = new Intent(this, RadioPlaybackService.class);
                    restore.putExtra("url", saved.getString("stream_url", null));
                    restore.putExtra("kind", saved.getString("active_kind", "radio"));
                    restore.putExtra("label", saved.getString("radio_title", "نداء"));
                    restore.putExtra("station", saved.getString("radio_station", ""));
                    restore.putExtra("local_path", saved.getString("stream_local_path", null));
                    restoreDuaQueueExtras(restore, saved);
                    intent = restore;
                } else return START_NOT_STICKY;
            }
            // If Android recreated the service after process eviction, the persisted stream
            // is restored below and remains in the foreground independently of the Activity.
        }
        if(intent!=null && ACTION_PAUSE_FOR_ADHAN.equals(intent.getAction())) {
            pauseForAdhan();
            // No active stream to preserve: do not leave an idle background service running.
            if (player == null) { stopSelf(); return START_NOT_STICKY; }
            return START_STICKY;
        }
        if(intent!=null && ACTION_RESUME_AFTER_ADHAN.equals(intent.getAction())) {
            resumeAfterAdhan();
            return player == null ? START_NOT_STICKY : START_STICKY;
        }
        createChannel();
        // Safety net for the five-second rule: if this service was started with
        // startForegroundService, Android kills the app when no notification appears in
        // time. Media3 takes the claim over once playback starts, but until then this
        // keeps us legal.
        try {
            Notification preparing = buildPlaybackNotification("نداء", "جارٍ تجهيز الصوت");
            if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIFICATION, preparing, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            else startForeground(NOTIFICATION, preparing);
        } catch (Exception error) {
            android.util.Log.w("ZadAlmoslem", "Preparing notification could not be posted", error);
        }
        // Media3 owns the foreground claim for a MediaSessionService: isPlaybackOngoing()
        // reads Media3's own "started in foreground" flag, not the player. Asking Media3
        // to post the notification is what actually keeps the service alive.
        requestForeground();
        startPlaybackWatchdog();
        String url=intent==null?null:intent.getStringExtra("url");
        String kind=intent==null?"radio":intent.getStringExtra("kind");
        boolean allowedRadio="https://service.webvideocore.net/CL1olYogIrDWvwqiIKK7eCxOS4PStqG9DuEjAr2ZjZQtvS3d4y9r0cvRhvS17SGN/a_7a4vuubc6mo8.m3u8".equals(url) ||
             "https://qurango.net/radio/tarateel".equals(url) ||
             "https://stream.radiojar.com/8s5u5tpdtwzuv".equals(url) ||
             "https://qurango.net/radio/mishary_alafasi".equals(url) ||
             "https://live.kwikmotion.com/sbrksaquranradiolive/srpksaquranradio/playlist.m3u8".equals(url) ||
             false;
        boolean allowedQuran=false,allowedLocal=false,allowedAudio=false;
        File localFile=null;
        String localPath=intent==null?null:intent.getStringExtra("local_path");
        if("dua".equals(kind)||"nasheed".equals(kind)){
            ArrayList<String> incomingUrls=intent==null?null:intent.getStringArrayListExtra("queue_urls");
            ArrayList<String> incomingTitles=intent==null?null:intent.getStringArrayListExtra("queue_titles");
            ArrayList<String> incomingPaths=intent==null?null:intent.getStringArrayListExtra("queue_local_paths");
            duaQueueUrls=new ArrayList<>();duaQueueTitles=new ArrayList<>();duaQueueLocalPaths=new ArrayList<>();
            if(incomingUrls!=null&&!incomingUrls.isEmpty()){
                duaQueueUrls.addAll(incomingUrls);
                for(int i=0;i<duaQueueUrls.size();i++){
                    duaQueueTitles.add(incomingTitles!=null&&i<incomingTitles.size()?incomingTitles.get(i):"دعاء");
                    duaQueueLocalPaths.add(incomingPaths!=null&&i<incomingPaths.size()?incomingPaths.get(i):"");
                }
            }else if(url!=null){duaQueueUrls.add(url);duaQueueTitles.add(intent==null?"الأدعية الصوتية":intent.getStringExtra("label"));duaQueueLocalPaths.add(localPath==null?"":localPath);}
            allowedAudio=!duaQueueUrls.isEmpty();
            for(int i=0;i<duaQueueUrls.size();i++){
                String path=i<duaQueueLocalPaths.size()?duaQueueLocalPaths.get(i):"";
                if(path!=null&&!path.isEmpty()&&isAllowedDuaLocalFile(path)){
                    if(i==0){try{localFile=new File(path).getCanonicalFile();allowedLocal=true;}catch(Exception ignored){}}
                    continue;
                }
                if("nasheed".equals(kind) ? !isAllowedNasheedUrl(duaQueueUrls.get(i)) : !isAllowedDuaUrl(duaQueueUrls.get(i)))allowedAudio=false;
            }
            if(allowedAudio){
                android.content.SharedPreferences.Editor qe=getSharedPreferences("zad_audio",MODE_PRIVATE).edit();
                String prefix="nasheed".equals(kind)?"nasheed_queue_":"dua_queue_";
                qe.putString(prefix+"urls",new JSONArray(duaQueueUrls).toString())
                  .putString(prefix+"titles",new JSONArray(duaQueueTitles).toString())
                  .putString(prefix+"local_paths",new JSONArray(duaQueueLocalPaths).toString()).apply();
            }
        }else{
            try {
                if("quran".equals(kind)&&localPath!=null){
                    File quranDir=new File(getFilesDir(),"quran").getCanonicalFile();
                    localFile=new File(localPath).getCanonicalFile();
                    allowedLocal=localFile.isFile()&&localFile.length()>10000&&localFile.getPath().startsWith(quranDir.getPath()+File.separator);
                }
                if(!allowedLocal){
                    android.net.Uri parsed=android.net.Uri.parse(url);
                    String host=parsed.getHost();
                    allowedQuran=("quran".equals(kind) || "quran_ayah".equals(kind)) && "https".equalsIgnoreCase(parsed.getScheme()) && host!=null &&
                        (("quran_ayah".equals(kind) && host.equalsIgnoreCase("cdn.islamic.network")) || host.equalsIgnoreCase("mp3quran.net") || host.toLowerCase().endsWith(".mp3quran.net") || host.equalsIgnoreCase("mp3quran.com") || host.toLowerCase().endsWith(".mp3quran.com"));
                    allowedAudio=("nasheed".equals(kind)||"ruqyah".equals(kind)) && "https".equalsIgnoreCase(parsed.getScheme()) && host!=null &&
                        (host.equalsIgnoreCase("archive.org") || host.toLowerCase().endsWith(".archive.org") || host.toLowerCase().endsWith(".us.archive.org") ||
                         host.equalsIgnoreCase("nourelquran.com") || host.equalsIgnoreCase("www.nourelquran.com"));
                }
                if("quran_ayah".equals(kind)){
                    ArrayList<String> incomingUrls=intent==null?null:intent.getStringArrayListExtra("queue_urls");
                    ArrayList<String> incomingTitles=intent==null?null:intent.getStringArrayListExtra("queue_titles");
                    duaQueueUrls=new ArrayList<>();duaQueueTitles=new ArrayList<>();duaQueueLocalPaths=new ArrayList<>();
                    if(incomingUrls!=null&&!incomingUrls.isEmpty())duaQueueUrls.addAll(incomingUrls);
                    else if(url!=null)duaQueueUrls.add(url);
                    for(int i=0;i<duaQueueUrls.size();i++){
                        String itemUrl=duaQueueUrls.get(i);android.net.Uri itemUri=android.net.Uri.parse(itemUrl);
                        String itemHost=itemUri.getHost();
                        if(!"https".equalsIgnoreCase(itemUri.getScheme())||itemHost==null||!itemHost.equalsIgnoreCase("cdn.islamic.network"))allowedQuran=false;
                        duaQueueTitles.add(incomingTitles!=null&&i<incomingTitles.size()?incomingTitles.get(i):"القرآن الكريم");
                        duaQueueLocalPaths.add("");
                    }
                    if(allowedQuran&&!duaQueueUrls.isEmpty()){
                        android.content.SharedPreferences.Editor qe=getSharedPreferences("zad_audio",MODE_PRIVATE).edit();
                        qe.putString("quran_ayah_queue_urls",new JSONArray(duaQueueUrls).toString())
                          .putString("quran_ayah_queue_titles",new JSONArray(duaQueueTitles).toString())
                          .putString("quran_ayah_queue_local_paths",new JSONArray(duaQueueLocalPaths).toString()).apply();
                    }
                }
            } catch(Exception ignored) {}
        }
        if(!allowedRadio && !allowedQuran && !allowedLocal && !allowedAudio) { stopRadio(); return START_NOT_STICKY; }
        String label=intent==null?null:intent.getStringExtra("label");
        getSharedPreferences("zad_audio",MODE_PRIVATE).edit().putBoolean("radio_playing",true).putBoolean("radio_ready",false).remove("radio_last_error").putString("active_kind",kind==null?"radio":kind).putString("radio_station",intent==null?"":intent.getStringExtra("station"))
          .putString("radio_title",label==null?defaultTitle(kind):label).putString("stream_url",url)
          .putString("stream_local_path",allowedLocal?localFile.getAbsolutePath():"")
          .putBoolean("radio_paused",false).putBoolean("waiting_for_audio_focus",false).apply();
        QuranHomeWidget.refreshAll(this);
        play(url,allowedLocal?localFile:null);
        return START_STICKY;
    }
    private boolean isAllowedNasheedUrl(String address){
        try{
            android.net.Uri parsed=android.net.Uri.parse(address);
            String host=parsed.getHost();
            if(!"https".equalsIgnoreCase(parsed.getScheme())||host==null)return false;
            return host.equalsIgnoreCase("archive.org")||host.toLowerCase().endsWith(".archive.org")||
                   host.equalsIgnoreCase("nourelquran.com")||host.equalsIgnoreCase("www.nourelquran.com");
        }catch(Exception e){return false;}
    }
    private boolean isAllowedDuaUrl(String address){
        try{android.net.Uri parsed=android.net.Uri.parse(address);String host=parsed.getHost();
            if(!"https".equalsIgnoreCase(parsed.getScheme())||host==null)return false;
            return host.equalsIgnoreCase("ourquraan.com")||host.equalsIgnoreCase("www.ourquraan.com")||
                   host.equalsIgnoreCase("archive.org")||host.toLowerCase().endsWith(".archive.org");
        }catch(Exception e){return false;}
    }
    private boolean isAllowedDuaLocalFile(String path){
        try{File candidate=new File(path).getCanonicalFile();File duaDir=new File(getFilesDir(),"duas").getCanonicalFile();
            File sharawy=new File(new File(getFilesDir(),"reminders"),"dua.mp3").getCanonicalFile();
            return candidate.isFile()&&candidate.length()>10000&&(candidate.getPath().startsWith(duaDir.getPath()+File.separator)||candidate.equals(sharawy));
        }catch(Exception e){return false;}
    }
    private void restoreDuaQueueExtras(Intent target,android.content.SharedPreferences saved){
        String kind=saved.getString("active_kind","");
        if(!"dua".equals(kind)&&!"nasheed".equals(kind)&&!"quran_ayah".equals(kind))return;
        String prefix="quran_ayah".equals(kind)?"quran_ayah_queue_":("nasheed".equals(kind)?"nasheed_queue_":"dua_queue_");
        target.putStringArrayListExtra("queue_urls",readStringArray(saved.getString(prefix+"urls","[]")));
        target.putStringArrayListExtra("queue_titles",readStringArray(saved.getString(prefix+"titles","[]")));
        target.putStringArrayListExtra("queue_local_paths",readStringArray(saved.getString(prefix+"local_paths","[]")));
    }
    private ArrayList<String> readStringArray(String raw){
        ArrayList<String> result=new ArrayList<>();try{JSONArray a=new JSONArray(raw);for(int i=0;i<a.length();i++)result.add(a.optString(i,""));}catch(Exception ignored){}return result;
    }
    // Move between available surahs for the currently selected reciter.
    private void playNextQuranSurah() { playQuranSurah(1,true); }
    private void playQuranSurah(int direction) { playQuranSurah(direction,false); }
    private void skipPlayback(boolean forward) {
        if(player==null)return;
        String kind=getSharedPreferences("zad_audio",MODE_PRIVATE).getString("active_kind","");
        if("quran".equals(kind)){playQuranSurah(forward?1:-1);return;}
        boolean resume=player.getPlayWhenReady()||resumeOnAudioFocusGain;
        if(forward){
            if(player.hasNextMediaItem())player.seekToNextMediaItem();
        }else if(player.hasPreviousMediaItem()){
            player.seekToPreviousMediaItem();
        }else if(player.getCurrentPosition()>2500L){
            player.seekTo(0L);
        }
        if(resume&&!adhanPauseRequested&&requestAudioFocus())player.play();
        else player.pause();
        updateRadioNotification(playbackTitle(),forward?"انتقل إلى المقطع التالي":"انتقل إلى المقطع السابق");
    }
    private void playQuranSurah(int direction,boolean forceResume) {
        android.content.SharedPreferences prefs=getSharedPreferences("zad_audio",MODE_PRIVATE);
        int current=prefs.getInt("last_quran_surah_id",0);
        String server=prefs.getString("last_quran_server","");
        String available=prefs.getString("last_quran_surah_list","");
        String reciter=prefs.getString("last_quran_reciter","القارئ");
        String storageKey=prefs.getString("last_quran_storage_key","unknown");
        if(current<1||current>114||server==null||server.trim().isEmpty())return;
        boolean resumePlayback=forceResume||(player!=null&&(player.getPlayWhenReady()||resumeOnAudioFocusGain));
        Set<Integer> surahs=new HashSet<>();
        if(available!=null)for(String part:available.split(",")){try{surahs.add(Integer.parseInt(part.trim()));}catch(Exception ignored){}}
        int target=current+direction;
        while(target>=1&&target<=114&&!surahs.isEmpty()&&!surahs.contains(target))target+=direction;
        if(target<1||target>114||(!surahs.isEmpty()&&!surahs.contains(target))){
            if(direction>0)stopRadio();
            return;
        }
        try{
            String base=server.endsWith("/")?server:server+"/";
            String nextUrl=base+String.format(java.util.Locale.US,"%03d.mp3",target);
            File quranDir=new File(getFilesDir(),"quran");
            File offline=new File(quranDir,"reciter_"+storageKey+"_surah_"+target+".mp3");
            File legacyOffline=new File(quranDir,"reciter_"+storageKey+"_surah_"+target+".mp3");
            File local=offline.isFile()&&offline.length()>10000?offline:(legacyOffline.isFile()&&legacyOffline.length()>10000?legacyOffline:null);
            String title="سورة رقم "+target+" — "+reciter;
            prefs.edit().putInt("last_quran_surah_id",target).putString("last_quran_url",nextUrl)
                    .putString("last_quran_title",title).putString("radio_title",title)
                    .putString("stream_url",nextUrl).putString("stream_local_path",local==null?"":local.getAbsolutePath())
                    .putBoolean("radio_playing",true).putBoolean("radio_paused",false).apply();
            QuranHomeWidget.refreshAll(this);
            Uri source=local==null?Uri.parse(nextUrl):Uri.fromFile(local);
            player.setMediaItem(MediaItem.fromUri(source));player.prepare();
            if(resumePlayback&&!adhanPauseRequested&&requestAudioFocus())player.play();else player.pause();
            updateRadioNotification(title,direction>0?"انتقل إلى السورة التالية":"انتقل إلى السورة السابقة");
        }catch(Exception e){
            android.util.Log.e("ZadAlmoslem","Could not change Quran surah",e);
            stopRadio();
        }
    }

    private void pauseForAdhan() {
        adhanPauseRequested = true;
        resumeOnAudioFocusGain = false;
        if (player == null || pausedForAdhan) return;
        resumeAfterAdhan = (player.getPlayWhenReady() || resumeOnAudioFocusGain) &&
                player.getPlaybackState() != Player.STATE_IDLE &&
                player.getPlaybackState() != Player.STATE_ENDED;
        resumeOnAudioFocusGain = false;
        if (!resumeAfterAdhan) return;
        positionBeforeAdhan = Math.max(0L, player.getCurrentPosition());
        pausedForAdhan = true;
        player.pause();
        android.util.Log.i("ZadAlmoslem", "Audio paused for adhan at " + positionBeforeAdhan);
    }

    private void resumeAfterAdhan() {
        adhanPauseRequested = false;
        boolean shouldResume = resumeAfterAdhan;
        long savedPosition = positionBeforeAdhan;
        pausedForAdhan = false;
        resumeAfterAdhan = false;
        if (player != null && shouldResume) {
            player.seekTo(savedPosition);
            resumeOnAudioFocusGain = true;
            if (requestAudioFocus()) {
                resumeOnAudioFocusGain = false;
                getSharedPreferences("zad_audio", MODE_PRIVATE).edit().putBoolean("waiting_for_audio_focus", false).apply();
                player.play();
                android.util.Log.i("ZadAlmoslem", "Audio resumed after adhan at " + savedPosition);
            } else {
                getSharedPreferences("zad_audio", MODE_PRIVATE).edit().putBoolean("waiting_for_audio_focus", true).apply();
                player.pause();
                android.util.Log.i("ZadAlmoslem", "Audio waiting for focus after adhan");
            }
        }
    }

    private void createChannel() {
        if(Build.VERSION.SDK_INT>=26) {
            NotificationManager nm=getSystemService(NotificationManager.class);
            NotificationChannel c=new NotificationChannel(CHANNEL,"إذاعة القرآن الكريم",NotificationManager.IMPORTANCE_LOW);
            c.setDescription("يظهر أثناء استمرار تشغيل الإذاعة في الخلفية"); nm.createNotificationChannel(c);
        }
    }
    private void play(String url,File localFile) {
        currentUrl = url;
        resetForNewMedia();
        try {
            String activeKind = getSharedPreferences("zad_audio", MODE_PRIVATE).getString("active_kind", "");
            String station = getSharedPreferences("zad_audio", MODE_PRIVATE).getString("radio_station", "");
            Map<String, String> requestHeaders = new HashMap<>();
            requestHeaders.put("Accept", "*/*");
            if ("radio".equals(activeKind) && "saudi".equals(station)) {
                requestHeaders.put("Referer", "https://radioplus.sba.sa/");
                requestHeaders.put("Origin", "https://radioplus.sba.sa");
            } else if ("radio".equals(activeKind) && "palestine".equals(station)) {
                requestHeaders.put("Icy-MetaData", "1");
                requestHeaders.put("Referer", "https://quran-radio.com/");
            } else if ("nasheed".equals(activeKind)) {
                String firstUrl = getSharedPreferences("zad_audio", MODE_PRIVATE).getString("stream_url", "");
                if (firstUrl != null && firstUrl.contains("nourelquran.com")) {
                    requestHeaders.put("Referer", "https://www.nourelquran.com/");
                    requestHeaders.put("Origin", "https://www.nourelquran.com");
                } else if (firstUrl != null && firstUrl.contains("archive.org")) {
                    requestHeaders.put("Referer", "https://archive.org/");
                }
            } else if ("ruqyah".equals(activeKind)) {
                requestHeaders.put("Referer", "https://archive.org/");
            }
            DefaultHttpDataSource.Factory httpFactory = new DefaultHttpDataSource.Factory()
                    .setUserAgent("Mozilla/5.0 (Linux; Android) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36 ZadAlmoslem")
                    .setDefaultRequestProperties(requestHeaders)
                    .setAllowCrossProtocolRedirects(true)
                    .setConnectTimeoutMs(20000)
                    .setReadTimeoutMs(45000);
            ensurePlayer();
            player.setAudioAttributes(new androidx.media3.common.AudioAttributes.Builder()
                    .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                    .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(), false);
            if (!listenerAttached) { listenerAttached = true;
            player.addListener(new Player.Listener() {
                @Override public void onPlaybackStateChanged(int state) {
                    if (state == Player.STATE_ENDED && "quran_ayah".equals(getSharedPreferences("zad_audio", MODE_PRIVATE).getString("active_kind", ""))) {
                        if(player!=null)player.pause();
                        getSharedPreferences("zad_audio",MODE_PRIVATE).edit().putBoolean("radio_playing",false).putBoolean("radio_paused",true).apply();
                        updateRadioNotification(playbackTitle(),"انتهت الآية الصوتية"); return;
                    }
                    if (state == Player.STATE_ENDED &&
                            "quran".equals(getSharedPreferences("zad_audio", MODE_PRIVATE).getString("active_kind", ""))) {
                        playNextQuranSurah();
                        return;
                    }
                    String endedKind=getSharedPreferences("zad_audio",MODE_PRIVATE).getString("active_kind","");
                    if(state==Player.STATE_ENDED && ("dua".equals(endedKind)||"nasheed".equals(endedKind))){
                        getSharedPreferences("zad_audio",MODE_PRIVATE).edit().putBoolean("radio_playing",false).putBoolean("radio_paused",true).apply();
                        updateRadioNotification(playbackTitle(),"nasheed".equals(endedKind)?"اكتملت قائمة الابتهالات":"اكتملت قائمة الأدعية");return;
                    }
                    if (state == Player.STATE_BUFFERING) {
                        getSharedPreferences("zad_audio", MODE_PRIVATE).edit().putBoolean("radio_ready", false).apply();
                        updateRadioNotification(playbackTitle(), "جارٍ الاتصال بالبث...");
                    } else if (state == Player.STATE_READY) {
                        consecutiveSkips = 0;
                        String active = getSharedPreferences("zad_audio", MODE_PRIVATE).getString("active_kind", "");
                        if ("radio".equals(active)) {
                            if (startupTimeout != null) playbackHandler.removeCallbacks(startupTimeout);
                            getSharedPreferences("zad_audio", MODE_PRIVATE).edit()
                                    .putBoolean("radio_ready", true).putBoolean("radio_playing", true)
                                    .remove("radio_last_error").apply();
                            QuranHomeWidget.refreshAll(RadioPlaybackService.this);
                            updateRadioNotification(playbackTitle(), "البث يعمل الآن");
                        } else {
                            getSharedPreferences("zad_audio", MODE_PRIVATE).edit().putBoolean("radio_ready", true).apply();
                            String title = ("quran".equals(active) || "quran_ayah".equals(active)) ? "استماع القرآن الكريم" :
                                    ("nasheed".equals(active) ? "الإنشاد والابتهالات" : ("dua".equals(active) ? playbackTitle() : "الرقية الشرعية"));
                            updateRadioNotification(title, "يعمل الآن");
                        }
                    }
                }
                @Override public void onMediaItemTransition(MediaItem mediaItem,int reason){
                    String active=getSharedPreferences("zad_audio",MODE_PRIVATE).getString("active_kind","");
                    if("radio".equals(active)&&mediaItem!=null&&player!=null){
                        // Next or previous moved to another station; keep the saved state in step.
                        int index=player.getCurrentMediaItemIndex();
                        if(index>=0&&index<RADIO_STATIONS.length){
                            getSharedPreferences("zad_audio",MODE_PRIVATE).edit()
                                    .putString("radio_station",RADIO_STATIONS[index][2])
                                    .putString("radio_title",RADIO_STATIONS[index][1])
                                    .putString("stream_url",RADIO_STATIONS[index][0])
                                    .putString("stream_local_path","")
                                    .putBoolean("radio_ready",false).apply();
                            updateRadioNotification(RADIO_STATIONS[index][1],"انتقل البث إلى المحطة التالية");
                        }
                        return;
                    }
                    if(mediaItem!=null && ("dua".equals(active)||"nasheed".equals(active)||"quran_ayah".equals(active))){
                        String title=mediaItem.mediaId==null?("nasheed".equals(active)?"الابتهالات الدينية":("quran_ayah".equals(active)?"القرآن الكريم":"الأدعية الصوتية")):mediaItem.mediaId;
                        getSharedPreferences("zad_audio",MODE_PRIVATE).edit().putString("radio_title",title).apply();
                        updateRadioNotification(title,"nasheed".equals(active)?"انتقل التشغيل تلقائيًا إلى الابتهال التالي":("quran_ayah".equals(active)?"انتقل التشغيل إلى الآية التالية":"انتقل التشغيل تلقائيًا إلى الدعاء التالي"));
                    }
                }
                @Override public void onIsPlayingChanged(boolean isPlaying) {
                    setPlaybackWakeLock(isPlaying);
                    getSharedPreferences("zad_audio", MODE_PRIVATE).edit().putBoolean("radio_paused", player == null || !player.getPlayWhenReady()).apply();
                    updateRadioNotification(playbackTitle(), isPlaying ? "يعمل الآن" : "متوقف مؤقتًا");
                }
                @Override public void onPlayerError(PlaybackException error) {
                    // Cancel the startup timeout so it cannot overwrite the real playback error.
                    if (startupTimeout != null) {
                        playbackHandler.removeCallbacks(startupTimeout);
                        startupTimeout = null;
                    }
                    String detail = error.getErrorCodeName() + ": " +
                            (error.getMessage() == null ? error.toString() : error.getMessage());
                    String failedKind = getSharedPreferences("zad_audio", MODE_PRIVATE).getString("active_kind", "");
                    // A bad or removed recording must not kill the rest of the sheikh playlist.
                    if (("nasheed".equals(failedKind) || "dua".equals(failedKind) || "quran_ayah".equals(failedKind) || "radio".equals(failedKind))
                            && player != null && player.hasNextMediaItem() && consecutiveSkips < 5) {
                        consecutiveSkips++;
                        android.util.Log.w("ZadAlmoslem", "Skipping unavailable track and trying the next one: " + detail);
                        player.seekToNextMediaItem();
                        player.prepare();
                        if (!adhanPauseRequested && requestAudioFocus()) player.play();
                        updateRadioNotification(playbackTitle(), "تعذر هذا التسجيل؛ جارٍ تشغيل المقطع التالي");
                        return;
                    }
                    getSharedPreferences("zad_audio", MODE_PRIVATE).edit()
                            .putBoolean("radio_ready", false).putBoolean("radio_playing", false)
                            .putString("radio_last_error", detail).apply();
                    QuranHomeWidget.refreshAll(RadioPlaybackService.this);
                    android.util.Log.e("ZadAlmoslem", "Audio playback failed: " + currentUrl, error);
                    showRadioFailure(detail);
                    try { if (player != null) player.stop(); } catch (Exception ignored) {}
                }
            });
            }
            setSourcesFor(activeKind, url, localFile, httpFactory);
            if (adhanPauseRequested) {
                positionBeforeAdhan = 0L;
                resumeAfterAdhan = true;
                pausedForAdhan = true;
                player.pause();
                requestForeground();
                android.util.Log.i("ZadAlmoslem", "Playback is waiting for the adhan to finish");
            } else {
                resumeOnAudioFocusGain = true;
                if (requestAudioFocus()) {
                    resumeOnAudioFocusGain = false;
                    getSharedPreferences("zad_audio", MODE_PRIVATE).edit().putBoolean("waiting_for_audio_focus", false).apply();
                    player.play();
                } else {
                    getSharedPreferences("zad_audio", MODE_PRIVATE).edit().putBoolean("waiting_for_audio_focus", true).apply();
                    player.pause();
                    retryAudioFocus(5);
                }
            }
            if ("radio".equals(getSharedPreferences("zad_audio", MODE_PRIVATE).getString("active_kind", ""))) {
                startupTimeout = () -> {
                    startupTimeout = null;
                    if (player != null && player.getPlaybackState() != Player.STATE_READY) {
                        String timeoutMessage = "انتهت مهلة الاتصال بالمحطة المختارة";
                        getSharedPreferences("zad_audio", MODE_PRIVATE).edit()
                                .putBoolean("radio_ready", false).putBoolean("radio_playing", false)
                                .putString("radio_last_error", timeoutMessage).apply();
                        try { player.stop(); } catch (Exception ignored) {}
                        QuranHomeWidget.refreshAll(RadioPlaybackService.this);
                        showRadioFailure(timeoutMessage);
                    }
                };
                playbackHandler.postDelayed(startupTimeout, 20000);
            }
        } catch(Exception e) {
            getSharedPreferences("zad_audio", MODE_PRIVATE).edit()
                    .putBoolean("radio_ready", false)
                    .putString("radio_last_error", e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()).apply();
            stopRadio();
        }
    }
    @Override public void onCreate() {
        super.onCreate();
        createChannel();
        ensurePlayer();
        mediaSession = new MediaSession.Builder(this, player)
                .setCallback(new SessionCallback())
                .setSessionActivity(openAppIntent())
                .build();
        setMediaNotificationProvider(new RadioNotificationProvider());
    }

    // Media3 asks for the session every time a controller (system UI, lock screen,
    // Bluetooth, Android Auto) connects. Returning the same session is what lets
    // playback continue and stay controllable after the app leaves the foreground.
    @Override public MediaSession onGetSession(MediaSession.ControllerInfo controllerInfo) {
        return mediaSession;
    }

    private void ensurePlayer() {
        if (player != null) return;
        player = new ExoPlayer.Builder(this)
                .setWakeMode(C.WAKE_MODE_NETWORK)
                // Per-ayah Quran audio arrives as many small files; a deeper buffer keeps
                // playback continuous when the connection hiccups between them.
                .setLoadControl(new androidx.media3.exoplayer.DefaultLoadControl.Builder()
                        .setBufferDurationsMs(30000, 120000, 2500, 5000)
                        .setPrioritizeTimeOverSizeThresholds(true)
                        .build())
                .build();
        player.setAudioAttributes(new androidx.media3.common.AudioAttributes.Builder()
                .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(), false);
        // Pause when wired headphones are unplugged or a Bluetooth headset drops.
        player.setHandleAudioBecomingNoisy(true);
    }

    private void resetForNewMedia() {
        if (startupTimeout != null) { playbackHandler.removeCallbacks(startupTimeout); startupTimeout = null; }
        abandonAudioFocus();
        setPlaybackWakeLock(false);
        try { if (player != null) { player.stop(); player.clearMediaItems(); } } catch (Exception ignored) {}
    }

    private PendingIntent openAppIntent() {
        String kind = getSharedPreferences("zad_audio", MODE_PRIVATE).getString("active_kind", "radio");
        Class<?> destination = "dua".equals(kind) ? MainActivity.class :
                ("quran_ayah".equals(kind) ? QuranTextActivity.class : ("quran".equals(kind) ? QuranListeningActivity.class :
                "ruqyah".equals(kind) ? RuqyahActivity.class : RadioActivity.class));
        Intent open = new Intent(this, destination);
        open.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(this, 7411, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private DefaultHttpDataSource.Factory httpFactoryFor(String activeKind, String station, String firstUrl) {
        Map<String, String> requestHeaders = new HashMap<>();
        requestHeaders.put("Accept", "*/*");
        if ("radio".equals(activeKind) && "saudi".equals(station)) {
            requestHeaders.put("Referer", "https://radioplus.sba.sa/");
            requestHeaders.put("Origin", "https://radioplus.sba.sa");
        } else if ("radio".equals(activeKind) && "palestine".equals(station)) {
            requestHeaders.put("Icy-MetaData", "1");
            requestHeaders.put("Referer", "https://quran-radio.com/");
        } else if ("nasheed".equals(activeKind)) {
            if (firstUrl != null && firstUrl.contains("nourelquran.com")) {
                requestHeaders.put("Referer", "https://www.nourelquran.com/");
                requestHeaders.put("Origin", "https://www.nourelquran.com");
            } else if (firstUrl != null && firstUrl.contains("archive.org")) {
                requestHeaders.put("Referer", "https://archive.org/");
            }
        } else if ("ruqyah".equals(activeKind)) {
            requestHeaders.put("Referer", "https://archive.org/");
        }
        return new DefaultHttpDataSource.Factory()
                .setUserAgent("Mozilla/5.0 (Linux; Android) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36 ZadAlmoslem")
                .setDefaultRequestProperties(requestHeaders)
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(20000)
                .setReadTimeoutMs(45000);
    }

    private MediaSource buildSource(String url, File localFile, String title, DataSource.Factory factory) {
        Uri uri = localFile != null ? Uri.fromFile(localFile) : Uri.parse(url);
        MediaItem item = new MediaItem.Builder()
                .setUri(uri)
                .setMediaMetadata(new MediaMetadata.Builder()
                        .setTitle(title == null ? playbackTitle() : title)
                        .setArtist("نداء – صلاة وذكر وقرآن")
                        .setArtworkUri(Uri.parse("android.resource://com.zad.almoslem/drawable/ic_launcher_round"))
                        .build())
                .build();
        // Keep explicit MIME selection for HLS playlists only. Progressive radio streams
        // may be MP3, AAC or ICY-wrapped; let Media3 sniff the response instead.
        if (localFile == null && url != null && url.toLowerCase().contains(".m3u8")) {
            return new HlsMediaSource.Factory(factory).createMediaSource(item);
        }
        return localFile != null
                ? new DefaultMediaSourceFactory(this).createMediaSource(item)
                : new DefaultMediaSourceFactory(factory).createMediaSource(item);
    }

    private void setSourcesFor(String activeKind, String url, File localFile, DefaultHttpDataSource.Factory httpFactory) {
        ArrayList<MediaSource> sources = new ArrayList<>();
        playbackStartIndex = 0;
        if ("radio".equals(activeKind)) {
            // The whole station list is one queue, so next and previous in the
            // notification and on the lock screen move between stations.
            int start = 0;
            for (int i = 0; i < RADIO_STATIONS.length; i++) if (RADIO_STATIONS[i][0].equals(url)) start = i;
            for (String[] stationDef : RADIO_STATIONS) {
                sources.add(buildSource(stationDef[0], null, stationDef[1], httpFactoryFor(activeKind, stationDef[2], stationDef[0])));
            }
            playbackStartIndex = start;
        } else if (("dua".equals(activeKind) || "nasheed".equals(activeKind) || "quran_ayah".equals(activeKind)) && !duaQueueUrls.isEmpty()) {
            for (int i = 0; i < duaQueueUrls.size(); i++) {
                String itemPath = i < duaQueueLocalPaths.size() ? duaQueueLocalPaths.get(i) : "";
                File itemLocal = itemPath == null || itemPath.isEmpty() ? null : (isAllowedDuaLocalFile(itemPath) ? new File(itemPath) : null);
                String itemTitle = i < duaQueueTitles.size() ? duaQueueTitles.get(i) : ("quran_ayah".equals(activeKind) ? "القرآن الكريم" : "دعاء");
                sources.add(buildSource(duaQueueUrls.get(i), itemLocal, itemTitle, httpFactory));
            }
        } else {
            sources.add(buildSource(url, localFile, playbackTitle(), httpFactory));
        }
        player.setMediaSources(sources, playbackStartIndex, 0L);
        player.prepare();
    }

    // Exposes transport commands to anything outside the app: the notification,
    // the lock screen, Bluetooth headsets and Android Auto.
    private final class SessionCallback implements MediaSession.Callback {
        @Override public MediaSession.ConnectionResult onConnect(MediaSession session, MediaSession.ControllerInfo controllerInfo) {
            Player.Commands commands = session.getPlayer().getAvailableCommands().buildUpon()
                    .add(Player.COMMAND_PLAY_PAUSE)
                    .add(Player.COMMAND_STOP)
                    .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .build();
            return new MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailablePlayerCommands(commands)
                    .build();
        }
        @Override public int onPlayerCommandRequest(MediaSession session, MediaSession.ControllerInfo controllerInfo, int command) {
            if (command == Player.COMMAND_STOP) {
                playbackHandler.post(RadioPlaybackService.this::stopRadio);
                return SessionResult.RESULT_SUCCESS;
            }
            if (command == Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM) {
                playbackHandler.post(() -> skipPlayback(true));
                return SessionResult.RESULT_SUCCESS;
            }
            if (command == Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM) {
                playbackHandler.post(() -> skipPlayback(false));
                return SessionResult.RESULT_SUCCESS;
            }
            return SessionResult.RESULT_SUCCESS;
        }
    }

    private boolean hasQuranNeighbour(boolean forward) {
        android.content.SharedPreferences p = getSharedPreferences("zad_audio", MODE_PRIVATE);
        String list = p.getString("last_quran_surah_list", "");
        int current = p.getInt("last_quran_surah_id", 0);
        if (list == null || list.isEmpty() || current < 1) return false;
        int previous = -1, next = -1;
        for (String part : list.split(",")) {
            int id;
            try { id = Integer.parseInt(part.trim()); } catch (Exception e) { continue; }
            if (id < 1 || id > 114 || id == current) continue;
            if (id < current && (previous < 0 || id > previous)) previous = id;
            if (id > current && (next < 0 || id < next)) next = id;
        }
        return forward ? next > 0 : previous > 0;
    }

    private boolean canSkip(boolean forward) {
        if (player == null) return false;
        String kind = getSharedPreferences("zad_audio", MODE_PRIVATE).getString("active_kind", "");
        if ("quran".equals(kind)) return hasQuranNeighbour(forward);
        return forward
                ? player.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                : player.isCommandAvailable(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM);
    }

    // One notification, owned by the media session, with the same controls as the lock screen.
    private final class RadioNotificationProvider implements MediaNotification.Provider {
        @Override public MediaNotification createNotification(MediaSession session, ImmutableList<CommandButton> customLayout,
                MediaNotification.ActionFactory actionFactory, MediaNotification.Provider.Callback onNotificationChanged) {
            Player p = session.getPlayer();
            boolean playing = p.getPlayWhenReady() && p.getPlaybackState() != Player.STATE_ENDED;
            NotificationCompat.Builder b = new NotificationCompat.Builder(RadioPlaybackService.this, CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_media_play)
                    .setContentTitle(playbackTitle())
                    .setContentText(p.getPlaybackState() == Player.STATE_BUFFERING ? "جارٍ الاتصال بالبث..."
                            : (playing ? "يعمل الآن" : "متوقف مؤقتًا"))
                    .setContentIntent(openAppIntent())
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setShowWhen(false)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
                    .setPriority(NotificationCompat.PRIORITY_LOW);
            boolean hasPrevious = canSkip(false), hasNext = canSkip(true);
            ArrayList<Integer> compact = new ArrayList<>();
            if (hasPrevious) {
                compact.add(compact.size());
                b.addAction(actionFactory.createMediaAction(session,
                        IconCompat.createWithResource(RadioPlaybackService.this, android.R.drawable.ic_media_previous),
                        "السابق", Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM));
            }
            compact.add(compact.size());
            b.addAction(actionFactory.createMediaAction(session,
                    IconCompat.createWithResource(RadioPlaybackService.this, playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play),
                    playing ? "إيقاف مؤقت" : "استئناف", Player.COMMAND_PLAY_PAUSE));
            if (hasNext) {
                compact.add(compact.size());
                b.addAction(actionFactory.createMediaAction(session,
                        IconCompat.createWithResource(RadioPlaybackService.this, android.R.drawable.ic_media_next),
                        "التالي", Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM));
            }
            compact.add(compact.size());
            b.addAction(actionFactory.createMediaAction(session,
                    IconCompat.createWithResource(RadioPlaybackService.this, android.R.drawable.ic_menu_close_clear_cancel),
                    "إيقاف", Player.COMMAND_STOP));
            int[] compactView = new int[Math.min(3, compact.size())];
            for (int i = 0; i < compactView.length; i++) compactView[i] = compact.get(i);
            b.setStyle(new androidx.media.app.NotificationCompat.MediaStyle()
                    .setMediaSession(android.support.v4.media.session.MediaSessionCompat.Token.fromToken(session.getPlatformToken()))
                    .setShowActionsInCompactView(compactView));
            return new MediaNotification(NOTIFICATION, b.build());
        }
        @Override public boolean handleCustomCommand(MediaSession session, String action, Bundle extras) { return false; }
    }

    private void requestForeground() {
        try {
            if (mediaSession != null) onUpdateNotification(mediaSession, true);
        } catch (Exception error) {
            android.util.Log.w("ZadAlmoslem", "Could not ask Media3 for the foreground notification", error);
        }
    }

    private final Runnable watchdog = new Runnable() {
        @Override public void run() {
            try {
                boolean wanted = player != null && (player.getPlayWhenReady() || resumeOnAudioFocusGain || (adhanPauseRequested && resumeAfterAdhan));
                boolean userPaused = getSharedPreferences("zad_audio", MODE_PRIVATE).getBoolean("radio_paused", false);
                if (player != null && !player.getPlayWhenReady() && !userPaused && !adhanPauseRequested) {
                    android.util.Log.w("ZadAlmoslem", "Unexplained pause while the service is alive; resuming playback");
                    if (requestAudioFocus()) player.play();
                    requestForeground();
                }
                if (wanted && !isPlaybackOngoing()) {
                    android.util.Log.i("ZadAlmoslem", "Playback wanted but service was not foreground; re-asserting it");
                    requestForeground();
                }
            } catch (Exception error) {
                android.util.Log.w("ZadAlmoslem", "Playback watchdog could not re-assert foreground", error);
            }
            playbackHandler.postDelayed(this, 4000);
        }
    };

    private void startPlaybackWatchdog() {
        playbackHandler.removeCallbacks(watchdog);
        playbackHandler.postDelayed(watchdog, 2000);
    }

    private void retryAudioFocus(int attemptsLeft) {
        playbackHandler.postDelayed(() -> {
            if (player == null || adhanPauseRequested) return;
            if (requestAudioFocus()) {
                resumeOnAudioFocusGain = false;
                getSharedPreferences("zad_audio", MODE_PRIVATE).edit().putBoolean("waiting_for_audio_focus", false).apply();
                player.play();
                requestForeground();
                android.util.Log.i("ZadAlmoslem", "Audio focus granted on retry; playback resumed");
            } else if (attemptsLeft > 1) {
                retryAudioFocus(attemptsLeft - 1);
            } else {
                android.util.Log.w("ZadAlmoslem", "Audio focus still refused after retries");
            }
        }, 3000);
    }

    private void handleAudioFocusChange(int focusChange) {
        android.util.Log.i("ZadAlmoslem", "onAudioFocusChange: " + focusChange);
        if (focusChange == AudioManager.AUDIOFOCUS_GAIN) {
            focusHeld = true;
            if (player != null && resumeOnAudioFocusGain && !adhanPauseRequested) {
                resumeOnAudioFocusGain = false;
                getSharedPreferences("zad_audio", MODE_PRIVATE).edit().putBoolean("waiting_for_audio_focus", false).apply();
                player.play();
                android.util.Log.i("ZadAlmoslem", "Audio resumed after external audio focus returned");
            }
            return;
        }
        if (focusChange == AudioManager.AUDIOFOCUS_LOSS) {
            focusHeld = false;
            // A LOSS that lands right after our own request is the framework echoing our
            // request back at us, not another app taking the audio. Ignore it.
            if (android.os.SystemClock.elapsedRealtime() - lastFocusRequestAt < 1500) {
                android.util.Log.i("ZadAlmoslem", "Ignoring self-inflicted audio focus loss");
                return;
            }
            resumeOnAudioFocusGain = false;
            if (player != null && player.getPlayWhenReady()) {
                player.pause();
                android.util.Log.i("ZadAlmoslem", "Audio stopped after permanent audio focus loss");
            }
            getSharedPreferences("zad_audio", MODE_PRIVATE).edit().putBoolean("waiting_for_audio_focus", false).apply();
            return;
        }
        if (focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT ||
                focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
            focusHeld = false;
            if (player != null && player.getPlayWhenReady()) {
                if (!adhanPauseRequested) resumeOnAudioFocusGain = true;
                getSharedPreferences("zad_audio", MODE_PRIVATE).edit().putBoolean("waiting_for_audio_focus", !adhanPauseRequested && resumeOnAudioFocusGain).apply();
                player.pause();
                android.util.Log.i("ZadAlmoslem", "Audio paused after external audio focus loss: " + focusChange);
            }
        }
    }

    private boolean requestAudioFocus() {
        if (audioManager == null) audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        if (audioManager == null) return false;
        // Asking again while we already hold focus makes the framework deliver a LOSS to our
        // own listener, which paused the player and never resumed it. One request, one hold.
        if (focusHeld) return true;
        lastFocusRequestAt = android.os.SystemClock.elapsedRealtime();
        if (Build.VERSION.SDK_INT >= 26) {
            if (audioFocusRequest == null) {
                android.media.AudioAttributes attributes = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build();
                audioFocusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                        .setAudioAttributes(attributes)
                        .setOnAudioFocusChangeListener(audioFocusListener, playbackHandler)
                        .setAcceptsDelayedFocusGain(true)
                        .setWillPauseWhenDucked(true)
                        .build();
            }
            int result = audioManager.requestAudioFocus(audioFocusRequest);
            android.util.Log.i("ZadAlmoslem", "requestAudioFocus -> " + result);
            // DELAYED means focus was granted but we must wait for the GAIN callback; that is
            // not a refusal and must not leave the player paused.
            if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) { focusHeld = true; return true; }
            if (result == AudioManager.AUDIOFOCUS_REQUEST_DELAYED) { focusHeld = true; return true; }
            return false;
        }
        int result = audioManager.requestAudioFocus(audioFocusListener,
                AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        android.util.Log.i("ZadAlmoslem", "requestAudioFocus (legacy) -> " + result);
        if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) { focusHeld = true; return true; }
        return false;
    }

    private void abandonAudioFocus() {
        if (audioManager == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 26 && audioFocusRequest != null)
                audioManager.abandonAudioFocusRequest(audioFocusRequest);
            else
                audioManager.abandonAudioFocus(audioFocusListener);
        } catch (Exception ignored) {}
        focusHeld = false;
        resumeOnAudioFocusGain = false;
    }

    private String defaultTitle(String kind) {
        if ("quran".equals(kind) || "quran_ayah".equals(kind)) return "استماع القرآن الكريم";
        if ("ruqyah".equals(kind)) return "الرقية الشرعية";
        if ("nasheed".equals(kind)) return "الإنشاد والابتهالات";
        if ("dua".equals(kind)) return "الأدعية الصوتية";
        return "إذاعة القرآن الكريم";
    }

    private String playbackTitle() {
        android.content.SharedPreferences p=getSharedPreferences("zad_audio",MODE_PRIVATE);
        String title=p.getString("radio_title","");
        return title.isEmpty()?defaultTitle(p.getString("active_kind","radio")):title;
    }

    private Notification buildPlaybackNotification(String title, String message) {
        String kind = getSharedPreferences("zad_audio", MODE_PRIVATE).getString("active_kind", "radio");
        Class<?> destination = "dua".equals(kind) ? MainActivity.class :
                ("quran_ayah".equals(kind) ? QuranTextActivity.class : ("quran".equals(kind) ? QuranListeningActivity.class :
                "ruqyah".equals(kind) ? RuqyahActivity.class : RadioActivity.class));
        Intent open = new Intent(this, destination);
        open.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if ("quran_ayah".equals(kind)) { android.content.SharedPreferences prefs=getSharedPreferences("zad_audio",MODE_PRIVATE); open.putExtra("surah_number",prefs.getInt("current_ayah_surah",1)); open.putExtra("target_ayah",prefs.getInt("current_ayah_number",1)); }
        PendingIntent content = PendingIntent.getActivity(this, 7411, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        boolean playing = player != null && (player.getPlayWhenReady() || resumeOnAudioFocusGain || (adhanPauseRequested && resumeAfterAdhan));
        Intent toggle = new Intent(this, RadioPlaybackService.class);
        toggle.setAction(ACTION_TOGGLE);
        PendingIntent toggleAction = PendingIntent.getService(this, 7413, toggle,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent stop = new Intent(this, RadioPlaybackService.class);
        stop.setAction(ACTION_STOP);
        PendingIntent stopAction = PendingIntent.getService(this, 7412, stop,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        boolean supportsSkip="quran".equals(kind)||"quran_ayah".equals(kind)||"nasheed".equals(kind)||"dua".equals(kind);
        Intent previous = new Intent(this, RadioPlaybackService.class);
        previous.setAction(ACTION_PREVIOUS);
        PendingIntent previousAction = PendingIntent.getService(this, 7414, previous,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent next = new Intent(this, RadioPlaybackService.class);
        next.setAction(ACTION_NEXT);
        PendingIntent nextAction = PendingIntent.getService(this, 7415, next,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        Notification.MediaStyle mediaStyle=mediaSession!=null
                ? new Notification.MediaStyle().setMediaSession(mediaSession.getPlatformToken())
                : new Notification.MediaStyle();
        if(supportsSkip)mediaStyle.setShowActionsInCompactView(0,1,2);
        else mediaStyle.setShowActionsInCompactView(0,1);
        b.setSmallIcon(android.R.drawable.ic_media_play)
                .setCategory(Notification.CATEGORY_TRANSPORT)
                .setPriority(Notification.PRIORITY_LOW)
                .setContentTitle(title == null ? "نداء – صلاة وذكر وقرآن" : title)
                .setContentText(message == null ? "تشغيل صوتي في الخلفية" : message)
                .setContentIntent(content).setOngoing(true).setOnlyAlertOnce(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setStyle(mediaStyle);
        if(supportsSkip)b.addAction(android.R.drawable.ic_media_previous,"السابق",previousAction);
        b.addAction(playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                playing ? "إيقاف مؤقت" : "استئناف", toggleAction);
        if(supportsSkip)b.addAction(android.R.drawable.ic_media_next,"التالي",nextAction);
        b.addAction(android.R.drawable.ic_menu_close_clear_cancel, "إيقاف", stopAction);
        return b.build();
    }

    private void updateRadioNotification(String title, String message) {
        try {
            // While a media session exists the notification belongs to Media3, which keeps
            // it in step with the player. Posting a second copy here would make the two
            // fight over the same notification id.
            if (mediaSession != null) return;
            Notification n = buildPlaybackNotification(title, message);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.notify(NOTIFICATION, n);
        } catch (Exception e) {
            android.util.Log.e("ZadAlmoslem", "Could not update radio notification", e);
        }
    }

    private void showRadioFailure(String detail) {
        try {
            String kind = getSharedPreferences("zad_audio", MODE_PRIVATE).getString("active_kind", "radio");
            Class<?> destination = "dua".equals(kind) ? MainActivity.class : MainActivity.class;
            Intent open = new Intent(this, destination);
            PendingIntent content = PendingIntent.getActivity(this, 7411, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Intent stop = new Intent(this, RadioPlaybackService.class);
            stop.setAction(ACTION_STOP);
            PendingIntent stopAction = PendingIntent.getService(this, 7412, stop,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
            String message = detail == null ? "تعذر استقبال البث" : detail;
            if (message.length() > 110) message = message.substring(0, 110);
            b.setSmallIcon(android.R.drawable.ic_dialog_alert)
                    .setContentTitle("تعذر تشغيل الصوت")
                    .setContentText(message)
                    .setStyle(new Notification.BigTextStyle().bigText(message))
                    .setContentIntent(content).setOngoing(true)
                    .addAction(android.R.drawable.ic_media_pause, "إغلاق", stopAction);
            getSystemService(NotificationManager.class).notify(NOTIFICATION, b.build());
        } catch (Exception e) {
            android.util.Log.e("ZadAlmoslem", "Could not show radio error notification", e);
        }
    }
    private void setPlaybackWakeLock(boolean playing) {
        try {
            if (playing) {
                if (playbackWakeLock == null) {
                    PowerManager powerManager = (PowerManager) getSystemService(POWER_SERVICE);
                    if (powerManager != null) {
                        playbackWakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,
                                "ZadAlmoslem:AudioPlayback");
                        playbackWakeLock.setReferenceCounted(false);
                    }
                }
                if (playbackWakeLock != null && !playbackWakeLock.isHeld()) playbackWakeLock.acquire();
            } else if (playbackWakeLock != null && playbackWakeLock.isHeld()) {
                playbackWakeLock.release();
            }
        } catch (Exception e) {
            android.util.Log.w("ZadAlmoslem", "Could not update playback wake lock", e);
        }
    }
    private void releasePlayer() {
        setPlaybackWakeLock(false);
        abandonAudioFocus();
        if (startupTimeout != null) {
            playbackHandler.removeCallbacks(startupTimeout);
            startupTimeout = null;
        }
        if (mediaSession != null) {
            try { mediaSession.release(); } catch (Exception ignored) {}
            mediaSession = null;
        }
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) {}
            try { player.release(); } catch (Exception ignored) {}
            player = null;
        }
    }
    private void stopRadio() { adhanPauseRequested=false; pausedForAdhan=false; resumeAfterAdhan=false; getSharedPreferences("zad_audio",MODE_PRIVATE).edit().putBoolean("radio_playing",false).putBoolean("radio_ready",false).putString("active_kind","").putString("radio_title","").remove("stream_url").remove("stream_local_path").remove("dua_queue_urls").remove("dua_queue_titles").remove("dua_queue_local_paths")
        .remove("nasheed_queue_urls").remove("nasheed_queue_titles").remove("nasheed_queue_local_paths")
        .putBoolean("radio_paused",false).putBoolean("waiting_for_audio_focus",false).apply(); QuranHomeWidget.refreshAll(this); resetForNewMedia(); stopForeground(true); stopSelf(); }
    @Override public void onTaskRemoved(Intent rootIntent) {
        // Keep the user-started media session visible when the app is swiped from Recents.
        android.content.SharedPreferences saved = getSharedPreferences("zad_audio", MODE_PRIVATE);
        if (player != null && saved.getBoolean("radio_playing", false)) {
            try {
                Notification notification = buildPlaybackNotification(
                        playbackTitle(), player.isPlaying() ? "يعمل في الخلفية" : "متوقف مؤقتًا");
                if (Build.VERSION.SDK_INT >= 29) {
                    startForeground(NOTIFICATION, notification,
                            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
                } else {
                    startForeground(NOTIFICATION, notification);
                }
                android.util.Log.i("ZadAlmoslem", "Foreground media playback retained after task removal");
            } catch (Exception e) {
                android.util.Log.e("ZadAlmoslem", "Could not reaffirm foreground playback", e);
            }
        }
        // Do not stop the service here. A user force-stop from Android Settings is
        // intentionally respected by the operating system and cannot be bypassed.
    }
    @Override public void onDestroy(){releasePlayer();super.onDestroy();}
    @Override public IBinder onBind(Intent intent){return null;}
}
