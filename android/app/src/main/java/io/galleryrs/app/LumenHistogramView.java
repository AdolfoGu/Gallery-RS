package io.galleryrs.app;
import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Bounded four-channel histogram using the editor's dark media palette. */
final class LumenHistogramView extends View {
    private static final int[] COLORS={0xffeef1f8,0xeaff7777,0xea80e6a2,0xea88b8ff};
    private final LumenPalette palette=LumenPalette.resolve("dark",true);
    private final Path path=new Path();private final RectF chart=new RectF();
    private int[][] bins;private int maximum=1;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    LumenHistogramView(Context c){super(c);setContentDescription(c.getString(R.string.lumen_adv_histogram));}
    void setBins(int[][] b){bins=b;maximum=1;if(b!=null)for(int[] row:b)for(int v:row)maximum=Math.max(maximum,v);invalidate();}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float pad=LumenUi.dp(getContext(),8),radius=LumenUi.dp(getContext(),12);
        chart.set(pad,pad,getWidth()-pad,getHeight()-pad);if(chart.isEmpty())return;
        p.setStyle(Paint.Style.FILL);p.setColor(palette.background);c.drawRoundRect(0,0,getWidth(),getHeight(),radius,radius,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(LumenUi.dp(getContext(),1));p.setColor(palette.controlOutline);
        c.drawRoundRect(1,1,getWidth()-1,getHeight()-1,radius,radius,p);
        p.setColor(palette.outline);
        for(int i=1;i<4;i++){float x=chart.left+chart.width()*i/4;c.drawLine(x,chart.top,x,chart.bottom,p);}
        c.drawLine(chart.left,chart.bottom,chart.right,chart.bottom,p);
        if(bins==null||bins.length<4)return;
        p.setStrokeWidth(Math.max(1,LumenUi.dp(getContext(),1.25f)));
        int saved=c.save();c.clipRect(chart);
        for(int channel=0;channel<4;channel++){
            if(bins[channel]==null||bins[channel].length<256)continue;
            path.rewind();for(int i=0;i<256;i++){float x=chart.left+chart.width()*i/255f,y=chart.bottom-chart.height()*bins[channel][i]/maximum;if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}
            p.setColor(COLORS[channel]);c.drawPath(path,p);
        }
        c.restoreToCount(saved);p.setStyle(Paint.Style.FILL);
    }
}
