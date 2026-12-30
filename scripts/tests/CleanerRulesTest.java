package io.galleryrs.app;
import java.io.*;
import java.nio.charset.StandardCharsets;
public final class CleanerRulesTest {
    static void ok(boolean b){if(!b)throw new AssertionError("Cleaner");}
    static String digest(String s)throws Exception{byte[] b=s.getBytes(StandardCharsets.UTF_8);return CleanerRules.hash(new ByteArrayInputStream(b),b.length,()->false);}
    public static void main(String[] args)throws Exception{
        ok(digest("abc").equals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"));
        ok(!digest("abc").equals(digest("abd")));
        try{CleanerRules.hash(new ByteArrayInputStream(new byte[2]),3,()->false);throw new AssertionError();}catch(IOException expected){}
        try{CleanerRules.hash(new ByteArrayInputStream(new byte[2]),2,()->true);throw new AssertionError();}catch(IOException expected){}
        ok(CleanerRules.canSelect(0,2,0)&&!CleanerRules.canSelect(1,2,1));
        ok(CleanerRules.canSelect(99,0,0)&&!CleanerRules.canSelect(100,0,0));
        ok(CleanerRules.plus(Long.MAX_VALUE,1)==Long.MAX_VALUE);
        java.util.List<java.util.List<String>> groups=new java.util.ArrayList<>();
        groups.add(java.util.Arrays.asList("old","new","favorite"));
        groups.add(java.util.Arrays.asList("a","b","c"));
        CleanerRules.Bulk bulk=CleanerRules.bulk(groups,java.util.Collections.singleton("favorite"));
        ok(bulk.eligible==4&&bulk.selected.equals(java.util.Arrays.asList("old","new","b","c")));
        for(int i=0;i<210;i++)groups.add(java.util.Arrays.asList("keep"+i,"copy"+i));
        bulk=CleanerRules.bulk(groups,java.util.Collections.singleton("favorite"));
        ok(bulk.eligible==214&&bulk.selected.size()==100&&!bulk.selected.contains("favorite")&&!bulk.selected.contains("a")&&!bulk.selected.contains("keep0"));
        ok(CleanerRules.bulk(java.util.Collections.singletonList(java.util.Arrays.asList("x","y")),new java.util.HashSet<>(java.util.Arrays.asList("x","y"))).selected.isEmpty());
        System.out.println("CleanerRulesTest OK");
    }
}
