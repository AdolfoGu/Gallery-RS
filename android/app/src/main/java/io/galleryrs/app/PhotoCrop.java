package io.galleryrs.app;

/** Crop rectangle in normalized coordinates of the oriented image. No pixel allocation. */
final class PhotoCrop {
    static final int FREE=0,ORIGINAL=1,SQUARE=2,LANDSCAPE_4_3=3,PORTRAIT_3_4=4,LANDSCAPE_16_9=5,PORTRAIT_9_16=6;
    private double l=0,t=0,r=1,b=1;
    private int mode=FREE;
    double[] rect(){double[] out=new double[4];rectInto(out);return out;}
    void rectInto(double[] out){if(out==null||out.length!=4)throw new IllegalArgumentException("Crop buffer");out[0]=l;out[1]=t;out[2]=r;out[3]=b;}
    int mode(){return mode;}
    boolean full(){return l==0&&t==0&&r==1&&b==1;}
    void reset(){l=t=0;r=b=1;mode=FREE;}
    private static double clamp(double v,double min,double max){return Math.max(min,Math.min(max,v));}
    private static double ratio(int mode,int w,int h){
        switch(mode){
            case ORIGINAL:return w/(double)h;
            case SQUARE:return 1;
            case LANDSCAPE_4_3:return 4.0/3;
            case PORTRAIT_3_4:return 3.0/4;
            case LANDSCAPE_16_9:return 16.0/9;
            case PORTRAIT_9_16:return 9.0/16;
            default:return 0;
        }
    }
    void choose(int next,int w,int h){
        if(next<FREE||next>PORTRAIT_9_16||w<=0||h<=0)throw new IllegalArgumentException("Invalid crop");
        mode=next;if(next==FREE)return;
        double q=ratio(mode,w,h)*h/w;
        double nw=Math.min(r-l,(b-t)*q),nh=nw/q;
        double x=(l+r)/2,y=(t+b)/2;
        l=x-nw/2;r=x+nw/2;t=y-nh/2;b=y+nh/2;
    }
    void move(double[] start,double dx,double dy){
        double x=clamp(dx,-start[0],1-start[2]),y=clamp(dy,-start[1],1-start[3]);
        l=start[0]+x;r=start[2]+x;t=start[1]+y;b=start[3]+y;
    }
    /** corner: 0 top-left, 1 top-right, 2 bottom-right, 3 bottom-left. */
    void resize(double[] start,int corner,double x,double y,int w,int h){
        boolean left=corner==0||corner==3,top=corner==0||corner==1;
        double ax=left?start[2]:start[0],ay=top?start[3]:start[1];
        double maxW=left?ax:1-ax,maxH=top?ay:1-ay;
        double dw=left?ax-x:x-ax,dh=top?ay-y:y-ay;
        double q=ratio(mode,w,h)*h/w;
        if(q>0){
            double max=Math.min(maxW,maxH*q);
            // Project drag onto the ratio-constrained diagonal in image pixel coordinates.
            double k=q*w;
            double candidate=(dw*w*k+dh*h*h)/(k*k+(double)h*h);
            double min=Math.min(max,Math.max(1.0/w,q/h)*2);
            dw=clamp(candidate*q,min,max);dh=dw/q;
        }else{
            dw=clamp(dw,Math.min(maxW,2.0/w),maxW);
            dh=clamp(dh,Math.min(maxH,2.0/h),maxH);
        }
        l=left?ax-dw:ax;r=left?ax:ax+dw;t=top?ay-dh:ay;b=top?ay:ay+dh;
        l=clamp(l,0,1);r=clamp(r,0,1);t=clamp(t,0,1);b=clamp(b,0,1);
    }
    /** Center scaling preserves the current aspect ratio and normalized bounds. */
    void scaleCentered(double factor,int w,int h){
        if(!Double.isFinite(factor)||factor<=0||w<=0||h<=0)throw new IllegalArgumentException("Invalid scale");
        double width=r-l,height=b-t,cx=(l+r)/2,cy=(t+b)/2;
        if(width<=0||height<=0)return;
        double maximum=Math.min(2*Math.min(cx,1-cx)/width,2*Math.min(cy,1-cy)/height);
        double minimum=Math.min(maximum,Math.max(2.0/(w*width),2.0/(h*height)));
        double scale=clamp(factor,minimum,maximum);
        double hw=width*scale/2,hh=height*scale/2;
        l=clamp(cx-hw,0,1);r=clamp(cx+hw,0,1);t=clamp(cy-hh,0,1);b=clamp(cy+hh,0,1);
    }
    private void swapAspect(){
        if(mode==LANDSCAPE_4_3)mode=PORTRAIT_3_4;else if(mode==PORTRAIT_3_4)mode=LANDSCAPE_4_3;
        else if(mode==LANDSCAPE_16_9)mode=PORTRAIT_9_16;else if(mode==PORTRAIT_9_16)mode=LANDSCAPE_16_9;
    }
    void rotateRight(){double nl=1-b,nt=l,nr=1-t,nb=r;l=nl;t=nt;r=nr;b=nb;swapAspect();}
    void rotateLeft(){double nl=t,nt=1-r,nr=b,nb=1-l;l=nl;t=nt;r=nr;b=nb;swapAspect();}
    void flipHorizontal(){double nl=1-r;r=1-l;l=nl;}
    void flipVertical(){double nt=1-b;b=1-t;t=nt;}
}
