package local.dashboard;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.KeyEvent;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.math.BigDecimal;

/**
 * One measurement row, full screen: the fields and running total above a calculator keypad.
 * What was measured before stands in a table over it.
 * Always held upright: an app that lies on its side turns for as long as a row is open.
 * While the description is typed, the app's own letter keyboard stands where the keypad was; nothing else moves.
 */
final class MeasureEditor {
    private final int BLACK=Md.SURFACE, WHITE=Md.ON_SURFACE, SECONDARY=Md.ON_SURFACE_VARIANT, MUTED=Md.OUTLINE;
    private final int PANEL=Md.CONTAINER, DIGIT=Md.CONTAINER_HIGH, FUNCTION=Md.KEY;
    private final int BLUE=Md.PRIMARY, CYAN=Md.PRIMARY, RED=Md.ERROR;
    private final int OPERATOR_TEXT=Md.ON_SURFACE, UNIT=Md.TERTIARY_CONTAINER, NEXT=Md.action;
    private static final String OPERATORS="÷×−+";

    /** What the person chose to do with the row. */
    interface Result {
        void save(String[] row,boolean another);
        void delete();
    }

    private final Activity activity;
    private final boolean imperial;
    /** The work being measured, for the sizes it takes; null in a note, which has them all. */
    private final Work work;
    /** Which of nos, length, breadth and height can be typed, and what they are called. */
    private final boolean[] open={true,true,true,true}; private final String[] names={"Nos","Length","Breadth","Height/Depth"};
    private final Typeface regular,medium,semibold;
    private final String[] row,typed=new String[4],before=new String[4];
    private final TextView[] values=new TextView[4];
    private final LinearLayout[] boxes=new LinearLayout[4];
    private TextView total,description,working,typing;
    private View bar;
    /** An app that can take a description by voice; its activity is one of these. */
    interface Speaker { void dictate(java.util.function.Consumer<String> into); }
    /** The description, and the calculations noted with it, which are kept out of sight here. */
    private String words,notes="";
    /** How tall the number keys stand, and the letters in their place. */
    private static final int KEYS=224;
    private static int upright;
    private View keypad,about;
    private EditText entry;
    private TextKeyboard keyboard;
    private int field;
    /** True until a figure is typed in the newly chosen field, so that typing replaces what was there. */
    private boolean fresh=true;

    /** Asks only for these sizes, or with `figure` for one plain number named so; no description and no row. */
    static Dialog sizes(Activity activity,String title,boolean imperial,String[] row,Work work,String figure,java.util.function.Consumer<String[]> save) {
        MeasureEditor editor=new MeasureEditor(activity,imperial,row,work); editor.words=title; editor.bare=true;
        if(figure!=null) { editor.names[0]=figure; for(int i=1;i<4;i++) editor.open[i]=false; } else editor.open[0]=false;
        return editor.open(1,true,new Result() { @Override public void save(String[] cells,boolean another) { save.accept(cells); } @Override public void delete() { } });
    }
    private boolean bare;

    /** An item of work: its shape, unit and name, and how its quantity is written. */
    static final class Work {
        final Shape shape; final String unit,name; final java.util.function.Function<String[],String> quantity;
        Work(Shape shape,String unit,String name,java.util.function.Function<String[],String> quantity) { this.shape=shape; this.unit=unit; this.name=name; this.quantity=quantity; }
    }

    private MeasureEditor(Activity activity,boolean imperial,String[] row,Work work) {
        this.activity=activity; this.imperial=imperial; this.row=row.clone(); this.work=work; words=Measurement.plain(row[0]); notes=Measurement.notes(row[0]);
        regular=face(400); medium=face(500); semibold=face(600);
        for(int i=0;i<4;i++) {
            before[i]=i==0?row[1]:work!=null?work.shape.show(work.unit,work.name,i+1,row[i+1],imperial):Measurement.format(row[i+1].isEmpty()?null:new BigDecimal(row[i+1]),imperial);
            typed[i]=before[i];
        }
        if(work!=null) {
            boolean[] asked=work.shape.asked(work.unit,work.name,row); String[] called=work.shape.names(work.unit,work.name);
            for(int i=0;i<3;i++) { open[i+1]=asked[i]; if(called[i]!=null) names[i+1]=called[i]; }
        }
    }

    /** A full-screen dialog, shared by every page of number keys. */
    static Dialog screen(Activity activity) { return Popup.window(activity,Md.SURFACE); }

    /** The row is {description, nos, length, breadth, height}, lengths in metres. Returns the dialog so the caller can watch it close. */
    static Dialog show(Activity activity,int number,boolean imperial,boolean adding,String[] row,Work work,String title,java.util.List<String[]> taken,Result result) {
        MeasureEditor editor=new MeasureEditor(activity,imperial,row,work); editor.title=title; editor.taken=taken; return editor.open(number,adding,result);
    }
    /** What the rows are of, and all of them as they stand; null for one that was taken out. */
    private String title;
    private java.util.List<String[]> taken;

    /** The rows so far under their headings, showing the last of them, or the one that is open. */
    private void sofar(LinearLayout into,int number,boolean adding) {
        float[] widths={2.1f,.7f,1.1f,1.1f,1.1f}; Table top=new Table(activity,widths,"lrrrr").title(title,""); into.addView(top,new LinearLayout.LayoutParams(-1,-2)); top.head("Description","Nos","L","B","H");
        View rule=new View(activity); rule.setBackgroundColor(Md.OUTLINE_VARIANT); into.addView(rule,new LinearLayout.LayoutParams(-1,dp(1)));
        Table rows=new Table(activity,widths,"lrrrr"); View here=null;
        for(int i=0;i<taken.size();i++) {
            String[] one=taken.get(i); if(one==null) continue;
            String[] size=new String[3]; for(int c=2;c<5;c++) size[c-2]=work!=null?work.shape.show(work.unit,work.name,c,one[c],imperial):Measurement.format(metres(one[c]),imperial);
            String about=Measurement.plain(one[0]); String[] called=work==null?new String[3]:work.shape.names(work.unit,work.name);
            LinearLayout line=rows.row(WHITE,null,about.isEmpty()?"Measurement "+(i+1):about,one[1],Table.size(activity,size[0],one[0],2,called[0]),Table.size(activity,size[1],one[0],3,called[1]),Table.size(activity,size[2],one[0],4,called[2]));
            if(!adding && i==number-1) { line.setBackgroundColor(Md.SECONDARY_CONTAINER); here=line; }
        }
        if(rows.getChildCount()==0) rows.none("Nothing measured yet");
        android.widget.ScrollView scroll=new android.widget.ScrollView(activity); scroll.setVerticalScrollBarEnabled(false); scroll.addView(rows); into.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        View open=here; scroll.addOnLayoutChangeListener((view,l,t,r,b,ol,ot,or,ob)->{ if(b-t!=ob-ot) scroll.post(()->scroll.scrollTo(0,open==null?rows.getHeight():Math.max(0,open.getBottom()-scroll.getHeight()))); });
        View line=new View(activity); line.setBackgroundColor(Md.OUTLINE_VARIANT); LinearLayout.LayoutParams under=new LinearLayout.LayoutParams(-1,dp(1)); under.setMargins(0,0,0,dp(Md.GAP)); into.addView(line,under);
    }
    /** A size that is the same in every measurement of this work. */
    private boolean fixed(int index) { return index>0 && work!=null && !work.shape.fixed[index-1].isEmpty() && work.shape.names(work.unit,work.name)[index-1]!=null; }

    private Dialog open(int number,boolean adding,Result result) {
        Dialog dialog=screen(activity);
        LinearLayout screen=column(); screen.setBackgroundColor(BLACK);
        if(App.FULLSCREEN) {
            activity.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            screen.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View view) { upright++; }
                // Not between a row and the next, which opens at once.
                @Override public void onViewDetachedFromWindow(View view) { upright--; activity.getWindow().getDecorView().postDelayed(()->{ if(upright==0) activity.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE); },150); }
            });
        }
        screen.setPadding(dp(Md.MARGIN),dp(Md.MARGIN-2),dp(Md.MARGIN-2),dp(Md.MARGIN-2));
        LinearLayout left=column(); left.setPadding(0,0,0,dp(4));
        description=label("",Type.TITLE,WHITE,medium); description.setMaxLines(3);
        description.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if(bare) left.addView(description,new LinearLayout.LayoutParams(-1,dp(Md.TOUCH)));
        else {
            sofar(left,number,adding);
            // The words, and across a line at the end of the same field a second way to give them: by voice where the app listens, else the keyboard.
            LinearLayout about=new LinearLayout(activity); about.setBackground(Md.input(activity,false,false,0));
            description.setPadding(dp(Md.INSET),dp(8),dp(Md.INSET),dp(8)); description.setOnClickListener(v->write(true));
            entry=TextKeyboard.field(activity,words,"What was measured"); entry.setOnFocusChangeListener(null); entry.setBackground(null); entry.setSingleLine(false); entry.setMaxLines(3); entry.setTypeface(medium); entry.setGravity(Gravity.CENTER_VERTICAL); entry.setPadding(dp(Md.INSET),dp(8),dp(Md.INSET),dp(8)); entry.setContentDescription("Description"); entry.setVisibility(View.GONE);
            android.widget.FrameLayout field=new android.widget.FrameLayout(activity); field.addView(description,new android.widget.FrameLayout.LayoutParams(-1,-1)); field.addView(entry,new android.widget.FrameLayout.LayoutParams(-1,-1)); about.addView(field,new LinearLayout.LayoutParams(0,-1,1)); this.about=about;
            View line=new View(activity); line.setBackgroundColor(Md.OUTLINE); about.addView(line,new LinearLayout.LayoutParams(dp(1),-1));
            boolean speaks=activity instanceof Speaker;
            about.addView(Popup.icon(activity,speaks?"ic_mic":"ic_edit",speaks?"Say the description":"Type the description",()->{ if(speaks) ((Speaker)activity).dictate(this::said); else write(true); }),new LinearLayout.LayoutParams(dp(Md.TOUCH),-1));
            left.addView(about,new LinearLayout.LayoutParams(-1,dp(64)));
        }
        describe(number);
        LinearLayout sizes=new LinearLayout(activity); int shown=0;
        for(int i=0;i<4;i++) {
            final int index=i;
            LinearLayout box=column();
            units[i]=fixed(i)?", fixed":i==0?"":i==2 && work!=null && work.shape.steel(work.unit,work.name)?" (mm)":imperial?" (ft in)":" (m)";
            TextView name=label(names[i].equals("Length")?"L":names[i].equals("Breadth")?"B":names[i].equals("Height/Depth")?"H":names[i],Type.CAPTION,SECONDARY,medium); name.setMaxLines(1); name.setEllipsize(android.text.TextUtils.TruncateAt.END); name.setPadding(dp(4),0,0,0);
            box.addView(name,new LinearLayout.LayoutParams(-1,dp(16))); box.setContentDescription(names[i]+units[i]);
            values[i]=label("",Type.TITLE,WHITE,Md.font(600)); values[i].setGravity(Gravity.CENTER);
            // What was typed last stays in sight; the line below has all of it.
            values[i].setSingleLine(true); values[i].setEllipsize(android.text.TextUtils.TruncateAt.START); values[i].setPadding(dp(4),0,dp(4),0);
            box.addView(values[i],new LinearLayout.LayoutParams(-1,dp(Md.INPUT)));
            if(fixed(i)) { typed[i]=work.shape.show(work.unit,work.name,i+1,work.shape.fixed[i-1],imperial); box.setAlpha(.6f); } else box.setOnClickListener(v->choose(index));
            boxes[i]=box;
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,-2,1); size.setMargins(shown==0?0:dp(Md.GAP),0,0,0);
            if(!open[i]) continue;
            sizes.addView(box,size); shown++;
        }
        LinearLayout.LayoutParams across=new LinearLayout.LayoutParams(-1,-2); across.setMargins(0,dp(Md.GAP),0,dp(4)); left.addView(sizes,across);
        if(bare) left.addView(new View(activity),new LinearLayout.LayoutParams(1,0,1));
        total=label("",Type.TITLE,WHITE,Md.font(600)); total.setGravity(Gravity.CENTER);
        total.setMaxLines(1); total.setAutoSizeTextTypeUniformWithConfiguration((int)Type.CAPTION,(int)Type.TITLE,1,android.util.TypedValue.COMPLEX_UNIT_SP);

        LinearLayout actions=new LinearLayout(activity);
        actions.addView(action(adding?"Close":"Delete row",adding?SECONDARY:RED,()->{ if(!adding) result.delete(); dialog.dismiss(); }),new LinearLayout.LayoutParams(dp(Md.TOUCH),-1));
        if(!adding) actions.addView(action("Close",SECONDARY,dialog::dismiss),new LinearLayout.LayoutParams(dp(Md.TOUCH),-1));
        actions.addView(total,new LinearLayout.LayoutParams(0,-1,1));
        if(!bare) { TextView next=action("Save & next",BLUE,()->finish(dialog,result,true)); next.setPadding(dp(8),0,dp(8),0); actions.addView(next,new LinearLayout.LayoutParams(-2,-1)); }
        actions.addView(action("Save",BLUE,()->finish(dialog,result,false)),new LinearLayout.LayoutParams(dp(Md.TOUCH),-1));
        left.addView(actions,new LinearLayout.LayoutParams(-1,dp(Md.TOUCH)));
        screen.addView(left,new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout keys=numbers();
        android.widget.FrameLayout both=new android.widget.FrameLayout(activity); keypad=keys; both.addView(keys);
        if(!bare) {
            keyboard=new TextKeyboard(activity,()->entry,"Done",()->write(false)).whole(); keyboard.setVisibility(View.GONE);
            both.addView(keyboard,new android.widget.FrameLayout.LayoutParams(-1,-1));
        }
        // Over the keys, everything typed for the chosen size and what it comes to so far.
        LinearLayout display=new LinearLayout(activity); display.setBackground(Md.input(activity,true,false,0)); display.setPadding(dp(Md.INSET),0,dp(Md.INSET),0); bar=display;
        working=label("",Type.BODY,SECONDARY,medium); working.setPadding(0,0,dp(12),0); working.setMaxLines(1); display.addView(working,new LinearLayout.LayoutParams(-2,-1));
        typing=label("",Type.HEADLINE,WHITE,Md.font(500,Type.HEADLINE)); typing.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL); typing.setMaxLines(2); typing.setAutoSizeTextTypeUniformWithConfiguration((int)Type.CAPTION,(int)Type.HEADLINE,1,android.util.TypedValue.COMPLEX_UNIT_SP); display.addView(typing,new LinearLayout.LayoutParams(0,-1,1));
        screen.addView(display,new LinearLayout.LayoutParams(-1,dp(Md.TOUCH)));
        View line=new View(activity); line.setBackgroundColor(Md.OUTLINE_VARIANT); LinearLayout.LayoutParams under=new LinearLayout.LayoutParams(-1,dp(1)); under.setMargins(0,dp(Md.GAP),0,dp(4)); screen.addView(line,under);
        screen.addView(both,new LinearLayout.LayoutParams(-1,dp(KEYS)));
        dialog.setContentView(screen);
        // Back leaves the letter keyboard before it closes the row.
        dialog.setOnKeyListener((closing,code,event)->{
            if(code!=KeyEvent.KEYCODE_BACK || !writing()) return false;
            if(event.getAction()==KeyEvent.ACTION_UP) write(false);
            return true;
        });
        int first=0; while(!open[first] || fixed(first)) first++; choose(first);
        dialog.show();
        return dialog;
    }

    /** The keypad: figures, then the units, brackets and operators, then the tall keys. Four rows, as the letters have. */
    private LinearLayout numbers() {
        LinearLayout all=new LinearLayout(activity),digits=column(),pairs=column(),last=column();
        rows(digits,new String[][]{{"7","8","9"},{"4","5","6"},{"1","2","3"},{"0","."}}); rows(pairs,new String[][]{{"(",")"},{"ft","in"},{"÷","×"},{"−","+"}});
        last.addView(Md.framed(key("C")),new LinearLayout.LayoutParams(-1,0,1)); last.addView(Md.framed(key("⌫")),new LinearLayout.LayoutParams(-1,0,1)); last.addView(Md.framed(key("Next")),new LinearLayout.LayoutParams(-1,0,2));
        all.addView(digits,new LinearLayout.LayoutParams(0,-1,3)); all.addView(pairs,new LinearLayout.LayoutParams(0,-1,2)); all.addView(last,new LinearLayout.LayoutParams(0,-1,1)); return all;
    }
    private void rows(LinearLayout into,String[][] keys) {
        for(String[] row:keys) {
            LinearLayout line=new LinearLayout(activity);
            for(String name:row) line.addView(Md.framed(key(name)),new LinearLayout.LayoutParams(0,-1,name.equals("0")?2:1));
            into.addView(line,new LinearLayout.LayoutParams(-1,0,1));
        }
    }
    private boolean writing() { return keyboard!=null && keyboard.getVisibility()==View.VISIBLE; }
    /** Letters for the description, or back to the numbers. */
    private void write(boolean on) {
        if(!on) words=entry.getText().toString().trim();
        entry.setVisibility(on?View.VISIBLE:View.GONE); description.setVisibility(on?View.GONE:View.VISIBLE); keyboard.setVisibility(on?View.VISIBLE:View.GONE); keypad.setVisibility(on?View.GONE:View.VISIBLE);
        about.setBackground(Md.input(activity,on,false,0)); if(bar!=null) bar.setVisibility(on?View.INVISIBLE:View.VISIBLE);
        if(on) { entry.requestFocus(); entry.setSelection(entry.length()); keyboard.follow(); }
        show();
    }

    /** The description with the calculations typed for the sizes noted in it. */
    private String noted(String text) {
        if(!bare) for(int i=1;i<4;i++) if(open[i] && !fixed(i) && !typed[i].equals(before[i])) text=Measurement.noted(text,names[i],typed[i]);
        return text;
    }
    /** A calculation in a box left behind is shown with what it comes to. */
    private String worked(int index) { return index==field?typed[index]:sum(index); }
    /** What is typed for a size, and if it is a calculation that can be worked out, what it comes to. */
    private String sum(int index) {
        if(index==0 || fixed(index) || !Measurement.sum(typed[index])) return typed[index];
        try { String[] cells=row.clone(); BigDecimal value=work!=null?work.shape.read(work.unit,work.name,index+1,typed[index],imperial):Measurement.length(typed[index],imperial); cells[index+1]=value.toPlainString(); return typed[index]+" = "+(work!=null?work.shape.show(work.unit,work.name,index+1,cells[index+1],imperial):Measurement.format(value,imperial)); }
        catch(IllegalArgumentException | ArithmeticException unfinished) { return typed[index]; }
    }

    private final String[] units=new String[4];
    /** Words that were spoken go after those already there. */
    private void said(String more) {
        if(writing()) write(false);
        words=words.isEmpty()?more:words+" "+more; entry.setText(words); describe(0);
    }
    /** What a box shows once it is left: only what its calculation comes to. */
    private String brief(int index) { String all=worked(index); int at=all.lastIndexOf(" = "); return at<0?all:all.substring(at+3); }

    private int number;
    private void describe(int at) {
        if(at>0) number=at;
        description.setText(words.isEmpty()?number+". Description":words);
        description.setTextColor(words.isEmpty()?MUTED:WHITE);
    }

    private void choose(int index) {
        if(writing()) write(false);
        field=index; fresh=true; show();
    }

    private void press(String key) {
        if(key.equals("Next")) { int next=field; do next=(next+1)%4; while(next!=field && (!open[next] || fixed(next))); choose(next); return; }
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
            values[i].setText(brief(i));
            values[i].setTextColor(WHITE);
            boolean on=i==field && !writing(); values[i].setBackground(Md.input(activity,on,false,0)); boxes[i].setSelected(on);
        }
        // The whole name of the chosen size, and all that was typed for it.
        working.setText(names[field]+units[field]); typing.setText(typed[field].isEmpty()?"0":sum(field)); typing.setTextColor(typed[field].isEmpty()?MUTED:WHITE);
        if(!bare) describe(0);
        String[] read=row.clone();
        int wrong=read(read);
        if(wrong>=0) { total.setText("…"); return; }
        if(bare) { total.setText(""); return; }
        if(work!=null) { total.setText(work.quantity.apply(work.shape.settle(work.unit,work.name,read))); return; }
        Measurement.Total sum=Measurement.total(Measurement.count(read[1]),imperial,metres(read[2]),metres(read[3]),metres(read[4]));
        total.setText(sum==null?"":"= "+ArchiCalc.number(sum.quantity).replace('-','−')+" "+sum.uom);
    }

    private static BigDecimal metres(String stored) { return stored.isEmpty()?null:new BigDecimal(stored); }

    /** Puts what has been typed into the row; returns the first field that cannot be understood, or -1. */
    private int read(String[] into) {
        for(int i=0;i<4;i++) {
            if(fixed(i)) continue;
            // An untouched length keeps its exact value rather than the rounded one on show.
            if(typed[i].equals(before[i])) continue;
            try {
                if(i==0) { Measurement.count(typed[i]); into[1]=typed[i]; }
                else { BigDecimal value=work!=null?work.shape.read(work.unit,work.name,i+1,typed[i],imperial):Measurement.length(typed[i],imperial); into[i+1]=value==null?"":value.toPlainString(); }
            } catch(IllegalArgumentException | ArithmeticException error) {
                return i;
            }
        }
        return -1;
    }

    private void finish(Dialog dialog,Result result,boolean another) {
        if(writing()) write(false);
        String[] saved=row.clone();
        int wrong=read(saved);
        if(wrong>=0) { choose(wrong); values[wrong].setTextColor(RED); return; }
        if(work!=null && !bare) work.shape.settle(work.unit,work.name,saved);
        saved[0]=noted((words+" "+notes).trim());
        dialog.dismiss();
        result.save(saved,another);
    }

    private View key(String name) {
        boolean unit=name.equals("ft") || name.equals("in"),number=name.matches("[0-9.]");
        String face=name.equals("ft")?"′ ft":name.equals("in")?"″ in":name;
        int color=name.equals("Next")?NEXT:unit?UNIT:number?DIGIT:FUNCTION;
        TextView key=Md.button(activity,color,name.equals("Next")?Md.onAction:OPERATORS.contains(name)?OPERATOR_TEXT:WHITE);
        key.setText(face); key.setTextSize(name.equals("Next")?Type.TITLE:Type.HEADLINE); key.setTypeface(number?regular:medium); key.setIncludeFontPadding(false);
        key.setContentDescription(name.equals("ft")?"Feet":name.equals("in")?"Inches":name.equals("⌫")?"Delete":name.equals("C")?"Clear":name);
        if(unit && !imperial) key.setAlpha(.35f);
        key.setOnClickListener(v->{ v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); press(name); });
        return key;
    }

    private TextView action(String value,int color,Runnable click) {
        TextView sign=Popup.sign(activity,value,color,click); if(sign!=null) return sign;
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
