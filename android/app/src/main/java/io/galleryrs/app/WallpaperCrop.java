package io.galleryrs.app;

/** Source-space crop independent of Android; zoom and pan never reveal empty pixels. */
final class WallpaperCrop {
    static final double MAX_ZOOM=5.0;
    private final int width,height;
    private final double baseWidth,baseHeight;
    private double zoom=1,cx,cy;
    WallpaperCrop(int width,int height,int targetWidth,int targetHeight){
        if(width<=0||height<=0||targetWidth<=0||targetHeight<=0)throw new IllegalArgumentException("Invalid dimensions");
        this.width=width;this.height=height;
        double ratio=targetWidth/(double)targetHeight;
        baseWidth=Math.min(width,height*ratio);
        baseHeight=Math.min(height,width/ratio);
        reset();
    }
    double zoom(){return zoom;}
    void reset(){zoom=1;cx=width/2.0;cy=height/2.0;clamp();}
    private void clamp(){
        double hw=baseWidth/(2*zoom),hh=baseHeight/(2*zoom);
        cx=Math.max(hw,Math.min(width-hw,cx));cy=Math.max(hh,Math.min(height-hh,cy));
    }
    void zoomTo(double value,double fx,double fy){
        if(!Double.isFinite(value)||!Double.isFinite(fx)||!Double.isFinite(fy))return;
        fx=Math.max(0,Math.min(1,fx));fy=Math.max(0,Math.min(1,fy));
        double next=Math.max(1,Math.min(MAX_ZOOM,value));
        cx+=(fx-.5)*baseWidth*(1/zoom-1/next);
        cy+=(fy-.5)*baseHeight*(1/zoom-1/next);
        zoom=next;clamp();
    }
    /** Fractions of preview dimensions: move the visible image in the drag direction. */
    void drag(double dx,double dy){
        if(!Double.isFinite(dx)||!Double.isFinite(dy))return;
        cx-=dx*baseWidth/zoom;cy-=dy*baseHeight/zoom;clamp();
    }
    int[] bounds(){int[] result=new int[4];bounds(result);return result;}
    void bounds(int[] result){
        if(result==null||result.length<4)throw new IllegalArgumentException("Invalid crop buffer");
        int w=Math.max(1,Math.min(width,(int)Math.round(baseWidth/zoom)));
        int h=Math.max(1,Math.min(height,(int)Math.round(baseHeight/zoom)));
        int left=Math.max(0,Math.min(width-w,(int)Math.round(cx-w/2.0)));
        int top=Math.max(0,Math.min(height-h,(int)Math.round(cy-h/2.0)));
        result[0]=left;result[1]=top;result[2]=left+w;result[3]=top+h;
    }
}
