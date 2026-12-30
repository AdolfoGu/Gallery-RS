package io.galleryrs.app;
final class PhotoExportPlan {
    final int width,height;
    final float[] matrix;
    PhotoExportPlan(int w,int h,int[] axes,double[] crop){
        if(w<=0||h<=0||axes.length!=4||crop.length!=4)throw new IllegalArgumentException("Invalid geometry");
        int a=axes[0],b=axes[1],c=axes[2],d=axes[3];
        if(Math.abs(a)+Math.abs(b)!=1||Math.abs(c)+Math.abs(d)!=1||Math.abs(a)+Math.abs(c)!=1||Math.abs(b)+Math.abs(d)!=1)throw new IllegalArgumentException("Invalid axes");
        for(double v:crop)if(!Double.isFinite(v)||v< -1e-8||v>1+1e-8)throw new IllegalArgumentException("Invalid crop");
        if(crop[0]>=crop[2]||crop[1]>=crop[3])throw new IllegalArgumentException("Empty crop");
        int ow=Math.abs(a)*w+Math.abs(b)*h,oh=Math.abs(c)*w+Math.abs(d)*h;
        int left=edge(crop[0],ow,ow-1),top=edge(crop[1],oh,oh-1);
        int right=Math.max(left+1,edge(crop[2],ow,ow)),bottom=Math.max(top+1,edge(crop[3],oh,oh));
        width=right-left;height=bottom-top;
        matrix=new float[]{a,b,-(Math.min(0,a*w)+Math.min(0,b*h))-left,c,d,-(Math.min(0,c*w)+Math.min(0,d*h))-top,0,0,1};
    }
    private static int edge(double f,int size,int max){return (int)Math.max(0,Math.min(max,Math.round(f*size)));}
}
