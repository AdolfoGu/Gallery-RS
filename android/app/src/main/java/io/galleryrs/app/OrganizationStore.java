package io.galleryrs.app;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;
import java.util.*;

final class OrganizationStore {
    private final SharedPreferences prefs;
    private final HashSet<String> favorites,pins;
    OrganizationStore(Context context){
        prefs=context.getApplicationContext().getSharedPreferences("lumen_organization_v1",Context.MODE_PRIVATE);
        favorites=new HashSet<>(prefs.getStringSet("favorites",Collections.emptySet()));
        pins=new HashSet<>(prefs.getStringSet("pinned_albums",Collections.emptySet()));
    }
    static String key(JSONObject item){
        if(item==null)return "";
        String uri=item.optString("uri");long added=item.optLong("added",-1);
        if(!uri.startsWith("content://media/")||added<=0||uri.indexOf('\n')>=0)return "";
        return uri+"\n"+added;
    }
    boolean favorite(JSONObject item){String key=key(item);return !key.isEmpty()&&favorites.contains(key);}
    Set<String> favoriteKeys(){return new HashSet<>(favorites);}
    boolean pinned(String id){return !id.isEmpty()&&pins.contains(id);}
    void setFavorites(Collection<String> keys,boolean value){
        if(value)favorites.addAll(keys);else favorites.removeAll(keys);
        prefs.edit().putStringSet("favorites",new HashSet<>(favorites)).apply();
    }
    void setPinned(String id,boolean value){
        if(id.isEmpty())return;
        if(value)pins.add(id);else pins.remove(id);
        prefs.edit().putStringSet("pinned_albums",new HashSet<>(pins)).apply();
    }
}
