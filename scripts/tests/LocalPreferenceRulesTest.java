package io.galleryrs.app;
import java.util.*;
public final class LocalPreferenceRulesTest {
    static void ok(boolean x){if(!x)throw new AssertionError("Preferences");}
    static void invalid(Map<String,Object> m){try{LocalPreferenceRules.normalize(m);throw new AssertionError("Accepted invalid input");}catch(IllegalArgumentException expected){}}
    public static void main(String[] args){
        Map<String,Object> m=LocalPreferenceRules.defaults();ok(LocalPreferenceRules.normalize(m).size()==7);
        m.put("theme","amoled");m.put("language","en");m.put("timeline_density",6);ok(LocalPreferenceRules.normalize(m).get("theme").equals("amoled"));
        m.put("public_trash_enabled",false);invalid(m);m.remove("public_trash_enabled");
        m.put("timeline_density",7);invalid(m);m.put("timeline_density",3);
        m.put("featured_photo","true");invalid(m);m.put("featured_photo",false);
        m.put("language","xx");invalid(m);m.put("language","system");
        m.remove("vault_density");invalid(m);
        ok(LocalPreferenceRules.plus(Long.MAX_VALUE,1)==Long.MAX_VALUE);
        System.out.println("LocalPreferenceRulesTest OK");
    }
}
