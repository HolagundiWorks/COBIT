package local.dashboard;

import android.os.ParcelFileDescriptor;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Text handed from one of ARLU's apps to another as an open file, as Android passes only about 1 MB directly. */
final class SharedFile {
    static final int LARGEST=20*1024*1024;

    private SharedFile() { }

    static String read(ParcelFileDescriptor file) throws IOException { return read(new ParcelFileDescriptor.AutoCloseInputStream(file)); }

    /** Reads to the end and closes it. */
    static String read(InputStream from) throws IOException {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(InputStream in=from) {
            byte[] part=new byte[16384];
            for(int count;(count=in.read(part))>0;) {
                bytes.write(part,0,count);
                if(bytes.size()>LARGEST) throw new IOException("The file is too large");
            }
        }
        return new String(bytes.toByteArray(),StandardCharsets.UTF_8);
    }
}
