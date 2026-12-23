package local.dashboard;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.os.Process;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Lets ARLU put the bills and item lists in its backups. Only apps signed with the same key are answered. */
public final class BillsProvider extends ContentProvider {
    /** `read` returns everything as an open `file`; `replace` puts the contents of such a file in its place. */
    @Override public Bundle call(String method,String none,Bundle extras) {
        Context context=getContext();
        if(context.getPackageManager().checkSignatures(Binder.getCallingUid(),Process.myUid())!=PackageManager.SIGNATURE_MATCH)
            throw new SecurityException("Not ARLU");
        CobitStore store=CobitStore.of(context);
        Bundle answer=new Bundle();
        try {
            if(method.equals("read")) {
                File file=File.createTempFile("bills",null,context.getCacheDir());
                try {
                    Files.write(file.toPath(),store.documents().toString().getBytes(StandardCharsets.UTF_8));
                    // Stays readable to ARLU once the name is gone.
                    answer.putParcelable("file",ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY));
                } finally { file.delete(); }
            } else if(method.equals("replace") && extras!=null) {
                ParcelFileDescriptor file=extras.getParcelable("file");
                answer.putBoolean("done",file!=null && store.replace(new JSONObject(SharedFile.read(file))));
            }
        } catch(IOException | JSONException error) { Log.w("Cobit","Could not exchange the bills with ARLU",error); }
        return answer;
    }

    @Override public boolean onCreate() { return true; }
    @Override public Cursor query(Uri uri,String[] columns,String where,String[] values,String order) { return null; }
    @Override public String getType(Uri uri) { return null; }
    @Override public Uri insert(Uri uri,ContentValues values) { return null; }
    @Override public int delete(Uri uri,String where,String[] values) { return 0; }
    @Override public int update(Uri uri,ContentValues values,String where,String[] args) { return 0; }
}
