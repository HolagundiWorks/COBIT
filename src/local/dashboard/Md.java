package local.dashboard;

import android.content.Context;
import android.content.res.AssetManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.util.SparseArray;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;
import com.google.android.material.snackbar.Snackbar;

/** Material's roles filled with the design tokens, IBM Plex, and square corners. */
final class Md {
    /** Set by `use` before a screen is built. A view reads them when it is made, so keep none in a static constant. */
    static boolean dark;
    static int SURFACE, CONTAINER, CONTAINER_HIGH, CONTAINER_HIGHEST, ON_SURFACE, ON_SURFACE_VARIANT, OUTLINE, OUTLINE_VARIANT, BORDER_STRONG;
    /** Links and what is chosen; the fill of a filled button and its text; the fill behind a chosen item. */
    static int PRIMARY, action, onAction, PRIMARY_CONTAINER, FOCUS;
    static int SECONDARY_CONTAINER, ON_SECONDARY_CONTAINER, TERTIARY, TERTIARY_CONTAINER;
    /** For words. The icons of a warning take SUPPORT_WARNING, too light to read on white. */
    static int ERROR, SUCCESS, WARNING, CAUTION, SUPPORT_WARNING, NOTICE;
    static int PRESS;
    static { use(Tokens.DARK); }

    static void use(Tokens on) {
        dark=on.dark; SURFACE=on.background; CONTAINER=on.layer; CONTAINER_HIGH=on.field; CONTAINER_HIGHEST=on.field; ON_SURFACE=on.text; ON_SURFACE_VARIANT=on.textSecondary; OUTLINE=on.textSecondary;
        OUTLINE_VARIANT=on.border; BORDER_STRONG=on.borderStrong; PRIMARY=on.link; action=on.action; onAction=on.textOnColor; PRIMARY_CONTAINER=on.highlight; FOCUS=on.focus;
        SECONDARY_CONTAINER=on.raised; ON_SECONDARY_CONTAINER=on.text; TERTIARY=on.accent; TERTIARY_CONTAINER=on.accentFill;
        ERROR=on.error; SUCCESS=on.successText; WARNING=on.warningText; CAUTION=on.cautionText; SUPPORT_WARNING=on.warning; NOTICE=on.noticeFill; PRESS=on.press;
    }

    /** The one corner radius, in dp, for every component. */
    static final int CORNER=0;

    /** The one layout grid, in dp: screen edge, space between cards, space inside a card, and the top bar of a screen. */
    static final int MARGIN=16, GAP=8, PAD=16, BAR=48;

    private Md() { }

    private static AssetManager assets;
    private static final SparseArray<Typeface> FONTS=new SparseArray<>();

    /** Call before any screen is built; the font is read from the app's assets. */
    static void init(Context context) { assets=context.getApplicationContext().getAssets(); }

    /** IBM Plex Sans at this weight. */
    static Typeface font(int weight) {
        Typeface font=FONTS.get(weight);
        if(font==null) {
            font=new Typeface.Builder(assets,"IBMPlexSans.ttf").setFontVariationSettings("'wght' "+weight)
                .setWeight(weight).build();
            FONTS.put(weight,font);
        }
        return font;
    }

    /** IBM Plex Mono, for figures and results: every digit is as wide as the next. */
    static Typeface mono(int weight) {
        int key=weight>=600?-600:-400; Typeface font=FONTS.get(key);
        if(font==null) { font=Typeface.createFromAsset(assets,key==-600?"IBMPlexMono-SemiBold.ttf":"IBMPlexMono-Regular.ttf"); FONTS.put(key,font); }
        return font;
    }

    /** A flat fill with the app's corner radius. */
    static GradientDrawable shape(Context context,int color) {
        GradientDrawable shape=new GradientDrawable(); shape.setColor(color);
        shape.setCornerRadius(CORNER*context.getResources().getDisplayMetrics().density);
        return shape;
    }

    /** Carbon's text field: a flat fill over a rule, outlined while it is typed in and red where it is wrong. */
    static Drawable input(Context context,boolean focused,boolean wrong) {
        int thin=Math.max(1,Math.round(context.getResources().getDisplayMetrics().density)); GradientDrawable fill=shape(context,CONTAINER_HIGH);
        if(focused || wrong) { fill.setStroke(2*thin,wrong?ERROR:FOCUS); return fill; }
        LayerDrawable whole=new LayerDrawable(new Drawable[]{shape(context,BORDER_STRONG),fill}); whole.setLayerInset(1,0,0,0,thin); return whole;
    }

    /** A flat Material button with no padding or minimum size of its own, so it fills the space it is given. */
    static MaterialButton button(Context context,int fill,int textColor) {
        float density=context.getResources().getDisplayMetrics().density;
        MaterialButton button=new MaterialButton(context);
        button.setAllCaps(false); button.setLetterSpacing(0); button.setGravity(Gravity.CENTER);
        button.setMinWidth(0); button.setMinimumWidth(0); button.setMinHeight(0); button.setMinimumHeight(0);
        button.setPadding(0,0,0,0); button.setInsetTop(0); button.setInsetBottom(0);
        button.setCornerRadius(Math.round(CORNER*density));
        button.setStateListAnimator(null); button.setElevation(0);
        button.setBackgroundTintList(ColorStateList.valueOf(fill));
        button.setRippleColor(ColorStateList.valueOf(PRESS));
        button.setTextColor(textColor);
        return button;
    }

    /** A compact switch: a slim track with a small round knob, rather than the library's large one. */
    static void style(MaterialSwitch toggle) {
        float density=toggle.getResources().getDisplayMetrics().density;
        int[][] states={{android.R.attr.state_checked},{}};
        GradientDrawable track=new GradientDrawable(); track.setCornerRadius(10*density);
        track.setSize(Math.round(36*density),Math.round(20*density));
        GradientDrawable knob=new GradientDrawable(); knob.setShape(GradientDrawable.OVAL);
        knob.setSize(Math.round(14*density),Math.round(14*density));
        toggle.setTrackDecorationDrawable(null);
        // Not an InsetDrawable: a switch would trim its track by that inset.
        int edge=Math.round(3*density);
        LayerDrawable thumb=new LayerDrawable(new Drawable[]{knob}); thumb.setLayerInset(0,edge,edge,edge,edge);
        toggle.setThumbDrawable(thumb);
        toggle.setTrackDrawable(track);
        toggle.setThumbTintList(ColorStateList.valueOf(Tokens.WHITE));
        toggle.setTrackTintList(new ColorStateList(states,new int[]{Tokens.GREEN_50,BORDER_STRONG}));
        toggle.setSwitchMinWidth(Math.round(36*density));
    }

    /** A thin track with a small round handle. */
    static void style(Slider slider) {
        float density=slider.getResources().getDisplayMetrics().density;
        slider.setTrackHeight(Math.round(3*density));
        slider.setThumbWidth(Math.round(14*density)); slider.setThumbHeight(Math.round(14*density));
        slider.setThumbTrackGapSize(0); slider.setTrackStopIndicatorSize(0);
        slider.setThumbElevation(0); slider.setHaloRadius(Math.round(16*density));
        slider.setThumbTintList(ColorStateList.valueOf(PRIMARY));
        slider.setTrackActiveTintList(ColorStateList.valueOf(PRIMARY));
        slider.setTrackInactiveTintList(ColorStateList.valueOf(OUTLINE_VARIANT));
    }

    /** A short message at the foot of the screen, with the app's corners where Android's toast has its own. */
    static void toast(View view,String message) {
        Snackbar bar=Snackbar.make(view,message,Snackbar.LENGTH_SHORT);
        bar.setBackgroundTint(CONTAINER_HIGHEST); bar.setTextColor(ON_SURFACE);
        TextView text=bar.getView().findViewById(com.google.android.material.R.id.snackbar_text);
        text.setTypeface(font(500)); text.setTextSize(Type.BODY);
        // Above the bar at the foot of the screen.
        android.view.ViewGroup.LayoutParams size=bar.getView().getLayoutParams();
        size.width=-1;
        if(size instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams place=(FrameLayout.LayoutParams)size;
            int edge=Math.round((MARGIN+GAP)*view.getResources().getDisplayMetrics().density);
            place.gravity=Gravity.BOTTOM|Gravity.LEFT; place.setMargins(edge/2,0,edge/2,edge/2+Math.round(64*view.getResources().getDisplayMetrics().density));
        }
        bar.getView().setLayoutParams(size);
        bar.show();
    }

    /** A key with a small gap around it. The gap is inside the frame, so keys in neighbouring rows still line up. */
    static View framed(View key) {
        int gap=Math.round(2*key.getResources().getDisplayMetrics().density);
        FrameLayout frame=new FrameLayout(key.getContext());
        FrameLayout.LayoutParams size=new FrameLayout.LayoutParams(-1,-1); size.setMargins(gap,gap,gap,gap);
        frame.addView(key,size);
        return frame;
    }
}
