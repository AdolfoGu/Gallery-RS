package io.galleryrs.app;
public final class LumenLanguageTest {
    private static void check(String expected,String mode,String system){
        if(!expected.equals(LumenLanguage.resolve(mode,system)))throw new AssertionError(mode+" / "+system);
    }
    public static void main(String[] args){
        check("es","es","en");check("en","en","es");check("en","system","en");check("es","system","es");check("es","system","fr");check("es","unknown","en");
        System.out.println("LumenLanguageTest OK");
    }
}
