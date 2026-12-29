package in.laksh.jarvis;

import android.content.ContentResolver;
import android.graphics.*;
import android.net.Uri;
import android.util.Base64;
import java.io.*;

/** Selected image only. Re-encode pixels without original metadata; never capture other apps. */
public final class VisualQuestion {
    public static Bitmap decode(ContentResolver resolver,Uri uri)throws IOException{
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
        try(InputStream in=resolver.openInputStream(uri)){if(in==null)throw new IOException("No image");BitmapFactory.decodeStream(in,null,o);}
        if(o.outWidth<=0||o.outHeight<=0||o.outWidth>16000||o.outHeight>16000)throw new IOException("Invalid/oversize image");
        int sample=1;while(o.outWidth/sample>1200||o.outHeight/sample>1200)sample*=2;
        o.inJustDecodeBounds=false;o.inSampleSize=sample;
        try(InputStream in=resolver.openInputStream(uri)){Bitmap b=BitmapFactory.decodeStream(in,null,o);if(b==null)throw new IOException("Image unreadable");return reduce(b);}
    }
    public static Bitmap reduce(Bitmap bitmap){
        float scale=Math.min(1f,1024f/Math.max(bitmap.getWidth(),bitmap.getHeight()));
        if(scale>=1)return bitmap;
        return Bitmap.createScaledBitmap(bitmap,Math.max(1,Math.round(bitmap.getWidth()*scale)),Math.max(1,Math.round(bitmap.getHeight()*scale)),true);
    }
    public static String encode(Bitmap b)throws IOException{
        for(int quality=82;quality>=30;quality-=12){
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            if(!reduce(b).compress(Bitmap.CompressFormat.JPEG,quality,out))throw new IOException("Cannot encode image");
            if(out.size()<=350000)return Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
        }throw new IOException("Selected image too large");
    }
}
