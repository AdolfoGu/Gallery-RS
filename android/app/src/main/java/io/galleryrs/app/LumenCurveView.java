package io.galleryrs.app;
import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import java.util.function.BooleanSupplier;
final class LumenCurveView extends View {
    private final PhotoAdvanced state;private final Runnable changed;private final BooleanSupplier allowed;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final int[] COLORS={0xffeef1f8,0xffff7474,0xff75e7a3,0xff87aaff};
    private int channel,index=-1;
    LumenCurveView(Context c,PhotoAdvanced state,BooleanSupplier allowed,Runnable changed){super(c);this.state=state;this.allowed=allowed;this.changed=changed;setContentDescription(c.getString(R.string.lumen_adv_curves));}
    void channel(int v){channel=v;invalidate();}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float pad=LumenUi.dp(getContext(),12),w=getWidth()-2*pad,h=getHeight()-2*pad;if(w<=0||h<=0)return;
        c.drawColor(0xff1b1f27);p.setColor(0xff353b46);p.setStrokeWidth(1);
        for(int i=0;i<5;i++){float x=pad+w*i/4,y=pad+h*i/4;c.drawLine(x,pad,x,pad+h,p);c.drawLine(pad,y,pad+w,y,p);}
        p.setColor(COLORS[channel]);p.setStrokeWidth(3);
        for(int i=0;i<4;i++)c.drawLine(pad+w*(i*255/4)/255f,pad+h*(1-state.point(channel,i)/255f),pad+w*((i+1)*255/4)/255f,pad+h*(1-state.point(channel,i+1)/255f),p);
        for(int i=0;i<5;i++)c.drawCircle(pad+w*(i*255/4)/255f,pad+h*(1-state.point(channel,i)/255f),LumenUi.dp(getContext(),5),p);
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(!allowed.getAsBoolean())return false;
        float pad=LumenUi.dp(getContext(),12),w=getWidth()-2*pad,h=getHeight()-2*pad;if(w<=0||h<=0)return false;
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){index=Math.max(0,Math.min(4,Math.round((e.getX()-pad)*4/w)));if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);}
        else if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP){if(action==MotionEvent.ACTION_UP)performClick();index=-1;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);return true;}
        if(index>=0&&(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_MOVE)){state.point(channel,index,Math.round(255*(1-(e.getY()-pad)/h)));changed.run();invalidate();}
        return true;
    }
    @Override public boolean performClick(){super.performClick();return true;}
}
