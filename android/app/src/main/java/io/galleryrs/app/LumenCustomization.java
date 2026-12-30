package io.galleryrs.app;

/** Pure layout/preference rules; no Android or media dependencies. */
final class LumenCustomization {
    static final String[] THEMES={"system","light","dark","amoled"};
    static final String[] START={"photos","albums","favorites"};
    static final String[] NAV={"auto","bottom"};
    static final int WIDE_DP=600;
    static int choice(String[] values,String value,int fallback){
        for(int i=0;i<values.length;i++)if(values[i].equals(value))return i;
        return fallback;
    }
    static int density(int value){return Math.max(2,Math.min(6,value));}
    static boolean sideNavigation(String mode,int widthDp,boolean landscape){
        return !"bottom".equals(mode)&&(landscape||widthDp>=WIDE_DP);
    }
    static boolean wideMosaic(int widthDp,boolean landscape){return landscape||widthDp>=WIDE_DP;}
    static boolean featured(boolean enabled,int widthDp,boolean landscape){
        return enabled&&!wideMosaic(widthDp,landscape);
    }
}
