package io.galleryrs.app;

final class LumenLanguage {
    static final String[] MODES={"es","en","system"};
    static String resolve(String mode,String system){
        if("en".equals(mode))return "en";
        if("system".equals(mode)&&"en".equals(system))return "en";
        return "es";
    }
}
