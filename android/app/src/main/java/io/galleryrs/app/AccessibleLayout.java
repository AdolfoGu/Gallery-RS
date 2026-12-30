package io.galleryrs.app;

/** Layout-only accessibility policy. No permission or media changes. */
final class AccessibleLayout {
    private AccessibleLayout(){}
    static boolean largeText(float scale){return Float.isFinite(scale)&&scale>1.3f;}
    static int headingLines(float scale){return largeText(scale)?4:2;}
    static int tabLines(float scale){return largeText(scale)?5:3;}
    static float editorPanelFraction(float scale){return largeText(scale)?.32f:.19f;}
    static boolean twoColumnSettings(int widthDp,float scale){return widthDp>=720&&!largeText(scale);}
}
