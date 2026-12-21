package com.zad.almoslem;
import android.Manifest;import android.app.Activity;import android.content.pm.PackageManager;import android.os.Build;import java.util.Calendar;import android.content.Intent;import android.graphics.Color;import android.graphics.Typeface;import android.graphics.drawable.GradientDrawable;import android.os.Bundle;import android.os.Handler;import android.os.Looper;import android.view.Gravity;import android.view.View;import android.widget.*;
import java.util.Locale;
public class HomeActivity extends Activity{
String[] prayers={"الفجر","الظهر","العصر","المغرب","العشاء"};TextView[] times=new TextView[5];TextView sunriseTime;LinearLayout prayerHero;TextView nextPrayerLine;TextView timeFormat24;TextView timeFormat12;TextView bootStatus;volatile boolean screenBuilt;Handler visualHandler=new Handler(Looper.getMainLooper());Runnable visualTicker=new Runnable(){public void run(){refreshAdhanVisual();visualHandler.postDelayed(this,1000);}};int dp(float n){return(int)(n*getResources().getDisplayMetrics().density+.5f);}
GradientDrawable shape(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));return d;}
TextView label(String s,int z,int c,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(z);t.setTextColor(c);t.setGravity(Gravity.CENTER);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
void open(Class<?> c){startActivity(new Intent(this,c));}
@Override public void onCreate(Bundle b){super.onCreate(b);
StartupTrace.install(this);
StartupTrace.step(this,"HomeActivity.onCreate started");
// The launch path used to build the whole screen, arm every alarm and start Firebase
// before the first frame was drawn. On the first launch after an install that work runs
// without compiled code and a cold disk, so the system splash stayed up long enough to
// look like a hang. Now onCreate draws a live screen and returns, and the work follows
// the first frame: the screen on the next loop turn, everything else on a worker thread.
showBootScreen();
new Handler(Looper.getMainLooper()).post(this::startupAfterFirstFrame);}

void showBootScreen(){
LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setGravity(Gravity.CENTER);
box.setBackgroundColor(AppThemeColors.bg(this));box.setPadding(dp(24),dp(24),dp(24),dp(24));
box.addView(label("نداء",24,Color.rgb(8,48,40),true));
box.addView(label("صلاة وذكر وقرآن",13,Color.rgb(120,135,125),false));
bootStatus=label("جارٍ التحميل…",15,Color.rgb(65,80,70),false);
box.addView(bootStatus);
try{setContentView(box);}catch(Throwable ignored){}
}

void startupAfterFirstFrame(){
try{Updater.checkAndPrompt(this);}catch(Throwable ignored){}
if(StartupTrace.status()==null)StartupTrace.bindStatus(bootStatus);
try{AppThemeColors.apply(this);}catch(Throwable e){StartupTrace.crash(this,e);}
StartupTrace.step(this,"theme ok");
new Thread(()->{
try{ReminderReceiver.ensureDefaultDailyReminders(this);StartupTrace.step(this,"reminders ok");}catch(Throwable e){StartupTrace.crash(this,e);}
try{RemoteAudioAssets.watchConnectivity(this);StartupTrace.step(this,"audio sync ok");}catch(Throwable e){StartupTrace.crash(this,e);}
},"zad-startup").start();
new Handler(Looper.getMainLooper()).postDelayed(()->{
StartupTrace.step(this,"building home screen");
try{build();screenBuilt=true;StartupTrace.step(this,"home screen built");}
catch(Throwable e){StartupTrace.crash(this,e);showStartupFallback(e);screenBuilt=true;}
afterScreenDrawn();
},60);
new Handler(Looper.getMainLooper()).postDelayed(this::startupWatchdog,6000);
}

void afterScreenDrawn(){
try{UpdateChecker.checkOnStart(this);}catch(Throwable e){StartupTrace.crash(this,e);}
try{
if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},2401);
else new Handler(Looper.getMainLooper()).postDelayed(this::promptFullScreenAdhanPermission,1200);
new Handler(Looper.getMainLooper()).postDelayed(this::promptExactAlarmPermission,1800);
}catch(Throwable e){StartupTrace.crash(this,e);}
}

void promptExactAlarmPermission(){
if(Build.VERSION.SDK_INT<31)return;
try{
android.app.AlarmManager manager=(android.app.AlarmManager)getSystemService(ALARM_SERVICE);
if(manager==null||manager.canScheduleExactAlarms())return;
android.content.SharedPreferences p=getSharedPreferences("zad_reminders",MODE_PRIVATE);
if(p.getBoolean("exact_alarm_prompt_shown",false))return;
p.edit().putBoolean("exact_alarm_prompt_shown",true).apply();
// Open the system screen straight away instead of only describing it: without this
// permission the alarms fall back to inexact and a prayer can arrive minutes late.
startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,android.net.Uri.parse("package:"+getPackageName())));
}catch(Throwable error){StartupTrace.crash(this,error);}
}

void startupWatchdog(){
if(screenBuilt)return;
if(bootStatus==null)return;
bootStatus.setText("التطبيق ما زال يجهّز الشاشة.\nآخر خطوة: "+StartupTrace.currentStep()+"\n\nإن طال الانتظار فأغلقه وافتحه مرة أخرى، وسيعمل.");
}

void promptFullScreenAdhanPermission(){
if(Build.VERSION.SDK_INT<34)return;
android.app.NotificationManager manager=(android.app.NotificationManager)getSystemService(NOTIFICATION_SERVICE);
if(manager==null||manager.canUseFullScreenIntent())return;
android.content.SharedPreferences p=getSharedPreferences("zad_reminders",MODE_PRIVATE);
if(p.getBoolean("full_screen_permission_prompted",false))return;
p.edit().putBoolean("full_screen_permission_prompted",true).apply();
new android.app.AlertDialog.Builder(this)
.setTitle("إظهار الأذان على شاشة الهاتف")
.setMessage("حتى تظهر خلفية الأذان كاملة على شاشة الهاتف عند قفل الجهاز، اسمح لنداء بإشعارات الشاشة الكاملة من إعدادات الهاتف.")
.setPositiveButton("فتح الإعدادات",(dialog,which)->{
try{startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,android.net.Uri.parse("package:"+getPackageName())));}
catch(Exception error){android.util.Log.e("ZadStartup","Could not open full-screen notification settings",error);}
})
.setNegativeButton("لاحقًا",null).show();
}
void showStartupFallback(Throwable error){LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setGravity(Gravity.CENTER);root.setPadding(dp(24),dp(24),dp(24),dp(24));root.setBackgroundColor(AppThemeColors.bg(this));TextView title=label("نداء",25,Color.rgb(8,48,40),true);TextView message=label("حدث تعذر أثناء تحميل بعض مكونات التطبيق.",15,Color.rgb(65,80,70),false);TextView details=label((error==null?"سبب غير محدد":error.getClass().getSimpleName()+": "+String.valueOf(error.getMessage())),13,Color.rgb(120,45,35),false);details.setTextIsSelectable(true);
String crash=StartupTrace.lastCrash(this);
TextView crashView=label(crash==null?"":"آخر خطأ مسجّل:\n"+crash,11,Color.rgb(90,90,90),false);crashView.setTextIsSelectable(true);
Button retry=new Button(this);retry.setText("إعادة المحاولة");retry.setOnClickListener(v->{try{build();}catch(Throwable e){StartupTrace.crash(this,e);showStartupFallback(e);}});root.addView(title);root.addView(message);root.addView(details);root.addView(crashView);root.addView(retry);setContentView(root);}
void build(){
ScrollView scroll=new ScrollView(this);
LinearLayout root=new LinearLayout(this);root.setOrientation(1);
root.setPadding(Ui.dp(this,16),Ui.dp(this,14),Ui.dp(this,16),Ui.dp(this,26));
root.setBackgroundColor(Ui.bg(this));scroll.addView(root);

LinearLayout hero=new LinearLayout(this);prayerHero=hero;
hero.setOrientation(1);hero.setGravity(Gravity.CENTER_HORIZONTAL);
hero.setPadding(Ui.dp(this,18),Ui.dp(this,20),Ui.dp(this,18),Ui.dp(this,20));
hero.setBackground(Ui.round(this,Ui.primary(this),24));
TextView brand=Ui.text(this,"نداء",21,Color.WHITE,true);brand.setGravity(Gravity.CENTER);hero.addView(brand);
TextView tag=Ui.text(this,"صلاة وذكر وقرآن",11.5f,Color.rgb(224,212,176),false);tag.setGravity(Gravity.CENTER);
LinearLayout.LayoutParams tagLp=new LinearLayout.LayoutParams(-2,-2);tagLp.topMargin=Ui.dp(this,4);hero.addView(tag,tagLp);
TextClock clock=new TextClock(this);clock.setFormat12Hour("hh:mm a");clock.setFormat24Hour("HH:mm");
clock.setTextSize(40);clock.setTextColor(Color.WHITE);clock.setGravity(Gravity.CENTER);
clock.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
LinearLayout.LayoutParams clockLp=new LinearLayout.LayoutParams(-2,-2);clockLp.topMargin=Ui.dp(this,12);hero.addView(clock,clockLp);
nextPrayerLine=Ui.text(this,"جارٍ حساب الصلاة القادمة…",12.5f,Color.rgb(238,229,199),true);
nextPrayerLine.setGravity(Gravity.CENTER);
LinearLayout.LayoutParams nextLp=new LinearLayout.LayoutParams(-2,-2);nextLp.topMargin=Ui.dp(this,10);hero.addView(nextPrayerLine,nextLp);
TextView ayah=Ui.text(this,"﴿ أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ ﴾",12.5f,Color.rgb(212,226,214),false);
ayah.setGravity(Gravity.CENTER);
LinearLayout.LayoutParams ayahLp=new LinearLayout.LayoutParams(-2,-2);ayahLp.topMargin=Ui.dp(this,14);hero.addView(ayah,ayahLp);
root.addView(hero,new LinearLayout.LayoutParams(-1,-2));

LinearLayout stripHeader=new LinearLayout(this);stripHeader.setOrientation(0);stripHeader.setGravity(Gravity.CENTER_VERTICAL);
TextView stripTitle=Ui.text(this,"مواقيت اليوم",15.5f,Ui.ink(this),true);
LinearLayout.LayoutParams stLp=new LinearLayout.LayoutParams(0,-2,1f);stLp.topMargin=Ui.dp(this,18);stripHeader.addView(stripTitle,stLp);
TextView detail=Ui.text(this,"بالتفصيل ‹",12,Ui.primary(this),true);
detail.setPadding(Ui.dp(this,8),Ui.dp(this,18),0,0);
detail.setOnClickListener(v->open(PrayerDashboardActivity.class));stripHeader.addView(detail);
root.addView(stripHeader,new LinearLayout.LayoutParams(-1,-2));

LinearLayout prayerCard=new LinearLayout(this);prayerCard.setOrientation(0);
prayerCard.setPadding(Ui.dp(this,6),Ui.dp(this,12),Ui.dp(this,6),Ui.dp(this,12));
prayerCard.setBackground(Ui.card(this));
LinearLayout.LayoutParams cardLp=new LinearLayout.LayoutParams(-1,-2);cardLp.topMargin=Ui.dp(this,8);
String[] glyphs={"🌅","☀️","🌤️","🌇","🌙"};
for(int i=0;i<prayers.length;i++){
LinearLayout cell=new LinearLayout(this);cell.setOrientation(1);cell.setGravity(Gravity.CENTER);
TextView g=Ui.text(this,glyphs[i],15,Ui.muted(this),false);g.setGravity(Gravity.CENTER);cell.addView(g);
TextView n=Ui.text(this,prayers[i],11,Ui.muted(this),true);n.setGravity(Gravity.CENTER);cell.addView(n);
times[i]=Ui.text(this,"--:--",13.5f,Ui.ink(this),true);times[i].setGravity(Gravity.CENTER);cell.addView(times[i]);
prayerCard.addView(cell,new LinearLayout.LayoutParams(0,-2,1f));
}
LinearLayout sunriseCell=new LinearLayout(this);sunriseCell.setOrientation(1);sunriseCell.setGravity(Gravity.CENTER);
TextView sg=Ui.text(this,"🌄",15,Ui.muted(this),false);sg.setGravity(Gravity.CENTER);sunriseCell.addView(sg);
TextView sn=Ui.text(this,"الشروق",11,Ui.muted(this),true);sn.setGravity(Gravity.CENTER);sunriseCell.addView(sn);
sunriseTime=Ui.text(this,"--:--",13.5f,Ui.ink(this),true);sunriseTime.setGravity(Gravity.CENTER);sunriseCell.addView(sunriseTime);
prayerCard.addView(sunriseCell,new LinearLayout.LayoutParams(0,-2,1f));
root.addView(prayerCard,cardLp);

LinearLayout actions=new LinearLayout(this);actions.setOrientation(0);actions.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
LinearLayout.LayoutParams actLp=new LinearLayout.LayoutParams(0,-2,1f);
actLp.topMargin=Ui.dp(this,12);actLp.setMarginEnd(Ui.dp(this,8));
actions.addView(Ui.button(this,"مواقيت الصلاة بالتفصيل",true,()->open(PrayerDashboardActivity.class)),actLp);
LinearLayout.LayoutParams actLp2=new LinearLayout.LayoutParams(0,-2,1f);actLp2.topMargin=Ui.dp(this,12);
actions.addView(Ui.button(this,"الأذان والتنبيهات",false,()->open(AdhanSettingsActivity.class)),actLp2);
root.addView(actions);

timeFormat24=Ui.text(this,"24 ساعة",12,Color.WHITE,true);
timeFormat12=Ui.text(this,"12 ساعة",12,Ui.muted(this),true);
LinearLayout seg=new LinearLayout(this);seg.setOrientation(0);seg.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
seg.setBackground(Ui.round(this,Ui.soft(this),14));
seg.setPadding(Ui.dp(this,4),Ui.dp(this,4),Ui.dp(this,4),Ui.dp(this,4));
TextView[] segs={timeFormat24,timeFormat12};
for(int i=0;i<segs.length;i++){
final boolean use24=i==0;
TextView opt=segs[i];
opt.setGravity(Gravity.CENTER);
opt.setPadding(Ui.dp(this,18),Ui.dp(this,7),Ui.dp(this,18),Ui.dp(this,7));
opt.setOnClickListener(v->{getSharedPreferences("zad_reminders",MODE_PRIVATE).edit().putBoolean("prayer_time_format_24",use24).apply();paintTimeFormat();refreshTimes();});
seg.addView(opt,new LinearLayout.LayoutParams(-2,-2));
}
LinearLayout.LayoutParams segLp=new LinearLayout.LayoutParams(-2,-2);
segLp.topMargin=Ui.dp(this,12);segLp.gravity=Gravity.END;
root.addView(seg,segLp);
paintTimeFormat();

root.addView(Ui.sectionTitle(this,"تصفّح عبادتك"));
java.util.List<View> tiles=new java.util.ArrayList<>();
tiles.add(Ui.tile(this,"mushaf","المصحف الشريف",()->open(MushafPageActivity.class)));
tiles.add(Ui.tile(this,"listening","استماع القرآن",()->open(QuranListeningActivity.class)));
tiles.add(Ui.tile(this,"radio","إذاعة القرآن",()->open(RadioActivity.class)));
tiles.add(Ui.tile(this,"tasbeeh","السبحة",()->open(TasbeehActivity.class)));
tiles.add(Ui.tile(this,"azkar","مكتبة الأذكار",()->open(AzkarActivity.class)));
tiles.add(Ui.tile(this,"prayer","بوصلة القبلة",()->open(QiblaActivity.class)));
Ui.grid(root,tiles,2,10);
setContentView(AppTabs.wrap(this,scroll,"home"));
refreshTimes();PrayerWidget.refreshAll(this);NextPrayerNotification.update(this);
}

void paintTimeFormat(){
if(timeFormat24==null||timeFormat12==null)return;
boolean use24=getSharedPreferences("zad_reminders",MODE_PRIVATE).getBoolean("prayer_time_format_24",true);
timeFormat24.setTextColor(use24?Color.WHITE:Ui.muted(this));
timeFormat12.setTextColor(use24?Ui.muted(this):Color.WHITE);
timeFormat24.setBackground(use24?Ui.round(this,Ui.primary(this),10):Ui.round(this,Color.TRANSPARENT,10));
timeFormat12.setBackground(use24?Ui.round(this,Color.TRANSPARENT,10):Ui.round(this,Ui.primary(this),10));
}

void updateNextPrayer(){
if(nextPrayerLine==null)return;
android.content.SharedPreferences p=getSharedPreferences("zad_reminders",MODE_PRIVATE);
boolean use24=p.getBoolean("prayer_time_format_24",true);
Calendar now=Calendar.getInstance();
int nowMin=now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE);
String bestName=null;int bestMin=Integer.MAX_VALUE;
for(String prayer:prayers){
int h=p.getInt("native_time_hour_"+prayer,-1);if(h<0)continue;
int m=p.getInt("native_time_minute_"+prayer,0);
int at=h*60+m;
if(at>nowMin&&at<bestMin){bestMin=at;bestName=prayer;}
}
if(bestName==null){
for(String prayer:prayers){
int h=p.getInt("native_time_hour_"+prayer,-1);if(h<0)continue;
int m=p.getInt("native_time_minute_"+prayer,0);
int at=h*60+m;
if(at<bestMin){bestMin=at;bestName=prayer;}
}
}
if(bestName==null){nextPrayerLine.setText("لم تُضبط المواقيت بعد");return;}
int diff=bestMin-nowMin;if(diff<0)diff+=24*60;
int hours=diff/60,minutes=diff%60;
String clock;
int h=bestMin/60,m=bestMin%60;
if(use24)clock=String.format(Locale.getDefault(),"%02d:%02d",h,m);
else{int dh=h%12;if(dh==0)dh=12;clock=String.format(Locale.getDefault(),"%d:%02d %s",dh,m,h<12?"ص":"م");}
String remaining=hours>0?(hours+" س "+minutes+" د"):(minutes+" د");
nextPrayerLine.setText("الصلاة القادمة · "+bestName+" "+clock+" · بعد "+remaining);
}

void refreshTimes(){updateNextPrayer();android.content.SharedPreferences p=getSharedPreferences("zad_reminders",MODE_PRIVATE);for(int i=0;i<prayers.length;i++){int h=p.getInt("native_time_hour_"+prayers[i],-1),m=p.getInt("native_time_minute_"+prayers[i],0);boolean use24=p.getBoolean("prayer_time_format_24",true);if(h<0)times[i].setText("--:--");else if(use24)times[i].setText(String.format(Locale.getDefault(),"%02d:%02d",h,m));else{int dh=h%12;if(dh==0)dh=12;times[i].setText(String.format(Locale.getDefault(),"%d:%02d %s",dh,m,h<12?"ص":"م"));}}int sh=p.getInt("native_sunrise_hour",-1),sm=p.getInt("native_sunrise_minute",0);if(sunriseTime!=null){if(sh<0)sunriseTime.setText("--:--");else if(p.getBoolean("prayer_time_format_24",true))sunriseTime.setText(String.format(Locale.getDefault(),"%02d:%02d",sh,sm));else{int dh=sh%12;if(dh==0)dh=12;sunriseTime.setText(String.format(Locale.getDefault(),"%d:%02d %s",dh,sm,sh<12?"ص":"م"));}}refreshAdhanVisual();}
void refreshAdhanVisual(){
if(prayerHero==null)return;
android.content.SharedPreferences p=getSharedPreferences("zad_reminders",MODE_PRIVATE);
boolean show=p.getBoolean("adhan_active",false);long now=System.currentTimeMillis();
for(String prayer:prayers){int h=p.getInt("native_time_hour_"+prayer,-1);if(h<0)continue;Calendar c=Calendar.getInstance();c.set(Calendar.HOUR_OF_DAY,h);c.set(Calendar.MINUTE,p.getInt("native_time_minute_"+prayer,0));c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);long delta=now-c.getTimeInMillis();if(delta>=0&&delta<15L*60L*1000L)show=true;}
if(show)prayerHero.setBackgroundResource(R.drawable.azhar_mosque_bg);else prayerHero.setBackground(shape(AppThemeColors.primary(this),20));
}
@Override protected void onResume(){super.onResume();if(times[0]!=null)refreshTimes();visualHandler.removeCallbacks(visualTicker);visualHandler.post(visualTicker);armAlarmsInBackground();}
void armAlarmsInBackground(){
new Thread(()->{
try{ReminderReceiver.rearmAll(this);}
catch(Throwable e){StartupTrace.crash(this,e);}
},"zad-alarms").start();
}
@Override protected void onPause(){visualHandler.removeCallbacks(visualTicker);super.onPause();}
}
