package io.galleryrs.app;

import java.util.Arrays;

public final class WallpaperCropTest {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static void same(int[] actual,int... expected){check(Arrays.equals(actual,expected),Arrays.toString(actual)+" != "+Arrays.toString(expected));}
    public static void main(String[] args){
        WallpaperCrop crop=new WallpaperCrop(4000,2000,1000,2000);
        same(crop.bounds(),1500,0,2500,2000);
        crop.zoomTo(2,.5,.5);same(crop.bounds(),1750,500,2250,1500);
        crop.drag(100,100);same(crop.bounds(),0,0,500,1000);
        crop.drag(-100,-100);same(crop.bounds(),3500,1000,4000,2000);
        crop.reset();same(crop.bounds(),1500,0,2500,2000);
        crop.zoomTo(2,0,0);same(crop.bounds(),1500,0,2000,1000);
        crop.zoomTo(100,1,1);check(crop.zoom()==5,"max zoom");
        crop.zoomTo(-1,.5,.5);check(crop.zoom()==1,"min zoom");
        crop.zoomTo(Double.NaN,.5,.5);check(crop.zoom()==1,"invalid zoom");
        WallpaperCrop portrait=new WallpaperCrop(1000,3000,2000,1000);
        same(portrait.bounds(),0,1250,1000,1750);
        WallpaperCrop tiny=new WallpaperCrop(1,1,1080,2400);
        tiny.zoomTo(5,.5,.5);tiny.drag(9,-9);same(tiny.bounds(),0,0,1,1);
        for(int n=1;n<=500;n++){
            WallpaperCrop sample=new WallpaperCrop(n,n+9,1080,2400);
            sample.zoomTo(n%7,.1,.9);sample.drag(n%2==0?10:-10,10);
            int[] buffer=new int[4];sample.bounds(buffer);same(buffer,sample.bounds());
            sample.drag(.05,-.05);sample.bounds(buffer);same(buffer,sample.bounds());
            int[] b=sample.bounds();check(b[0]>=0&&b[1]>=0&&b[2]<=n&&b[3]<=n+9&&b[2]>b[0]&&b[3]>b[1],"bounded crop");
        }
        try{crop.bounds(new int[3]);throw new AssertionError("short buffer accepted");}catch(IllegalArgumentException expected){}
        System.out.println("WallpaperCropTest passed");
    }
}
