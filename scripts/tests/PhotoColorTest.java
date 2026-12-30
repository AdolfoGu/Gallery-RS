package io.galleryrs.app;
public final class PhotoColorTest {
    static void check(boolean x){if(!x)throw new AssertionError("color");}
    static void near(float a,float b){check(Math.abs(a-b)<0.001f);}
    static void neutral(PhotoColor c){float[] m=c.matrix();for(int i=0;i<20;i++)near(m[i],i==0||i==6||i==12||i==18?1:0);}
    public static void main(String[] args){
        PhotoColor c=new PhotoColor();neutral(c);
        c.preset(5);float[] m=c.matrix();near(m[0],m[5]);near(m[1],m[6]);near(m[2],m[7]);
        c.strength(0);neutral(c);c.reset();
        c.set(PhotoColor.BRIGHTNESS,50);near(c.matrix()[4],32);near(c.matrix()[9],32);near(c.matrix()[14],32);
        c.reset();c.set(PhotoColor.WARMTH,100);near(c.matrix()[4],28);near(c.matrix()[14],-28);
        c.reset();c.preset(2);c.set(PhotoColor.CONTRAST,200);check(c.value(PhotoColor.CONTRAST)==100);
        for(int i=0;i<PhotoColor.PRESETS;i++){c.preset(i);for(float x:c.matrix())check(Float.isFinite(x));near(c.matrix()[18],1);}
        c.resetManual();check(c.value(PhotoColor.CONTRAST)==0);c.reset();neutral(c);
        System.out.println("PhotoColorTest OK");
    }
}
