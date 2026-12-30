package io.galleryrs.app;

import java.util.List;
import java.util.Set;

/** Stable-ID navigation after a verified vault deletion. Never select a retired record. */
final class VaultPaging {
    private VaultPaging(){}
    static String nextAfterDelete(List<String> ordered,String removed,Set<String> live){
        int at=ordered.indexOf(removed);
        if(at<0||live.contains(removed))return null;
        for(int i=at+1;i<ordered.size();i++)if(live.contains(ordered.get(i)))return ordered.get(i);
        for(int i=at-1;i>=0;i--)if(live.contains(ordered.get(i)))return ordered.get(i);
        return null;
    }
    static int anchor(List<String> ordered,String id,int fallback){
        if(ordered.isEmpty())return -1;
        int at=id==null?-1:ordered.indexOf(id);
        return at>=0?at:Math.max(0,Math.min(fallback,ordered.size()-1));
    }
}
