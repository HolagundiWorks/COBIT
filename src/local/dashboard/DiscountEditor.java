package local.dashboard;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.math.BigDecimal;
import java.util.function.Consumer;

/** The discount of a bill, an estimate or a contract, full screen like the other figures: what it comes to above, the number keys below. */
final class DiscountEditor {
    private final Activity activity;
    private final BigDecimal gross;
    private final TextView percent,before,less,after;
    private String typed;
    /** Until a key is pressed, typing replaces the discount that was there. */
    private boolean fresh=true;

    /** The amount before the discount, and the discount there is; `save` gets the percentage as typed. */
    static void show(Activity activity,BigDecimal gross,BigDecimal discount,Consumer<String> save) { new DiscountEditor(activity,gross,discount).open(save); }

    private DiscountEditor(Activity activity,BigDecimal gross,BigDecimal discount) {
        this.activity=activity; this.gross=gross; typed=Cobit.percent(discount);
        percent=label(Type.HEADLINE,Md.ON_SURFACE,600); before=label(Type.TITLE,Md.ON_SURFACE,500); less=label(Type.TITLE,Md.ON_SURFACE,500); after=label(Type.HEADLINE,Md.ON_SURFACE,600);
    }

    private void open(Consumer<String> save) {
        Dialog dialog=MeasureEditor.screen(activity);
        LinearLayout screen=column(); screen.setBackgroundColor(Md.SURFACE);
        screen.setPadding(dp(Md.MARGIN),dp(Md.MARGIN-2),dp(Md.MARGIN-2),dp(Md.MARGIN-2));
        LinearLayout left=column(); left.setPadding(dp(Md.PAD),dp(Md.PAD),dp(Md.PAD),dp(4)); left.setBackground(Md.shape(activity,Md.CONTAINER));
        line(left,"Amount",before,38,false); line(left,"Discount",percent,52,true); line(left,"Less",less,38,false); line(left,"After discount, before taxes",after,48,false);
        left.addView(new android.view.View(activity),new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout actions=new LinearLayout(activity);
        actions.addView(action("No discount",Md.ON_SURFACE_VARIANT,()->{ dialog.dismiss(); save.accept(""); }),new LinearLayout.LayoutParams(0,-1,1));
        actions.addView(action("Close",Md.ON_SURFACE_VARIANT,dialog::dismiss),new LinearLayout.LayoutParams(0,-1,1));
        actions.addView(action("Save",Md.PRIMARY,()->{ dialog.dismiss(); save.accept(typed); }),new LinearLayout.LayoutParams(0,-1,1));
        left.addView(actions,new LinearLayout.LayoutParams(-1,dp(48)));
        screen.addView(left,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout keys=column();
        for(String[] row:new String[][]{{"7","8","9"},{"4","5","6"},{"1","2","3"},{"0",".","⌫"}}) {
            LinearLayout three=new LinearLayout(activity);
            for(String name:row) {
                TextView key=Md.button(activity,name.equals("⌫")?Md.SECONDARY_CONTAINER:Md.CONTAINER_HIGH,Md.ON_SURFACE);
                key.setText(name); key.setTextSize(Type.HEADLINE); key.setTypeface(Md.font(400)); key.setIncludeFontPadding(false); if(name.equals("⌫")) key.setContentDescription("Delete");
                key.setOnClickListener(v->{ v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); press(name); });
                three.addView(Md.framed(key),new LinearLayout.LayoutParams(0,-1,1));
            }
            keys.addView(three,new LinearLayout.LayoutParams(-1,0,1));
        }
        LinearLayout.LayoutParams foot=new LinearLayout.LayoutParams(-1,Math.min(dp(240),activity.getResources().getDisplayMetrics().heightPixels*45/100)); foot.setMargins(0,dp(6),0,0);
        screen.addView(keys,foot);
        dialog.setContentView(screen); show(); dialog.show();
    }

    private void press(String key) {
        String next=key.equals("⌫")?typed.substring(0,Math.max(0,typed.length()-1)):(fresh?"":typed)+key;
        if(next.equals(".")) next="0.";
        try { Cobit.percent(next); } catch(IllegalArgumentException tooMuch) { return; }
        typed=next; fresh=false; show();
    }
    private void show() {
        Cobit.Total total=new Cobit.Total(); total.gross=gross; Cobit.less(total,Cobit.percent(typed));
        percent.setText(typed.isEmpty()?"0 %":typed+" %"); percent.setTextColor(typed.isEmpty()?Md.OUTLINE:Md.ON_SURFACE);
        before.setText("₹ "+Cobit.money(total.gross)); less.setText("− ₹ "+Cobit.money(total.less)); after.setText("₹ "+Cobit.money(total.amount));
    }

    private void line(LinearLayout to,String name,TextView value,int height,boolean entry) {
        LinearLayout line=new LinearLayout(activity); line.setPadding(dp(10),0,dp(10),0);
        if(entry) { GradientDrawable shape=Md.shape(activity,Md.CONTAINER_HIGH); shape.setStroke(dp(2),Md.PRIMARY); line.setBackground(shape); }
        TextView head=label(Type.BODY,Md.ON_SURFACE_VARIANT,500); head.setText(name); line.addView(head,new LinearLayout.LayoutParams(0,-1,1));
        value.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL); line.addView(value,new LinearLayout.LayoutParams(-2,-1));
        to.addView(line,new LinearLayout.LayoutParams(-1,dp(height)));
    }
    private TextView action(String value,int color,Runnable click) {
        TextView text=Md.button(activity,0,color); text.setText(value); text.setTextSize(Type.BODY); text.setTypeface(Md.font(600)); text.setOnClickListener(v->click.run());
        return text;
    }
    private TextView label(float size,int color,int weight) {
        TextView text=new TextView(activity); text.setTextSize(size); text.setTextColor(color); text.setTypeface(Md.font(weight));
        text.setGravity(Gravity.CENTER_VERTICAL); text.setIncludeFontPadding(false); text.setMaxLines(1);
        return text;
    }
    private LinearLayout column() { LinearLayout view=new LinearLayout(activity); view.setOrientation(LinearLayout.VERTICAL); return view; }
    private int dp(float value) { return Math.round(value*activity.getResources().getDisplayMetrics().density); }
}
