package local.dashboard;

import androidx.appcompat.app.AlertDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.BooleanSupplier;

/**
 * The app's one popup, laid out for an upright screen: the title, the body, and the actions at the foot, where the thumb is.
 */
final class Popup {
    static final int FILLED=0, TONAL=1, PLAIN=2, DANGER=3;

    /** A button of the popup. The popup closes when `click` returns true. */
    static final class Action {
        final String name; final int style; final BooleanSupplier click;
        Action(String name,int style,BooleanSupplier click) { this.name=name; this.style=style; this.click=click; }
    }

    private Popup() { }

    static Action close(String name) { return new Action(name,TONAL,()->true); }
    static Action run(String name,int style,Runnable task) { return new Action(name,style,()->{ task.run(); return true; }); }

    /** A centred panel `width` dp wide, or as wide as the screen allows, over a dimmed page. */
    static Dialog show(Activity activity,String title,View body,int width,Action... actions) {
        DisplayMetrics screen=activity.getResources().getDisplayMetrics();
        Dialog dialog=window(activity,Tokens.OVERLAY);
        LinearLayout panel=new LinearLayout(activity); panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(Md.shape(activity,Md.CONTAINER));
        panel.setPadding(dp(activity,20),dp(activity,20),dp(activity,20),dp(activity,12));
        panel.setClickable(true);
        TextView heading=text(activity,title,Type.HEADLINE,Md.ON_SURFACE); heading.setMaxLines(3); heading.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams above=new LinearLayout.LayoutParams(-1,-2); above.setMargins(0,0,0,dp(activity,12)); panel.addView(heading,above);
        panel.addView(body,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout foot=new LinearLayout(activity); foot.setGravity(Gravity.RIGHT);
        for(int i=0;i<actions.length;i++) {
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-2,dp(activity,40)); size.setMargins(i==0?0:dp(activity,8),0,0,0);
            foot.addView(run(activity,dialog,actions[i]),size);
        }
        LinearLayout.LayoutParams below=new LinearLayout.LayoutParams(-1,-2); below.setMargins(0,dp(activity,16),0,0); panel.addView(foot,below);
        LinearLayout scrim=new LinearLayout(activity); scrim.setGravity(Gravity.CENTER);
        scrim.setOnClickListener(v->dialog.dismiss());
        scrim.addView(panel,new LinearLayout.LayoutParams(Math.min(dp(activity,width),screen.widthPixels-dp(activity,32)),-2));
        dialog.setContentView(scrim,new android.view.ViewGroup.LayoutParams(-1,-1));
        dialog.show();
        return dialog;
    }

    /** A full-screen page; `body` takes all the room under the top row. The first action is the way out, an arrow at the left. */
    static Dialog page(Activity activity,String title,View body,Action... actions) {
        Dialog dialog=window(activity,Md.SURFACE);
        LinearLayout panel=new LinearLayout(activity); panel.setOrientation(LinearLayout.VERTICAL);
        LinearLayout top=new LinearLayout(activity); top.setGravity(Gravity.CENTER_VERTICAL);
        MaterialButton back=run(activity,dialog,new Action("",PLAIN,actions[0].click)); back.setContentDescription(actions[0].name);
        back.setIcon(activity.getDrawable(activity.getResources().getIdentifier("ic_back","drawable",activity.getPackageName()))); back.setIconTint(ColorStateList.valueOf(Md.ON_SURFACE));
        back.setIconSize(dp(activity,22)); back.setIconPadding(0); back.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        top.addView(back,new LinearLayout.LayoutParams(dp(activity,40),dp(activity,40)));
        boolean lengthy=title.length()>20; TextView heading=text(activity,title,lengthy?Type.HEADER:Type.HEADLINE,Md.ON_SURFACE); heading.setMaxLines(lengthy?2:1); heading.setEllipsize(android.text.TextUtils.TruncateAt.END); heading.setPadding(dp(activity,6),0,0,0);
        top.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        for(int i=1;i<actions.length;i++) { LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-2,dp(activity,36)); size.setMargins(dp(activity,8),0,0,0); top.addView(run(activity,dialog,actions[i]),size); }
        LinearLayout.LayoutParams high=new LinearLayout.LayoutParams(-1,dp(activity,48)); high.setMargins(0,0,0,dp(activity,8)); panel.addView(top,high);
        panel.setPadding(dp(activity,Md.MARGIN),dp(activity,4),dp(activity,Md.MARGIN),dp(activity,6));
        panel.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        dialog.setContentView(panel,new android.view.ViewGroup.LayoutParams(-1,-1));
        dialog.show();
        return dialog;
    }

    /** A yes-or-no question, in Material's own dialog. */
    static void confirm(Activity activity,String title,String message,String keep,String act,Runnable task) {
        AlertDialog dialog=new MaterialAlertDialogBuilder(activity).setTitle(title).setMessage(message)
            .setNegativeButton(keep,null).setPositiveButton(act,(shown,which)->task.run()).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(Md.ERROR);
        // The library's dialog would otherwise use the phone's own font.
        TextView heading=dialog.findViewById(androidx.appcompat.R.id.alertTitle),body=dialog.findViewById(android.R.id.message);
        if(heading!=null) heading.setTypeface(Md.font(400));
        if(body!=null) body.setTypeface(Md.font(400));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTypeface(Md.font(500));
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTypeface(Md.font(500));
    }

    static TextView text(Activity activity,String value,float size,int color) {
        TextView text=new TextView(activity);
        text.setText(value); text.setTextSize(size); text.setTextColor(color); text.setTypeface(Md.font(400));
        text.setLineSpacing(dp(activity,2),1);
        return text;
    }

    /** A flat button, also used for the cells of the date and time grids. */
    static MaterialButton button(Activity activity,String name,int style,Runnable click) {
        MaterialButton button=Md.button(activity,0,Md.ON_SURFACE);
        button.setText(name); button.setTextSize(Type.HEADER); button.setTypeface(Md.font(500));
        button.setMinWidth(dp(activity,40)); button.setMinimumWidth(dp(activity,40));
        // A day or a minute in a grid has a narrow cell, which padding would push onto two lines.
        int side=name.length()<=2?0:dp(activity,style==PLAIN||style==DANGER?10:14);
        button.setPadding(side,0,side,0);
        paint(button,style);
        button.setOnClickListener(v->click.run());
        return button;
    }

    static void paint(MaterialButton button,int style) {
        button.setTextColor(style==FILLED?Md.onAction:style==TONAL?Md.ON_SECONDARY_CONTAINER:style==DANGER?Md.ERROR:Md.ON_SURFACE);
        button.setBackgroundTintList(ColorStateList.valueOf(style==FILLED?Md.action:style==TONAL?Md.SECONDARY_CONTAINER:0));
    }

    /** Carbon's content switcher: one of a few views of the same thing. */
    static LinearLayout switcher(Activity activity,String[] names,int chosen,java.util.function.IntConsumer choose) {
        LinearLayout row=new LinearLayout(activity); int edge=Math.max(1,dp(activity,1)); android.graphics.drawable.GradientDrawable frame=Md.shape(activity,0); frame.setStroke(edge,Md.ON_SURFACE); row.setBackground(frame); row.setPadding(edge,edge,edge,edge);
        for(int i=0;i<names.length;i++) { int one=i; boolean on=i==chosen; MaterialButton button=Md.button(activity,on?Md.ON_SURFACE:0,on?Md.SURFACE:Md.ON_SURFACE); button.setText(names[i]); button.setTextSize(Type.BODY); button.setTypeface(Md.font(on?600:400)); button.setMaxLines(1); button.setSelected(on); button.setContentDescription(names[i]+(on?", chosen":"")); if(!on) button.setOnClickListener(v->choose.accept(one)); row.addView(button,new LinearLayout.LayoutParams(0,-1,1)); }
        return row;
    }
    /** One button of a toggle group, looking like the content switcher: the chosen one is filled. */
    static void choice(MaterialButton button) {
        int[][] states={{android.R.attr.state_checked},{}};
        button.setBackgroundTintList(new ColorStateList(states,new int[]{Md.ON_SURFACE,0})); button.setTextColor(new ColorStateList(states,new int[]{Md.SURFACE,Md.ON_SURFACE})); button.setStrokeColor(ColorStateList.valueOf(Md.ON_SURFACE));
    }
    /** System, light or dark, over the switches of a settings page. `chosen` runs first, to close the page: the screen is built again once nothing is open over it. */
    static LinearLayout theme(Activity activity,Runnable chosen) { return switcher(activity,Look.NAMES,Look.chosen(activity),at->{ chosen.run(); Look.choose(activity,at); }); }
    /** An icon that acts by itself, with a name for those who cannot see it and for a long press. */
    static MaterialButton icon(Activity activity,String icon,String name,Runnable click) {
        MaterialButton button=button(activity,"",PLAIN,click); button.setPadding(0,0,0,0); button.setContentDescription(name); button.setTooltipText(name); button.setIcon(activity.getDrawable(activity.getResources().getIdentifier(icon,"drawable",activity.getPackageName())));
        button.setIconTint(ColorStateList.valueOf(Md.ON_SURFACE)); button.setIconSize(dp(activity,20)); button.setIconPadding(0); button.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START); return button;
    }
    static android.graphics.drawable.Drawable drawable(Activity activity,String icon,int size,int color) {
        android.graphics.drawable.Drawable made=activity.getDrawable(activity.getResources().getIdentifier(icon,"drawable",activity.getPackageName())).mutate(); made.setTint(color); made.setBounds(0,0,dp(activity,size),dp(activity,size)); return made;
    }

    /** One that fills the screen between the bars of the phone, which take its colour. */
    static Dialog window(Activity activity,int background) {
        Dialog dialog=new Dialog(activity,Md.dark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar); android.view.Window window=dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(background));
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS); window.setStatusBarColor(0); window.setNavigationBarColor(0);
        if(!Md.dark && background!=Tokens.OVERLAY) window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        return dialog;
    }

    private static MaterialButton run(Activity activity,Dialog dialog,Action action) { return button(activity,action.name,action.style,()->{ if(action.click.getAsBoolean()) dialog.dismiss(); }); }

    private static int dp(Activity activity,float value) { return Math.round(value*activity.getResources().getDisplayMetrics().density); }
}
