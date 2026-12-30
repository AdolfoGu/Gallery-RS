package io.galleryrs.app;
import android.content.Context;
import android.graphics.*;
import android.view.View;
final class LumenHistogramView extends View {
    private int[][] bins;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    LumenHistogramView(Context c){super(c);setContentDescription(c.getString(R.string.lumen_adv_histogram));}
    void setBins(int[][] b){bins=b;invalidate();}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);c.drawColor(0xff1b1f27);if(bins==null)return;
        float w=getWidth(),h=getHeight();p.setColor(0xff353b46);p.setStrokeWidth(1);
        for(int i=1;i<4;i++)c.drawLine(w*i/4,0,w*i/4,h,p);
        int max=1;for(int[] row:bins)for(int v:row)max=Math.max(max,v);
        int[] colors={0xffdce3ef,0xcfff6262,0xcf68e494,0xcf6c9eff};
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);
        for(int channel=0;channel<4;channel++){
            Path path=new Path();for(int i=0;i<256;i++){float x=w*i/255,y=h-2-(h-4)*bins[channel][i]/max;if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}
            p.setColor(colors[channel]);c.drawPath(path,p);
        }
        p.setStyle(Paint.Style.FILL);
    }
}
