package io.galleryrs.app;

public final class AccessibleLayoutTest {
    private static void check(boolean value){if(!value)throw new AssertionError("Accessible layout");}
    public static void main(String[] args){
        check(!AccessibleLayout.largeText(1f));check(AccessibleLayout.largeText(1.5f));check(AccessibleLayout.largeText(2f));
        check(AccessibleLayout.headingLines(1f)==2);check(AccessibleLayout.headingLines(2f)==4);
        check(AccessibleLayout.tabLines(1f)==3);check(AccessibleLayout.tabLines(1.5f)==5);
        check(AccessibleLayout.editorPanelFraction(2f)>AccessibleLayout.editorPanelFraction(1f));
        check(AccessibleLayout.twoColumnSettings(720,1f));check(!AccessibleLayout.twoColumnSettings(719,1f));
        check(!AccessibleLayout.twoColumnSettings(1200,1.5f));check(!AccessibleLayout.twoColumnSettings(1200,2f));
        System.out.println("AccessibleLayoutTest OK (12 checks)");
    }
}
