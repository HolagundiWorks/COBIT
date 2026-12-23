package local.dashboard;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.widget.TextView;

/**
 * A wordmark in ARLU's style: letters 86.5 units tall and a corner mark that rises above the last one, 127 units in all.
 * Drawn as shapes, so it is as sharp in a printed PDF as on screen.
 */
final class Logo {
    private static final float HEIGHT=127, LETTERS=86.5f;
    private final float width;
    private final Path corner;
    private final Path[] letters;

    /** Where paths overlap they add up; within one path, an inner outline is a hole. */
    Logo(float width,Path corner,Path... letters) {
        this.width=width; this.corner=corner; this.letters=letters;
        for(Path letter:letters) letter.setFillType(Path.FillType.EVEN_ODD);
    }

    float width(float height) { return height*width/HEIGHT; }

    /** Draws it `height` tall with its left end at `x` and its letters standing on `baseline`. */
    void draw(Canvas canvas,float x,float baseline,float height,int color,int accent) {
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        canvas.save();
        canvas.translate(x,baseline-height); canvas.scale(height/HEIGHT,height/HEIGHT);
        paint.setColor(color); for(Path letter:letters) canvas.drawPath(letter,paint);
        paint.setColor(accent); canvas.drawPath(corner,paint);
        canvas.restore();
    }

    /** Puts it and a thin divider in front of a screen's title, its letters as tall as the title's capitals. */
    void title(TextView title,int accent) {
        float density=title.getResources().getDisplayMetrics().density, tall=title.getTextSize()*.74f*HEIGHT/LETTERS;
        int gap=Math.round(12*density);
        title.setCompoundDrawablesWithIntrinsicBounds(new Mark(tall,gap,density,accent),null,null,null);
        title.setCompoundDrawablePadding(gap);
    }

    /** By itself, this many pixels tall. */
    Drawable drawable(float tall,int accent) { return new Mark(tall,0,0,accent); }

    /** With a gap, a divider follows it and the letters are centred rather than the whole. */
    private final class Mark extends Drawable {
        private final float tall,line; private final int gap,accent;
        Mark(float tall,int gap,float line,int accent) { this.tall=tall; this.gap=gap; this.line=line; this.accent=accent; }
        /** Room below the letters equal to the corner mark's above them, so centring this centres the letters. */
        private float below() { return gap==0?0:tall*(HEIGHT-LETTERS)/HEIGHT; }
        @Override public int getIntrinsicWidth() { return (int)Math.ceil(width(tall)+gap+line); }
        @Override public int getIntrinsicHeight() { return (int)Math.ceil(tall+below()); }
        @Override public void draw(Canvas canvas) {
            float left=getBounds().left, baseline=getBounds().top+tall;
            Logo.this.draw(canvas,left,baseline,tall,Md.ON_SURFACE,accent);
            if(gap==0) return;
            Paint paint=new Paint(); paint.setColor(Md.OUTLINE_VARIANT);
            float x=left+width(tall)+gap, middle=baseline-tall*LETTERS/HEIGHT/2, half=tall*.6f;
            canvas.drawRect(x,middle-half,x+line,middle+half,paint);
        }
        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter filter) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
