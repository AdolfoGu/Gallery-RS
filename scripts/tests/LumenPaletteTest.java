package io.galleryrs.app;

public final class LumenPaletteTest {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static double channel(int c){double x=c/255.0;return x<=0.04045?x/12.92:Math.pow((x+0.055)/1.055,2.4);}
    private static double luminance(int c){return 0.2126*channel((c>>>16)&255)+0.7152*channel((c>>>8)&255)+0.0722*channel(c&255);}
    private static double contrast(int a,int b){double x=luminance(a),y=luminance(b);return (Math.max(x,y)+0.05)/(Math.min(x,y)+0.05);}
    public static void main(String[] args){
        check(LumenPalette.resolve("system",false).light,"system light");
        check(!LumenPalette.resolve("system",true).light,"system dark");
        check(LumenPalette.resolve("light",true).light,"explicit light");
        check(!LumenPalette.resolve("dark",false).light,"explicit dark");
        check(LumenPalette.resolve("amoled",false).background==0xff000000,"AMOLED black");
        check(LumenPalette.resolve("unknown",false).background==0xff111318,"safe dark fallback");
        for(String mode:new String[]{"light","dark","amoled"}){
            LumenPalette p=LumenPalette.resolve(mode,false);
            check(contrast(p.foreground,p.background)>=4.5,mode+" foreground/background");
            check(contrast(p.secondary,p.surface)>=4.5,mode+" secondary/surface");
            check(contrast(p.accent,p.selected)>=4.5,mode+" selected label");
            check(contrast(p.onAccent,p.accent)>=4.5,mode+" primary action");
            for(int surface:new int[]{p.background,p.surface,p.selected}){
                check(contrast(p.foreground,surface)>=4.5,mode+" foreground");
                check(contrast(p.secondary,surface)>=4.5,mode+" secondary");
                check(contrast(p.accent,surface)>=4.5,mode+" accent");
                check(contrast(p.controlOutline,surface)>=3,mode+" interactive outline");
                check(contrast(p.destructive(),surface)>=4.5,mode+" destructive text");
            }
        }
        check(LumenPalette.TOUCH>=48,"touch target");
        System.out.println("LumenPaletteTest OK");
    }
}
