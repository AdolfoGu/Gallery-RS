package io.galleryrs.app;

final class CropViewportTest {
    private static void near(double a,double b){if(Math.abs(a-b)>1e-8)throw new AssertionError(a+" != "+b);}
    public static void main(String[] args){
        CropViewport v=new CropViewport();
        v.pinch(2,400,300,400,300,1000,800,1000,600);
        near(v.zoom,2);near(v.dx,100);near(v.dy,100);
        v.pinch(1,400,300,420,320,1000,800,1000,600);
        near(v.dx,120);near(v.dy,120);
        v.pan(10000,-10000,1000,800,1000,600);
        near(v.dx,500);near(v.dy,-200);
        v.pinch(.001,500,400,500,400,1000,800,1000,600);
        near(v.zoom,1);near(v.dx,0);near(v.dy,0);
        v.pinch(100,500,400,500,400,1000,800,1000,600);near(v.zoom,5);
        v.pinch(Double.NaN,500,400,500,400,1000,800,1000,600);near(v.zoom,5);
        v.reset();near(v.zoom,1);near(v.dx,0);near(v.dy,0);
        System.out.println("CropViewport: focal pinch, pan, clamping, limits and reset passed");
    }
}
