package local.dashboard;

import android.view.View;
import com.google.android.material.textfield.TextInputEditText;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.Supplier;

/** A letter keyboard in the calculator's style, for typing into the app's own fields without the phone's keyboard. */
final class TextKeyboard extends LinearLayout {
    private final int WHITE=Md.ON_SURFACE, DIGIT=Md.CONTAINER_HIGH, FUNCTION=Md.KEY, ENTER=Md.action;
    /** How tall the keys stand, in dp, everywhere the keyboard appears. */
    static final int HEIGHT=App.FULLSCREEN?144:212;
    private static final String[][] LETTERS={{"q","w","e","r","t","y","u","i","o","p"},{"a","s","d","f","g","h","j","k","l"},
        {"⇧","z","x","c","v","b","n","m","⌫"}};
    private static final String[][] SYMBOLS={{"1","2","3","4","5","6","7","8","9","0"},{"-","/","(",")","&","@","'","\"",":"},
        {"#","+","×","=",",",";","?","!","⌫"},
        {"_","$","%","*","|","\\","[","]","{","}","<",">"}};

    /** Where the keys type: one of the app's fields, or whatever another app has focused. */
    interface Keys {
        void type(String text);
        /** Removes the selection, or else the character before the cursor. */
        void delete();
        /** The text before the cursor, which decides whether a capital is offered. */
        String before();
    }

    private final Keys keys;
    private final Runnable enter;
    private final String enterName;
    private final Typeface regular,medium;
    private boolean symbols,capital;
    // The letter keys and Shift as they stand, so a change of case only relabels them.
    private final java.util.List<TextView> letters=new java.util.ArrayList<>();
    private TextView shift;

    TextKeyboard(Context context,Supplier<EditText> target,String enterName,Runnable enter) {
        this(context,into(target),enterName,enter,false);
    }

    TextKeyboard(Context context,Keys keys,String enterName,Runnable enter,boolean symbols) {
        super(context);
        this.keys=keys; this.enterName=enterName; this.enter=enter; this.symbols=symbols;
        regular=face(400); medium=face(500);
        setOrientation(VERTICAL);
        build();
        follow();
    }

    private boolean whole;
    /** Not parted in landscape: for keys that have only a part of the screen. */
    TextKeyboard whole() { whole=true; build(); follow(); return this; }

    private static Keys into(Supplier<EditText> target) {
        return new Keys() {
            private int from(EditText edit) { return Math.max(0,Math.min(edit.getSelectionStart(),edit.getSelectionEnd())); }
            private int to(EditText edit) { return Math.max(0,Math.max(edit.getSelectionStart(),edit.getSelectionEnd())); }
            @Override public void type(String text) {
                EditText edit=target.get();
                if(edit!=null) edit.getText().replace(from(edit),to(edit),text);
            }
            @Override public void delete() {
                EditText edit=target.get();
                if(edit==null) return;
                int from=from(edit),to=to(edit);
                if(from==to && from>0) from--;
                edit.getText().delete(from,to);
            }
            @Override public String before() {
                EditText edit=target.get();
                return edit==null?"":edit.getText().toString().substring(0,Math.max(0,edit.getSelectionStart()));
            }
        };
    }

    /** A field in the same style that takes a cursor but never raises the phone's keyboard. */
    static EditText field(Context context,String value,String hint) {
        EditText edit=new TextInputEditText(context);
        edit.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        edit.setShowSoftInputOnFocus(false);
        edit.setText(value); edit.setSelection(edit.length()); edit.setHint(hint); edit.setSingleLine(true);
        edit.setTextColor(Md.ON_SURFACE); edit.setHintTextColor(Md.OUTLINE); edit.setTextSize(Type.TITLE);
        Md.face(edit,400); edit.setIncludeFontPadding(false);
        float density=context.getResources().getDisplayMetrics().density;
        edit.setPadding(Math.round(Md.INSET*density),0,Math.round(Md.INSET*density),0);
        frame(edit,false);
        edit.setOnFocusChangeListener((view,focused)->frame(edit,focused));
        return edit;
    }

    /** A field for a line shows 32 of the 48 dp it answers over; one for a paragraph shows all of itself. */
    private static void frame(EditText edit,boolean focused) { boolean lines=(edit.getInputType()&InputType.TYPE_TEXT_FLAG_MULTI_LINE)!=0; edit.setBackground(lines?Md.input(edit.getContext(),focused,false,0):Md.input(edit.getContext(),focused,false)); }

    /** Offers a capital at the start of the text and of each sentence. Call when the field changes. */
    void follow() {
        String before=keys.before();
        setCapital(before.isEmpty() || before.endsWith(". ") || before.endsWith("\n"));
    }

    /** The keys stay where they are: replacing them would lose a tap that lands before the new ones are laid out. */
    private void setCapital(boolean on) {
        if(on==capital) return;
        capital=on;
        for(TextView key:letters) key.setText(label(key.getContentDescription().toString()));
        if(shift!=null) shift.setBackgroundTintList(ColorStateList.valueOf(on?Md.OUTLINE_VARIANT:FUNCTION));
    }

    private String label(String letter) { return capital?letter.toUpperCase(java.util.Locale.ENGLISH):letter; }

    private void build() {
        removeAllViews(); letters.clear(); shift=null;
        String[][] rows=symbols?SYMBOLS:LETTERS;
        // Held in landscape the keys part into two halves, one under each thumb.
        boolean split=!whole && (getContext() instanceof android.app.Activity?App.FULLSCREEN:getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE);
        float half=symbols?6:5.5f;
        for(int i=0;i<rows.length;i++) {
            String[] row=rows[i];
            int middle=(row.length+1)/2;
            float inset=i==1?.25f:0;
            if(split) addView(halves(java.util.Arrays.copyOfRange(row,0,middle),java.util.Arrays.copyOfRange(row,middle,row.length),half,inset),
                new LayoutParams(-1,0,1));
            else {
                LinearLayout line=new LinearLayout(getContext());
                if(i==1) line.setPadding(dp(16),0,dp(16),0);
                for(String name:row) add(line,name,width(name));
                addView(line,new LayoutParams(-1,0,1));
            }
        }
        String change=symbols?"abc":"123";
        if(split) addView(halves(new String[]{change,",","space"},new String[]{"space",".",enterName},half,0),new LayoutParams(-1,0,1));
        else {
            LinearLayout bottom=new LinearLayout(getContext());
            add(bottom,change,1.5f); add(bottom,",",1); add(bottom,"space",4.5f); add(bottom,".",1); add(bottom,enterName,2);
            addView(bottom,new LayoutParams(-1,0,1));
        }
    }

    private LinearLayout halves(String[] left,String[] right,float units,float inset) {
        LinearLayout line=new LinearLayout(getContext());
        for(int side=0;side<2;side++) {
            LinearLayout part=new LinearLayout(getContext());
            part.setWeightSum(units); part.setGravity(side==0?Gravity.START:Gravity.END);
            if(inset>0 && side==0) part.addView(new View(getContext()),new LayoutParams(0,1,inset));
            for(String name:side==0?left:right) add(part,name,name.equals("space")?units-2.5f:name.equals(enterName)?1.5f:name.equals("123") || name.equals("abc")?1.5f:width(name));
            if(inset>0 && side==1) part.addView(new View(getContext()),new LayoutParams(0,1,inset));
            line.addView(part,new LayoutParams(0,-1,units));
            if(side==0) line.addView(new View(getContext()),new LayoutParams(0,1,2.5f));
        }
        return line;
    }

    private float width(String name) { return name.equals("⇧") || name.equals("⌫") && !symbols?1.5f:1; }

    private void add(LinearLayout line,String name,float weight) {
        line.addView(Md.framed(key(name)),new LayoutParams(0,-1,weight));
    }

    private TextView key(String name) {
        boolean letter=name.length()==1 && name.charAt(0)>='a' && name.charAt(0)<='z';
        boolean plain=letter || name.equals("space") || name.length()==1 && !name.equals("⇧") && !name.equals("⌫");
        int fill=name.equals(enterName)?ENTER:name.equals("⇧") && capital?Md.OUTLINE_VARIANT:plain?DIGIT:FUNCTION;
        TextView key=Md.button(getContext(),fill,fill==ENTER?Md.onAction:WHITE);
        key.setText(letter?label(name):name);
        key.setTextSize(Type.TITLE);
        key.setTypeface(plain?regular:medium); key.setIncludeFontPadding(false);
        key.setContentDescription(name.equals("⇧")?"Shift":name.equals("⌫")?"Delete":name);
        if(letter) letters.add(key);
        if(name.equals("⇧")) shift=key;
        key.setOnClickListener(v->{ v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); press(name); });
        return key;
    }

    private void press(String name) {
        if(name.equals(enterName)) { enter.run(); return; }
        if(name.equals("⇧")) { setCapital(!capital); return; }
        if(name.equals("123") || name.equals("abc")) { symbols=!symbols; build(); return; }
        if(name.equals("⌫")) keys.delete();
        else keys.type(name.equals("space")?" ":capital && name.length()==1?name.toUpperCase(java.util.Locale.ENGLISH):name);
        follow();
    }

    private Typeface face(int weight) {
        return Md.font(weight);
    }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
}
