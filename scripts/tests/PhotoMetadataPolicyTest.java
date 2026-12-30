package io.galleryrs.app;

import java.util.LinkedHashMap;
import java.util.Map;
public final class PhotoMetadataPolicyTest {
    static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}
    public static void main(String[] args){
        Map<String,String> source=new LinkedHashMap<>();
        source.put("Make","Camera");source.put("DateTimeOriginal","2026:12:29 12:00:00");
        source.put("GPSLatitude","1");source.put("GPSLongitude","2");source.put("Orientation","6");
        source.put("UserComment","private");source.put("MakerNote","opaque");source.put("ImageWidth","300");
        source.put("Model","");
        check(PhotoMetadataPolicy.selected(PhotoMetadataPolicy.Mode.STRIP,source).isEmpty(),"strip default");
        Map<String,String> kept=PhotoMetadataPolicy.selected(PhotoMetadataPolicy.Mode.CAMERA_ONLY,source);
        check(kept.size()==2&&"Camera".equals(kept.get("Make"))&&kept.containsKey("DateTimeOriginal"),"allowlist");
        check(!kept.containsKey("GPSLatitude")&&!kept.containsKey("GPSLongitude")&&!kept.containsKey("Orientation")&&!kept.containsKey("MakerNote"),"exclude sensitive and stale tags");
        check(source.size()==9,"source unchanged");
        check(PhotoMetadataPolicy.selected(PhotoMetadataPolicy.Mode.CAMERA_ONLY,null).isEmpty(),"missing metadata");
        System.out.println("PhotoMetadataPolicyTest OK");
    }
}
