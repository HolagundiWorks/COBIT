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
import com.google.android.material.shape.RelativeCornerSize;
import com.google.android.material.shape.ShapeAppearanceModel;
import com.google.android.material.slider.Slider;
import com.google.android.material.snackbar.Snackbar;

/** Material 3 in the colours of Carbon, ultra compact: its roles, shapes, states and sizes. */
final class Md {
    /** Set by `use` before a screen is built. A view reads them when it is made, so keep none in a static constant. */
    static boolean dark;
    static int SURFACE, CONTAINER, CONTAINER_HIGH, CONTAINER_HIGHEST, ON_SURFACE, ON_SURFACE_VARIANT, OUTLINE, OUTLINE_VARIANT, BORDER_STRONG;
    /** Links and what is chosen; the fill of a filled button and its text; the fill behind a chosen item. */
    static int PRIMARY, action, onAction, PRIMARY_CONTAINER, FOCUS;
    static int KEY, SECONDARY_CONTAINER, ON_SECONDARY_CONTAINER, TERTIARY, TERTIARY_CONTAINER;
    /** For words. The icons of a warning take SUPPORT_WARNING, too light to read on white. */
    static int ERROR, SUCCESS, WARNING, CAUTION, SUPPORT_WARNING, NOTICE;
    static int PRESS;
    static { use(Tokens.DARK); }

    static void use(Tokens on) {
        dark=on.dark; SURFACE=on.background; CONTAINER=on.layer; CONTAINER_HIGH=on.field; CONTAINER_HIGHEST=on.field; ON_SURFACE=on.text; ON_SURFACE_VARIANT=on.textSecondary; OUTLINE=on.textSecondary;
        OUTLINE_VARIANT=on.border; BORDER_STRONG=on.borderStrong; PRIMARY=on.link; action=on.action; onAction=on.textOnColor; PRIMARY_CONTAINER=on.highlight; FOCUS=on.focus;
        SECONDARY_CONTAINER=on.highlight; KEY=on.raised; ON_SECONDARY_CONTAINER=on.text; TERTIARY=on.accent; TERTIARY_CONTAINER=on.accentFill;
        ERROR=on.error; SUCCESS=on.successText; WARNING=on.warningText; CAUTION=on.cautionText; SUPPORT_WARNING=on.warning; NOTICE=on.noticeFill; PRESS=on.press;
    }

    /** In dp: the corner of everything rectangular. Buttons and chosen items are round-ended, and what is round is a true circle. */
    static final int CORNER=8;

    /** What is seen of an icon, a button and a field, in dp. All of them answer over `TOUCH`, which is also how tall a row is. An icon that ends a row is drawn out by `EDGE`, so that it stands at the screen edge. */
    static final int ICON=16, BUTTON=28, INPUT=32, TOUCH=36, EDGE=(TOUCH-ICON)/2;

    /**
     * The one layout grid, in steps of 4 dp: screen edge, space between parts, space between groups, space inside a field or a dialog, the title bar, and the top bar of a page.
     * A card has no fill, border or shadow, so what is in it begins at the screen edge; dividers and space hold it together.
     */
    static final int MARGIN=12, GAP=8, GROUP=12, PAD=0, INSET=8, BAR=40, HEAD=40;

    /** Where a page runs on under a floating bar: what it keeps free at its end, and at the foot of the screen when the bar is away, in dp. */
    static int below,edge;

    private Md() { }

    private static AssetManager assets;
    static final String FACE="NotoSans.ttf";
    private static final SparseArray<Typeface> FONTS=new SparseArray<>();

    /** Call before any screen is built; the font is read from the app's assets. */
    static void init(Context context) { assets=context.getApplicationContext().getAssets(); }

    /** Held upright, where rows of many columns do not fit. */
    static boolean upright(Context context) { return !App.FULLSCREEN && context.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT; }

    /** Names a part of the page for those who go through it by its headings. */
    static void heading(View view) { if(android.os.Build.VERSION.SDK_INT>=28) view.setAccessibilityHeading(true); }

    /** Hides the phone's own bars again, which come back with every dialog, if the app fills the screen. */
    static void fill(android.app.Activity activity) {
        if(App.FULLSCREEN) activity.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    /** Light throughout, as asked: 300 for text and 400 for labels and titles, which stand out by their size and colour. */
    static Typeface font(int weight) { return weigh(weight>=500?400:300); }
    /** Small words stay heavy enough to read, and large ones are thinner still. */
    static Typeface font(int weight,float size) { return size>=Type.DISPLAY?weigh(200):size>=Type.HEADLINE?weigh(300):size<=Type.CAPTION?weigh(400):font(weight); }
    private static Typeface weigh(int one) {
        Typeface font=FONTS.get(one);
        if(font==null) { font=new Typeface.Builder(assets,FACE).setFontVariationSettings("'wght' "+one).setWeight(one).setFallback("sans-serif").build(); FONTS.put(one,font); }
        return font;
    }
    /** The library's own parts would use the phone's font. The size is to be set before. */
    static void face(View view,int weight) {
        if(view instanceof TextView) ((TextView)view).setTypeface(font(weight,((TextView)view).getTextSize()/view.getResources().getDisplayMetrics().scaledDensity));
        if(view instanceof android.view.ViewGroup) for(int i=0;i<((android.view.ViewGroup)view).getChildCount();i++) face(((android.view.ViewGroup)view).getChildAt(i),weight);
    }

    /** IBM Plex Sans at this weight, for what is printed: the PDFs keep the face of the paper. */
    static Typeface print(int weight) {
        Typeface font=FONTS.get(-weight);
        if(font==null) {
            font=new Typeface.Builder(assets,"IBMPlexSans.ttf").setFontVariationSettings("'wght' "+weight).setWeight(weight).build();
            FONTS.put(-weight,font);
        }
        return font;
    }

    static GradientDrawable shape(Context context,int color) { return shape(context,color,CORNER); }
    static GradientDrawable shape(Context context,int color,float corner) {
        GradientDrawable shape=new GradientDrawable(); shape.setColor(color);
        shape.setCornerRadius(corner*context.getResources().getDisplayMetrics().density);
        return shape;
    }

    /** A flat fill that answers a touch. */
    static Drawable press(Context context,int color) { return press(context,color,CORNER); }
    static Drawable press(Context context,int color,float corner) { return new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(PRESS),shape(context,color,corner),shape(context,Tokens.WHITE,corner)); }

    /** Material's outlined text field, its edge thick while it is typed in and red where it is wrong. In a place `TOUCH` high, `INPUT` are seen. */
    static Drawable input(Context context,boolean focused,boolean wrong) { return input(context,focused,wrong,(TOUCH-INPUT)/2); }
    static Drawable input(Context context,boolean focused,boolean wrong,int over) {
        float density=context.getResources().getDisplayMetrics().density; int inset=Math.round(over*density);
        GradientDrawable box=shape(context,CONTAINER_HIGH); box.setStroke(Math.max(1,Math.round((focused || wrong?2:1)*density)),wrong?ERROR:focused?PRIMARY:BORDER_STRONG);
        // Not an InsetDrawable, which would replace the padding of the field.
        LayerDrawable whole=new LayerDrawable(new Drawable[]{box}) { @Override public boolean getPadding(android.graphics.Rect padding) { padding.setEmpty(); return false; } }; whole.setLayerInset(0,0,inset,0,inset); return whole;
    }

    /** Round ends, whatever the height. */
    static final ShapeAppearanceModel ROUND=ShapeAppearanceModel.builder().setAllCornerSizes(new RelativeCornerSize(.5f)).build();

    /** A flat Material button with no padding or minimum size of its own, so it fills the space it is given. */
    static MaterialButton button(Context context,int fill,int textColor) {
        float density=context.getResources().getDisplayMetrics().density;
        MaterialButton button=new MaterialButton(context);
        button.setAllCaps(false); button.setLetterSpacing(0); button.setGravity(Gravity.CENTER);
        button.setMinWidth(0); button.setMinimumWidth(0); button.setMinHeight(0); button.setMinimumHeight(0);
        button.setPadding(0,0,0,0); button.setInsetTop(0); button.setInsetBottom(0);
        button.setShapeAppearanceModel(ROUND);
        button.setStateListAnimator(null); button.setElevation(0);
        button.setBackgroundTintList(ColorStateList.valueOf(fill));
        button.setRippleColor(ColorStateList.valueOf(PRESS));
        button.setTextColor(textColor);
        return button;
    }

    /** Material's switch, 32 by 18 dp, in the app's colours. */
    static void style(MaterialSwitch toggle) {
        float density=toggle.getResources().getDisplayMetrics().density; int[][] states={{android.R.attr.state_checked},{}};
        GradientDrawable track=new GradientDrawable(); track.setColor(new ColorStateList(states,new int[]{action,CONTAINER_HIGHEST})); track.setStroke(Math.round(density),new ColorStateList(states,new int[]{action,OUTLINE})); track.setCornerRadius(9*density); track.setSize(Math.round(32*density),Math.round(18*density));
        GradientDrawable dot=new GradientDrawable(); dot.setShape(GradientDrawable.OVAL); dot.setColor(new ColorStateList(states,new int[]{onAction,OUTLINE})); dot.setSize(Math.round(12*density),Math.round(12*density));
        LayerDrawable thumb=new LayerDrawable(new Drawable[]{dot}); int side=Math.round(2*density),over=Math.round(3*density); thumb.setLayerInset(0,side,over,side,over);
        toggle.setTrackDecorationDrawable(null); toggle.setThumbIconDrawable(null); toggle.setTrackTintList(null); toggle.setThumbTintList(null); toggle.setTrackDrawable(track); toggle.setThumbDrawable(thumb);
        toggle.setSwitchMinWidth(Math.round(32*density)); toggle.setSwitchPadding(0); toggle.setMinWidth(Math.round(TOUCH*density)); toggle.setMinHeight(Math.round(TOUCH*density));
    }

    /** Material's slider, a dot of 10 dp on a line of 2, in the app's colours. */
    static void style(Slider slider) {
        float density=slider.getResources().getDisplayMetrics().density; slider.setTrackHeight(Math.round(2*density)); slider.setThumbWidth(Math.round(10*density)); slider.setThumbHeight(Math.round(10*density)); slider.setThumbTrackGapSize(0); slider.setTrackStopIndicatorSize(0); slider.setTrackInsideCornerSize(0); slider.setHaloRadius(Math.round(20*density)); slider.setThumbElevation(0);
        slider.setThumbTintList(ColorStateList.valueOf(action)); slider.setTrackActiveTintList(ColorStateList.valueOf(action)); slider.setTrackInactiveTintList(ColorStateList.valueOf(BORDER_STRONG));
        slider.setHaloTintList(ColorStateList.valueOf(PRESS));
    }

    /** Material's snackbar, in the colours of the other theme. */
    static void toast(View view,String message) {
        Snackbar bar=Snackbar.make(view,message,Snackbar.LENGTH_SHORT);
        bar.setBackgroundTint(ON_SURFACE); bar.setTextColor(SURFACE);
        TextView text=bar.getView().findViewById(com.google.android.material.R.id.snackbar_text);
        text.setTypeface(font(400)); text.setTextSize(Type.BODY);
        // As wide as its words and at the left, where it covers no keys, instead of a bar across the landscape screen.
        boolean upright=upright(view.getContext());
        android.view.ViewGroup.LayoutParams size=bar.getView().getLayoutParams();
        size.width=upright?-1:-2;
        if(size instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams place=(FrameLayout.LayoutParams)size;
            int edge=Math.round((MARGIN+GAP)*view.getResources().getDisplayMetrics().density);
            place.gravity=Gravity.BOTTOM|Gravity.LEFT; if(upright) place.setMargins(edge/2,0,edge/2,edge/2+Math.round(Math.max(Popup.BAR,below)*view.getResources().getDisplayMetrics().density)); else place.setMargins(edge,0,edge,edge);
        }
        bar.getView().setLayoutParams(size);
        bar.show();
    }

    /** A key of a keyboard or a number pad, with a small gap around it. The gap is inside the frame, so keys in neighbouring rows still line up. */
    static View framed(View key) {
        if(key instanceof MaterialButton) ((MaterialButton)key).setCornerRadius(Math.round(CORNER*key.getResources().getDisplayMetrics().density));
        int gap=Math.round(2*key.getResources().getDisplayMetrics().density);
        FrameLayout frame=new FrameLayout(key.getContext());
        FrameLayout.LayoutParams size=new FrameLayout.LayoutParams(-1,-1); size.setMargins(gap,gap,gap,gap);
        frame.addView(key,size);
        return frame;
    }
}
