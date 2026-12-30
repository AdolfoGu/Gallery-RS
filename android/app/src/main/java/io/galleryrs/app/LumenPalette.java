package io.galleryrs.app;

/** LUMEN color and geometry tokens, independent of Android UI classes. */
final class LumenPalette {
    static final int TOUCH=48, BAR=52, ICON_RADIUS=24, FIELD_RADIUS=16, NAV_ICON=22;
    static final int MEDIA_ACCENT=0xffa9c7ff, MEDIA_ON_ACCENT=0xff111318, MEDIA_RIPPLE=0x44ffffff;
    final boolean light,amoled;
    final int background,surface,foreground,secondary,accent,outline,controlOutline,selected,onAccent,ripple;
    private LumenPalette(boolean light,boolean amoled){
        this.light=light;this.amoled=amoled;
        background=light?0xfff8f9fc:amoled?0xff000000:0xff111318;
        surface=light?0xffffffff:amoled?0xff101114:0xff1b1f27;
        foreground=light?0xff171b23:amoled?0xfff2f4f8:0xffeef1f8;
        secondary=light?0xff515a69:0xffb9c2d0;
        accent=light?0xff345da8:MEDIA_ACCENT;
        outline=light?0xffdce1e9:amoled?0xff30343d:0xff353b46;
        // Decorative dividers stay subtle; interactive outlines meet 3:1 on all surfaces.
        controlOutline=light?0xff6b778a:0xff8491a5;
        selected=light?0xffd8e5ff:0xff28436a;
        onAccent=light?0xffffffff:MEDIA_ON_ACCENT;
        ripple=light?0x22345da8:0x33a9c7ff;
    }
    int destructive(){return light?0xffaf2031:0xffffb4b9;}
    static LumenPalette resolve(String mode,boolean systemNight){
        return new LumenPalette("light".equals(mode)||("system".equals(mode)&&!systemNight),"amoled".equals(mode));
    }
}
