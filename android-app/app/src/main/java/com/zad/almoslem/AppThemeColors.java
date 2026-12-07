package com.zad.almoslem;
import android.app.Activity;import android.content.res.Configuration;import android.graphics.Color;
public final class AppThemeColors{
private AppThemeColors(){}
/** The choice the user made: system, green, light or dark. */
public static String preference(Activity a){return a.getSharedPreferences("zad_settings",Activity.MODE_PRIVATE).getString("app_theme","system");}
/** The theme actually in force. "system" follows the phone's dark mode. */
public static String get(Activity a){
String choice=preference(a);
if("system".equals(choice)){
int mode=a.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK;
return mode==Configuration.UI_MODE_NIGHT_YES?"dark":"green";
}
return choice;
}
public static boolean isDark(Activity a){return "dark".equals(get(a));}
public static int bg(Activity a){String t=get(a);return "dark".equals(t)?Color.rgb(16,25,31):"light".equals(t)?Color.rgb(247,248,250):Color.rgb(244,247,243);}
public static int surface(Activity a){return "dark".equals(get(a))?Color.rgb(30,42,50):Color.WHITE;}
public static int text(Activity a){return "dark".equals(get(a))?Color.rgb(236,241,244):Color.rgb(25,55,44);}
public static int muted(Activity a){return "dark".equals(get(a))?Color.rgb(178,192,200):Color.rgb(85,99,91);}
public static int primary(Activity a){if("dark".equals(get(a)))return Color.rgb(24,70,58);return "light".equals(get(a))?Color.rgb(21,100,76):Color.rgb(8,48,40);}
public static int nav(Activity a){return "dark".equals(get(a))?Color.rgb(10,17,23):Color.rgb(16,34,54);}
public static int accent(Activity a){return Color.rgb(50,199,181);}
public static void apply(Activity a){int p=primary(a);a.getWindow().setStatusBarColor(p);a.getWindow().setNavigationBarColor(nav(a));}
}
