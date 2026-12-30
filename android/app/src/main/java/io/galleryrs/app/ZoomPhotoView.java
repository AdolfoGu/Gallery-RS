package io.galleryrs.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.AnimatedImageDrawable;
import android.view.View;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.ViewConfiguration;
import android.view.animation.PathInterpolator;
import android.widget.ImageView;

/** Bounded, focal-point image gestures. The timeline has its own independent gesture engine. */
final class ZoomPhotoView extends ImageView {
    interface PageListener { void onPage(int direction); }
    private static final float MAX_ZOOM=5f;
    private final Matrix matrix=new Matrix();
    private final ScaleGestureDetector pinch;
    private final GestureDetector taps;
    private final int slop;
    private final PathInterpolator easing=new PathInterpolator(0.2f,0f,0f,1f);
    private float fit=1f,zoom=1f,x=0f,y=0f,downX,downY;
    private boolean multi,startedZoomed,doubleTap;
    private ValueAnimator zoomAnimator,pageAnimator;
    private ImageView outgoing;
    private boolean pageLoading;
    private boolean animationWanted;
    private PageListener pageListener;
    private Runnable infoListener;
    void setInfoListener(Runnable listener){infoListener=listener;}
    ZoomPhotoView(Context context){
        super(context);
        setScaleType(ScaleType.MATRIX);setClickable(true);
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
        pinch=new ScaleGestureDetector(context,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScaleBegin(ScaleGestureDetector detector){cancelZoom();return getDrawable()!=null;}
            @Override public boolean onScale(ScaleGestureDetector detector){
                float factor=detector.getScaleFactor();
                if(Float.isNaN(factor)||Float.isInfinite(factor)||factor<=0f)return false;
                scaleTo(zoom*factor,detector.getFocusX(),detector.getFocusY());return true;
            }
        });
        pinch.setQuickScaleEnabled(false);pinch.setStylusScaleEnabled(false);
        taps=new GestureDetector(context,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(MotionEvent e){return true;}
            @Override public boolean onSingleTapConfirmed(MotionEvent e){return performClick();}
            @Override public boolean onDoubleTap(MotionEvent e){
                doubleTap=true;if(getDrawable()!=null)animateZoom(zoom>1.01f?1f:2.5f,e.getX(),e.getY());return true;
            }
            @Override public boolean onScroll(MotionEvent start,MotionEvent end,float dx,float dy){
                if(!multi&&!doubleTap&&zoom>1.001f){x-=dx;y-=dy;apply();}return true;
            }
        });
    }
    void setPageListener(PageListener listener){pageListener=listener;}
    void setOutgoingView(ImageView view){outgoing=view;}
    void setPageLoading(boolean value){pageLoading=value;}
    boolean isPageAnimating(){return pageAnimator!=null&&pageAnimator.isRunning();}
    boolean hasAnimation(){return getDrawable() instanceof AnimatedImageDrawable;}
    boolean isAnimationRunning(){return hasAnimation()&&((AnimatedImageDrawable)getDrawable()).isRunning();}
    private void stopAnimation(){if(hasAnimation())((AnimatedImageDrawable)getDrawable()).stop();}
    private void startAnimationIfReady(){if(animationWanted&&hasAnimation()&&isAttachedToWindow()&&getWindowVisibility()==View.VISIBLE&&!isPageAnimating())((AnimatedImageDrawable)getDrawable()).start();}
    void suspendForShare(){animationWanted=false;stopAnimation();cancelZoom();cancelPage();}
    void toggleAnimation(){if(!hasAnimation())return;animationWanted=!animationWanted;if(animationWanted)startAnimationIfReady();else stopAnimation();}
    @Override public boolean performClick(){super.performClick();return true;}
    private void cancelZoom(){if(zoomAnimator!=null){zoomAnimator.cancel();zoomAnimator=null;}}
    private void finishPage(){
        setTranslationX(0f);setAlpha(1f);
        if(outgoing!=null){if(outgoing.getDrawable() instanceof AnimatedImageDrawable)((AnimatedImageDrawable)outgoing.getDrawable()).stop();outgoing.setTranslationX(0f);outgoing.setVisibility(View.GONE);outgoing.setImageDrawable(null);}
    }
    private void cancelPage(){
        if(pageAnimator!=null){ValueAnimator old=pageAnimator;pageAnimator=null;old.cancel();}
        finishPage();
    }
    void clearPhoto(){
        animationWanted=false;stopAnimation();cancelZoom();cancelPage();animate().cancel();setAlpha(1f);setImageDrawable(null);pageLoading=false;
        zoom=1f;fit=1f;x=0f;y=0f;matrix.reset();setImageMatrix(matrix);
    }
    void showMedia(Drawable drawable,int direction){
        cancelZoom();animationWanted=false;stopAnimation();cancelPage();animate().cancel();
        Drawable old=getDrawable();
        Matrix oldMatrix=new Matrix(getImageMatrix());
        boolean slide=direction!=0&&outgoing!=null&&old!=null&&getWidth()>0&&ValueAnimator.areAnimatorsEnabled();
        // Detach from this ImageView before transferring the stopped drawable to the outgoing view.
        setImageDrawable(drawable);resetFit();animationWanted=hasAnimation();
        if(!slide){
            if(direction==0&&old==null&&getWidth()>0&&ValueAnimator.areAnimatorsEnabled()){
                setAlpha(0f);animate().alpha(1f).setDuration(180).setInterpolator(easing).start();
            }
            startAnimationIfReady();return;
        }
        outgoing.setImageDrawable(old);outgoing.setImageMatrix(oldMatrix);outgoing.setVisibility(View.VISIBLE);
        float distance=getWidth()*direction;
        setTranslationX(distance);outgoing.setTranslationX(0f);
        ValueAnimator motion=ValueAnimator.ofFloat(0f,1f);pageAnimator=motion;
        motion.setDuration(260);motion.setInterpolator(easing);
        motion.addUpdateListener(a->{float progress=(float)a.getAnimatedValue();setTranslationX(distance*(1f-progress));outgoing.setTranslationX(-distance*progress);});
        motion.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator animation){if(pageAnimator==motion){pageAnimator=null;finishPage();startAnimationIfReady();}}
        });
        motion.start();
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();startAnimationIfReady();}
    @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);if(visibility==View.VISIBLE)startAnimationIfReady();else stopAnimation();}
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);cancelPage();resetFit();startAnimationIfReady();}
    private void resetFit(){
        cancelZoom();Drawable d=getDrawable();
        if(d==null||getWidth()<=0||getHeight()<=0)return;
        fit=Math.min(getWidth()/(float)Math.max(1,d.getIntrinsicWidth()),getHeight()/(float)Math.max(1,d.getIntrinsicHeight()));
        zoom=1f;x=0f;y=0f;apply();
    }
    private void scaleTo(float value,float fx,float fy){
        if(getDrawable()==null)return;
        float next=Math.max(1f,Math.min(MAX_ZOOM,value));
        float ratio=next/zoom;x=fx-(fx-x)*ratio;y=fy-(fy-y)*ratio;zoom=next;apply();
    }
    private void apply(){
        Drawable d=getDrawable();if(d==null)return;
        float scale=fit*zoom,w=d.getIntrinsicWidth()*scale,h=d.getIntrinsicHeight()*scale;
        x=w<=getWidth()?(getWidth()-w)/2f:Math.max(getWidth()-w,Math.min(0f,x));
        y=h<=getHeight()?(getHeight()-h)/2f:Math.max(getHeight()-h,Math.min(0f,y));
        matrix.setScale(scale,scale);matrix.postTranslate(x,y);setImageMatrix(matrix);
    }
    private void animateZoom(float target,float fx,float fy){
        cancelZoom();
        if(!ValueAnimator.areAnimatorsEnabled()){scaleTo(target,fx,fy);return;}
        zoomAnimator=ValueAnimator.ofFloat(zoom,target);zoomAnimator.setDuration(220);zoomAnimator.setInterpolator(easing);
        zoomAnimator.addUpdateListener(a->scaleTo((float)a.getAnimatedValue(),fx,fy));zoomAnimator.start();
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(pageLoading||isPageAnimating())return true;
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            multi=false;doubleTap=false;cancelZoom();downX=e.getX();downY=e.getY();startedZoomed=zoom>1.001f;
        }
        if(e.getPointerCount()>1&&!multi){
            multi=true;MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);taps.onTouchEvent(cancel);cancel.recycle();
        }
        pinch.onTouchEvent(e);
        if(!multi)taps.onTouchEvent(e);
        if(action==MotionEvent.ACTION_UP&&!multi&&!doubleTap&&!startedZoomed&&zoom<=1.001f){
            float dx=e.getX()-downX,dy=e.getY()-downY;
            float threshold=Math.max(slop*3f,getWidth()*0.12f);
            if(Math.abs(dx)>threshold&&Math.abs(dx)>Math.abs(dy)*1.5f&&pageListener!=null)pageListener.onPage(dx<0?1:-1);
            else if(dy<-Math.max(slop*3f,getHeight()*0.10f)&&-dy>Math.abs(dx)*1.5f&&infoListener!=null)infoListener.run();
        }
        return true;
    }
    @Override protected void onDetachedFromWindow(){stopAnimation();cancelZoom();cancelPage();animate().cancel();super.onDetachedFromWindow();}
}
