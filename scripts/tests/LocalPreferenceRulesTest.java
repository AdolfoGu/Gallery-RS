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
        Map<String,Object> saved=LocalPreferenceRules.defaults(),draft=new LinkedHashMap<>(saved);
        ok(LocalPreferenceRules.changedKeys(saved,draft).isEmpty());
        draft.put("theme","light");draft.put("vault_density",6);
        ok(LocalPreferenceRules.changedKeys(saved,draft).equals(Arrays.asList("theme","vault_density")));
        ok(saved.get("theme").equals("dark")&&saved.get("vault_density").equals(4));
        draft.put("navigation_mode","bottom");
        ok(LocalPreferenceRules.changedKeys(saved,draft).equals(Arrays.asList("theme","navigation_mode","vault_density")));
        draft.put("public_trash_enabled",false);
        try{LocalPreferenceRules.changedKeys(saved,draft);throw new AssertionError("Unexpected destructive preference");}catch(IllegalArgumentException expected){}
        System.out.println("LocalPreferenceRulesTest OK");
    }
}
