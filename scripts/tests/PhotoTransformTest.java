package io.galleryrs.app;

import java.util.Arrays;
public final class PhotoTransformTest {
    static void check(boolean yes,String msg){if(!yes)throw new AssertionError(msg);}
    static void axes(PhotoTransform t,int... expected){check(Arrays.equals(t.axes(),expected),"axes: "+Arrays.toString(t.axes()));}
    static void fit(PhotoTransform t,int w,int h,int vw,int vh){
        float[] m=t.fit(w,h,vw,vh);
        float minX=Float.POSITIVE_INFINITY,minY=minX,maxX=Float.NEGATIVE_INFINITY,maxY=maxX;
        for(int x:new int[]{0,w})for(int y:new int[]{0,h}){
            float xx=m[0]*x+m[1]*y+m[2],yy=m[3]*x+m[4]*y+m[5];
            minX=Math.min(minX,xx);minY=Math.min(minY,yy);maxX=Math.max(maxX,xx);maxY=Math.max(maxY,yy);
        }
        check(minX>=-0.01f&&minY>=-0.01f&&maxX<=vw+0.01f&&maxY<=vh+0.01f,"inside bounds");
        check(Math.abs(minX+maxX-vw)<0.01f&&Math.abs(minY+maxY-vh)<0.01f,"centered");
        check(Math.abs(maxX-minX-vw)<0.01f||Math.abs(maxY-minY-vh)<0.01f,"fit");
    }
    public static void main(String[] args){
        PhotoTransform t=new PhotoTransform();check(t.identity(),"initial");
        t.rotateRight();axes(t,0,-1,1,0);check(t.width(300,200)==200&&t.height(300,200)==300,"swap dimensions");
        t.rotateLeft();check(t.identity(),"inverse");
        t.flipHorizontal();axes(t,-1,0,0,1);t.flipHorizontal();check(t.identity(),"horizontal inverse");
        t.flipVertical();axes(t,1,0,0,-1);t.flipVertical();check(t.identity(),"vertical inverse");
        for(int i=0;i<4;i++){fit(t,300,200,400,600);fit(t,200,300,600,400);t.flipHorizontal();fit(t,300,200,400,600);t.flipHorizontal();t.rotateRight();}
        check(t.identity(),"full rotation");t.rotateRight();t.flipHorizontal();axes(t,0,1,1,0);
        t.reset();check(t.identity(),"reset");
        try{t.fit(0,2,3,4);throw new AssertionError("invalid bounds");}catch(IllegalArgumentException expected){}
        PhotoTransform reuse=new PhotoTransform();float[] buffer=new float[9];
        for(int i=0;i<4;i++){reuse.rotateRight();reuse.flipHorizontal();reuse.fitInto(400,300,320,240,buffer);
            if(!java.util.Arrays.equals(buffer,reuse.fit(400,300,320,240)))throw new AssertionError("fitInto");}
        System.out.println("PhotoTransformTest OK");
    }
}
