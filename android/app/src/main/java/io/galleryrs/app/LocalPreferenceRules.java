package io.galleryrs.app;
import java.util.*;

/** Explicit portable preferences only; no identities, permissions, credentials or destructive settings. */
final class LocalPreferenceRules {
    static final int SCHEMA=1,MAX_BYTES=16*1024;
    static final String[] KEYS={"theme","language","start_section","navigation_mode","timeline_density","featured_photo","vault_density"};
    static Map<String,Object> normalize(Map<String,?> input){
        if(input.size()!=KEYS.length)throw new IllegalArgumentException("Unexpected keys");
        LinkedHashMap<String,Object> out=new LinkedHashMap<>();
        out.put("theme",choice(input,"theme",LumenCustomization.THEMES));
        out.put("language",choice(input,"language",LumenLanguage.MODES));
        out.put("start_section",choice(input,"start_section",LumenCustomization.START));
        out.put("navigation_mode",choice(input,"navigation_mode",LumenCustomization.NAV));
        out.put("timeline_density",density(input,"timeline_density"));
        Object featured=input.get("featured_photo");if(!(featured instanceof Boolean))throw new IllegalArgumentException("Boolean");
        out.put("featured_photo",featured);
        out.put("vault_density",density(input,"vault_density"));
        return Collections.unmodifiableMap(out);
    }
    static List<String> changedKeys(Map<String,?> saved,Map<String,?> draft){
        Map<String,Object> before=normalize(saved),after=normalize(draft);ArrayList<String> changed=new ArrayList<>();
        for(String key:KEYS)if(!Objects.equals(before.get(key),after.get(key)))changed.add(key);
        return Collections.unmodifiableList(changed);
    }
    private static String choice(Map<String,?> input,String key,String[] choices){
        Object v=input.get(key);if(!(v instanceof String)||!Arrays.asList(choices).contains(v))throw new IllegalArgumentException(key);return (String)v;
    }
    private static int density(Map<String,?> input,String key){
        Object v=input.get(key);if(!(v instanceof Integer)||(Integer)v<2||(Integer)v>6)throw new IllegalArgumentException(key);return (Integer)v;
    }
    static Map<String,Object> defaults(){
        LinkedHashMap<String,Object> m=new LinkedHashMap<>();
        m.put("theme","dark");m.put("language","es");m.put("start_section","photos");m.put("navigation_mode","auto");m.put("timeline_density",4);m.put("featured_photo",true);m.put("vault_density",4);return m;
    }
    static long plus(long a,long b){return b>0&&a>Long.MAX_VALUE-b?Long.MAX_VALUE:a+Math.max(0,b);}
    private LocalPreferenceRules(){}
}
