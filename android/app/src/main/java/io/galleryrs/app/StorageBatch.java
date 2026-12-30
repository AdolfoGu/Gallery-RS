package io.galleryrs.app;
import java.util.*;

/** Selection caps apply before confirmation, including select-all and drag. */
final class StorageBatch {
    static final int LIMIT=100;
    private StorageBatch(){}
    static boolean add(Set<String> selected,String id){
        if(id==null||selected.contains(id)||selected.size()>=LIMIT)return false;
        return selected.add(id);
    }
    static boolean addAll(Set<String> selected,Iterable<String> ids){
        boolean changed=false;
        for(String id:ids){if(selected.size()>=LIMIT)break;changed|=add(selected,id);}
        return changed;
    }
    static <T> ArrayList<T> first(List<T> source){
        return new ArrayList<>(source.subList(0,Math.min(source.size(),LIMIT)));
    }
}
