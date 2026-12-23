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
 * The app's one popup, laid out for a landscape screen: the title and the actions share the top row, so the whole
 * height below is left for a body that spreads sideways.
 */
final class Popup {
    static final int FILLED=0, TONAL=1, PLAIN=2, DANGER=3;
    private static final int IMMERSIVE=View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;

    /** A button in the top row. The popup closes when `click` returns true. */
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
        Dialog dialog=window(activity,0x99000000);
        LinearLayout panel=panel(activity,dialog,title,actions);
        panel.setBackground(Md.shape(activity,Md.CONTAINER_HIGH));
        panel.setPadding(dp(activity,20),dp(activity,16),dp(activity,16),dp(activity,20));
        panel.setClickable(true);
        panel.addView(body,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout scrim=new LinearLayout(activity); scrim.setGravity(Gravity.CENTER);
        scrim.setOnClickListener(v->dialog.dismiss());
        scrim.addView(panel,new LinearLayout.LayoutParams(Math.min(dp(activity,width),screen.widthPixels-dp(activity,48)),-2));
        dialog.setContentView(scrim,new android.view.ViewGroup.LayoutParams(-1,-1));
        dialog.show();
        return dialog;
    }

    /** A full-screen page for typing; `body` takes all the room under the top row. */
    static Dialog page(Activity activity,String title,View body,Action... actions) {
        Dialog dialog=window(activity,Md.SURFACE);
        LinearLayout panel=panel(activity,dialog,title,actions);
        panel.setPadding(dp(activity,Md.MARGIN),dp(activity,Md.MARGIN),dp(activity,Md.MARGIN),dp(activity,Md.MARGIN-2));
        panel.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        dialog.setContentView(panel,new android.view.ViewGroup.LayoutParams(-1,-1));
        dialog.show();
        return dialog;
    }

    /** A yes-or-no question, in Material's own dialog. */
    static void confirm(Activity activity,String title,String message,String keep,String act,Runnable task) {
        AlertDialog dialog=new MaterialAlertDialogBuilder(activity).setTitle(title).setMessage(message)
            .setNegativeButton(keep,null).setPositiveButton(act,(shown,which)->task.run()).create();
        dialog.setOnDismissListener(closed->activity.getWindow().getDecorView().setSystemUiVisibility(IMMERSIVE));
        dialog.getWindow().getDecorView().setSystemUiVisibility(IMMERSIVE);
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(Md.ERROR);
        // The library's dialog would otherwise use the phone's own font.
        TextView heading=dialog.findViewById(androidx.appcompat.R.id.alertTitle),body=dialog.findViewById(android.R.id.message);
        if(heading!=null) heading.setTypeface(Md.font(400));
        if(body!=null) body.setTypeface(Md.font(400));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTypeface(Md.font(500));
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTypeface(Md.font(500));
    }

    /** Lays views side by side in equal columns. */
    static LinearLayout columns(Activity activity,View... views) {
        LinearLayout row=new LinearLayout(activity);
        for(int i=0;i<views.length;i++) {
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,-2,1);
            size.setMargins(i==0?0:dp(activity,24),0,0,0);
            row.addView(views[i],size);
        }
        return row;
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
        int side=name.length()<=2?0:dp(activity,style==PLAIN||style==DANGER?10:18);
        button.setPadding(side,0,side,0);
        paint(button,style);
        button.setOnClickListener(v->click.run());
        return button;
    }

    static void paint(MaterialButton button,int style) {
        button.setTextColor(style==FILLED?Md.onAction:style==TONAL?Md.ON_SECONDARY_CONTAINER:style==DANGER?Md.ERROR:Md.ON_SURFACE);
        button.setBackgroundTintList(ColorStateList.valueOf(style==FILLED?Md.action:style==TONAL?Md.SECONDARY_CONTAINER:0));
    }

    private static Dialog window(Activity activity,int background) {
        Dialog dialog=new Dialog(activity,android.R.style.Theme_Material_NoActionBar_Fullscreen);
        dialog.getWindow().setBackgroundDrawable(new ColorDrawable(background));
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        dialog.getWindow().getDecorView().setSystemUiVisibility(IMMERSIVE);
        dialog.setOnDismissListener(closed->activity.getWindow().getDecorView().setSystemUiVisibility(IMMERSIVE));
        return dialog;
    }

    private static LinearLayout panel(Activity activity,Dialog dialog,String title,Action[] actions) {
        LinearLayout panel=new LinearLayout(activity); panel.setOrientation(LinearLayout.VERTICAL);
        LinearLayout top=new LinearLayout(activity); top.setGravity(Gravity.CENTER_VERTICAL);
        TextView heading=text(activity,title,Type.HEADLINE,Md.ON_SURFACE);
        heading.setSingleLine(true);
        top.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        for(Action action:actions) {
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-2,dp(activity,40));
            size.setMargins(dp(activity,8),0,0,0);
            top.addView(button(activity,action.name,action.style,()->{ if(action.click.getAsBoolean()) dialog.dismiss(); }),size);
        }
        LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,-2); size.setMargins(0,0,0,dp(activity,12));
        panel.addView(top,size);
        return panel;
    }

    private static int dp(Activity activity,float value) { return Math.round(value*activity.getResources().getDisplayMetrics().density); }
}
