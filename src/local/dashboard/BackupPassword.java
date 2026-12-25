package local.dashboard;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;

/** The password backups are encrypted with, once the user has set one. It is kept in the Vault, for the daily ones. */
final class BackupPassword {
    private static final int SHORTEST=8;

    private BackupPassword() { }

    static String of(Context context) { return Vault.open(context,"backup-password").getString("password",""); }
    private static boolean keep(Context context,String password) { return Vault.open(context,"backup-password").edit().putString("password",password).commit(); }

    /** The backup as it goes into a file. Takes a second with a password. */
    static String wrap(Context context,String text) throws IOException {
        String password=of(context); if(password.isEmpty()) return text;
        try { return Crypt.lock(App.NAME,password,text); } catch(GeneralSecurityException error) { throw new IOException(error); }
    }

    static String about(Context context) { return of(context).isEmpty()?"Not set. Whoever has the file can read it":"Set. New backups are encrypted"; }

    /** Sets one, or changes or removes the one there is. `changed` runs once that is done. */
    static void change(Activity activity,Runnable changed) {
        if(of(activity).isEmpty()) { choose(activity,changed); return; }
        Popup.show(activity,"Backup password",Popup.text(activity,"New backups are encrypted with your password. Those made before keep the password they were made with.",Type.TITLE,Md.ON_SURFACE),560,
            Popup.close("Close"),Popup.run("Remove",Popup.DANGER,()->{ keep(activity,""); changed.run(); }),Popup.run("Change",Popup.FILLED,()->choose(activity,changed)));
    }

    /** Its line among the backup settings; `add` puts a name and a button there and gives back the text under the name. */
    static void line(Activity activity,BiFunction<String,View,TextView> add,Runnable changed) {
        MaterialButton button=Popup.button(activity,"Change",Popup.PLAIN,()->{}); button.setTextColor(Md.PRIMARY); TextView words=add.apply("Password",button);
        Runnable show=()->{ words.setText(about(activity)); button.setText(of(activity).isEmpty()?"Set":"Change"); };
        button.setOnClickListener(v->change(activity,()->{ show.run(); changed.run(); })); show.run();
    }

    private static void choose(Activity activity,Runnable changed) {
        ask(activity,"Backup password","At least "+SHORTEST+" characters","Write it down and keep it safe. Without it a backup cannot be opened by anyone, and it cannot be found out.","Save",typed->{
            if(typed.length()<SHORTEST) return "At least "+SHORTEST+" characters";
            if(!keep(activity,typed)) return "It could not be stored";
            changed.run(); return null;
        });
    }

    /** Gives on what is in the file, first asking for the password if it has one. */
    static void unlock(Activity activity,String file,Consumer<String> then) {
        if(!Crypt.locked(file)) { then.accept(file); return; }
        String own=of(activity); if(!own.isEmpty()) try { then.accept(Crypt.unlock(own,file)); return; } catch(GeneralSecurityException other) { /* It was made with another one. */ }
        ask(activity,"This backup has a password","The password it was made with","","Open",typed->{
            String text; try { text=Crypt.unlock(typed,file); } catch(GeneralSecurityException wrong) { return "That is not its password, or the file is damaged"; }
            activity.getWindow().getDecorView().post(()->then.accept(text)); return null;
        });
    }

    /** One field with the keyboard, shown as it is typed. What `take` returns is shown as wrong and keeps the page open. */
    private static void ask(Activity activity,String title,String hint,String below,String act,Function<String,String> take) {
        LinearLayout body=new LinearLayout(activity); body.setOrientation(LinearLayout.VERTICAL); float density=activity.getResources().getDisplayMetrics().density;
        EditText field=TextKeyboard.field(activity,"",hint); field.setTextSize(Type.HEADLINE); body.addView(field,new LinearLayout.LayoutParams(-1,Math.round(44*density)));
        TextView note=Popup.text(activity,below,Type.BODY,Md.ON_SURFACE_VARIANT); note.setPadding(Math.round(4*density),Math.round(8*density),0,0); body.addView(note); body.addView(new View(activity),new LinearLayout.LayoutParams(-1,0,1));
        Dialog[] page={null}; java.util.function.BooleanSupplier go=()->{ String no=take.apply(field.getText().toString()); if(no!=null) { note.setText(no); note.setTextColor(Md.ERROR); } return no==null; };
        TextKeyboard keyboard=new TextKeyboard(activity,()->field,act,()->{ if(go.getAsBoolean()) page[0].dismiss(); }); body.addView(keyboard,new LinearLayout.LayoutParams(-1,Math.round(TextKeyboard.HEIGHT*density)));
        page[0]=Popup.page(activity,title,body,Popup.close("Cancel"),new Popup.Action(act,Popup.FILLED,go)); field.requestFocus(); keyboard.follow();
    }
}
