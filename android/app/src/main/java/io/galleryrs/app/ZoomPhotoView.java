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
    interface Neighbors { Bitmap preview(int direction); boolean exists(int direction); }
    private static final float MAX_ZOOM=5f;
    private final Matrix matrix=new Matrix();
    private final Matrix neighborMatrix=new Matrix();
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
    private Neighbors neighbors;
    private android.view.VelocityTracker velocity;
    private float dragOffset;
    private boolean dragging;
    void setNeighbors(Neighbors n){neighbors=n;}
    ZoomPhotoView(Context context){
        super(context);
        setScaleType(ScaleType.MATRIX);setClickable(true);setFocusable(true);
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
            @Override public boolean onSingleTapConfirmed(MotionEvent e){return canNavigate()&&performClick();}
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
    boolean isAtFit(){return zoom<=1.001f&&Math.abs(dragOffset)<.5f;}
    boolean isPageAnimating(){return pageAnimator!=null&&pageAnimator.isRunning();}
    boolean hasAnimation(){return getDrawable() instanceof AnimatedImageDrawable;}
    boolean isAnimationRunning(){return hasAnimation()&&((AnimatedImageDrawable)getDrawable()).isRunning();}
    private void stopAnimation(){if(hasAnimation())((AnimatedImageDrawable)getDrawable()).stop();}
    private void startAnimationIfReady(){if(animationWanted&&hasAnimation()&&isAttachedToWindow()&&getWindowVisibility()==View.VISIBLE&&!isPageAnimating())((AnimatedImageDrawable)getDrawable()).start();}
    void suspendForShare(){animationWanted=false;stopAnimation();cancelZoom();cancelPage();}
    void toggleAnimation(){if(!hasAnimation())return;animationWanted=!animationWanted;if(animationWanted)startAnimationIfReady();else stopAnimation();}
    @Override public boolean performClick(){super.performClick();return true;}
    private boolean canNavigate(){return isEnabled()&&!pageLoading&&!isPageAnimating()&&!dragging&&getDrawable()!=null;}
    private boolean canPage(int direction){return canNavigate()&&pageListener!=null&&neighbors!=null&&neighbors.exists(direction);}
    private boolean accessiblePage(int direction){if(!canPage(direction))return false;cancelZoom();pageListener.onPage(direction);return true;}
    private boolean accessibleZoom(float target){
        if(!canNavigate())return false;
        cancelZoom();scaleTo(target,getWidth()/2f,getHeight()/2f);
        sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);return true;
    }
    private void addAction(android.view.accessibility.AccessibilityNodeInfo info,int id,int label){
        info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(id,getContext().getString(label)));
    }
    @Override public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo info){
        super.onInitializeAccessibilityNodeInfo(info);
        if(!canNavigate())return;
        if(android.os.Build.VERSION.SDK_INT>=30)info.setStateDescription(getContext().getString(R.string.lumen_rc7_zoom_state,Math.round(zoom*100)));
        if(canPage(-1))addAction(info,R.id.viewer_previous,R.string.lumen_rc7_previous);
        if(canPage(1))addAction(info,R.id.viewer_next,R.string.lumen_rc7_next);
        if(zoom<MAX_ZOOM-.001f)addAction(info,R.id.viewer_zoom_in,R.string.lumen_rc7_zoom_in);
        if(zoom>1.001f){addAction(info,R.id.viewer_zoom_out,R.string.lumen_rc7_zoom_out);addAction(info,R.id.viewer_zoom_reset,R.string.lumen_rc7_zoom_reset);}
    }
    @Override public boolean performAccessibilityAction(int action,android.os.Bundle args){
        if(action==R.id.viewer_previous)return accessiblePage(-1);
        if(action==R.id.viewer_next)return accessiblePage(1);
        if(action==R.id.viewer_zoom_in)return accessibleZoom(zoom*1.25f);
        if(action==R.id.viewer_zoom_out)return accessibleZoom(zoom/1.25f);
        if(action==R.id.viewer_zoom_reset)return accessibleZoom(1f);
        return super.performAccessibilityAction(action,args);
    }
    @Override public boolean onKeyDown(int code,android.view.KeyEvent event){
        if(canNavigate()){
            switch(code){
                case android.view.KeyEvent.KEYCODE_PAGE_UP:return accessiblePage(-1);
                case android.view.KeyEvent.KEYCODE_PAGE_DOWN:return accessiblePage(1);
                case android.view.KeyEvent.KEYCODE_PLUS:case android.view.KeyEvent.KEYCODE_EQUALS:case android.view.KeyEvent.KEYCODE_NUMPAD_ADD:return accessibleZoom(zoom*1.25f);
                case android.view.KeyEvent.KEYCODE_MINUS:case android.view.KeyEvent.KEYCODE_NUMPAD_SUBTRACT:return accessibleZoom(zoom/1.25f);
                case android.view.KeyEvent.KEYCODE_0:return accessibleZoom(1f);
            }
        }
        return super.onKeyDown(code,event);
    }
    private void cancelZoom(){if(zoomAnimator!=null){zoomAnimator.cancel();zoomAnimator=null;}}
    private void finishPage(){
        dragOffset=0;dragging=false;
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
        float initialOffset=dragOffset;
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
        float start=FluidPaging.progress(initialOffset,distance);
        setTranslationX(distance*(1f-start));outgoing.setTranslationX(-distance*start);
        ValueAnimator motion=ValueAnimator.ofFloat(start,1f);pageAnimator=motion;
        motion.setDuration(Math.max(90,Math.round(250*(1f-start))));motion.setInterpolator(easing);
        motion.addUpdateListener(a->{float progress=(float)a.getAnimatedValue();setTranslationX(distance*(1f-progress));outgoing.setTranslationX(-distance*progress);});
        motion.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator animation){if(pageAnimator==motion){pageAnimator=null;finishPage();startAnimationIfReady();}}
        });
        motion.start();
    }
    void refineMedia(Drawable drawable){
        // Never replace an animating page's outgoing drawable; the current page keeps its zoom.
        float oldZoom=zoom;float cx=getWidth()/2f,cy=getHeight()/2f;
        Drawable old=getDrawable();float nx=old==null?.5f:(cx-x)/(fit*zoom*Math.max(1,old.getIntrinsicWidth()));
        float ny=old==null?.5f:(cy-y)/(fit*zoom*Math.max(1,old.getIntrinsicHeight()));
        stopAnimation();setImageDrawable(drawable);resetFit();zoom=oldZoom;
        x=cx-nx*drawable.getIntrinsicWidth()*fit*zoom;y=cy-ny*drawable.getIntrinsicHeight()*fit*zoom;apply();
        animationWanted=hasAnimation();startAnimationIfReady();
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
    private void recycleVelocity(){if(velocity!=null){velocity.recycle();velocity=null;}}
    private void drawDrag(float offset){
        dragOffset=offset;setTranslationX(offset);
        if(outgoing==null||neighbors==null||offset==0){if(outgoing!=null)outgoing.setVisibility(View.GONE);return;}
        int direction=offset<0?1:-1;Bitmap bitmap=neighbors.preview(direction);
        if(bitmap==null||bitmap.isRecycled()){outgoing.setVisibility(View.GONE);return;}
        Drawable d=outgoing.getDrawable();
        if(!(d instanceof BitmapDrawable)||((BitmapDrawable)d).getBitmap()!=bitmap)outgoing.setImageBitmap(bitmap);
        float fit=Math.min(getWidth()/(float)bitmap.getWidth(),getHeight()/(float)bitmap.getHeight());
        neighborMatrix.setScale(fit,fit);neighborMatrix.postTranslate((getWidth()-bitmap.getWidth()*fit)/2f,(getHeight()-bitmap.getHeight()*fit)/2f);
        outgoing.setImageMatrix(neighborMatrix);outgoing.setTranslationX(offset+direction*getWidth());outgoing.setVisibility(View.VISIBLE);
    }
    private void returnPage(){
        if(dragOffset==0||!ValueAnimator.areAnimatorsEnabled()){finishPage();return;}
        ValueAnimator motion=ValueAnimator.ofFloat(dragOffset,0);pageAnimator=motion;motion.setDuration(180);motion.setInterpolator(easing);
        motion.addUpdateListener(a->drawDrag((float)a.getAnimatedValue()));
        motion.addListener(new AnimatorListenerAdapter(){@Override public void onAnimationEnd(Animator a){if(pageAnimator==motion){pageAnimator=null;finishPage();startAnimationIfReady();}}});
        motion.start();
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(pageLoading||isPageAnimating())return true;
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            multi=false;doubleTap=false;dragging=false;cancelZoom();downX=e.getRawX();downY=e.getRawY();startedZoomed=zoom>1.001f;
            recycleVelocity();velocity=android.view.VelocityTracker.obtain();
        }
        if(velocity!=null){MotionEvent screen=MotionEvent.obtain(e);screen.offsetLocation(e.getRawX()-e.getX(),e.getRawY()-e.getY());velocity.addMovement(screen);screen.recycle();}
        if(e.getPointerCount()>1&&!multi){
            multi=true;MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);taps.onTouchEvent(cancel);cancel.recycle();
            if(dragging){finishPage();dragging=false;}
        }
        pinch.onTouchEvent(e);
        if(!multi&&!startedZoomed&&!doubleTap&&zoom<=1.001f&&action==MotionEvent.ACTION_MOVE){
            float dx=e.getRawX()-downX,dy=e.getRawY()-downY;
            if(!dragging&&FluidPaging.horizontal(dx,dy,slop)){
                dragging=true;MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);taps.onTouchEvent(cancel);cancel.recycle();
            }
            if(dragging){
                int direction=dx<0?1:-1;
                boolean available=neighbors!=null&&neighbors.exists(direction)&&neighbors.preview(direction)!=null;
                // Keep the current image on screen if the neighbor has not been decoded.
                float offset=FluidPaging.offset(dx,getWidth(),available);
                if(ValueAnimator.areAnimatorsEnabled())drawDrag(offset);return true;
            }
        }
        if(!multi&&!dragging)taps.onTouchEvent(e);
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
            float dx=e.getRawX()-downX,dy=e.getRawY()-downY,vx=0;
            if(velocity!=null){velocity.computeCurrentVelocity(1000);vx=velocity.getXVelocity();}
            recycleVelocity();
            if(action==MotionEvent.ACTION_UP&&!multi&&!doubleTap&&!startedZoomed&&zoom<=1.001f){
                int direction=dx<0?1:-1;
                if(FluidPaging.commit(dx,dy,vx,getWidth(),slop)&&pageListener!=null&&neighbors!=null&&neighbors.exists(direction)){
                    dragging=false;pageListener.onPage(direction);return true;
                }
            }
            if(dragging||dragOffset!=0){dragging=false;returnPage();}
        }
        return true;
    }
    void rejectPage(){returnPage();}
    @Override protected void onDetachedFromWindow(){recycleVelocity();stopAnimation();cancelZoom();cancelPage();animate().cancel();super.onDetachedFromWindow();}
}
