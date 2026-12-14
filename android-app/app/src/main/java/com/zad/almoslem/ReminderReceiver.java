package com.zad.almoslem;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import java.util.Calendar;

public class ReminderReceiver extends BroadcastReceiver {
    public static final String CHANNEL_ID = "zad_reminders";
    private static final String PRAYER_CHANNEL_ID = "zad_prayer_alerts_v3";
    private static final String PRAYER_TONE_CHANNEL_ID = "zad_prayer_tone";
    private static final String IQAMA_CHANNEL_ID = "zad_iqama_v2";
    private static final String IQAMA_PLAYBACK_CHANNEL_ID = "zad_iqama_v2_playback";
    private static final String GENTLE_CHANNEL_ID = "zad_gentle_reminders_v3";
    private static final String AUDIO_FALLBACK_CHANNEL_ID = "zad_reminder_audio_fallback_v3";
    private static final String POWER_SAVER_CHANNEL_ID = "zad_power_saver_visual_v1";
    private static final String POWER_SAVER_PRAYER_CHANNEL_ID = "zad_power_saver_prayer_visual_v1";

    public static void scheduleDaily(Context context, String key, int hour, int minute, String title) {
        android.content.SharedPreferences p=context.getSharedPreferences("zad_reminders", Context.MODE_PRIVATE);
        p.edit().putInt(key+"_hour",hour).putInt(key+"_minute",minute).putString(key+"_title",title).putBoolean(key+"_enabled",true).apply();
        Calendar c=Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY,hour); c.set(Calendar.MINUTE,minute); c.set(Calendar.SECOND,0); c.set(Calendar.MILLISECOND,0);
        if(c.getTimeInMillis()<=System.currentTimeMillis()) c.add(Calendar.DAY_OF_YEAR,1);
        schedule(context,key,c.getTimeInMillis(),title,true);
    }
    public static void cancelDaily(Context context,String key) {
        context.getSharedPreferences("zad_reminders",Context.MODE_PRIVATE).edit().putBoolean(key+"_enabled",false).apply();
        cancel(context,key);
    }

    public static void setGentleRemindersEnabled(Context context, boolean enabled) {
        android.content.SharedPreferences p=context.getSharedPreferences("zad_reminders",Context.MODE_PRIVATE);
        p.edit().putBoolean("gentle_enabled",enabled).apply();
        if(enabled) scheduleGentleReminder(context); else cancel(context,"gentle_reminder");
    }
    public static void setGentleReminderInterval(Context context,int hours) {
        int safe=Math.max(1,Math.min(6,hours));
        context.getSharedPreferences("zad_reminders",Context.MODE_PRIVATE).edit().putInt("gentle_interval_hours",safe).apply();
        scheduleGentleReminder(context);
    }
    public static void scheduleGentleReminder(Context context) {
        android.content.SharedPreferences p=context.getSharedPreferences("zad_reminders",Context.MODE_PRIVATE);
        if(!p.getBoolean("gentle_enabled",false)){cancel(context,"gentle_reminder");return;}
        int hours=Math.max(1,Math.min(6,p.getInt("gentle_interval_hours",3)));
        int startHour=Math.max(0,Math.min(23,p.getInt("gentle_start_hour",9)));
        int startMinute=Math.max(0,Math.min(59,p.getInt("gentle_start_minute",0)));
        Calendar next=Calendar.getInstance();
        next.set(Calendar.HOUR_OF_DAY,startHour);
        next.set(Calendar.MINUTE,startMinute);
        next.set(Calendar.SECOND,0);
        next.set(Calendar.MILLISECOND,0);
        long intervalMillis=hours*60L*60L*1000L;
        if(next.getTimeInMillis()<=System.currentTimeMillis()){
            long elapsed=System.currentTimeMillis()-next.getTimeInMillis();
            long steps=(elapsed/intervalMillis)+1L;
            next.setTimeInMillis(next.getTimeInMillis()+steps*intervalMillis);
        }
        long at=next.getTimeInMillis();
        p.edit().putLong("gentle_next_at",at).apply();
        schedule(context,"gentle_reminder",at,"تذكير لطيف من نداء",false);
    }

    public static void ensureDefaultDailyReminders(Context context) {
        android.content.SharedPreferences p=context.getSharedPreferences("zad_reminders",Context.MODE_PRIVATE);
        if(!p.contains("morning_enabled"))
            scheduleDaily(context,"morning",7,0,"حان وقت أذكار الصباح، لا تنس وردك من ذكر الله.");
        if(!p.contains("evening_enabled"))
            scheduleDaily(context,"evening",17,0,"حان وقت أذكار المساء، لا تنس وردك من ذكر الله.");
        if(!p.contains("qiyam_enabled"))
            scheduleDaily(context,"qiyam",4,0,"حان وقت قيام الليل، قم إلى الصلاة والذكر.");
        if(!p.contains("gentle_enabled")) p.edit().putBoolean("gentle_enabled",true).putInt("gentle_interval_hours",3).putInt("gentle_start_hour",9).putInt("gentle_start_minute",0).apply();
        // Rebuild saved alarms whenever the app is opened. Android removes alarms after
        // force-stop/restart scenarios; checking only whether preferences exist leaves
        // enabled reminders silently unscheduled.
        for(String key:new String[]{"morning","evening","qiyam"}) {
            if(p.getBoolean(key+"_enabled",false)) {
                scheduleDaily(context,key,p.getInt(key+"_hour",7),p.getInt(key+"_minute",0),
                        p.getString(key+"_title","تذكير من نداء"));
            }
        }
        if(p.getBoolean("gentle_enabled",false)) scheduleGentleReminder(context);
        ensureIqamaChannel(context);
        rescheduleApproachAlerts(context);
    }
    /** Created once when the app runs, not at fire time: Android keeps a channel's sound as it was first created. */
    private static void ensureIqamaChannel(Context context) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (nm.getNotificationChannel(IQAMA_PLAYBACK_CHANNEL_ID) == null) {
            NotificationChannel silent=new NotificationChannel(IQAMA_PLAYBACK_CHANNEL_ID,"الإقامة — إشعار مرافق",NotificationManager.IMPORTANCE_HIGH);
            silent.setDescription("إشعار الإقامة عندما يتولى التطبيق تشغيل صوت الإقامة نفسه");
            silent.setSound(null,null);
            silent.enableVibration(true);
            nm.createNotificationChannel(silent);
        }
        if (nm.getNotificationChannel(IQAMA_CHANNEL_ID) != null) return;
        NotificationChannel ch=new NotificationChannel(IQAMA_CHANNEL_ID,"الإقامة",NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("تذكير مسموع بوقت الإقامة بعد الأذان");
        ch.enableVibration(true);
        ch.setSound(android.net.Uri.parse("android.resource://"+context.getPackageName()+"/"+R.raw.iqama_call),
                new android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_ALARM)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build());
        nm.createNotificationChannel(ch);
        // The call itself plays through the alarm stream from the foreground service. This
        // companion channel carries the same heads-up notification without a second sound.
        if (nm.getNotificationChannel(IQAMA_PLAYBACK_CHANNEL_ID) == null) {
            NotificationChannel silent=new NotificationChannel(IQAMA_PLAYBACK_CHANNEL_ID,"الإقامة — إشعار مرافق",NotificationManager.IMPORTANCE_HIGH);
            silent.setDescription("إشعار الإقامة عندما يتولى التطبيق تشغيل صوت الإقامة نفسه");
            silent.setSound(null,null);
            silent.enableVibration(true);
            nm.createNotificationChannel(silent);
        }
    }
    /** One id for the iqama notification, so a fallback repost replaces the silent one. */
    private static final int IQAMA_NOTIFICATION_ID = "zad_iqama_notification".hashCode();

    /**
     * Posts the iqama notification. audible=true means the channel carries the call sound
     * itself, which is the fallback whenever the app cannot play the recording.
     */
    static void postIqamaNotification(Context context,String title,boolean audible) {
        NotificationManager manager=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
        if(manager==null) return;
        String channel=Build.VERSION.SDK_INT>=26?(audible?IQAMA_CHANNEL_ID:IQAMA_PLAYBACK_CHANNEL_ID):CHANNEL_ID;
        Intent openIqama=new Intent(context,HomeActivity.class);
        PendingIntent content=PendingIntent.getActivity(context,0,openIqama,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder=Build.VERSION.SDK_INT>=26?new Notification.Builder(context,channel):new Notification.Builder(context);
        builder.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText("حان وقت الإقامة.")
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(content);
        if(Build.VERSION.SDK_INT<26 && audible) builder.setDefaults(Notification.DEFAULT_SOUND|Notification.DEFAULT_VIBRATE);
        manager.notify(IQAMA_NOTIFICATION_ID,builder.build());
    }

    /** The adhan flag is a handshake with AdhanPlaybackService; a killed service leaves it behind. */
    private static boolean isAdhanPlaying(android.content.SharedPreferences p) {
        if(!p.getBoolean("adhan_active",false)) return false;
        long started=p.getLong("adhan_started_at",0L);
        if(started<=0L || System.currentTimeMillis()-started>10L*60L*1000L) {
            p.edit().putBoolean("adhan_active",false).remove("adhan_started_at").apply();
            return false;
        }
        return true;
    }

    /** A force-stop drops the alarm but leaves iqama_at_ behind, so check the alarm itself. */
    private static boolean iqamaAlarmExists(Context context,String name) {
        Intent i=new Intent(context,ReminderReceiver.class);
        PendingIntent pi=PendingIntent.getBroadcast(context,("iqama_"+name).hashCode(),i,PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE);
        return pi!=null;
    }

    private static String todayStamp() { return String.valueOf(System.currentTimeMillis()/86400000L); }

    private static void scheduleApproachAlert(Context context,String name,long prayerAt) {
        String alertKey="approach_"+name;
        android.content.SharedPreferences prefs=context.getSharedPreferences(SILENT_PREFS,Context.MODE_PRIVATE);
        if(!prefs.getBoolean("approach_alert_enabled",true)){cancel(context,alertKey);return;}
        int minutes=Math.max(1,Math.min(60,prefs.getInt("approach_alert_minutes",15)));
        long alertAt=prayerAt-minutes*60L*1000L;
        if(alertAt>System.currentTimeMillis()) {
            schedule(context,alertKey,alertAt,"اقتربت صلاة "+name+"، بقي على الصلاة "+minutes+" دقيقة. استعد للصلاة.",false);
        } else {
            cancel(context,alertKey);
        }
    }
    public static void cancelPrayer(Context context,String name) {
        String key="prayer_"+name;
        cancel(context,key);
        cancel(context,"approach_"+name);
        cancel(context,"iqama_"+name);
        context.getSharedPreferences(SILENT_PREFS,Context.MODE_PRIVATE).edit().remove(key).remove("iqama_at_"+name).apply();
    }
    /** What the user chose for this prayer: full, short, silent or none. */
    static String prayerMode(android.content.SharedPreferences p,String name) {
        // The older «تفعيل الصلاة» switch wins when it is off: a prayer the user has
        // switched off must never sound, whatever the newer per-prayer choice says.
        if(!p.getBoolean("prayer_enabled_"+name,true)) return "none";
        String saved=p.getString("prayer_mode_"+name,null);
        if(saved!=null && (saved.equals("full")||saved.equals("short")||saved.equals("silent")||saved.equals("none"))) return saved;
        // An install that predates the per-prayer screen keeps behaving as it did.
        if(!p.getBoolean("adhan_enabled",true)) return "silent";
        String legacy=p.getString("adhan_mode","adhan");
        if("off".equals(legacy)) return "silent";
        if("tone".equals(legacy)) return "short";
        return "full";
    }

    /** The iqama reminder is a second alarm, minutes after the adhan of the same prayer. */
    static void scheduleIqama(Context context,String name,long prayerAt) {
        String key="iqama_"+name;
        android.content.SharedPreferences p=context.getSharedPreferences(SILENT_PREFS,Context.MODE_PRIVATE);
        if(!p.getBoolean("iqama_enabled_"+name,false) || "none".equals(prayerMode(p,name))) {
            p.edit().remove("iqama_at_"+name).apply();
            cancel(context,key);
            return;
        }
        int minutes=Math.max(1,Math.min(60,p.getInt("iqama_minutes_"+name,15)));
        long at=prayerAt+minutes*60L*1000L;
        long now=System.currentTimeMillis();
        long waiting=p.getLong("iqama_at_"+name,0L);
        if(at<=now) { p.edit().remove("iqama_at_"+name).apply(); cancel(context,key); return; }
        // A later day's iqama must never overwrite a closer one that is already waiting,
        // but only while that closer alarm really exists: a force-stop removes the alarm
        // and leaves the saved time behind, and then nothing would ever be armed again.
        if(waiting>now && waiting<at && iqamaAlarmExists(context,name)) return;
        p.edit().putLong("iqama_at_"+name,at).apply();
        schedule(context,key,at,"حان وقت الإقامة — صلاة "+name,false);
    }

    /** Arms the iqama that follows the adhan that just fired, counted from now. */
    private static void armTodayIqama(Context context,String name,android.content.SharedPreferences p) {
        String key="iqama_"+name;
        if(!p.getBoolean("iqama_enabled_"+name,false) || "none".equals(prayerMode(p,name))) { cancel(context,key); return; }
        int gap=Math.max(1,Math.min(60,p.getInt("iqama_minutes_"+name,15)));
        long iqamaAt=System.currentTimeMillis()+gap*60L*1000L;
        p.edit().putLong("iqama_at_"+name,iqamaAt).apply();
        schedule(context,key,iqamaAt,"حان وقت الإقامة — صلاة "+name,false);
    }

    /** Called when the user changes a prayer's setting, so today's alarm follows it. */
    public static void refreshPrayer(Context context,String name) {
        long at=context.getSharedPreferences(SILENT_PREFS,Context.MODE_PRIVATE).getLong("prayer_"+name,0L);
        if(at>System.currentTimeMillis()) schedulePrayer(context,name,at);
    }

    /** Called when the user changes the iqama setting, so today's prayer picks it up. */
    public static void refreshIqama(Context context,String name) {
        android.content.SharedPreferences p=context.getSharedPreferences(SILENT_PREFS,Context.MODE_PRIVATE);
        p.edit().remove("iqama_at_"+name).apply();
        if(todayStamp().equals(p.getString("iqama_fired_"+name,""))) { cancel(context,"iqama_"+name); return; }
        long prayerAt=p.getLong("prayer_"+name,0L);
        // Keep today's prayer, even if its adhan already passed: switching the iqama on a
        // few minutes late should still arm it for today instead of pushing it to tomorrow.
        if(prayerAt>0L) scheduleIqama(context,name,prayerAt);
        else cancel(context,"iqama_"+name);
    }

    public static void schedulePrayer(Context context,String name,long at) {
        if(at<=System.currentTimeMillis()) return;
        String key="prayer_"+name;
        context.getSharedPreferences("zad_reminders",Context.MODE_PRIVATE).edit().putLong(key,at).apply();
        schedule(context,key,at,"حان الآن وقت صلاة "+name,false);
        scheduleApproachAlert(context,name,at);
        scheduleIqama(context,name,at);
    }
    public static void rescheduleApproachAlerts(Context context) {
        android.content.SharedPreferences prefs=context.getSharedPreferences(SILENT_PREFS,Context.MODE_PRIVATE);
        long now=System.currentTimeMillis();
        for(String name:new String[]{"الفجر","الظهر","العصر","المغرب","العشاء"}) {
            long at=prefs.getLong("prayer_"+name,0L);
            if(at>now) scheduleApproachAlert(context,name,at);
            else cancel(context,"approach_"+name);
        }
    }
    /**
     * Re-arms every reminder this app owns: prayers (with their iqama), daily athkar, the
     * gentle reminder, Ramadan, the khatma and the widgets. Called on boot and on every app
     * open, because a force-stop or a battery sweep drops alarms without telling anyone.
     */
    public static void rearmAll(Context context) {
        ensureDefaultDailyReminders(context);
        RamadanReminderReceiver.scheduleAll(context);
        android.content.SharedPreferences p=context.getSharedPreferences("zad_reminders",Context.MODE_PRIVATE);
        if(p.getBoolean("gentle_enabled",false)) scheduleGentleReminder(context);
        for(String key:new String[]{"morning","evening","qiyam"}) {
            if(p.getBoolean(key+"_enabled",false))
                scheduleDaily(context,key,p.getInt(key+"_hour",7),p.getInt(key+"_minute",0),p.getString(key+"_title","تذكير من نداء"));
        }
        for(String name:new String[]{"الفجر","الظهر","العصر","المغرب","العشاء"}) {
            if(!p.getBoolean("prayer_enabled_"+name,true)) continue;
            int hour=p.getInt("native_time_hour_"+name,-1);
            int minute=p.getInt("native_time_minute_"+name,0);
            long now=System.currentTimeMillis();
            if(hour>=0&&hour<=23&&minute>=0&&minute<=59) {
                String zoneId=p.getString("native_city_timezone","");
                if(zoneId.isEmpty()&&"Egypt".equals(p.getString("native_country","Egypt")))zoneId="Africa/Cairo";
                if(zoneId.isEmpty())zoneId=java.util.TimeZone.getDefault().getID();
                Calendar next=Calendar.getInstance(java.util.TimeZone.getTimeZone(zoneId));
                next.set(Calendar.HOUR_OF_DAY,hour);
                next.set(Calendar.MINUTE,minute);
                next.set(Calendar.SECOND,0);
                next.set(Calendar.MILLISECOND,0);
                if(next.getTimeInMillis()<=now) next.add(Calendar.DAY_OF_YEAR,1);
                schedulePrayer(context,name,next.getTimeInMillis());
            } else {
                long at=p.getLong("prayer_"+name,0L);
                if(at>now) schedulePrayer(context,name,at);
            }
        }
        KhatmaReminderReceiver.scheduleNext(context);
        PrayerWidget.refreshAll(context);
        NextPrayerNotification.update(context);
    }

    private static void schedule(Context context,String key,long at,String title,boolean daily) {
        AlarmManager am=(AlarmManager)context.getSystemService(Context.ALARM_SERVICE);
        Intent i=new Intent(context,ReminderReceiver.class);
        i.putExtra("key",key); i.putExtra("title",title); i.putExtra("daily",daily);
        int id=key.hashCode();
        PendingIntent pi=PendingIntent.getBroadcast(context,id,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        arm(context,at,pi,title);
        armBackup(context,key,at,title,daily);
    }

    /**
     * Arms an alarm the system treats as a user alarm (setAlarmClock): it fires in Doze and is
     * never deferred the way setExactAndAllowWhileIdle can be. Without the exact-alarm
     * permission the call throws, and the fallback is no longer silent - the user is told.
     */
    static void arm(Context context,long at,PendingIntent pi,String label) {
        AlarmManager am=(AlarmManager)context.getSystemService(Context.ALARM_SERVICE);
        if(am==null) return;
        Intent show=new Intent(context,HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent showPi=PendingIntent.getActivity(context,4242,show,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(at,showPi),pi);
        } catch(SecurityException blocked) {
            try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi); } catch(Exception ignored) {}
            postExactAlarmBlocked(context);
        }
    }

    /** A second chance 90 seconds later: if the first alarm never reached us, this one does. */
    private static void armBackup(Context context,String key,long at,String title,boolean daily) {
        AlarmManager am=(AlarmManager)context.getSystemService(Context.ALARM_SERVICE);
        if(am==null) return;
        Intent i=new Intent(context,ReminderReceiver.class);
        i.putExtra("key",key); i.putExtra("title",title); i.putExtra("daily",daily); i.putExtra("backup",true);
        PendingIntent pi=PendingIntent.getBroadcast(context,key.hashCode()+1,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at+90000L,pi); } catch(Exception ignored) {}
    }

    /** Tells the user the system is blocking exact alarms; a silent downgrade loses the adhan. */
    static void postExactAlarmBlocked(Context context) {
        try {
            NotificationManager nm=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
            if(nm==null) return;
            if(Build.VERSION.SDK_INT>=26 && nm.getNotificationChannel("zad_alarm_health")==null) {
                android.app.NotificationChannel channel=new android.app.NotificationChannel("zad_alarm_health","حالة التنبيهات",NotificationManager.IMPORTANCE_HIGH);
                channel.setDescription("تنبيهات عن أعذار النظام التي قد تمنع الأذان من الضرب في وقته");
                nm.createNotificationChannel(channel);
            }
            Intent open=new Intent(context,AlarmHealthActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent pi=PendingIntent.getActivity(context,4243,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            String body="النظام مانع التنبيهات الدقيقة لنداء، فالأذان ممكن يتأخر أو ميجيش. اضغط لتفعيلها من إعدادات التنبيهات.";
            android.app.Notification.Builder builder = Build.VERSION.SDK_INT>=26
                    ? new android.app.Notification.Builder(context,"zad_alarm_health")
                    : new android.app.Notification.Builder(context);
            builder.setSmallIcon(android.R.drawable.ic_popup_reminder)
                    .setContentTitle("الأذان مش مضمون في وقته")
                    .setContentText(body)
                    .setStyle(new android.app.Notification.BigTextStyle().bigText(body))
                    .setAutoCancel(true)
                    .setContentIntent(pi);
            nm.notify(9150,builder.build());
        } catch(Throwable ignored) {}
    }
    private static void cancel(Context context,String key) {
        Intent i=new Intent(context,ReminderReceiver.class);
        PendingIntent pi=PendingIntent.getBroadcast(context,key.hashCode(),i,PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE);
        if(pi!=null){((AlarmManager)context.getSystemService(Context.ALARM_SERVICE)).cancel(pi);pi.cancel();}
        PendingIntent backup=PendingIntent.getBroadcast(context,key.hashCode()+1,i,PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE);
        if(backup!=null){((AlarmManager)context.getSystemService(Context.ALARM_SERVICE)).cancel(backup);backup.cancel();}
    }
    private static final String SILENT_PREFS = "zad_reminders";
    private static void activateSilentMode(Context context,String prayerName) {
        if (Build.VERSION.SDK_INT < 23) return;
        NotificationManager nm=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
        android.media.AudioManager audio=(android.media.AudioManager)context.getSystemService(Context.AUDIO_SERVICE);
        if (nm == null || audio == null || !nm.isNotificationPolicyAccessGranted()) return;
        android.content.SharedPreferences prefs=context.getSharedPreferences(SILENT_PREFS,Context.MODE_PRIVATE);
        int current=audio.getRingerMode();
        if (current != android.media.AudioManager.RINGER_MODE_NORMAL) return;
        prefs.edit().putInt("silent_previous_ringer",current).putBoolean("silent_restore_pending",true).apply();
        audio.setRingerMode(android.media.AudioManager.RINGER_MODE_SILENT);
        AlarmManager am=(AlarmManager)context.getSystemService(Context.ALARM_SERVICE);
        Intent restore=new Intent(context,ReminderReceiver.class);
        restore.putExtra("action","restore_silent");
        PendingIntent pi=PendingIntent.getBroadcast(context,987654,restore,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        int gap=15;
        if(prefs.getBoolean("iqama_enabled_"+prayerName,false))
            gap=Math.min(15,Math.max(1,Math.min(60,prefs.getInt("iqama_minutes_"+prayerName,15))));
        long at=System.currentTimeMillis()+gap*60L*1000L;
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);
        else if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);
        else am.setExact(AlarmManager.RTC_WAKEUP,at,pi);
    }
    private static void restoreSilentMode(Context context) {
        if (Build.VERSION.SDK_INT < 23) return;
        android.content.SharedPreferences prefs=context.getSharedPreferences(SILENT_PREFS,Context.MODE_PRIVATE);
        if (!prefs.getBoolean("silent_restore_pending",false)) return;
        android.media.AudioManager audio=(android.media.AudioManager)context.getSystemService(Context.AUDIO_SERVICE);
        NotificationManager nm=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (audio != null && nm != null && nm.isNotificationPolicyAccessGranted()
                && audio.getRingerMode()==android.media.AudioManager.RINGER_MODE_SILENT) {
            audio.setRingerMode(prefs.getInt("silent_previous_ringer",android.media.AudioManager.RINGER_MODE_NORMAL));
        }
        prefs.edit().putBoolean("silent_restore_pending",false).remove("silent_previous_ringer").apply();
    }

    @Override public void onReceive(Context context,Intent intent) {
        if (intent != null && "restore_silent".equals(intent.getStringExtra("action"))) {
            restoreSilentMode(context);
            return;
        }
        if (intent == null) return;
        String key=intent.getStringExtra("key"),title=intent.getStringExtra("title");
        if(key!=null&&intent.getBooleanExtra("backup",false)) {
            long fired=context.getSharedPreferences("zad_reminders",Context.MODE_PRIVATE).getLong("fired_"+key,0L);
            if(fired>0L&&System.currentTimeMillis()-fired<180000L) return;
        }
        if(key!=null&&!intent.getBooleanExtra("backup",false)) {
            context.getSharedPreferences("zad_reminders",Context.MODE_PRIVATE).edit().putLong("fired_"+key,System.currentTimeMillis()).apply();
        }
        if(key==null)return;
        boolean prayer=key.startsWith("prayer_");
        android.content.SharedPreferences prefs=context.getSharedPreferences("zad_reminders",Context.MODE_PRIVATE);
        // A duplicate/stale delivery can arrive after the first receiver has already
        // advanced this prayer alarm to tomorrow. Do not replay today's adhan or dua.
        if (prayer) {
            long scheduledPrayerAt=prefs.getLong(key,0L);
            if (scheduledPrayerAt>System.currentTimeMillis()+60_000L) {
                android.util.Log.i("ZadAlmoslem","Ignoring duplicate or stale prayer alarm: "+key);
                return;
            }
        }
        if (key.startsWith("iqama_")) {
            String iqamaPrayer=key.substring("iqama_".length());
            if(!prefs.getBoolean("iqama_enabled_"+iqamaPrayer,false)) return;
            if("none".equals(prayerMode(prefs,iqamaPrayer))) return;
            prefs.edit().remove("iqama_at_"+iqamaPrayer)
                    .putString("iqama_fired_"+iqamaPrayer,todayStamp())
                    .apply();
            String iqamaTitle="الإقامة — صلاة "+iqamaPrayer;
            // The service refuses to play while an adhan is running, which would leave the
            // reminder on the silent channel and therefore unheard. If the adhan is really
            // still playing, let the audible channel carry the call instead.
            boolean adhanPlaying=isAdhanPlaying(prefs);
            boolean audioStarted=false;
            if(!adhanPlaying) {
                try {
                    ReminderAudioService.play(context,"iqama",iqamaTitle);
                    audioStarted=true;
                } catch (Exception error) {
                    android.util.Log.e("ZadAlmoslem","Unable to start the iqama audio",error);
                }
            }
            postIqamaNotification(context,iqamaTitle,adhanPlaying || !audioStarted);
            return;
        }
        if ("gentle_reminder".equals(key)) {
            if(!prefs.getBoolean("gentle_enabled",false)) return;
            String[] messages={
                "تذكير من القرآن: ألا بذكر الله تطمئن القلوب.",
                "تذكير من القرآن: فاذكروني أذكركم.",
                "تذكير من القرآن: يا أيها الذين آمنوا اذكروا الله ذكرا كثيرا.",
                "تذكير من القرآن: الذين يذكرون الله قياما وقعودا وعلى جنوبهم."
            };
            int index=prefs.getInt("gentle_message_index",0)%messages.length;
            if(index<0) index+=messages.length;
            title=messages[index];
            prefs.edit().putInt("gentle_message_index",(index+1)%messages.length).apply();
            scheduleGentleReminder(context);
        }
        boolean exactAlarmAudioAllowed = Build.VERSION.SDK_INT < 31
                || ((AlarmManager) context.getSystemService(Context.ALARM_SERVICE)).canScheduleExactAlarms();
        boolean audioStartFailed = false;
        boolean powerSaverEnabled = prefs.getBoolean("power_saver_enabled", false);
        boolean reminderAudioMasterEnabled = prefs.getBoolean("reminder_audio_master_enabled", true) && !powerSaverEnabled;
        if (reminderAudioMasterEnabled && !prayer && ("morning".equals(key) || "evening".equals(key) || "qiyam".equals(key))) {
            if (prefs.getBoolean(key + "_audio_enabled", true) && exactAlarmAudioAllowed) {
                try { ReminderAudioService.play(context, key); } catch (Exception error) {
                    audioStartFailed = true;
                    android.util.Log.e("ZadAlmoslem", "Unable to start daily reminder audio", error);
                }
            }
        } else if (reminderAudioMasterEnabled && key.startsWith("approach_")) {
            if (prefs.getBoolean("approach_alert_enabled", true) && exactAlarmAudioAllowed) {
                try { ReminderAudioService.play(context, "approach", title, "approach"); } catch (Exception error) {
                    audioStartFailed = true;
                    android.util.Log.e("ZadAlmoslem", "Unable to start prayer approach audio", error);
                }
            }
        } else if (reminderAudioMasterEnabled && "gentle_reminder".equals(key)) {
            if (prefs.getBoolean("gentle_audio_enabled", true) && exactAlarmAudioAllowed) {
                try {
                    int audioIndex=prefs.getInt("gentle_message_index",1)-1;
                    if(audioIndex<0)audioIndex=3;
                    ReminderAudioService.play(context, "gentle", title, "gentle_"+audioIndex);
                } catch (Exception error) {
                    audioStartFailed = true;
                    android.util.Log.e("ZadAlmoslem", "Unable to start gentle reminder audio", error);
                }
            }
        }
        String prayerName = prayer ? key.substring("prayer_".length()) : "";
        String prayerMode = prayer ? prayerMode(prefs,prayerName) : "";
        boolean thisPrayerEnabled = prayer && !"none".equals(prayerMode);
        boolean adhanEnabled = prayer ? thisPrayerEnabled : prefs.getBoolean("adhan_enabled",true);
        String adhanMode = prayer
                ? (("full".equals(prayerMode) || "short".equals(prayerMode)) ? "adhan" : "off")
                : (powerSaverEnabled ? "takbeer" : prefs.getString("adhan_mode","adhan"));
        if (prayer && thisPrayerEnabled && prefs.getBoolean("prayer_silent_" + prayerName, false)) activateSilentMode(context,prayerName);
        boolean shortAdhan = prayer && "short".equals(prayerMode) && !powerSaverEnabled;
        if(prayer && adhanEnabled && thisPrayerEnabled && ("full".equals(prayerMode) || "short".equals(prayerMode) || powerSaverEnabled)) {
            Intent audio=new Intent(context,AdhanPlaybackService.class);
            audio.setAction(AdhanPlaybackService.ACTION_PLAY);
            audio.putExtra("prayer",prayerName);
            String selectedVoice = "الفجر".equals(prayerName)
                    ? prefs.getString("adhan_fajr_voice", "doha")
                    : prefs.getString("adhan_voice_" + prayerName, prefs.getString("adhan_voice","basit"));
            audio.putExtra("voice", selectedVoice);
            audio.putExtra("play_dua_after",shortAdhan ? false : prefs.getBoolean("dua_after_adhan_enabled",true));
            if(shortAdhan) audio.putExtra("max_seconds",30);
            try {
                // Play the adhan even when Android has not granted the exact-alarm
                // permission. An inexact alarm may arrive a few minutes late, and a late
                // adhan is far better than a silent one - which is what this gate used to
                // cause, with nothing on screen but a notification.
                prefs.edit().remove("adhan_last_start_error").apply();
                if(Build.VERSION.SDK_INT>=26) context.startForegroundService(audio);
                else context.startService(audio);
            } catch(Exception error) {
                String detail = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
                prefs.edit().putString("adhan_last_start_error", detail).apply();
                android.util.Log.e("ZadAlmoslem", "Unable to start adhan playback service for " + prayerName, error);
            }
        }
        if(prayer) {
            // Advance by one local calendar day, not a fixed 24-hour duration.
            String zoneId=prefs.getString("native_city_timezone","");
            if(zoneId.isEmpty() && "Egypt".equals(prefs.getString("native_country","Egypt"))) zoneId="Africa/Cairo";
            if(zoneId.isEmpty()) zoneId=java.util.TimeZone.getDefault().getID();
            Calendar nextPrayer = Calendar.getInstance(java.util.TimeZone.getTimeZone(zoneId));
            long previous = prefs.getLong(key, 0L);
            if (previous <= 0L) previous = System.currentTimeMillis();
            nextPrayer.setTimeInMillis(previous);
            nextPrayer.add(Calendar.DAY_OF_YEAR, 1);
            long next = nextPrayer.getTimeInMillis();
            prefs.edit().putLong(key,next).apply();
            schedule(context,key,next,title,false);
            scheduleApproachAlert(context,prayerName,next);
            // Arm today's iqama from the moment the adhan actually fired. Arming
            // tomorrow's iqama here reused the same iqama_<prayer> PendingIntent and
            // replaced the iqama that was still waiting minutes later, so it never fired.
            armTodayIqama(context,prayerName,prefs);
            // The widget moves to the next prayer at the moment this one arrives, so it
            // does not depend on the launcher's own refresh period.
            PrayerWidget.refreshAll(context);NextPrayerNotification.update(context);
        }
        NotificationManager nm=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
        boolean gentle="gentle_reminder".equals(key);
        boolean gentleAudioEnabled = prefs.getBoolean("gentle_audio_enabled", true);
        boolean approachAlert = key.startsWith("approach_");
        boolean dailyAudioReminder = "morning".equals(key) || "evening".equals(key) || "qiyam".equals(key);
        boolean fallbackAudioNotification = !powerSaverEnabled && reminderAudioMasterEnabled && !prayer && (!exactAlarmAudioAllowed || audioStartFailed) && (
                (gentle && gentleAudioEnabled)
                || (approachAlert && prefs.getBoolean("approach_alert_enabled", true))
                || (dailyAudioReminder && prefs.getBoolean(key + "_audio_enabled", true)));
        String channelId=prayer?(powerSaverEnabled?POWER_SAVER_PRAYER_CHANNEL_ID:
                ((adhanEnabled && thisPrayerEnabled && "tone".equals(adhanMode))?PRAYER_TONE_CHANNEL_ID:PRAYER_CHANNEL_ID)):
                (powerSaverEnabled?POWER_SAVER_CHANNEL_ID:
                (gentle?(fallbackAudioNotification?AUDIO_FALLBACK_CHANNEL_ID:GENTLE_CHANNEL_ID):
                (fallbackAudioNotification?AUDIO_FALLBACK_CHANNEL_ID:CHANNEL_ID)));
        if(Build.VERSION.SDK_INT>=26){
            NotificationChannel ch;
            if(prayer && powerSaverEnabled) {
                ch=new NotificationChannel(POWER_SAVER_PRAYER_CHANNEL_ID,"إشعارات الصلاة — توفير الطاقة",NotificationManager.IMPORTANCE_HIGH);
                ch.setDescription("تنبيه مرئي عند دخول وقت الصلاة دون صوت أو اهتزاز");
                ch.setSound(null,null);
                ch.enableVibration(false);
            } else if(prayer){
                ch=new NotificationChannel(PRAYER_CHANNEL_ID,"إشعارات الصلاة الصامتة",NotificationManager.IMPORTANCE_HIGH);
                ch.setDescription("إشعار دخول وقت الصلاة بدون صوت");
                ch.setSound(null,null);
                ch.enableVibration(true);
                nm.createNotificationChannel(ch);
                NotificationChannel toneCh=new NotificationChannel(PRAYER_TONE_CHANNEL_ID,"تنبيه صوتي للصلاة",NotificationManager.IMPORTANCE_HIGH);
                toneCh.setDescription("نغمة قصيرة عند دخول وقت الصلاة");
                toneCh.enableVibration(true);
                nm.createNotificationChannel(toneCh);
            } else if(powerSaverEnabled) {
                ch=new NotificationChannel(POWER_SAVER_CHANNEL_ID,"إشعارات توفير الطاقة",NotificationManager.IMPORTANCE_LOW);
                ch.setDescription("إشعارات مرئية فقط دون صوت أو اهتزاز عند تفعيل وضع توفير الطاقة");
                ch.setSound(null,null);
                ch.enableVibration(false);
            } else if(fallbackAudioNotification) {
                // If exact alarms are unavailable, Android may reject the background
                // audio foreground-service launch. Use a distinct audible notification
                // channel so the reminder is not silently lost.
                ch=new NotificationChannel(AUDIO_FALLBACK_CHANNEL_ID,"تنبيهات صوتية احتياطية من نداء",NotificationManager.IMPORTANCE_DEFAULT);
                ch.setDescription("صوت إشعار بديل للتذكيرات عند عدم توفر إذن تشغيل الصوت في الخلفية");
                ch.setSound(android.provider.Settings.System.DEFAULT_NOTIFICATION_URI,
                        new android.media.AudioAttributes.Builder()
                                .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build());
                ch.enableVibration(true);
            } else if(gentle) {
                ch=new NotificationChannel(GENTLE_CHANNEL_ID,"تذكيرات إيمانية خفيفة",NotificationManager.IMPORTANCE_LOW);
                ch.setDescription("تذكيرات قصيرة بالصلاة على النبي والذكر والاستغفار، دون صوت أو اهتزاز");
                ch.setSound(null,null);
                ch.enableVibration(false);
            } else {
                ch=new NotificationChannel(CHANNEL_ID,"تنبيهات نداء",NotificationManager.IMPORTANCE_HIGH);
                ch.setDescription("تنبيهات الأذكار وقيام الليل");
            }
            nm.createNotificationChannel(ch);
        }
        Intent open=new Intent(context,MainActivity.class);
        PendingIntent content=PendingIntent.getActivity(context,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        PendingIntent fullScreen=null;
        if(prayer && adhanEnabled && thisPrayerEnabled && !"off".equals(adhanMode)) {
            Intent screen=new Intent(context,AdhanFullScreenActivity.class);
            screen.putExtra("prayer",prayerName);
            screen.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
            fullScreen=PendingIntent.getActivity(context,7300+Math.abs(prayerName.hashCode()%1000),screen,
                    PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        }
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(context,channelId):new Notification.Builder(context);
        String startError = prayer ? prefs.getString("adhan_last_start_error", "") : "";
        String notificationText = title==null?"تذكير من نداء":title;
        if(prayer && !"none".equals(prayerMode) && prefs.getBoolean("iqama_enabled_"+prayerName,false))
            notificationText = notificationText + " · الإقامة بعد "+prefs.getInt("iqama_minutes_"+prayerName,15)+" دقيقة";
        if (!startError.isEmpty()) notificationText = "تعذر بدء الأذان: " + startError;
        b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(gentle?"تذكير لطيف من نداء":"نداء – صلاة وذكر وقرآن").setContentText(notificationText).setAutoCancel(true).setContentIntent(content);
        if(prayer) {
            b.setCategory(Notification.CATEGORY_ALARM)
             .setVisibility(Notification.VISIBILITY_PUBLIC)
             .setPriority(Notification.PRIORITY_MAX);
        }
        if(fullScreen!=null) b.setFullScreenIntent(fullScreen,true);
        if(prayer && adhanEnabled && thisPrayerEnabled && "tone".equals(adhanMode)) b.setDefaults(Notification.DEFAULT_SOUND|Notification.DEFAULT_VIBRATE);
        else if(prayer && adhanEnabled && thisPrayerEnabled && "off".equals(adhanMode)) { /* no alert */ }
        else if(powerSaverEnabled || (gentle && exactAlarmAudioAllowed) || fallbackAudioNotification) b.setDefaults(0);
        else b.setDefaults(Notification.DEFAULT_VIBRATE);
        // "off" means silent prayer alert, not suppressing the notification itself.
        if(!prayer || (adhanEnabled && thisPrayerEnabled)) nm.notify(key.hashCode(),b.build());
        if(intent.getBooleanExtra("daily",false)){
            String k=key.replace("daily_","");
            if(prefs.getBoolean(k+"_enabled",false)) scheduleDaily(context,k,prefs.getInt(k+"_hour",7),prefs.getInt(k+"_minute",0),prefs.getString(k+"_title","تذكير من نداء"));
        }
    }
}
