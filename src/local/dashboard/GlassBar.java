package local.dashboard;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RecordingCanvas;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.IntConsumer;

/**
 * The app's main places on a round-ended bar of frosted glass, floating over the page that runs on behind it.
 * Material's own bar holds five places at most. Before Android 12, which cannot blur, the glass is nearly opaque.
 */
final class GlassBar extends LinearLayout {
    private final View behind; private final FrameLayout[] marks; private final ImageView[] signs; private final TextView[] names; private int chosen=-1;
    private final Paint edge=new Paint(Paint.ANTI_ALIAS_FLAG); private final int[] here=new int[2],there=new int[2]; private final Object blurred;
    private final ViewTreeObserver.OnPreDrawListener follow;

    /** @param behind what shows through; it must not hold the bar itself. @param places name, icon and what to call it aloud */
    GlassBar(Activity activity,View behind,String[][] places,IntConsumer choose) {
        super(activity); this.behind=behind; marks=new FrameLayout[places.length]; signs=new ImageView[places.length]; names=new TextView[places.length];
        setWillNotDraw(false); setClickable(true); setPadding(dp(8),0,dp(8),0); setClipToOutline(true);
        setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View view,Outline outline) { outline.setRoundRect(0,0,view.getWidth(),view.getHeight(),view.getHeight()/2f); } });
        edge.setStyle(Paint.Style.STROKE); edge.setStrokeWidth(dp(1)); edge.setColor(Tokens.faint(Md.ON_SURFACE,0x2e));
        for(int i=0;i<places.length;i++) {
            int at=i; LinearLayout place=new LinearLayout(activity); place.setOrientation(VERTICAL); place.setGravity(Gravity.CENTER); place.setContentDescription(places[i][2]);
            FrameLayout mark=marks[i]=new FrameLayout(activity); ImageView sign=signs[i]=new ImageView(activity); sign.setImageDrawable(activity.getDrawable(getResources().getIdentifier(places[i][1],"drawable",activity.getPackageName())));
            mark.addView(sign,new FrameLayout.LayoutParams(dp(Md.ICON),dp(Md.ICON),Gravity.CENTER)); place.addView(mark,new LayoutParams(dp(44),dp(24)));
            TextView name=names[i]=Popup.text(activity,places[i][0],Type.CAPTION,Md.ON_SURFACE_VARIANT); name.setGravity(Gravity.CENTER); name.setMaxLines(1); name.setIncludeFontPadding(false); name.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); LayoutParams under=new LayoutParams(-1,-2); under.setMargins(0,dp(4),0,0); place.addView(name,under);
            place.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(Md.PRESS),null,Md.shape(activity,Tokens.WHITE,28))); place.setOnClickListener(view->choose.accept(at)); addView(place,new LayoutParams(0,-1,1));
        }
        blurred=Build.VERSION.SDK_INT>=31?node():null; follow=()->{ if(behind.isDirty()) invalidate(); return true; };
    }
    private Object node() { RenderNode node=new RenderNode("Glass"); if(Build.VERSION.SDK_INT>=31) node.setRenderEffect(RenderEffect.createBlurEffect(dp(20),dp(20),Shader.TileMode.CLAMP)); return node; }

    void mark(int place) {
        if(chosen==place) return; chosen=place;
        for(int i=0;i<names.length;i++) {
            boolean on=i==place; int color=on?Md.ON_SURFACE:Md.ON_SURFACE_VARIANT; marks[i].setBackground(on?Md.shape(getContext(),Md.SECONDARY_CONTAINER,12):null); signs[i].setColorFilter(color); names[i].setTextColor(color); names[i].setTypeface(Md.font(on?600:500)); ((View)marks[i].getParent()).setSelected(on);
        }
        invalidate();
    }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); getViewTreeObserver().addOnPreDrawListener(follow); }
    @Override protected void onDetachedFromWindow() { getViewTreeObserver().removeOnPreDrawListener(follow); super.onDetachedFromWindow(); }

    @Override protected void onDraw(Canvas canvas) {
        boolean glass=blurred!=null && canvas.isHardwareAccelerated();
        if(glass) {
            RenderNode node=(RenderNode)blurred; node.setPosition(0,0,getWidth(),getHeight()); getLocationInWindow(here); behind.getLocationInWindow(there);
            RecordingCanvas under=node.beginRecording(getWidth(),getHeight()); try { under.drawColor(Md.SURFACE); under.translate(there[0]-here[0],there[1]-here[1]); behind.draw(under); } finally { node.endRecording(); }
            canvas.drawRenderNode(node);
        }
        // Enough of a tint for the names to read over anything that passes under them.
        canvas.drawColor(Tokens.faint(Md.CONTAINER_HIGH,glass?0xb8:0xf5)); float half=edge.getStrokeWidth()/2,round=getHeight()/2f; canvas.drawRoundRect(half,half,getWidth()-half,getHeight()-half,round,round,edge);
    }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
}
