package local.dashboard;

import android.content.Context;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The one table of the apps: a line of headings, rows between dividers, and what they come to at its foot.
 * Words stand at the left and wrap; figures stand at the right on one line and shrink before they are cut.
 * The same class is in ARLU, ARTO and COBIT.
 */
final class Table extends LinearLayout {
    private final float[] widths; private final String sides; private String[] names={};

    /** @param sides one letter for each column: `l` for words, `r` for figures, `c` for a short mark */
    Table(Context context,float[] widths,String sides) {
        super(context); this.widths=widths; this.sides=sides;
        setOrientation(VERTICAL);
    }

    /** What the table is about, over its headings, with what can be done to all of it at the right. */
    Table title(CharSequence name,String about,View... actions) {
        LinearLayout line=line(actions.length>0?-Md.EDGE:Md.PAD); line.setMinimumHeight(dp(Md.TOUCH)); LinearLayout words=new LinearLayout(getContext()); words.setOrientation(VERTICAL); words.setPadding(0,dp(4),dp(8),dp(4));
        TextView head=text(name,Type.TITLE,Md.ON_SURFACE,600); head.setMaxLines(3); head.setEllipsize(TextUtils.TruncateAt.END); words.addView(head);
        if(!about.isEmpty()) { TextView more=text(about,Type.BODY,Md.ON_SURFACE_VARIANT,400); words.addView(more); }
        line.addView(words,new LayoutParams(0,-2,1)); for(View one:actions) line.addView(one,new LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH)));
        addView(line,new LayoutParams(-1,-2)); return this;
    }
    Table head(String... names) {
        this.names=names; LinearLayout line=line(Md.PAD); line.setMinimumHeight(dp(32));
        for(int i=0;i<names.length;i++) line.addView(cell(names[i],i,Type.CAPTION,Md.ON_SURFACE_VARIANT,500),room(i));
        addView(line,new LayoutParams(-1,-2)); return this;
    }
    /** @param click may be null */
    LinearLayout row(int color,Runnable click,CharSequence... values) {
        divide(); LinearLayout line=line(Md.PAD); line.setMinimumHeight(dp(Md.TOUCH)); StringBuilder says=new StringBuilder();
        for(int i=0;i<values.length;i++) {
            line.addView(cell(values[i],i,Type.BODY,i==0 && sides.charAt(0)=='c'?Md.ON_SURFACE_VARIANT:color,400),room(i));
            if(values[i].length()>0) says.append(says.length()==0?"":", ").append(i<names.length && sides.charAt(i)=='r'?names[i]+" ":"").append(values[i].toString().replace('\n',' '));
        }
        if(click!=null) { line.setBackground(Md.press(getContext(),0,0)); line.setOnClickListener(v->click.run()); line.setContentDescription(says); }
        addView(line,new LayoutParams(-1,-2)); return line;
    }
    /** More about the row above, across the table. */
    void under(CharSequence words,int color) {
        TextView text=text(words,Type.CAPTION,color,400); text.setPadding(dp(Md.PAD),0,dp(Md.PAD),dp(8)); addView(text,new LayoutParams(-1,-2));
    }
    /** Across the table where there are no rows. */
    void none(String words) { divide(); TextView text=text(words,Type.BODY,Md.ON_SURFACE_VARIANT,400); text.setPadding(dp(Md.PAD),dp(12),dp(Md.PAD),dp(12)); addView(text,new LayoutParams(-1,-2)); }
    /** @param action at the left, and may be null */
    void foot(View action,String name,String sum,int color) {
        divide(); LinearLayout line=line(Md.PAD); line.setMinimumHeight(dp(Md.TOUCH));
        if(action!=null) { LayoutParams size=new LayoutParams(-2,dp(Md.TOUCH)); size.setMargins(-dp(action instanceof TextView && ((TextView)action).length()==0?Md.EDGE:8),0,dp(8),0); line.addView(action,size); }
        line.addView(text(name,Type.BODY,Md.ON_SURFACE_VARIANT,500),new LayoutParams(0,-2,1)); TextView value=text(sum,Type.TITLE,color,600); value.setGravity(Gravity.RIGHT); line.addView(value); addView(line,new LayoutParams(-1,-2));
    }

    /** A name over something smaller and quieter, in one cell. */
    static CharSequence two(Context context,String first,String second) {
        if(second.isEmpty()) return first; SpannableStringBuilder both=new SpannableStringBuilder(first).append("\n"); int from=both.length(); both.append(second);
        both.setSpan(new ForegroundColorSpan(Md.ON_SURFACE_VARIANT),from,both.length(),0);
        both.setSpan(new AbsoluteSizeSpan(Math.round(Type.CAPTION*context.getResources().getDisplayMetrics().scaledDensity)),from,both.length(),0); return both;
    }
    /** A size, and small under it the calculation it comes from, if there is one. */
    static CharSequence size(Context context,String shown,String words,int cell,String called) { return two(context,shown,shown.isEmpty()?"":Measurement.behind(words,cell,called)); }
    static void strike(LinearLayout row) { for(int i=1;i<row.getChildCount();i++) ((TextView)row.getChildAt(i)).setPaintFlags(android.graphics.Paint.STRIKE_THRU_TEXT_FLAG|android.graphics.Paint.ANTI_ALIAS_FLAG); }

    private void divide() { if(getChildCount()==0) return; View line=new View(getContext()); line.setBackgroundColor(Md.OUTLINE_VARIANT); addView(line,new LayoutParams(-1,Math.max(1,dp(1)))); }
    private LinearLayout line(int right) { LinearLayout line=new LinearLayout(getContext()); line.setGravity(Gravity.CENTER_VERTICAL); line.setPadding(dp(Md.PAD),0,dp(right),0); return line; }
    private LayoutParams room(int column) { return new LayoutParams(0,-2,widths[column]); }
    private TextView cell(CharSequence value,int column,float size,int color,int weight) {
        char side=sides.charAt(column); TextView text=side=='l'?new TextView(getContext()):new Figure(getContext(),size); style(text,value,size,color,weight);
        text.setGravity(side=='r'?Gravity.RIGHT:Gravity.LEFT); if(side=='l') { text.setMaxLines(5); text.setEllipsize(TextUtils.TruncateAt.END); }
        text.setPadding(column==0?0:dp(4),dp(4),column==widths.length-1?0:dp(4),dp(4)); return text;
    }
    private TextView text(CharSequence value,float size,int color,int weight) { TextView text=new TextView(getContext()); style(text,value,size,color,weight); return text; }
    private static void style(TextView text,CharSequence value,float size,int color,int weight) { text.setText(value); text.setTextSize(size); text.setTextColor(color); Md.face(text,weight); }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }

    /** Figures never wrap within a line: they grow smaller until they fit, down to nine sp. */
    private static final class Figure extends TextView {
        private final float usual;
        Figure(Context context,float usual) { super(context); this.usual=usual; setFontFeatureSettings("tnum"); }
        @Override protected void onMeasure(int width,int height) {
            int room=MeasureSpec.getSize(width)-getPaddingLeft()-getPaddingRight(); float size=usual; setTextSize(size);
            while(size>9 && widest()>room) setTextSize(--size);
            super.onMeasure(width,height);
        }
        private float widest() { float most=0; for(String line:getText().toString().split("\n")) most=Math.max(most,getPaint().measureText(line)); return most; }
    }
}
