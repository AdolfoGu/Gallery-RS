package io.galleryrs.app;

public final class PhotoCropTest {
    static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    static void near(double a,double b){check(Math.abs(a-b)<1e-8,"expected "+b+" actual "+a);}
    static void valid(PhotoCrop c){double[] q=c.rect();check(q[0]>=-1e-9&&q[1]>=-1e-9&&q[2]<=1+1e-9&&q[3]<=1+1e-9&&q[2]>q[0]&&q[3]>q[1],"valid crop bounds");}
    static void aspect(PhotoCrop c,int w,int h,double expected){double[] q=c.rect();near((q[2]-q[0])*w/((q[3]-q[1])*h),expected);}
    public static void main(String[] args){
        PhotoCrop c=new PhotoCrop();check(c.full(),"initial");c.choose(PhotoCrop.SQUARE,400,300);aspect(c,400,300,1);
        double[] start=c.rect();c.resize(start,0,0.4,0.3,400,300);valid(c);aspect(c,400,300,1);
        c.move(c.rect(),10,-10);valid(c);aspect(c,400,300,1);
        double[] old=c.rect();c.rotateRight();valid(c);aspect(c,300,400,1);c.rotateLeft();for(int i=0;i<4;i++)near(c.rect()[i],old[i]);
        c.flipHorizontal();c.flipHorizontal();c.flipVertical();c.flipVertical();for(int i=0;i<4;i++)near(c.rect()[i],old[i]);
        c.reset();c.choose(PhotoCrop.LANDSCAPE_16_9,400,300);aspect(c,400,300,16.0/9);
        c.rotateRight();check(c.mode()==PhotoCrop.PORTRAIT_9_16,"rotated ratio");aspect(c,300,400,9.0/16);
        c.reset();c.choose(PhotoCrop.ORIGINAL,400,300);aspect(c,400,300,4.0/3);
        c.reset();c.resize(c.rect(),0,0.2,0.3,400,300);valid(c);near(c.rect()[0],0.2);near(c.rect()[1],0.3);
        c.resize(c.rect(),2,-10,-10,400,300);valid(c);
        for(int mode=1;mode<=6;mode++)for(int corner=0;corner<4;corner++){
            c.reset();c.choose(mode,1920,1080);double[] q=c.rect();
            c.resize(q,corner,corner%2==0?-2:2,corner<2?-2:2,1920,1080);valid(c);
        }
        PhotoCrop reuse=new PhotoCrop();double[] buffer=new double[4];
        reuse.choose(PhotoCrop.SQUARE,400,300);reuse.rotateRight();reuse.rectInto(buffer);
        if(!java.util.Arrays.equals(buffer,reuse.rect()))throw new AssertionError("rectInto");
        c.reset();c.choose(PhotoCrop.SQUARE,400,300);
        for(int i=0;i<30;i++){c.scaleCentered(.9,400,300);valid(c);aspect(c,400,300,1);}
        for(int i=0;i<50;i++){c.scaleCentered(1/.9,400,300);valid(c);aspect(c,400,300,1);}
        c.move(c.rect(),.03,-.03);valid(c);aspect(c,400,300,1);
        c.reset();c.scaleCentered(.9,400,300);near(c.rect()[0],.05);near(c.rect()[2],.95);
        c.reset();check(c.full()&&c.mode()==PhotoCrop.FREE,"reset");System.out.println("PhotoCropTest OK");
    }
}
