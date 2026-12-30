package io.galleryrs.app;

import java.util.LinkedHashMap;
import java.util.Map;

/** Explicit allowlist for future edited copies. Never copy raw EXIF blocks. */
final class PhotoMetadataPolicy {
    enum Mode { STRIP, CAMERA_ONLY }
    static final String[] TAGS={"Make","Model","DateTimeOriginal","FNumber","PhotographicSensitivity","ExposureTime","FocalLength","LensModel"};
    static Map<String,String> selected(Mode mode,Map<String,String> source){
        Map<String,String> result=new LinkedHashMap<>();
        if(mode!=Mode.CAMERA_ONLY||source==null)return result;
        for(String tag:TAGS){String value=source.get(tag);if(value!=null&&!value.isEmpty())result.put(tag,value);}
        return result;
    }
    private PhotoMetadataPolicy(){}
}
