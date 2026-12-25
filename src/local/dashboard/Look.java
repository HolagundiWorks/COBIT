package local.dashboard;

import android.app.Activity;
import android.view.View;

import androidx.appcompat.app.AppCompatDelegate;

/** The one theme, light, whatever the phone is set to. The same class is in ARLU, ARTO, COBIT and ACAL. */
final class Look {
    private Look() { }

    /** Before the activity is created: what Material brings of its own stays light too. */
    static void before() { AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO); }
    /** Once it is: dark signs on the phone's bars over a light page. */
    static void apply(Activity activity) {
        View root=activity.getWindow().getDecorView(); root.setSystemUiVisibility(root.getSystemUiVisibility()|View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }
}
