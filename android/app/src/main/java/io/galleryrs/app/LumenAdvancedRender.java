package io.galleryrs.app;
import android.graphics.Bitmap;
import java.io.IOException;
import java.util.function.BooleanSupplier;

/** In-place tone and spatial passes; retain only a bounded ring of source rows. */
final class LumenAdvancedRender {
    static void check(BooleanSupplier stop)throws IOException{if(Thread.currentThread().isInterrupted()||stop.getAsBoolean())throw new IOException("Cancelled");}
    static void apply(Bitmap bm,PhotoAdvanced.Snapshot s,BooleanSupplier stop)throws IOException{
        if(!s.active)return;
        int w=bm.getWidth(),h=bm.getHeight();
        if(s.tonal){
            int[] row=new int[w];
            for(int y=0;y<h;y++){check(stop);bm.getPixels(row,0,w,0,y,w,1);for(int x=0;x<w;x++)row[x]=PhotoAdvanced.tone(row[x],s);bm.setPixels(row,0,w,0,y,w,1);}
        }
        if(!s.spatial&&s.v[PhotoAdvanced.VIGNETTE]==0)return;
        int radius=Math.max(1,Math.min(10,Math.round(Math.min(w,h)/450f))),far=radius*3,n=2*far+1;
        int[][] rows=new int[n][w];int[] out=new int[w];
        for(int i=0;i<n;i++)bm.getPixels(rows[i],0,w,0,Math.max(0,Math.min(h-1,i-far)),w,1);
        int head=0;
        for(int y=0;y<h;y++){
            check(stop);int[] center=rows[(head+far)%n];
            for(int x=0;x<w;x++){
                int p=center[x],l=PhotoAdvanced.lum(p);
                double a=l,b=l,c=l;
                if(s.spatial){a=average(rows,head,far,w,x,1,p);b=average(rows,head,far,w,x,radius,p);c=average(rows,head,far,w,x,far,p);}
                out[x]=PhotoAdvanced.finish(p,a,b,c,2*(x+.5)/w-1,2*(y+.5)/h-1,s);
            }
            bm.setPixels(out,0,w,0,y,w,1);
            int next=y+far+1;
            if(next<h)bm.getPixels(rows[head],0,w,0,next,w,1);
            else System.arraycopy(rows[(head+n-1)%n],0,rows[head],0,w);
            head=(head+1)%n;
        }
    }
    private static double average(int[][] rows,int head,int far,int w,int x,int rad,int p){
        int sum=0,count=0;
        for(int dy=-1;dy<=1;dy++){int[] row=rows[(head+far+dy*rad)%rows.length];for(int dx=-1;dx<=1;dx++){
            int q=row[Math.max(0,Math.min(w-1,x+dx*rad))];if((q>>>24)!=0){sum+=PhotoAdvanced.lum(q);count++;}
        }}
        return count==0?PhotoAdvanced.lum(p):sum/(double)count;
    }
    static int[][] histogram(Bitmap bm,BooleanSupplier stop)throws IOException{
        int[][] bins=new int[4][256];int w=bm.getWidth(),h=bm.getHeight();int[] row=new int[w];
        for(int y=0;y<h;y++){check(stop);bm.getPixels(row,0,w,0,y,w,1);for(int p:row){if((p>>>24)==0)continue;bins[0][PhotoAdvanced.lum(p)]++;bins[1][(p>>>16)&255]++;bins[2][(p>>>8)&255]++;bins[3][p&255]++;}}
        return bins;
    }
    private LumenAdvancedRender(){}
}
