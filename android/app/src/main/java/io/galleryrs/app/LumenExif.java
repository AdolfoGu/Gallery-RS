package io.galleryrs.app;

import android.content.ContentResolver;
import androidx.exifinterface.media.ExifInterface;
import android.net.Uri;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Read-only, normal provider stream. No require-original, permission request, GPS values or logging. */
final class LumenExif {
    static final String[] EXTRA_TAGS={"Software","DateTimeDigitized","DateTime","OffsetTimeOriginal","Flash","WhiteBalance","ExposureBiasValue","ColorSpace"};
    static final class Result {
        final Map<String,String> camera,extra;
        final String width,height,orientation;
        final boolean gpsVisible;
        Result(Map<String,String> camera,Map<String,String> extra,String width,String height,String orientation,boolean gpsVisible){
            this.camera=Collections.unmodifiableMap(new LinkedHashMap<>(camera));this.extra=Collections.unmodifiableMap(new LinkedHashMap<>(extra));
            this.width=width;this.height=height;this.orientation=orientation;this.gpsVisible=gpsVisible;
        }
    }
    private static String clean(String s){
        if(s==null)return "";
        String value=s.replaceAll("[\\p{Cntrl}]"," ").trim();
        return value.length()>256?value.substring(0,256):value;
    }
    static Result read(ContentResolver resolver,Uri uri)throws IOException{
        try(InputStream in=resolver.openInputStream(uri)){
            if(in==null)throw new IOException("No image stream");
            ExifInterface exif=new ExifInterface(in);
            Map<String,String> fields=new LinkedHashMap<>();
            for(String tag:PhotoMetadataPolicy.TAGS){
                String value=clean(exif.getAttribute(tag));if(!value.isEmpty())fields.put(tag,value);
            }
            String width=clean(exif.getAttribute("ImageWidth")),height=clean(exif.getAttribute("ImageLength"));
            String orientation=clean(exif.getAttribute("Orientation"));
            boolean gps=exif.getAttribute("GPSLatitude")!=null&&exif.getAttribute("GPSLongitude")!=null;
            Map<String,String> extra=new LinkedHashMap<>();
            for(String tag:EXTRA_TAGS){String value=clean(exif.getAttribute(tag));if(!value.isEmpty())extra.put(tag,value);}
            return new Result(fields,extra,width,height,orientation,gps);
        }
    }
    private LumenExif(){}
}
