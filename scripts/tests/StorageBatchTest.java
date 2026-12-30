package io.galleryrs.app;
import java.util.*;
final class StorageBatchTest {
    private static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        ArrayList<String> ids=new ArrayList<>();for(int i=0;i<201;i++)ids.add("id"+i);
        Set<String> selected=new LinkedHashSet<>();
        check(StorageBatch.addAll(selected,ids));check(selected.size()==100);
        check(!StorageBatch.add(selected,"id100"));check(!StorageBatch.add(selected,"id0"));
        selected.remove("id0");check(StorageBatch.add(selected,"id100"));check(selected.size()==100);
        List<String> remaining=new ArrayList<>(ids.subList(100,201));
        check(StorageBatch.first(ids).size()==100);check(StorageBatch.first(remaining).size()==100);
        check(StorageBatch.first(remaining.subList(100,101)).size()==1);
        Set<String> favorites=Set.of("id0","id200");
        CleanerRules.Bulk bulk=CleanerRules.bulk(List.of(ids),favorites);
        check(bulk.eligible==199&&bulk.selected.size()==100);
        check(Collections.disjoint(bulk.selected,favorites));
        check(!CleanerRules.canSelect(100,201,100));check(!CleanerRules.canSelect(99,2,1));
        check(CleanerRules.canSelect(99,201,99));
        System.out.println("StorageBatch: 201 records, 100 cap, favorites, retained copy and successive batches passed");
    }
}
