package io.galleryrs.app;

import java.util.List;
import java.util.Set;
import java.util.Objects;

final class VaultPagingTest {
    private static void equal(Object actual,Object expected){if(!Objects.equals(actual,expected))throw new AssertionError(actual+" != "+expected);}
    public static void main(String[] args){
        List<String> ids=List.of("a","b","c","d");
        equal(VaultPaging.nextAfterDelete(ids,"b",Set.of("a","c","d")),"c");
        equal(VaultPaging.nextAfterDelete(ids,"d",Set.of("a","b","c")),"c");
        equal(VaultPaging.nextAfterDelete(ids,"a",Set.of("d")),"d");
        equal(VaultPaging.nextAfterDelete(ids,"c",Set.of("a")),"a");
        equal(VaultPaging.nextAfterDelete(ids,"b",Set.of("b","c")),null);
        equal(VaultPaging.nextAfterDelete(ids,"d",Set.of()),null);
        equal(VaultPaging.nextAfterDelete(ids,"missing",Set.of("a")),null);
        equal(VaultPaging.nextAfterDelete(ids,"b",Set.of("new")),null);
        equal(VaultPaging.anchor(List.of("a","c","d"),"c",2),1);
        equal(VaultPaging.anchor(List.of("a","d"),"c",2),1);
        equal(VaultPaging.anchor(List.of(),"c",2),-1);
        System.out.println("VaultPaging: verified successor, previous, empty, failed delete and stable anchor passed");
    }
}
