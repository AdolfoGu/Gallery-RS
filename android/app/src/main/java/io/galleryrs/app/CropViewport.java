package io.galleryrs.app;

/** Viewport-only zoom. Crop coordinates stay in normalized image space. */
final class CropViewport {
    double zoom=1,dx,dy;
    void reset(){zoom=1;dx=dy=0;}
    void clamp(double viewW,double viewH,double imageW,double imageH){
        double x=Math.max(0,(imageW*zoom-viewW)/2),y=Math.max(0,(imageH*zoom-viewH)/2);
        dx=Math.max(-x,Math.min(x,dx));dy=Math.max(-y,Math.min(y,dy));
    }
    void pan(double x,double y,double vw,double vh,double iw,double ih){
        if(!Double.isFinite(x)||!Double.isFinite(y))return;
        dx+=x;dy+=y;clamp(vw,vh,iw,ih);
    }
    void pinch(double factor,double oldX,double oldY,double newX,double newY,double vw,double vh,double iw,double ih){
        if(!Double.isFinite(factor)||factor<=0||!Double.isFinite(oldX)||!Double.isFinite(oldY)||!Double.isFinite(newX)||!Double.isFinite(newY))return;
        double next=Math.max(1,Math.min(5,zoom*factor)),ratio=next/zoom;
        dx=newX-vw/2-(oldX-vw/2-dx)*ratio;
        dy=newY-vh/2-(oldY-vh/2-dy)*ratio;
        zoom=next;clamp(vw,vh,iw,ih);
    }
}
