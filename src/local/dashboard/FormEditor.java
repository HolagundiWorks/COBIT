package local.dashboard;

import android.app.Activity;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.function.Consumer;

/** A full-screen page of Material text fields in at most two rows, over ARLU's own keyboard. */
final class FormEditor {
    private FormEditor() { }

    static void show(Activity activity,String title,String[] names,String[] values,Consumer<String[]> save) {
        EditText[] fields=new EditText[names.length];
        LinearLayout body=new LinearLayout(activity); body.setOrientation(LinearLayout.VERTICAL);
        int across=names.length>4?3:Math.min(2,names.length);
        LinearLayout line=null;
        for(int i=0;i<names.length;i++) {
            if(i%across==0) { line=new LinearLayout(activity); body.addView(line,new LinearLayout.LayoutParams(-1,-2)); }
            TextInputLayout box=new TextInputLayout(activity,null,com.google.android.material.R.attr.textInputOutlinedStyle);
            box.setHint(names[i]); box.setTypeface(Md.font(400));
            float corner=dp(activity,Md.CORNER); box.setBoxCornerRadii(corner,corner,corner,corner);
            TextInputEditText field=new TextInputEditText(box.getContext());
            field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); field.setShowSoftInputOnFocus(false);
            field.setSingleLine(true); field.setTextSize(Type.TITLE); field.setTypeface(Md.font(500)); field.setText(values[i]); field.setSelection(field.length());
            field.setPadding(dp(activity,14),dp(activity,13),dp(activity,14),dp(activity,13));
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
        Popup.page(activity,title,body,Popup.close("Close"),Popup.run("Save",Popup.FILLED,()->{
            String[] typed=new String[fields.length];
            for(int i=0;i<typed.length;i++) typed[i]=fields[i].getText().toString().trim();
            save.accept(typed);
        }));
        fields[0].requestFocus(); fields[0].setSelection(fields[0].length());
        keyboard.follow();
    }

    private static int dp(Activity activity,float value) { return Math.round(value*activity.getResources().getDisplayMetrics().density); }
}
