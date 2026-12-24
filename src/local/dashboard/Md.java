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

/** Material 3 roles filled with Carbon colours, Google Sans Flex, and rounded shapes. */
final class Md {
    // Colour values are the Carbon design system's Gray 100 theme; the roles they fill are Material's.
    static final int SURFACE=0xff161616, CONTAINER=0xff262626, CONTAINER_HIGH=0xff333333, CONTAINER_HIGHEST=0xff393939;
    static final int ON_SURFACE=0xfff4f4f4, ON_SURFACE_VARIANT=0xffc6c6c6, OUTLINE=0xff8d8d8d, OUTLINE_VARIANT=0xff525252;
    static final int PRIMARY=0xff78a9ff, ON_PRIMARY=0xff161616, PRIMARY_CONTAINER=0xff0043ce;
    static final int SECONDARY_CONTAINER=0xff474747, ON_SECONDARY_CONTAINER=0xfff4f4f4;
    static final int TERTIARY=0xff3ddbd9, TERTIARY_CONTAINER=0xff004144;
    static final int ERROR=0xfffa4d56;
    // Carbon's support colours, for alerts and status.
    static final int SUCCESS=0xff42be65, WARNING=0xfff1c21b, CAUTION=0xffff832b;

    /** The fill of a filled button and the text on it. An app with a brand of its own may set others before it draws. */
    static int action=PRIMARY, onAction=ON_PRIMARY;

    /** The one corner radius, in dp, for every component. */
    static final int CORNER=4;

    /** The one layout grid, in dp: screen edge, space between cards, space inside a card, and the top bar of a screen. */
    static final int MARGIN=12, GAP=8, PAD=14, BAR=48;

    private Md() { }

    private static AssetManager assets;
    private static final SparseArray<Typeface> FONTS=new SparseArray<>();

    /** Call before any screen is built; the font is read from the app's assets. */
    static void init(Context context) { assets=context.getApplicationContext().getAssets(); }

    /** Google Sans Flex at this weight. */
    static Typeface font(int weight) {
        Typeface font=FONTS.get(weight);
        if(font==null) {
            font=new Typeface.Builder(assets,"GoogleSansFlex.ttf").setFontVariationSettings("'wght' "+weight)
                .setWeight(weight).build();
            FONTS.put(weight,font);
        }
        return font;
    }

    /** A flat fill with the app's corner radius. */
    static GradientDrawable shape(Context context,int color) {
        GradientDrawable shape=new GradientDrawable(); shape.setColor(color);
        shape.setCornerRadius(CORNER*context.getResources().getDisplayMetrics().density);
        return shape;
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
        button.setRippleColor(ColorStateList.valueOf(0x55ffffff));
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
        toggle.setThumbTintList(ColorStateList.valueOf(ON_SURFACE));
        toggle.setTrackTintList(new ColorStateList(states,new int[]{PRIMARY,OUTLINE_VARIANT}));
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
