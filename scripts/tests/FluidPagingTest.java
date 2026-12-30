package io.galleryrs.app;

final class FluidPagingTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    private static void near(float a,float b){if(Math.abs(a-b)>.0001f)throw new AssertionError(a+" != "+b);}
    public static void main(String[] args){
        check(FluidPaging.commit(-210,15,-100,1000,8));
        check(FluidPaging.commit(30,2,1000,1000,8));
        check(!FluidPaging.commit(30,2,-1000,1000,8));
        check(!FluidPaging.commit(210,190,1000,1000,8));
        check(!FluidPaging.commit(20,0,0,1000,8));
        check(!FluidPaging.commit(200,0,0,0,8));
        near(FluidPaging.offset(-1500,1000,true),-1000);
        near(FluidPaging.offset(700,1000,false),100);
        near(FluidPaging.offset(-100,1000,false),-18);
        near(FluidPaging.progress(-350,1000),.35f);
        near(FluidPaging.progress(350,-1000),.35f);
        near(FluidPaging.progress(350,1000),0);
        near(FluidPaging.progress(-2000,1000),1);
        System.out.println("FluidPaging: direction, velocity, threshold, edge resistance and continuous settle passed");
    }
}
