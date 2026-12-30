package io.galleryrs.app;
public final class PhotoAdvancedTest {
    static void ok(boolean v){if(!v)throw new AssertionError("Advanced color");}
    static int gray(int v){return 0xff000000|v<<16|v<<8|v;}
    public static void main(String[] args){
        PhotoAdvanced a=new PhotoAdvanced();PhotoAdvanced.Snapshot s=a.snapshot();ok(!s.active);
        for(int i=0;i<256;i++){ok(s.lut[0][i]==i);ok(PhotoAdvanced.tone(gray(i),s)==gray(i));}
        a.set(PhotoAdvanced.SHADOWS,60);s=a.snapshot();ok(PhotoAdvanced.lum(PhotoAdvanced.tone(gray(60),s))>60);ok(PhotoAdvanced.tone(gray(240),s)==gray(240));
        a.reset();a.set(PhotoAdvanced.HIGHLIGHTS,-80);s=a.snapshot();ok(PhotoAdvanced.lum(PhotoAdvanced.tone(gray(200),s))<200);ok(PhotoAdvanced.tone(gray(30),s)==gray(30));
        a.reset();a.point(1,2,200);s=a.snapshot();int p=PhotoAdvanced.tone(0x807f7f7f,s);ok((p>>>24)==128&&((p>>>16)&255)==200&&((p>>>8)&255)==127);
        a.reset();a.set(PhotoAdvanced.VIGNETTE,100);s=a.snapshot();ok(PhotoAdvanced.finish(gray(150),150,150,150,0,0,s)==gray(150));ok(PhotoAdvanced.lum(PhotoAdvanced.finish(gray(150),150,150,150,1,1,s))<100);
        a.reset();a.set(PhotoAdvanced.NOISE,100);s=a.snapshot();ok(PhotoAdvanced.lum(PhotoAdvanced.finish(gray(130),120,120,120,0,0,s))<130);
        a.reset();a.set(PhotoAdvanced.SHARP,100);s=a.snapshot();ok(PhotoAdvanced.lum(PhotoAdvanced.finish(gray(130),120,120,120,0,0,s))>130);
        a.reset();ok(!a.snapshot().active);System.out.println("PhotoAdvancedTest OK");
    }
}
