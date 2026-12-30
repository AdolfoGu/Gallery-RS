package io.galleryrs.app;

/** Deterministic page gesture policy, independent of Android and image decoding. */
final class FluidPaging {
    private FluidPaging(){}
    static boolean horizontal(float dx,float dy,float slop){
        return Math.abs(dx)>slop&&Math.abs(dx)>Math.abs(dy)*1.3f;
    }
    static boolean commit(float dx,float dy,float vx,float width,float slop){
        if(width<=0||!horizontal(dx,dy,slop))return false;
        float threshold=Math.max(slop*3f,width*.16f);
        boolean fling=Math.abs(dx)>slop*2&&Math.abs(vx)>750&&Math.signum(vx)==Math.signum(dx);
        return Math.abs(dx)>threshold||fling;
    }
    static float offset(float dx,float width,boolean available){
        if(width<=0)return 0;
        float bound=available?width:width*.10f;
        return Math.max(-bound,Math.min(bound,available?dx:dx*.18f));
    }
    static float progress(float offset,float distance){
        return distance==0?0:Math.max(0f,Math.min(1f,-offset/distance));
    }
}
