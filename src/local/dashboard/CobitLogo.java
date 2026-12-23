package local.dashboard;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

/** The contractor's own logo. It is redrawn at the size a bill needs, which also leaves behind whatever else the file held. */
final class CobitLogo {
    private static final int WIDEST=1000, TALLEST=500, LARGEST=20*1024*1024, KEPT=400*1024;

    private CobitLogo() { }

    static byte[] read(Context context,Uri file) throws IOException {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream(); byte[] part=new byte[16384];
        try(InputStream in=context.getContentResolver().openInputStream(file)) {
            if(in==null) throw new IOException("No such file");
            for(int count;(count=in.read(part))>0;) { bytes.write(part,0,count); if(bytes.size()>LARGEST) throw new IOException("Too large"); }
        }
        return prepare(bytes.toByteArray());
    }

    /** Throws if this is not a picture. */
    static byte[] prepare(byte[] file) throws IOException {
        Bitmap picture;
        if(Build.VERSION.SDK_INT>=28) picture=ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(file)),(decoder,info,source)->{
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            int wide=info.getSize().getWidth(),tall=info.getSize().getHeight(); float scale=scale(wide,tall);
            if(scale<1) decoder.setTargetSize(Math.max(1,Math.round(wide*scale)),Math.max(1,Math.round(tall*scale)));
        });
        else {
            BitmapFactory.Options size=new BitmapFactory.Options(); size.inJustDecodeBounds=true; BitmapFactory.decodeByteArray(file,0,file.length,size);
            float scale=scale(size.outWidth,size.outHeight);
            size.inJustDecodeBounds=false; for(size.inSampleSize=1;size.inSampleSize*2*scale<=1;) size.inSampleSize*=2;
            picture=size.outWidth<1?null:BitmapFactory.decodeByteArray(file,0,file.length,size);
        }
        if(picture==null) throw new IOException("Not a picture");
        ByteArrayOutputStream out=new ByteArrayOutputStream(); picture.compress(Bitmap.CompressFormat.PNG,100,out);
        if(out.size()>KEPT) {
            Bitmap paper=Bitmap.createBitmap(picture.getWidth(),picture.getHeight(),Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(paper); canvas.drawColor(Color.WHITE); canvas.drawBitmap(picture,0,0,null);
            out.reset(); paper.compress(Bitmap.CompressFormat.JPEG,92,out);
        }
        return out.toByteArray();
    }
    private static float scale(int wide,int tall) { return Math.min(WIDEST/(float)Math.max(1,wide),TALLEST/(float)Math.max(1,tall)); }

    /** Null without a logo. */
    static Bitmap picture(byte[] logo) { return logo==null?null:BitmapFactory.decodeByteArray(logo,0,logo.length); }
}
