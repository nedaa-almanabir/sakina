package com.zad.almoslem;
import android.app.Activity;import android.content.Intent;import android.graphics.Color;import android.graphics.Typeface;import android.graphics.drawable.GradientDrawable;import android.os.Bundle;import android.view.Gravity;import android.widget.*;
public class MoreActivity extends Activity{
private int dp(float n){return(int)(n*getResources().getDisplayMetrics().density+.5f);}
private void open(Class<?> c){startActivity(new Intent(this,c));}
private TextView label(String s,int z,int c,boolean b){TextView t=new TextView(this);t.setText(s);t.setTextSize(z);t.setTextColor(c);t.setGravity(Gravity.RIGHT);if(b)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
private void section(LinearLayout root,String title){TextView h=label(title,18,AppThemeColors.primary(this),true);h.setPadding(dp(3),dp(18),dp(3),dp(9));root.addView(h);}
private void add(LinearLayout root,String title,String desc,Class<?> target){LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(dp(15),dp(12),dp(15),dp(12));GradientDrawable bg=new GradientDrawable();bg.setColor(AppThemeColors.surface(this));bg.setCornerRadius(dp(15));card.setBackground(bg);card.addView(label(title,16,AppThemeColors.text(this),true));TextView d=label(desc,12,AppThemeColors.muted(this),false);d.setPadding(0,dp(4),0,0);card.addView(d);card.setOnClickListener(v->open(target));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(9);root.addView(card,lp);}

private void addPowerSaverQuickToggle(LinearLayout root){
 LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(dp(15),dp(12),dp(15),dp(12));
 GradientDrawable bg=new GradientDrawable();bg.setColor(AppThemeColors.surface(this));bg.setCornerRadius(dp(15));card.setBackground(bg);
 card.addView(label("وضع توفير الطاقة",16,AppThemeColors.text(this),true));
 TextView desc=label("إيقاف أصوات التذكيرات وخفض صوت الأذان. يمكنك تشغيله أو إيقافه مباشرة من هنا.",12,AppThemeColors.muted(this),false);desc.setPadding(0,dp(4),0,dp(6));card.addView(desc);
 Switch toggle=new Switch(this);toggle.setText("تفعيل وضع توفير الطاقة");
 android.content.SharedPreferences prefs=getSharedPreferences("zad_reminders",MODE_PRIVATE);
 toggle.setChecked(prefs.getBoolean("power_saver_enabled",false));card.addView(toggle);
 toggle.setOnCheckedChangeListener((button,enabled)->{
  prefs.edit().putBoolean("power_saver_enabled",enabled).apply();
  if(enabled)ReminderAudioService.stop(this);
  Toast.makeText(this,enabled?"تم تفعيل وضع توفير الطاقة":"تم إيقاف وضع توفير الطاقة",Toast.LENGTH_SHORT).show();
 });
 LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(9);root.addView(card,lp);
}
@Override public void onCreate(Bundle b){super.onCreate(b);AppThemeColors.apply(this);build();}
private void build(){ScrollView scroll=new ScrollView(this);LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(14),dp(14),dp(14),dp(24));root.setBackgroundColor(AppThemeColors.bg(this));scroll.addView(root);
TextView title=label("المزيد من خدمات نداء",23,AppThemeColors.text(this),true);title.setGravity(Gravity.CENTER);title.setPadding(0,0,0,dp(4));root.addView(title);
title.setOnLongClickListener(v->{startActivity(new Intent(this,AdminActivity.class));return true;});
section(root,"🕌 الصلاة والأذان");
add(root,"مواقيت الصلاة","عرض المواقيت وتحديثها واختيار المدينة",PrayerDashboardActivity.class);
add(root,"الأذان والتنبيهات لكل صلاة","لكل صلاة: أذان كامل، أذان قصير، صامت، أو بلا تنبيه، مع تذكير الإقامة وعدد دقائقها",AdhanSettingsActivity.class);
add(root,"إعدادات الأذان","اختيار صوت كل صلاة والتحكم في مستوى الصوت والتنزيل",MainActivity.class);
add(root,"خلفيات شاشة الأذان","اختر صورة تظهر على الشاشة كاملة عند دخول وقت الصلاة",AdhanWallpaperSettingsActivity.class);
add(root,"التنبيهات اليومية","إدارة التذكيرات والأذكار والتنبيهات",DailyReminderSettingsActivity.class);
addPowerSaverQuickToggle(root);
section(root,"📿 الرقية والابتهالات");
add(root,"الرقية الشرعية","اختيار القارئ وتشغيل الرقية أو إيقافها",RuqyahActivity.class);
add(root,"الابتهالات والإنشاد","تسجيلات الابتهالات الدينية",AudioLibraryActivity.class);
section(root,"🎞️ محتوى إيماني");
add(root,"الوقفات الإيمانية","وقفة قصيرة متجددة من المحتوى المنشور في لوحة الإدارة",FaithReflectionsActivity.class);

section(root,"🧭 خدمات إسلامية");
add(root,"بوصلة القبلة","تحديد اتجاه القبلة",QiblaActivity.class);
add(root,"المكتبة الإسلامية","الكتب والسنة والأدعية",FaithLibraryActivity.class);
add(root,"التقويم الهجري والميلادي","المناسبات والتواريخ",CalendarActivity.class);
section(root,"☀️ الأذكار والأوراد");
add(root,"مكتبة الأذكار","٦١ ذكرًا في ٨ تصنيفات: الصباح والمساء والاستيقاظ والنوم وبعد الصلاة والهم والحزن والسفر والاستخارة، مع النص والمصدر والعداد",AzkarActivity.class);
add(root,"وردي اليومي","متابعة الورد والأذكار اليومية",DailyWirdActivity.class);
add(root,"ورد يوم الجمعة","أذكار وأعمال يوم الجمعة",FridayWirdActivity.class);
add(root,"ختمة القرآن","تقسيم الختمة على أيام، ورد يومي بالجزء والصفحة، تقدمك، وتذكير بالورد",KhatmaActivity.class);
section(root,"⚙️ إعدادات التطبيق");
add(root,"حالة التنبيهات","التنبيهات الدقيقة والصلاحيات وأقرب موعد، وخطوات تشغيل ColorOS",AlarmHealthActivity.class);
add(root,"اللغة والثيم","اختيار لغة الواجهة وتغيير ألوان التطبيق",LanguageSettingsActivity.class);
setContentView(AppTabs.wrap(this,scroll,"more"));}
}
