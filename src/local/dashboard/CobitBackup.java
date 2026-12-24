package local.dashboard;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.provider.MediaStore;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** All of COBIT in one file: the contractor's details, logo and terms, the clients, bills, estimates, contracts, item lists and material lists. */
final class CobitBackup {
    final JSONObject documents; final String made; int bills,estimates,lists,contracts,clients,sheets,damaged; boolean company;

    /** Reads such a file. Throws if it is something else. */
    CobitBackup(String text) throws IOException {
        try {
            JSONObject file=new JSONObject(text);
            if(!file.optString("app").equals("COBIT") || file.getInt("format")!=1) throw new IOException("Not a backup");
            documents=file.getJSONObject("documents"); made=file.optString("made");
            for(java.util.Iterator<String> keys=documents.keys();keys.hasNext();) {
                String key=keys.next();
                switch(CobitStore.what(key,documents.getString(key))) {
                    case "bill": bills++; break;
                    case "estimate": estimates++; break;
                    case "list": lists++; break;
                    case "contract": contracts++; break;
                    case "client": clients++; break;
                    case "material list": sheets++; break;
                    case "company": company=true; break;
                    case "setting": break;
                    case "": throw new IOException("Not a backup");
                    default: damaged++; // When it was saved; it goes along as it is, and is not to keep the rest from being restored.
                }
            }
        } catch(JSONException error) { throw new IOException(error); }
    }

    String contents() { return count(bills,"bill")+", "+count(estimates,"estimate")+", "+count(contracts,"contract")+", "+count(clients,"client")+", "+count(lists,"item list")+", "+count(sheets,"material list")+(company?" and the contractor's details":"")+(damaged>0?" ("+damaged+" more cannot be opened: damaged)":""); }
    private static String count(int count,String one) { return count+" "+one+(count==1?"":"s"); }

    static String name() { return "COBIT backup "+LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss",Locale.ENGLISH))+".json"; }
    static String text(CobitStore store) {
        try { return new JSONObject().put("app","COBIT").put("format",1).put("made",LocalDateTime.now().withNano(0).toString()).put("documents",store.documents()).toString(); }
        catch(JSONException impossible) { throw new IllegalStateException(impossible); }
    }

    /** Saves one in Downloads and returns its name. Needs Android 10. */
    static String save(Context context,CobitStore store) throws IOException {
        String name=name(); write(context,name,BackupPassword.wrap(context,text(store))); return name;
    }
    /** Puts a file of this name in Downloads. Needs Android 10. */
    static Uri write(Context context,String name,String text) throws IOException {
        ContentResolver files=context.getContentResolver(); ContentValues values=new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME,name); values.put(MediaStore.MediaColumns.MIME_TYPE,"application/json"); values.put(MediaStore.MediaColumns.RELATIVE_PATH,"Download/COBIT");
        Uri uri=files.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
        if(uri==null) throw new IOException("Downloads refused the file");
        try(OutputStream out=files.openOutputStream(uri)) { out.write(text.getBytes(StandardCharsets.UTF_8)); }
        catch(IOException | RuntimeException error) { files.delete(uri,null,null); throw error; }
        return uri;
    }

    /** Saves what is here now, then puts this backup in its place. Returns the name of the copy saved. */
    String restore(Context context,CobitStore store) throws IOException {
        String copy=save(context,store);
        try { if(!store.replace(documents)) throw new IOException("Not stored"); } catch(JSONException error) { throw new IOException(error); }
        return copy;
    }
}
