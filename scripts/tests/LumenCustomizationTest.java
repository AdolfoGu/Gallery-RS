package io.galleryrs.app;

public final class LumenCustomizationTest {
    private static void check(boolean condition,String msg){if(!condition)throw new AssertionError(msg);}
    public static void main(String[] args){
        check(!LumenCustomization.sideNavigation("auto",360,false),"phone bottom");
        check(LumenCustomization.sideNavigation("auto",599,true),"landscape side");
        check(!LumenCustomization.sideNavigation("auto",599,false),"below tablet breakpoint");
        check(LumenCustomization.sideNavigation("auto",600,false),"tablet portrait side");
        check(!LumenCustomization.sideNavigation("bottom",900,true),"explicit bottom");
        check(LumenCustomization.wideMosaic(600,false),"tablet mosaic");
        check(LumenCustomization.featured(true,360,false),"phone featured eligible");
        check(!LumenCustomization.featured(false,360,false),"featured disabled");
        check(!LumenCustomization.featured(true,600,false),"wide no hero");
        check(LumenCustomization.density(0)==2&&LumenCustomization.density(9)==6,"density bounds");
        check(LumenCustomization.choice(LumenCustomization.START,"favorites",0)==2,"favorite start");
        check(LumenCustomization.choice(LumenCustomization.START,"unknown",0)==0,"invalid start");
        System.out.println("LumenCustomizationTest OK");
    }
}
