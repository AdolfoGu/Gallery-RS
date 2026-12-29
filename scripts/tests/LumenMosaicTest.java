package io.galleryrs.app;

public class LumenMosaicTest {
    public static void main(String[] args) {
        int cases=0;
        for(int count=0;count<=128;count++) for(int density=2;density<=6;density++)
        for(boolean landscape:new boolean[]{false,true}) for(boolean grouped:new boolean[]{false,true})
        for(boolean hero:new boolean[]{false,true}) for(int width:new int[]{240,360,393,720,1080}) {
            int cursor=0;
            for(LumenMosaic.Row row:LumenMosaic.build(count,density,landscape,grouped,hero&&grouped,i->"month-"+(i/17),m->m,i->true)) {
                if(row.count==0) continue;
                if(row.start!=cursor) throw new AssertionError("duplicate or gap: "+cursor);
                int[][] bounds=new int[row.count][];
                for(int i=0;i<row.count;i++) {
                    int[] b=bounds[i]=LumenMosaic.bounds(row,i,width,3,220);
                    if(b[0]<0||b[1]<0||b[2]>width||b[2]<=b[0]||b[3]<=b[1]) throw new AssertionError("invalid bounds");
                    for(int k=0;k<i;k++) {int[] p=bounds[k];if(Math.max(p[0],b[0])<Math.min(p[2],b[2])&&Math.max(p[1],b[1])<Math.min(p[3],b[3]))throw new AssertionError("overlap");}
                }
                cursor+=row.count;
            }
            if(cursor!=count)throw new AssertionError("missing items");
            cases++;
        }
        System.out.println("PASS: "+cases+" layout combinations, complete order and non-overlapping bounds");
    }
}
