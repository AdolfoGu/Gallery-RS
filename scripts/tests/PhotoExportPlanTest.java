package io.galleryrs.app;
public final class PhotoExportPlanTest {
    static void check(boolean x){if(!x)throw new AssertionError("geometry");}
    public static void main(String[] args){
        PhotoTransform t=new PhotoTransform();double[] full={0,0,1,1};
        PhotoExportPlan p=new PhotoExportPlan(400,300,t.axes(),full);check(p.width==400&&p.height==300);
        t.rotateRight();p=new PhotoExportPlan(400,300,t.axes(),full);check(p.width==300&&p.height==400&&p.matrix[2]==300&&p.matrix[5]==0);
        p=new PhotoExportPlan(400,300,t.axes(),new double[]{.25,.25,.75,.75});check(p.width==150&&p.height==200&&p.matrix[2]==225&&p.matrix[5]==-100);
        t.reset();t.flipHorizontal();p=new PhotoExportPlan(400,300,t.axes(),full);check(p.matrix[0]==-1&&p.matrix[2]==400);
        p=new PhotoExportPlan(400,300,t.axes(),new double[]{.99999,.99999,1,1});check(p.width==1&&p.height==1);
        try{new PhotoExportPlan(1,1,new int[]{1,1,0,1},full);throw new AssertionError("invalid axes");}catch(IllegalArgumentException expected){}
        System.out.println("PhotoExportPlanTest OK");
    }
}
