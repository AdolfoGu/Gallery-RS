package io.galleryrs.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import java.util.function.BooleanSupplier;

/** Draws a crop overlay or the cropped preview with the original bounded bitmap. */
final class LumenCropView extends View {
    private Bitmap bitmap;
    private final PhotoTransform transform;
    private final PhotoCrop crop;
    private final BooleanSupplier authorized;
    private final Runnable changed;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Matrix matrix=new Matrix();
    private final RectF image=new RectF(),frame=new RectF(),processedBounds=new RectF();
    private final float[] fitValues=new float[9];
    private final double[] cropValues=new double[4];
    private boolean croppedPreview,cropEditing=true,compareOriginal;
    private android.graphics.ColorMatrixColorFilter colorFilter;
    private Bitmap processed;
    void setProcessed(Bitmap value){processed=value;invalidate();}
    void setColor(float[] values){colorFilter=new android.graphics.ColorMatrixColorFilter(values);invalidate();}
    void setCompareOriginal(boolean value){compareOriginal=value;invalidate();}
    void setCropEditing(boolean value){if(cropEditing!=value)viewport.reset();cropEditing=value;endGesture();invalidate();}
    private int drag=-2,pointer=-1;
    private final CropViewport viewport=new CropViewport();
    private float baseWidth,baseHeight,lastX,lastY,focusX,focusY,span;
    private boolean tracking,pinching,panOnly;
    private int pinchA=-1,pinchB=-1;
    private double startX,startY;
    private double[] start;
    LumenCropView(Context c,Bitmap bitmap,PhotoTransform transform,PhotoCrop crop,BooleanSupplier authorized,Runnable changed){
        super(c);this.bitmap=bitmap;this.transform=transform;this.crop=crop;this.authorized=authorized;this.changed=changed;
        setContentDescription(c.getString(R.string.lumen_crop_frame));setFocusable(true);
    }
    void showCropped(boolean value){croppedPreview=value;endGesture();invalidate();}
    void resetViewport(){viewport.reset();endGesture();invalidate();}
    void clear(){setProcessed(null);bitmap=null;viewport.reset();endGesture();invalidate();}
    private float dp(float n){return LumenUi.dp(getContext(),n);}
    private boolean geometry(){
        if(bitmap==null||bitmap.isRecycled()||getWidth()<=0||getHeight()<=0)return false;
        int w=bitmap.getWidth(),h=bitmap.getHeight();
        transform.fitInto(w,h,getWidth(),getHeight(),fitValues);
        matrix.setValues(fitValues);
        image.set(0,0,w,h);matrix.mapRect(image);
        baseWidth=image.width();baseHeight=image.height();
        if(cropEditing&&!croppedPreview&&!compareOriginal){
            viewport.clamp(getWidth(),getHeight(),baseWidth,baseHeight);
            matrix.postScale((float)viewport.zoom,(float)viewport.zoom,getWidth()/2f,getHeight()/2f);
            matrix.postTranslate((float)viewport.dx,(float)viewport.dy);
            image.set(0,0,w,h);matrix.mapRect(image);
        }
        crop.rectInto(cropValues);double[] q=cropValues;
        frame.set(image.left+(float)q[0]*image.width(),image.top+(float)q[1]*image.height(),
            image.left+(float)q[2]*image.width(),image.top+(float)q[3]*image.height());
        return frame.width()>0&&frame.height()>0;
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);canvas.drawColor(Color.BLACK);
        if(!authorized.getAsBoolean()||!geometry())return;
        paint.setColor(Color.WHITE);paint.setStyle(Paint.Style.FILL);
        if(compareOriginal){
            paint.setColorFilter(null);
            float scale=Math.min(getWidth()/(float)bitmap.getWidth(),getHeight()/(float)bitmap.getHeight());
            float w=bitmap.getWidth()*scale,h=bitmap.getHeight()*scale;
            processedBounds.set((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2);
            canvas.drawBitmap(bitmap,null,processedBounds,paint);return;
        }
        if(!compareOriginal&&(croppedPreview||!cropEditing)&&processed!=null&&!processed.isRecycled()){
            paint.setColorFilter(null);float scale=Math.min(getWidth()/(float)processed.getWidth(),getHeight()/(float)processed.getHeight());
            float w=processed.getWidth()*scale,h=processed.getHeight()*scale;
            processedBounds.set((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2);
            canvas.drawBitmap(processed,null,processedBounds,paint);return;
        }
        paint.setColorFilter(compareOriginal?null:colorFilter);
        if(croppedPreview||!cropEditing){
            float scale=Math.min(getWidth()/frame.width(),getHeight()/frame.height());
            float x=(getWidth()-frame.width()*scale)/2f,y=(getHeight()-frame.height()*scale)/2f;
            canvas.save();canvas.clipRect(x,y,x+frame.width()*scale,y+frame.height()*scale);
            matrix.postTranslate(-frame.left,-frame.top);matrix.postScale(scale,scale);matrix.postTranslate(x,y);
            canvas.drawBitmap(bitmap,matrix,paint);paint.setColorFilter(null);canvas.restore();return;
        }
        canvas.drawBitmap(bitmap,matrix,paint);paint.setColorFilter(null);
        paint.setColor(0xb8000000);
        canvas.drawRect(image.left,image.top,image.right,frame.top,paint);
        canvas.drawRect(image.left,frame.bottom,image.right,image.bottom,paint);
        canvas.drawRect(image.left,frame.top,frame.left,frame.bottom,paint);
        canvas.drawRect(frame.right,frame.top,image.right,frame.bottom,paint);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(1));paint.setColor(0xbbffffff);
        for(int i=1;i<=2;i++){
            float x=frame.left+frame.width()*i/3f,y=frame.top+frame.height()*i/3f;
            canvas.drawLine(x,frame.top,x,frame.bottom,paint);canvas.drawLine(frame.left,y,frame.right,y,paint);
        }
        paint.setStrokeWidth(dp(2));paint.setColor(LumenPalette.MEDIA_ACCENT);canvas.drawRect(frame,paint);
        paint.setStyle(Paint.Style.FILL);
        float radius=dp(5);
        canvas.drawCircle(frame.left,frame.top,radius,paint);canvas.drawCircle(frame.right,frame.top,radius,paint);
        canvas.drawCircle(frame.left,frame.bottom,radius,paint);canvas.drawCircle(frame.right,frame.bottom,radius,paint);
    }
    private void endGesture(){
        drag=-2;pointer=-1;start=null;tracking=false;pinching=false;panOnly=false;pinchA=pinchB=-1;
        if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
    }
    private void beginPinch(MotionEvent e,int a,int b){
        pinchA=e.getPointerId(a);pinchB=e.getPointerId(b);pinching=true;panOnly=true;drag=-2;start=null;
        focusX=(e.getX(a)+e.getX(b))/2;focusY=(e.getY(a)+e.getY(b))/2;
        span=(float)Math.hypot(e.getX(a)-e.getX(b),e.getY(a)-e.getY(b));
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(!canAdjust()||!geometry()){endGesture();return false;}
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            tracking=true;panOnly=false;pinching=false;
            float x=e.getX(),y=e.getY(),limit=dp(28),best=limit*limit;
            float[] xs={frame.left,frame.right,frame.right,frame.left},ys={frame.top,frame.top,frame.bottom,frame.bottom};
            drag=-2;
            for(int i=0;i<4;i++){float dx=x-xs[i],dy=y-ys[i],d=dx*dx+dy*dy;if(d<=best){best=d;drag=i;}}
            if(drag==-2&&frame.contains(x,y))drag=-1;
            if(drag==-2)panOnly=true;
            pointer=e.getPointerId(0);lastX=x;lastY=y;start=crop.rect();startX=(x-image.left)/image.width();startY=(y-image.top)/image.height();
            if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);return true;
        }
        if(!tracking)return false;
        if(action==MotionEvent.ACTION_POINTER_DOWN){if(!pinching)beginPinch(e,0,e.getActionIndex());return true;}
        if(action==MotionEvent.ACTION_POINTER_UP){
            int lifted=e.getActionIndex(),first=-1,second=-1;
            for(int i=0;i<e.getPointerCount();i++)if(i!=lifted){if(first<0)first=i;else if(second<0)second=i;}
            if(second>=0)beginPinch(e,first,second);
            else if(first>=0){pinching=false;panOnly=true;pointer=e.getPointerId(first);lastX=e.getX(first);lastY=e.getY(first);}
            return true;
        }
        if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP){if(action==MotionEvent.ACTION_UP)performClick();endGesture();return true;}
        if(action==MotionEvent.ACTION_MOVE){
            if(pinching){
                int i=e.findPointerIndex(pinchA),j=e.findPointerIndex(pinchB);if(i<0||j<0)return true;
                float x=(e.getX(i)+e.getX(j))/2,y=(e.getY(i)+e.getY(j))/2;
                float next=(float)Math.hypot(e.getX(i)-e.getX(j),e.getY(i)-e.getY(j));
                viewport.pinch(span>1?next/span:1,focusX,focusY,x,y,getWidth(),getHeight(),baseWidth,baseHeight);
                focusX=x;focusY=y;span=next;invalidate();return true;
            }
            int idx=e.findPointerIndex(pointer);if(idx<0)return true;
            if(panOnly){
                viewport.pan(e.getX(idx)-lastX,e.getY(idx)-lastY,getWidth(),getHeight(),baseWidth,baseHeight);
                lastX=e.getX(idx);lastY=e.getY(idx);invalidate();return true;
            }
            double x=(e.getX(idx)-image.left)/image.width(),y=(e.getY(idx)-image.top)/image.height();
            if(drag==-1)crop.move(start,x-startX,y-startY);
            else if(drag>=0){
                boolean left=drag==0||drag==3,top=drag==0||drag==1;
                double cx=(left?start[0]:start[2])+x-startX,cy=(top?start[1]:start[3])+y-startY;
                crop.resize(start,drag,cx,cy,transform.width(bitmap.getWidth(),bitmap.getHeight()),transform.height(bitmap.getWidth(),bitmap.getHeight()));
            }
            changed.run();invalidate();
        }
        return true;
    }
    private final int[] cropActions={R.id.wallpaper_action_left,R.id.wallpaper_action_right,R.id.wallpaper_action_up,R.id.wallpaper_action_down,R.id.wallpaper_action_zoom_out,R.id.wallpaper_action_zoom_in};
    private boolean canAdjust(){return !compareOriginal&&!croppedPreview&&cropEditing&&authorized.getAsBoolean()&&bitmap!=null&&!bitmap.isRecycled();}
    @Override public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo info){
        super.onInitializeAccessibilityNodeInfo(info);if(!canAdjust())return;
        int[] labels={R.string.lumen_compat_crop_left,R.string.lumen_compat_crop_right,R.string.lumen_compat_crop_up,R.string.lumen_compat_crop_down,R.string.lumen_compat_crop_smaller,R.string.lumen_compat_crop_larger};
        for(int i=0;i<cropActions.length;i++)info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(cropActions[i],getContext().getString(labels[i])));
        info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(R.id.crop_view_zoom_in,getContext().getString(R.string.lumen_rc43_zoom_in)));
        info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(R.id.crop_view_zoom_out,getContext().getString(R.string.lumen_rc43_zoom_out)));
    }
    @Override public boolean performAccessibilityAction(int action,android.os.Bundle args){
        if(canAdjust()&&geometry()&&(action==R.id.crop_view_zoom_in||action==R.id.crop_view_zoom_out)){
            viewport.pinch(action==R.id.crop_view_zoom_in?1.25:.8,getWidth()/2.0,getHeight()/2.0,getWidth()/2.0,getHeight()/2.0,getWidth(),getHeight(),baseWidth,baseHeight);invalidate();return true;
        }
        if(canAdjust())for(int i=0;i<cropActions.length;i++)if(action==cropActions[i]){
            if(i<4)crop.move(crop.rect(),i==0?-.03:i==1?.03:0,i==2?-.03:i==3?.03:0);
            else crop.scaleCentered(i==4?.9:1/.9,transform.width(bitmap.getWidth(),bitmap.getHeight()),transform.height(bitmap.getWidth(),bitmap.getHeight()));
            double[] q=crop.rect();announceForAccessibility(getContext().getString(R.string.lumen_compat_crop_state,
                Math.round(q[0]*100),Math.round(q[1]*100),Math.round((q[2]-q[0])*100),Math.round((q[3]-q[1])*100)));
            changed.run();invalidate();return true;
        }
        return super.performAccessibilityAction(action,args);
    }
    @Override public boolean performClick(){super.performClick();return true;}
}
