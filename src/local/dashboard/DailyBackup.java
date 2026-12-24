package local.dashboard;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.util.Log;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Keeps a backup of every day on which something was changed, in Downloads/COBIT, and the latest in one file in the
 * user's Google Drive once they have chosen where. Drive's own app takes the file there: COBIT never signs in, and
 * sees nothing else in the Drive. It runs when COBIT is opened or left, when the PC's page stops, and five minutes
 * after a change, which is whenever there can be something new.
 */
final class DailyBackup {
    /** The part of the Google Drive app that offers its files to others. */
    static final String DRIVE="com.google.android.apps.docs.storage", DRIVE_APP="com.google.android.apps.docs";
    static final String FILE="COBIT backup.json";
    private static final String DAILY="COBIT daily ", FOLDER="Download/COBIT/";
    private static final int KEPT=30;
    private static final ExecutorService worker=Executors.newSingleThreadExecutor(work->new Thread(work,"cobit-backup"));

    private DailyBackup() { }

    // About this phone, and so kept apart from what is backed up.
    private static SharedPreferences notes(Context context) { return context.getSharedPreferences("cobit-daily",Context.MODE_PRIVATE); }

    static boolean on(Context context) { return notes(context).getBoolean("on",true); }
    static void turn(Context context,boolean on) { notes(context).edit().putBoolean("on",on).commit(); CobitStore.of(context).tell(); if(on) run(context); }
    static boolean connected(Context context) { return !notes(context).getString("drive","").isEmpty(); }
    static boolean hasDrive(Context context) { return context.getPackageManager().resolveContentProvider(DRIVE,0)!=null; }

    /** How the copies on the phone, or the one in Drive, are doing. */
    static String about(Context context,boolean drive) {
        SharedPreferences notes=notes(context); String of=drive?"drive-":"phone-"; long time=notes.getLong(of+"time",0);
        if(drive && !connected(context)) return "Not connected";
        if(!on(context)) return drive?"Waits until daily backup is on":"Off";
        if(!drive && Build.VERSION.SDK_INT<29) return "On this phone it needs Android 10";
        String last=time==0?"":DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a",Locale.ENGLISH).format(Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault())).replace("am","AM").replace("pm","PM");
        if(wrong(context,drive)) return (drive?"Could not reach Google Drive":"Could not save")+(last.isEmpty()?"":". Last saved "+last);
        return last.isEmpty()?"On. Saves when there is something new":"Last saved "+last;
    }
    static boolean wrong(Context context,boolean drive) { return on(context) && (!drive || connected(context)) && notes(context).getBoolean((drive?"drive-":"phone-")+"wrong",false); }

    /** Takes the file made in Google Drive as the place for the backups, and fills it. */
    static void connect(Context context,Uri file) {
        Context app=context.getApplicationContext();
        worker.execute(()->{
            forget(app,file);
            boolean kept=true;
            try { app.getContentResolver().takePersistableUriPermission(file,Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION); }
            catch(SecurityException refused) { Log.w("Cobit","Google Drive did not grant lasting access",refused); kept=false; }
            notes(app).edit().putString("drive",kept?file.toString():"").remove("drive-mark").remove("drive-time").putBoolean("drive-wrong",false).commit();
            if(kept) drive(app,true); else CobitStore.of(app).tell();
        });
    }
    /** The file stays in Drive. */
    static void disconnect(Context context) {
        Context app=context.getApplicationContext();
        worker.execute(()->{ forget(app,null); notes(app).edit().remove("drive").remove("drive-mark").remove("drive-time").remove("drive-wrong").commit(); CobitStore.of(app).tell(); });
    }
    private static void forget(Context app,Uri except) {
        String was=notes(app).getString("drive",""); if(was.isEmpty() || except!=null && was.equals(except.toString())) return;
        try { app.getContentResolver().releasePersistableUriPermission(Uri.parse(was),Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION); }
        catch(SecurityException gone) { Log.i("Cobit","That access had ended already"); }
    }

    /** Saves what has changed since the last time. Returns at once; the work is done on a thread of its own. */
    static void run(Context context) {
        Context app=context.getApplicationContext();
        worker.execute(()->{ if(on(app)) { phone(app); drive(app,false); } });
    }

    /** After the password was changed: the next ones are written anew, though nothing else is different. */
    static void again(Context context) { notes(context).edit().remove("phone-mark").remove("drive-mark").commit(); run(context); }

    /** After a failure what was saved before turned out to be all there is. */
    private static void right(Context app,String of) { if(notes(app).getBoolean(of+"wrong",false)) { notes(app).edit().putBoolean(of+"wrong",false).commit(); CobitStore.of(app).tell(); } }

    private static void phone(Context app) {
        if(Build.VERSION.SDK_INT<29) return;
        CobitStore store=CobitStore.of(app); String mark,text;
        synchronized(store) { mark=store.mark(); if(mark.isEmpty() || mark.equals(notes(app).getString("phone-mark",""))) { right(app,"phone-"); return; } text=CobitBackup.text(store); }
        try { write(app,today(app),BackupPassword.wrap(app,text)); done(app,"phone-",mark); thin(app); }
        catch(IOException | RuntimeException error) { failed(app,"phone-",error); }
    }
    private static void drive(Context app,boolean first) {
        String place=notes(app).getString("drive",""); if(place.isEmpty()) return;
        CobitStore store=CobitStore.of(app); String mark,text;
        synchronized(store) { mark=store.mark(); if(!first && (mark.isEmpty() || mark.equals(notes(app).getString("drive-mark","")))) { right(app,"drive-"); return; } text=CobitBackup.text(store); }
        try { write(app,Uri.parse(place),BackupPassword.wrap(app,text)); done(app,"drive-",mark); }
        catch(IOException | RuntimeException error) { failed(app,"drive-",error); }
    }
    private static void done(Context app,String of,String mark) {
        notes(app).edit().putString(of+"mark",mark).putLong(of+"time",System.currentTimeMillis()).putBoolean(of+"wrong",false).commit(); CobitStore.of(app).tell();
    }
    private static void failed(Context app,String of,Exception error) {
        Log.w("Cobit","Could not save the daily backup: "+of,error); notes(app).edit().putBoolean(of+"wrong",true).commit(); CobitStore.of(app).tell();
    }

    private static void write(Context app,Uri file,String text) throws IOException {
        try(OutputStream out=app.getContentResolver().openOutputStream(file,"wt")) {
            if(out==null) throw new FileNotFoundException("No file to write to");
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    /** Today's file, made if this is the first of the day. Android adds a number to its name if one from before a new install is there. */
    private static Uri today(Context app) throws IOException {
        String name=DAILY+LocalDate.now()+".json"; ContentResolver files=app.getContentResolver();
        try(Cursor found=find(files,MediaStore.MediaColumns.DISPLAY_NAME+" LIKE ?",DAILY+LocalDate.now()+"%")) { if(found!=null && found.moveToFirst()) return ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI,found.getLong(0)); }
        ContentValues values=new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME,name); values.put(MediaStore.MediaColumns.MIME_TYPE,"application/json"); values.put(MediaStore.MediaColumns.RELATIVE_PATH,FOLDER);
        Uri made=files.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
        if(made==null) throw new IOException("Downloads refused the file");
        return made;
    }
    /** Removes the oldest daily files beyond the number kept. Backups made by hand are never touched. */
    private static void thin(Context app) {
        ContentResolver files=app.getContentResolver();
        try(Cursor found=find(files,MediaStore.MediaColumns.DISPLAY_NAME+" LIKE ?",DAILY+"____-__-__%")) {
            for(int i=0;found!=null && found.moveToNext();i++) if(i>=KEPT) files.delete(ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI,found.getLong(0)),null,null);
        } catch(RuntimeException error) { Log.w("Cobit","Could not remove an old daily backup",error); }
    }
    /** COBIT's own files only, as Android shows it no others. Latest day first. */
    private static Cursor find(ContentResolver files,String where,String name) {
        return files.query(MediaStore.Downloads.EXTERNAL_CONTENT_URI,new String[]{MediaStore.MediaColumns._ID},where+" AND "+MediaStore.MediaColumns.RELATIVE_PATH+"=?",new String[]{name,FOLDER},MediaStore.MediaColumns.DISPLAY_NAME+" DESC");
    }
}
