package io.galleryrs.app;

/** Exact orthogonal transforms of a photo in displayed coordinates; no pixel mutation. */
final class PhotoTransform {
    private int a=1,b=0,c=0,d=1;
    void reset(){a=1;b=0;c=0;d=1;}
    private void compose(int e,int f,int g,int h){
        int na=e*a+f*c,nb=e*b+f*d,nc=g*a+h*c,nd=g*b+h*d;
        a=na;b=nb;c=nc;d=nd;
    }
    void rotateRight(){compose(0,-1,1,0);}
    void rotateLeft(){compose(0,1,-1,0);}
    void flipHorizontal(){compose(-1,0,0,1);}
    void flipVertical(){compose(1,0,0,-1);}
    int width(int w,int h){return Math.abs(a)*w+Math.abs(b)*h;}
    int height(int w,int h){return Math.abs(c)*w+Math.abs(d)*h;}
    int[] axes(){return new int[]{a,b,c,d};}
    boolean identity(){return a==1&&b==0&&c==0&&d==1;}
    float[] fit(int w,int h,int viewportW,int viewportH){
        if(w<=0||h<=0||viewportW<=0||viewportH<=0)throw new IllegalArgumentException("Invalid image bounds");
        float scale=Math.min(viewportW/(float)width(w,h),viewportH/(float)height(w,h));
        float x=viewportW/2f-scale*(a*w/2f+b*h/2f);
        float y=viewportH/2f-scale*(c*w/2f+d*h/2f);
        return new float[]{scale*a,scale*b,x,scale*c,scale*d,y,0,0,1};
    }
}
