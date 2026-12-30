package io.galleryrs.app;

import android.animation.ValueAnimator;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.widget.ImageView;

/** A bounded tile-to-fit transition. No snapshot of the whole gallery or extra bitmap. */
final class ViewerMotion {
    private ValueAnimator active;
    private final PathInterpolator ease=new PathInterpolator(.2f,0f,0f,1f);
    boolean running(){return active!=null;}
    void cancel(){if(active!=null){ValueAnimator a=active;active=null;a.cancel();}}
    boolean fadeExit(View body,ImageView photo,View toolbar,View navigation,Runnable done){
        if(!ValueAnimator.areAnimatorsEnabled())return false;
        cancel();photo.animate().cancel();
        ValueAnimator animation=ValueAnimator.ofFloat(1f,0f);active=animation;
        animation.setDuration(160);animation.setInterpolator(ease);
        animation.addUpdateListener(a->{float p=(float)a.getAnimatedValue();photo.setAlpha(p);toolbar.setAlpha(p);navigation.setAlpha(p);body.setBackgroundColor(Color.argb(Math.round(p*255),0,0,0));});
        animation.addListener(new android.animation.AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(android.animation.Animator a){if(active==animation){active=null;done.run();}}
        });animation.start();return true;
    }
    boolean run(View body,ImageView photo,View toolbar,View navigation,Rect tile,boolean enter,Runnable done){
        if(!ValueAnimator.areAnimatorsEnabled()||tile==null||tile.isEmpty()||photo.getWidth()<=0||photo.getHeight()<=0)return false;
        Drawable d=photo.getDrawable();if(d==null||d.getIntrinsicWidth()<=0||d.getIntrinsicHeight()<=0)return false;
        float w=photo.getWidth(),h=photo.getHeight(),fit=Math.min(w/d.getIntrinsicWidth(),h/d.getIntrinsicHeight());
        float scale=Math.min(1f,Math.max(tile.width()/(d.getIntrinsicWidth()*fit),tile.height()/(d.getIntrinsicHeight()*fit)));
        int[] loc=new int[2];photo.getLocationOnScreen(loc);
        float dx=tile.exactCenterX()-loc[0]-w/2,dy=tile.exactCenterY()-loc[1]-h/2;
        cancel();photo.animate().cancel();photo.setAlpha(1f);photo.setPivotX(w/2);photo.setPivotY(h/2);
        ValueAnimator animation=ValueAnimator.ofFloat(enter?0f:1f,enter?1f:0f);active=animation;
        animation.setDuration(enter?240:210);animation.setInterpolator(ease);
        java.util.function.Consumer<Float> draw=p->{
            photo.setScaleX(scale+(1-scale)*p);photo.setScaleY(scale+(1-scale)*p);
            photo.setTranslationX(dx*(1-p));photo.setTranslationY(dy*(1-p));
            body.setBackgroundColor(Color.argb(Math.round(p*255),0,0,0));
            toolbar.setAlpha(p);navigation.setAlpha(p);
        };
        draw.accept(enter?0f:1f);
        animation.addUpdateListener(a->draw.accept((float)a.getAnimatedValue()));
        animation.addListener(new android.animation.AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(android.animation.Animator a){
                if(active!=animation)return;active=null;
                if(enter){photo.setScaleX(1);photo.setScaleY(1);photo.setTranslationX(0);photo.setTranslationY(0);body.setBackgroundColor(Color.BLACK);toolbar.setAlpha(1);navigation.setAlpha(1);}
                done.run();
            }
        });animation.start();return true;
    }
}
