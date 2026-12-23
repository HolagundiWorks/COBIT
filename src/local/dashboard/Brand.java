package local.dashboard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.widget.TextView;

/**
 * The ARLU logo: four letters and the corner mark.
 * The app icon in res/drawable/ic_launcher_foreground.xml has the same A and corner.
 */
final class Brand {
    private static final Logo LOGO=new Logo(473,corner(),word());

    private Brand() { }

    static float width(float height) { return LOGO.width(height); }

    /** Draws the logo with its left end at `x` and its letters standing on `baseline`. */
    static void draw(Canvas canvas,float x,float baseline,float height,int letters) { LOGO.draw(canvas,x,baseline,height,letters,Md.WARNING); }

    /** Puts the logo and a thin divider in front of a screen's title. */
    static void title(TextView title) { LOGO.title(title,Md.WARNING); }

    /** The logo by itself, `dp` tall. */
    static Drawable logo(Context context,float dp) { return LOGO.drawable(dp*context.getResources().getDisplayMetrics().density,Md.WARNING); }

    private static Path word() {
        Path path=new Path();
        // A
        path.moveTo(0,127); path.lineTo(47.6f,38); path.lineTo(51,38); path.lineTo(98.8f,127); path.lineTo(82,127);
        path.lineTo(49.3f,66); path.lineTo(16.2f,127); path.close();
        // R
        path.moveTo(129.6f,40.5f); path.lineTo(185.9f,40.5f); path.arcTo(157.7f,40.5f,214.1f,96.9f,-90,176.5f,false);
        path.lineTo(216,127); path.lineTo(196.4f,127); path.lineTo(168.6f,96.9f); path.lineTo(143.4f,96.9f);
        path.lineTo(143.4f,127); path.lineTo(129.6f,127); path.lineTo(129.6f,82.5f); path.lineTo(185.9f,82.5f);
        path.arcTo(171.9f,54.5f,199.9f,82.5f,90,-180,false); path.lineTo(129.6f,54.5f); path.close();
        // L
        path.moveTo(249.6f,40.5f); path.lineTo(264.1f,40.5f); path.lineTo(264.1f,113); path.lineTo(320.1f,113);
        path.lineTo(320.1f,127); path.lineTo(249.6f,127); path.close();
        // U
        path.moveTo(340.6f,40.5f); path.lineTo(354.4f,40.5f); path.lineTo(354.4f,83.6f); path.arcTo(354.4f,54,413.6f,113.2f,180,-180,false);
        path.lineTo(413.6f,40.5f); path.lineTo(427.4f,40.5f); path.lineTo(427.4f,83.6f); path.arcTo(340.6f,40.2f,427.4f,127,0,180,false);
        path.close();
        return path;
    }

    private static Path corner() {
        Path path=new Path();
        path.moveTo(413,0); path.lineTo(473,0); path.lineTo(473,52.5f); path.lineTo(460.6f,52.5f);
        path.lineTo(460.6f,12.5f); path.lineTo(413,12.5f); path.close();
        return path;
    }
}
