package local.dashboard;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.widget.ImageView;
import android.widget.LinearLayout;

/** Who makes the apps, and the About page that is the same in each of them. */
final class Maker {
    static final String NAME="Holagundi Works", MAIL="office@hcworks.in", SITE="https://github.com/HolagundiWorks";

    private Maker() { }

    static String version(Activity activity) {
        try { return activity.getPackageManager().getPackageInfo(activity.getPackageName(),0).versionName; }
        catch(android.content.pm.PackageManager.NameNotFoundException impossible) { return ""; }
    }
    /** What stands under "About" in a menu. */
    static String line(Activity activity) { return "Version "+version(activity)+"  ·  "+NAME; }

    /** The logo, what the app is, its version and who made it. `sources` may be empty. */
    static void about(Activity activity,String app,Drawable logo,String motto,String home,String sources) {
        LinearLayout body=new LinearLayout(activity); body.setOrientation(LinearLayout.VERTICAL); float dp=activity.getResources().getDisplayMetrics().density;
        ImageView mark=new ImageView(activity); mark.setImageDrawable(logo); mark.setContentDescription(app); LinearLayout.LayoutParams place=new LinearLayout.LayoutParams(-2,-2); place.setMargins(0,Math.round(4*dp),0,Math.round(12*dp)); body.addView(mark,place);
        body.addView(Popup.text(activity,motto,Type.HEADLINE,Md.ON_SURFACE)); body.addView(Popup.text(activity,"Version "+version(activity),Type.BODY,Md.ON_SURFACE_VARIANT));
        body.addView(Popup.text(activity,"\nDeveloper",Type.CAPTION,Md.ON_SURFACE_VARIANT)); body.addView(Popup.text(activity,NAME+"\n"+MAIL,Type.TITLE,Md.ON_SURFACE));
        if(!sources.isEmpty()) body.addView(Popup.text(activity,"\n"+sources,Type.CAPTION,Md.ON_SURFACE_VARIANT));
        Popup.show(activity,"About",body,520,Popup.close("Close"),
            Popup.run("GitHub",Popup.TONAL,()->open(activity,new Intent(Intent.ACTION_VIEW,Uri.parse(home)),"There is no browser on this phone")),
            Popup.run("Email",Popup.FILLED,()->open(activity,new Intent(Intent.ACTION_SENDTO,Uri.parse("mailto:"+MAIL)).putExtra(Intent.EXTRA_SUBJECT,app+" "+version(activity)),"There is no mail app on this phone")));
    }
    private static void open(Activity activity,Intent what,String none) {
        try { activity.startActivity(what); } catch(ActivityNotFoundException missing) { Md.toast(activity.getWindow().getDecorView(),none); }
    }
}
