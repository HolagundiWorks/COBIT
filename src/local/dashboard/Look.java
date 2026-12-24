package local.dashboard;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.view.View;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * The theme: light, dark or as the phone has it. A change waits until no page is open over the screen, so that nothing
 * half typed is lost. The same class is in ARLU, ARTO, COBIT and Archi Calc.
 */
final class Look {
    static final String[] NAMES={"System","Light","Dark"};
    private static final int[] MODES={AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,AppCompatDelegate.MODE_NIGHT_NO,AppCompatDelegate.MODE_NIGHT_YES};
    private static final String KEY="theme";

    private Look() { }

    private static SharedPreferences store(Context context) { return context.getSharedPreferences("look",Context.MODE_PRIVATE); }
    static int chosen(Context context) { return Math.max(0,Math.min(2,store(context).getInt(KEY,0))); }

    /** Before the activity is created. */
    static void before(Context context) { AppCompatDelegate.setDefaultNightMode(MODES[chosen(context)]); }
    /** Once it is, and before its views are. */
    static void apply(Activity activity) {
        boolean dark=dark(activity.getResources().getConfiguration()); Md.use(dark?Tokens.DARK:Tokens.LIGHT);
        // Dark signs on the phone's bars over a light page.
        View root=activity.getWindow().getDecorView(); int bars=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        root.setSystemUiVisibility(dark?root.getSystemUiVisibility()&~bars:root.getSystemUiVisibility()|bars);
    }
    static void choose(Activity activity,int one) {
        store(activity).edit().putInt(KEY,one).apply(); AppCompatDelegate.setDefaultNightMode(MODES[one]);
    }

    /** For onConfigurationChanged and onWindowFocusChanged: builds the screen again if its theme is no longer the one that is on. */
    static void follow(Activity activity) {
        if(activity.hasWindowFocus() && !activity.isFinishing() && dark(activity.getResources().getConfiguration())!=Md.dark) activity.recreate();
    }
    static boolean dark(Configuration now) { return (now.uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES; }
}
