package local.dashboard;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowManager;
import android.view.KeyEvent;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.math.BigDecimal;

/**
 * One measurement row, full screen: the fields and running total on the left, a calculator keypad on the right.
 * Tapping the description swaps in the app's own letter keyboard.
 */
final class MeasureEditor {
    private static final int BLACK=Md.SURFACE, WHITE=Md.ON_SURFACE, SECONDARY=Md.ON_SURFACE_VARIANT, MUTED=Md.OUTLINE;
    private static final int PANEL=Md.CONTAINER, DIGIT=Md.CONTAINER_HIGH, FUNCTION=Md.SECONDARY_CONTAINER;
    private static final int BLUE=Md.PRIMARY, CYAN=Md.PRIMARY, RED=Md.ERROR;
    private static final int OPERATOR_TEXT=Md.PRIMARY, UNIT=Md.TERTIARY_CONTAINER, NEXT=Md.PRIMARY_CONTAINER;
    private static final String OPERATORS="÷×−+";

    /** What the person chose to do with the row. */
    interface Result {
        void save(String[] row,boolean another);
        void delete();
    }

    private final Activity activity;
    private final boolean imperial;
    private final Typeface regular,medium,semibold;
    private final String[] row,typed=new String[4],before=new String[4];
    private final TextView[] values=new TextView[4];
    private final LinearLayout[] boxes=new LinearLayout[4];
    private TextView total,description;
    private String words;
    private View keypad,writing;
    private EditText entry;
    private TextKeyboard keyboard;
    private int field;
    /** True until a figure is typed in the newly chosen field, so that typing replaces what was there. */
    private boolean fresh=true;

    private MeasureEditor(Activity activity,boolean imperial,String[] row) {
        this.activity=activity; this.imperial=imperial; this.row=row.clone(); words=row[0];
        regular=face(400); medium=face(500); semibold=face(600);
        for(int i=0;i<4;i++) {
            before[i]=i==0?row[1]:Measurement.format(row[i+1].isEmpty()?null:new BigDecimal(row[i+1]),imperial);
            typed[i]=before[i];
        }
    }

    /** A full-screen dialog with the system bars kept hidden, shared by both row editors. */
    static Dialog screen(Activity activity) {
        Dialog dialog=new Dialog(activity,android.R.style.Theme_Material_NoActionBar_Fullscreen);
        if(dialog.getWindow()!=null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(BLACK));
            dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
            dialog.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }
        return dialog;
    }

    /** The row is {description, nos, length, breadth, height}, lengths in metres. Returns the dialog so the caller can watch it close. */
    static Dialog show(Activity activity,int number,boolean imperial,boolean adding,String[] row,Result result) {
        return new MeasureEditor(activity,imperial,row).open(number,adding,result);
    }

    private Dialog open(int number,boolean adding,Result result) {
        Dialog dialog=screen(activity);
        LinearLayout screen=new LinearLayout(activity); screen.setBackgroundColor(BLACK);
        screen.setPadding(dp(Md.MARGIN),dp(Md.MARGIN-2),dp(Md.MARGIN-2),dp(Md.MARGIN-2));
        LinearLayout left=column(); left.setPadding(dp(Md.PAD),dp(Md.PAD),dp(Md.PAD),dp(4)); left.setBackground(rounded(PANEL));
        description=label("",Type.TITLE,WHITE,medium); description.setMaxLines(1);
        description.setEllipsize(android.text.TextUtils.TruncateAt.END);
        description.setPadding(dp(10),0,dp(10),0); description.setBackground(rounded(DIGIT));
        description.setOnClickListener(v->write(true));
        left.addView(description,new LinearLayout.LayoutParams(-1,dp(44)));
        describe(number);
        String[] names={"Nos",imperial?"Length (ft in)":"Length (m)",imperial?"Breadth (ft in)":"Breadth (m)",imperial?"Height/Depth (ft in)":"Height/Depth (m)"};
        for(int i=0;i<4;i++) {
            final int index=i;
            LinearLayout box=new LinearLayout(activity); box.setPadding(dp(10),0,dp(10),0);
            box.addView(label(names[i],Type.BODY,SECONDARY,medium),new LinearLayout.LayoutParams(-2,-1));
            values[i]=label("",Type.HEADLINE,WHITE,semibold); values[i].setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
            values[i].setMaxLines(1);
            values[i].setAutoSizeTextTypeUniformWithConfiguration(8,(int)Type.HEADLINE,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            box.addView(values[i],new LinearLayout.LayoutParams(0,-1,1));
            box.setOnClickListener(v->choose(index));
            boxes[i]=box;
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,0,1); size.setMargins(0,dp(4),0,0);
            left.addView(box,size);
        }
        total=label("",Type.HEADLINE,CYAN,semibold); total.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        total.setMaxLines(1); total.setAutoSizeTextTypeUniformWithConfiguration(8,(int)Type.HEADLINE,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        left.addView(total,new LinearLayout.LayoutParams(-1,dp(42)));

        LinearLayout actions=new LinearLayout(activity);
        actions.addView(action(adding?"Close":"Delete row",adding?SECONDARY:RED,()->{ if(!adding) result.delete(); dialog.dismiss(); }),new LinearLayout.LayoutParams(0,-1,1));
        if(!adding) actions.addView(action("Close",SECONDARY,dialog::dismiss),new LinearLayout.LayoutParams(0,-1,1));
        actions.addView(action("Save & next",BLUE,()->finish(dialog,result,true)),new LinearLayout.LayoutParams(0,-1,1));
        actions.addView(action("Save",BLUE,()->finish(dialog,result,false)),new LinearLayout.LayoutParams(0,-1,1));
        left.addView(actions,new LinearLayout.LayoutParams(-1,dp(44)));
        LinearLayout.LayoutParams leftSize=new LinearLayout.LayoutParams(0,-1,10); leftSize.setMargins(0,dp(2),0,dp(2));
        screen.addView(left,leftSize);

        LinearLayout digits=column();
        for(String[] keys:new String[][]{{"7","8","9"},{"4","5","6"},{"1","2","3"},{"0","."}}) {
            LinearLayout line=new LinearLayout(activity);
            for(String name:keys) line.addView(Md.framed(key(name)),new LinearLayout.LayoutParams(0,-1,name.equals("0")?2:1));
            digits.addView(line,new LinearLayout.LayoutParams(-1,0,1));
        }
        LinearLayout.LayoutParams digitSize=new LinearLayout.LayoutParams(0,-1,8); digitSize.setMargins(dp(6),0,0,0);
        screen.addView(digits,digitSize);
        LinearLayout pairs=column();
        for(String[] pair:new String[][]{{"ft","in"},{"(",")"},{"÷","×"},{"−","+"}}) {
            LinearLayout line=new LinearLayout(activity);
            for(String name:pair) line.addView(Md.framed(key(name)),new LinearLayout.LayoutParams(0,-1,1));
            pairs.addView(line,new LinearLayout.LayoutParams(-1,0,1));
        }
        screen.addView(pairs,new LinearLayout.LayoutParams(0,-1,5));
        LinearLayout last=column();
        last.addView(Md.framed(key("C")),new LinearLayout.LayoutParams(-1,0,1));
        last.addView(Md.framed(key("⌫")),new LinearLayout.LayoutParams(-1,0,1));
        last.addView(Md.framed(key("Next")),new LinearLayout.LayoutParams(-1,0,2));
        screen.addView(last,new LinearLayout.LayoutParams(0,-1,3));

        keypad=screen; writing=writer(number);
        android.widget.FrameLayout both=new android.widget.FrameLayout(activity);
        both.addView(keypad); both.addView(writing);
        writing.setVisibility(View.GONE);
        dialog.setContentView(both);
        // Back leaves the letter keyboard before it closes the row.
        dialog.setOnKeyListener((closing,code,event)->{
            if(code!=KeyEvent.KEYCODE_BACK || writing.getVisibility()!=View.VISIBLE) return false;
            if(event.getAction()==KeyEvent.ACTION_UP) write(false);
            return true;
        });
        choose(0);
        dialog.show();
        return dialog;
    }

    /** The description page: its field at the top and the letter keyboard filling the rest. */
    private View writer(int number) {
        LinearLayout page=column(); page.setBackgroundColor(BLACK); page.setPadding(dp(Md.MARGIN-2),dp(Md.MARGIN),dp(Md.MARGIN-2),dp(Md.MARGIN-2));
        LinearLayout.LayoutParams full=new LinearLayout.LayoutParams(-1,-2); full.setMargins(dp(2),0,dp(2),0);
        TextView heading=label(number+". Description",Type.BODY,SECONDARY,semibold);
        heading.setPadding(dp(2),0,0,0);
        page.addView(heading,new LinearLayout.LayoutParams(-1,dp(26)));
        entry=TextKeyboard.field(activity,words,"What was measured");
        entry.setTextSize(Type.HEADLINE);
        full.height=dp(76);
        page.addView(entry,full);
        page.addView(new View(activity),new LinearLayout.LayoutParams(-1,0,1));
        keyboard=new TextKeyboard(activity,()->entry,"Done",()->write(false));
        page.addView(keyboard,new LinearLayout.LayoutParams(-1,dp(TextKeyboard.HEIGHT)));
        return page;
    }

    private void write(boolean on) {
        if(on) { writing.setVisibility(View.VISIBLE); keypad.setVisibility(View.GONE); entry.requestFocus(); entry.setSelection(entry.length()); keyboard.follow(); }
        else {
            words=entry.getText().toString().trim();
            describe(0);
            keypad.setVisibility(View.VISIBLE); writing.setVisibility(View.GONE);
        }
    }

    private int number;
    private void describe(int at) {
        if(at>0) number=at;
        description.setText(words.isEmpty()?number+". Description":words);
        description.setTextColor(words.isEmpty()?MUTED:WHITE);
    }

    private void choose(int index) {
        field=index; fresh=true; show();
    }

    private void press(String key) {
        if(key.equals("Next")) { choose((field+1)%4); return; }
        String text=typed[field];
        boolean figure=key.matches("[0-9.]");
        if(key.equals("C")) text="";
        else if(key.equals("⌫")) { if(!text.isEmpty()) text=text.substring(0,text.length()-1); }
        else if(key.equals("ft") || key.equals("in")) {
            // A unit mark only means something on an imperial length, straight after a number.
            if(!imperial || field==0 || text.isEmpty() || !Character.isDigit(text.charAt(text.length()-1))) return;
            text+=key.equals("ft")?"'":"\"";
        } else {
            if(fresh && figure) text="";
            int end=text.length()-1;
            // A second operator replaces the first.
            if(end>=0 && OPERATORS.contains(key) && OPERATORS.indexOf(text.charAt(end))>=0) text=text.substring(0,end);
            if(text.length()<40) text+=key;
        }
        typed[field]=text; fresh=false; show();
    }

    private void show() {
        for(int i=0;i<4;i++) {
            values[i].setText(typed[i]);
            values[i].setTextColor(WHITE);
            GradientDrawable shape=rounded(DIGIT);
            if(i==field) shape.setStroke(dp(2),BLUE);
            boxes[i].setBackground(shape);
            boxes[i].setSelected(i==field);
        }
        String[] read=row.clone();
        int wrong=read(read);
        if(wrong>=0) { total.setText("…"); return; }
        Measurement.Total sum=Measurement.total(Measurement.count(read[1]),imperial,metres(read[2]),metres(read[3]),metres(read[4]));
        total.setText(sum==null?"":"= "+ArchiCalc.number(sum.quantity).replace('-','−')+" "+sum.uom);
    }

    private static BigDecimal metres(String stored) { return stored.isEmpty()?null:new BigDecimal(stored); }

    /** Puts what has been typed into the row; returns the first field that cannot be understood, or -1. */
    private int read(String[] into) {
        for(int i=0;i<4;i++) {
            // An untouched length keeps its exact value rather than the rounded one on show.
            if(typed[i].equals(before[i])) continue;
            try {
                if(i==0) { Measurement.count(typed[i]); into[1]=typed[i]; }
                else { BigDecimal value=Measurement.length(typed[i],imperial); into[i+1]=value==null?"":value.toPlainString(); }
            } catch(IllegalArgumentException | ArithmeticException error) {
                return i;
            }
        }
        return -1;
    }

    private void finish(Dialog dialog,Result result,boolean another) {
        String[] saved=row.clone();
        int wrong=read(saved);
        if(wrong>=0) { choose(wrong); values[wrong].setTextColor(RED); return; }
        saved[0]=words;
        dialog.dismiss();
        result.save(saved,another);
    }

    private View key(String name) {
        boolean unit=name.equals("ft") || name.equals("in"),number=name.matches("[0-9.]");
        String face=name.equals("ft")?"′ ft":name.equals("in")?"″ in":name;
        int color=name.equals("Next")?NEXT:unit?UNIT:number?DIGIT:FUNCTION;
        TextView key=Md.button(activity,color,OPERATORS.contains(name)?OPERATOR_TEXT:name.equals("C")?RED:WHITE);
        key.setText(face); key.setTextSize(Type.HEADLINE); key.setTypeface(number?regular:medium); key.setIncludeFontPadding(false);
        key.setContentDescription(name.equals("ft")?"Feet":name.equals("in")?"Inches":name.equals("⌫")?"Delete":name.equals("C")?"Clear":name);
        if(unit && !imperial) key.setAlpha(.35f);
        key.setOnClickListener(v->{ v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); press(name); });
        return key;
    }

    private TextView action(String value,int color,Runnable click) {
        TextView text=Md.button(activity,0,color);
        text.setText(value); text.setTextSize(Type.BODY); text.setTypeface(semibold);
        text.setOnClickListener(v->click.run());
        return text;
    }
    private TextView label(String value,float size,int color,Typeface font) {
        TextView text=new TextView(activity); text.setText(value); text.setTextSize(size); text.setTextColor(color);
        text.setTypeface(font); text.setGravity(Gravity.CENTER_VERTICAL); text.setIncludeFontPadding(false);
        return text;
    }
    private LinearLayout column() { LinearLayout view=new LinearLayout(activity); view.setOrientation(LinearLayout.VERTICAL); return view; }
    private GradientDrawable rounded(int color) {
        GradientDrawable shape=new GradientDrawable(); shape.setColor(color); shape.setCornerRadius(dp(Md.CORNER));
        return shape;
    }
    private Typeface face(int weight) {
        return Md.font(weight);
    }
    private int dp(float value) { return Math.round(value*activity.getResources().getDisplayMetrics().density); }
}
