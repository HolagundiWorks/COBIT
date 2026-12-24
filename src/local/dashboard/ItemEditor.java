package local.dashboard;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** One item of a list, full screen, laid out like a measurement row: name, unit and rate above, the number keys below. */
final class ItemEditor {
    interface Result { void save(Cobit.Item item,boolean another); void delete(); /** Comes just before `save`, if a quantity was asked for. */ default void quantity(java.math.BigDecimal quantity) { } }

    private final Activity activity;
    private final Cobit.Item item;
    private final int number;
    private final java.util.Map<String,TextView> units=new java.util.LinkedHashMap<>();
    private TextView name,rate,shape;
    private String typed;
    /** The quantity, in a contract; null where none is asked for. */
    private String amount;
    private boolean counting;
    private TextView quantity;
    private View rateBox,quantityBox;
    /** Until a key is pressed, typing replaces the figure that was there. */
    private boolean fresh=true;
    private View keypad,writing;
    private EditText entry;
    private TextKeyboard keyboard;

    private ItemEditor(Activity activity,int number,Cobit.Item item) {
        this.activity=activity; this.number=number; this.item=item.copy();
        typed=item.rate==null?"":item.rate.stripTrailingZeros().toPlainString();
    }

    static void show(Activity activity,int number,boolean adding,Cobit.Item item,Result result) { new ItemEditor(activity,number,item).open(adding,result); }
    /** Asks for a quantity too, which may be left empty. */
    static void show(Activity activity,int number,boolean adding,Cobit.Item item,java.math.BigDecimal quantity,Result result) {
        ItemEditor editor=new ItemEditor(activity,number,item); editor.amount=quantity==null?"":quantity.stripTrailingZeros().toPlainString(); editor.open(adding,result);
    }

    private void open(boolean adding,Result result) {
        Dialog dialog=MeasureEditor.screen(activity);
        LinearLayout screen=column(); screen.setBackgroundColor(Md.SURFACE);
        screen.setPadding(dp(Md.MARGIN),dp(Md.MARGIN-2),dp(Md.MARGIN-2),dp(Md.MARGIN-2));
        LinearLayout left=column(); left.setPadding(dp(Md.PAD),dp(Md.PAD),dp(Md.PAD),dp(4)); left.setBackground(Md.shape(activity,Md.CONTAINER));
        name=label("",Type.TITLE,Md.ON_SURFACE,500); name.setMaxLines(2); name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setPadding(dp(10),0,dp(10),0); name.setBackground(Md.shape(activity,Md.CONTAINER_HIGH)); name.setOnClickListener(v->write(true));
        left.addView(name,new LinearLayout.LayoutParams(-1,dp(52)));
        TextView heading=label("Unit",Type.CAPTION,Md.ON_SURFACE_VARIANT,500);
        left.addView(heading,new LinearLayout.LayoutParams(-1,dp(24)));
        LinearLayout line=null; int at=0;
        for(String unit:Cobit.UNITS.keySet()) {
            if(at%5==0) { line=new LinearLayout(activity); line.setWeightSum(5); left.addView(line,new LinearLayout.LayoutParams(-1,dp(48))); }
            TextView choice=Md.button(activity,Md.CONTAINER_HIGH,Md.ON_SURFACE); choice.setText(unit); choice.setTextSize(Type.BODY); choice.setTypeface(Md.font(500));
            choice.setOnClickListener(v->{ if(!item.unit.equals(unit)) { item.unit=unit; item.shape=new Shape(); item.shape.fromName(unit,item.name); } show(); });
            units.put(unit,choice); line.addView(Md.framed(choice),new LinearLayout.LayoutParams(0,-1,1)); at++;
        }
        shape=Md.button(activity,0,Md.PRIMARY); shape.setTextSize(Type.BODY); shape.setTypeface(Md.font(500)); shape.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL); shape.setPadding(dp(4),0,dp(4),0); shape.setMaxLines(2); shape.setOnClickListener(v->sizes()); left.addView(shape,new LinearLayout.LayoutParams(-1,dp(48)));
        LinearLayout box=new LinearLayout(activity); box.setPadding(dp(10),0,dp(10),0);
        GradientDrawable edge=Md.shape(activity,Md.CONTAINER_HIGH); edge.setStroke(dp(2),Md.PRIMARY); box.setBackground(edge);
        box.addView(label(amount==null?"Rate, excluding taxes":"Rate",Type.BODY,Md.ON_SURFACE_VARIANT,500),new LinearLayout.LayoutParams(-2,-1));
        rate=label("",Type.HEADLINE,Md.ON_SURFACE,600); rate.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL); rate.setMaxLines(1);
        rate.setAutoSizeTextTypeUniformWithConfiguration(8,(int)Type.HEADLINE,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        box.addView(rate,new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout.LayoutParams boxSize=new LinearLayout.LayoutParams(-1,-2); boxSize.setMargins(0,dp(6),0,dp(4));
        rateBox=box; LinearLayout boxes=column(); boxes.addView(box,new LinearLayout.LayoutParams(-1,dp(48))); left.addView(boxes,boxSize);
        if(amount!=null) {
            LinearLayout count=new LinearLayout(activity); count.setPadding(dp(10),0,dp(10),0); quantityBox=count;
            count.addView(label("Quantity",Type.BODY,Md.ON_SURFACE_VARIANT,500),new LinearLayout.LayoutParams(-2,-1));
            quantity=label("",Type.HEADLINE,Md.ON_SURFACE,600); quantity.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL); quantity.setMaxLines(1);
            quantity.setAutoSizeTextTypeUniformWithConfiguration(8,(int)Type.HEADLINE,1,android.util.TypedValue.COMPLEX_UNIT_SP); count.addView(quantity,new LinearLayout.LayoutParams(0,-1,1));
            LinearLayout.LayoutParams side=new LinearLayout.LayoutParams(-1,dp(48)); side.setMargins(0,dp(6),0,0); boxes.addView(count,side);
            box.setOnClickListener(v->{ counting=false; fresh=true; show(); }); count.setOnClickListener(v->{ counting=true; fresh=true; show(); });
        }
        LinearLayout actions=new LinearLayout(activity);
        actions.addView(action(adding?"Close":"Delete item",adding?Md.ON_SURFACE_VARIANT:Md.ERROR,()->{ if(!adding) result.delete(); dialog.dismiss(); }),new LinearLayout.LayoutParams(0,-1,1));
        if(!adding) actions.addView(action("Close",Md.ON_SURFACE_VARIANT,dialog::dismiss),new LinearLayout.LayoutParams(0,-1,1));
        actions.addView(action("Save & next",Md.PRIMARY,()->finish(dialog,result,true)),new LinearLayout.LayoutParams(0,-1,1));
        actions.addView(action("Save",Md.PRIMARY,()->finish(dialog,result,false)),new LinearLayout.LayoutParams(0,-1,1));
        // As wide as their words need.
        float[] shares=adding?new float[]{1,1.2f,1}:new float[]{1.25f,.8f,1.25f,.8f}; for(int i=0;i<actions.getChildCount();i++) ((LinearLayout.LayoutParams)actions.getChildAt(i).getLayoutParams()).weight=shares[i];
        left.addView(new android.view.View(activity),new LinearLayout.LayoutParams(1,0,1));
        left.addView(actions,new LinearLayout.LayoutParams(-1,dp(44)));
        screen.addView(left,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout keys=column();
        for(String[] row:new String[][]{{"7","8","9"},{"4","5","6"},{"1","2","3"},{"0",".","⌫"}}) {
            LinearLayout three=new LinearLayout(activity);
            for(String key:row) three.addView(Md.framed(key(key)),new LinearLayout.LayoutParams(0,-1,1));
            keys.addView(three,new LinearLayout.LayoutParams(-1,0,1));
        }
        LinearLayout.LayoutParams foot=new LinearLayout.LayoutParams(-1,Math.min(dp(240),activity.getResources().getDisplayMetrics().heightPixels*45/100)); foot.setMargins(0,dp(6),0,0);
        screen.addView(keys,foot);

        keypad=screen; writing=writer();
        FrameLayout both=new FrameLayout(activity); both.addView(keypad); both.addView(writing); writing.setVisibility(View.GONE);
        dialog.setContentView(both);
        dialog.setOnKeyListener((closing,code,event)->{
            if(code!=KeyEvent.KEYCODE_BACK || writing.getVisibility()!=View.VISIBLE) return false;
            if(event.getAction()==KeyEvent.ACTION_UP) write(false);
            return true;
        });
        show(); dialog.show();
        // A new item starts with its name.
        if(adding) write(true);
    }

    /** What is measured for this item, and which sizes are the same every time. */
    private void sizes() {
        boolean imperial=CobitStore.of(activity).imperial(); LinearLayout body=column(); Dialog[] open={null}; String[] names=item.shape.names(item.unit,item.name); int[] forms=Shape.choices(item.unit); boolean any=false; for(String one:names) any|=one!=null;
        java.util.function.BiConsumer<String,Runnable> add=(text,run)->{ TextView one=action(text,Md.ON_SURFACE,()->{ open[0].dismiss(); run.run(); show(); }); one.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL); one.setPadding(dp(4),0,dp(4),0); body.addView(one,new LinearLayout.LayoutParams(-1,dp(46))); };
        if(forms.length>1) for(int form:forms) { String[] one=Shape.FORMS[form]; add.accept((item.shape.form.equals(one[0])?"✓  ":"")+one[1],()->{ if(!item.shape.form.equals(one[0])) { item.shape.form=one[0]; java.util.Arrays.fill(item.shape.fixed,""); } }); }
        if(any) add.accept(item.shape.anyFixed()?"Change the fixed sizes":"Fix a size, such as a thickness",()->{
            Shape free=item.shape.copy(); java.util.Arrays.fill(free.fixed,""); String[] cells={"","",item.shape.fixed[0],item.shape.fixed[1],item.shape.fixed[2]};
            MeasureEditor.sizes(activity,"Fill in only what is always the same",imperial,cells,new MeasureEditor.Work(free,item.unit,item.name,now->""),null,now->{ for(int i=0;i<3;i++) item.shape.fixed[i]=now[i+2].isEmpty() || new java.math.BigDecimal(now[i+2]).signum()<=0?"":now[i+2]; show(); });
        });
        if(item.shape.anyFixed()) add.accept("Fix nothing",()->java.util.Arrays.fill(item.shape.fixed,""));
        if(body.getChildCount()==0) return;
        open[0]=Popup.show(activity,"Sizes of "+(item.name.isEmpty()?"this item":item.name),body,400,Popup.close("Close"));
    }
    private View writer() {
        LinearLayout page=column(); page.setBackgroundColor(Md.SURFACE); page.setPadding(dp(Md.MARGIN),dp(Md.MARGIN),dp(Md.MARGIN),dp(Md.MARGIN-2));
        page.addView(label(number+". Item of work",Type.BODY,Md.ON_SURFACE_VARIANT,600),new LinearLayout.LayoutParams(-1,dp(26)));
        entry=TextKeyboard.field(activity,item.name,"Such as brickwork in cement mortar"); entry.setTextSize(Type.HEADLINE);
        page.addView(entry,new LinearLayout.LayoutParams(-1,dp(76)));
        page.addView(new View(activity),new LinearLayout.LayoutParams(-1,0,1));
        keyboard=new TextKeyboard(activity,()->entry,"Done",()->write(false));
        page.addView(keyboard,new LinearLayout.LayoutParams(-1,dp(TextKeyboard.HEIGHT)));
        return page;
    }

    private void write(boolean on) {
        if(on) { writing.setVisibility(View.VISIBLE); keypad.setVisibility(View.GONE); entry.requestFocus(); entry.setSelection(entry.length()); keyboard.follow(); }
        else { item.name=entry.getText().toString().trim(); keypad.setVisibility(View.VISIBLE); writing.setVisibility(View.GONE); show(); }
    }

    private void press(String key) {
        String now=counting?amount:typed,next=key.equals("⌫")?now.substring(0,Math.max(0,now.length()-1)):(fresh?"":now)+key;
        if(next.equals(".")) next="0.";
        try { if(counting) Contract.quantity(next); else Cobit.rate(next); } catch(IllegalArgumentException tooMuch) { return; }
        if(counting) amount=next; else typed=next;
        fresh=false; show();
    }

    private void show() {
        name.setText(item.name.isEmpty()?number+". Item of work":item.name); name.setTextColor(item.name.isEmpty()?Md.OUTLINE:Md.ON_SURFACE);
        String[] names=item.shape.names(item.unit,item.name); StringBuilder asked=new StringBuilder(); for(String one:names) if(one!=null) asked.append(asked.length()==0?"":" × ").append(one); String fixed=item.shape.about(item.unit,item.name,CobitStore.of(activity).imperial());
        shape.setText(asked.length()==0?"Measured by quantity only":"Measured by "+asked.toString().toLowerCase(java.util.Locale.ENGLISH)+(fixed.isEmpty()?"":"\n"+fixed+", fixed"));
        rate.setText(typed.isEmpty()?"":"₹ "+typed+" per "+item.unit);
        if(amount!=null) {
            quantity.setText(amount.isEmpty()?"":amount);
            for(View one:new View[]{rateBox,quantityBox}) { GradientDrawable edge=Md.shape(activity,Md.CONTAINER_HIGH); if((one==quantityBox)==counting) edge.setStroke(dp(2),Md.PRIMARY); one.setBackground(edge); }
        }
        for(java.util.Map.Entry<String,TextView> unit:units.entrySet()) {
            boolean chosen=unit.getKey().equals(item.unit);
            unit.getValue().setBackgroundTintList(android.content.res.ColorStateList.valueOf(chosen?Md.action:Md.CONTAINER_HIGH));
            unit.getValue().setTextColor(chosen?Md.onAction:Md.ON_SURFACE); unit.getValue().setSelected(chosen);
        }
    }

    private void finish(Dialog dialog,Result result,boolean another) {
        if(item.name.isEmpty()) { name.setTextColor(Md.ERROR); return; }
        item.rate=Cobit.rate(typed);
        dialog.dismiss(); if(amount!=null) result.quantity(Contract.quantity(amount));
        result.save(item,another);
    }

    private View key(String name) {
        TextView key=Md.button(activity,name.equals("⌫")?Md.SECONDARY_CONTAINER:Md.CONTAINER_HIGH,Md.ON_SURFACE);
        key.setText(name); key.setTextSize(Type.HEADLINE); key.setTypeface(Md.font(400)); key.setIncludeFontPadding(false);
        if(name.equals("⌫")) key.setContentDescription("Delete");
        key.setOnClickListener(v->{ v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); press(name); });
        return key;
    }
    private TextView action(String value,int color,Runnable click) {
        TextView text=Md.button(activity,0,color); text.setText(value); text.setTextSize(Type.BODY); text.setTypeface(Md.font(600)); text.setOnClickListener(v->click.run());
        return text;
    }
    private TextView label(String value,float size,int color,int weight) {
        TextView text=new TextView(activity); text.setText(value); text.setTextSize(size); text.setTextColor(color); text.setTypeface(Md.font(weight));
        text.setGravity(Gravity.CENTER_VERTICAL); text.setIncludeFontPadding(false);
        return text;
    }
    private LinearLayout column() { LinearLayout view=new LinearLayout(activity); view.setOrientation(LinearLayout.VERTICAL); return view; }
    private int dp(float value) { return Math.round(value*activity.getResources().getDisplayMetrics().density); }
}
