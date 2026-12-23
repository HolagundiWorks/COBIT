package local.dashboard;

import android.app.Activity;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.function.Consumer;

/** A full-screen page of Material text fields in at most two rows, or a short one over a long one, above ARLU's own keyboard. */
final class FormEditor {
    private FormEditor() { }

    static void show(Activity activity,String title,String[] names,String[] values,Consumer<String[]> save) { show(activity,title,names,values,false,null,null,save); }

    /** With `tall`, every field has a line of its own and the last one is for a paragraph. `other` is one more button, which gets the fields to fill in. */
    static void show(Activity activity,String title,String[] names,String[] values,boolean tall,String other,Consumer<EditText[]> fill,Consumer<String[]> save) {
        EditText[] fields=new EditText[names.length];
        LinearLayout body=new LinearLayout(activity); body.setOrientation(LinearLayout.VERTICAL);
        int across=tall?1:names.length>4?3:Math.min(2,names.length);
        LinearLayout line=null;
        for(int i=0;i<names.length;i++) {
            if(i%across==0) { line=new LinearLayout(activity); body.addView(line,new LinearLayout.LayoutParams(-1,-2)); }
            TextInputLayout box=new TextInputLayout(activity,null,com.google.android.material.R.attr.textInputOutlinedStyle);
            box.setHint(names[i]); box.setTypeface(Md.font(400));
            float corner=dp(activity,Md.CORNER); box.setBoxCornerRadii(corner,corner,corner,corner);
            TextInputEditText field=new TextInputEditText(box.getContext());
            field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); field.setShowSoftInputOnFocus(false);
            boolean paragraph=tall && i==names.length-1;
            if(paragraph) { field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS|InputType.TYPE_TEXT_FLAG_MULTI_LINE); field.setMinLines(names.length==1?5:4); field.setMaxLines(names.length==1?5:4); field.setGravity(android.view.Gravity.TOP); }
            else field.setSingleLine(true);
            field.setTextSize(paragraph?Type.HEADER:Type.TITLE); field.setTypeface(Md.font(500)); field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(Math.max(values[i].length(),paragraph?3000:300))}); field.setText(values[i]); field.setSelection(field.length());
            int high=dp(activity,tall?9:13); field.setPadding(dp(activity,14),high,dp(activity,14),high);
            box.addView(field,new LinearLayout.LayoutParams(-1,-2)); fields[i]=field;
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,-2,1); size.setMargins(i%across==0?0:dp(activity,Md.GAP),0,0,dp(activity,6));
            line.addView(box,size);
        }
        // A last row that is not full keeps the width of the others.
        for(int i=names.length;i%across!=0;i++) { LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,1,1); size.setMargins(dp(activity,Md.GAP),0,0,0); line.addView(new View(activity),size); }
        int[] chosen={0};
        TextKeyboard keyboard=new TextKeyboard(activity,()->fields[chosen[0]],names.length==1?"Done":"Next",names.length==1?()->{}:()->fields[(chosen[0]+1)%fields.length].requestFocus());
        for(int i=0;i<fields.length;i++) {
            final int index=i;
            View.OnFocusChangeListener own=fields[i].getOnFocusChangeListener();
            fields[i].setOnFocusChangeListener((view,focused)->{ if(own!=null) own.onFocusChange(view,focused); if(focused) { chosen[0]=index; keyboard.follow(); } });
        }
        body.addView(new View(activity),new LinearLayout.LayoutParams(-1,0,1));
        body.addView(keyboard,new LinearLayout.LayoutParams(-1,dp(activity,TextKeyboard.HEIGHT)));
        java.util.List<Popup.Action> actions=new java.util.ArrayList<>(); actions.add(Popup.close("Close"));
        if(other!=null) actions.add(new Popup.Action(other,Popup.TONAL,()->{ fill.accept(fields); return false; }));
        actions.add(Popup.run("Save",Popup.FILLED,()->{
            String[] typed=new String[fields.length];
            for(int i=0;i<typed.length;i++) typed[i]=fields[i].getText().toString().trim();
            save.accept(typed);
        }));
        Popup.page(activity,title,body,actions.toArray(new Popup.Action[0]));
        fields[0].requestFocus(); fields[0].setSelection(fields[0].length());
        keyboard.follow();
    }

    private static int dp(Activity activity,float value) { return Math.round(value*activity.getResources().getDisplayMetrics().density); }
}
