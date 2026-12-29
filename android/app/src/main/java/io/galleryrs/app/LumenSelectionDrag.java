package io.galleryrs.app;

import android.graphics.RectF;
import android.view.*;
import android.widget.AbsListView;
import java.util.LinkedHashSet;

final class LumenSelectionDrag{
        final AbsListView list;
        final int slop;
        final java.util.function.BooleanSupplier active,selecting;
        final java.util.function.Function<View,java.util.List<View>> tiles;
        final java.util.function.Consumer<java.util.Collection<String>> add;
        final Runnable cancelMotion;
        private int dp(int n){return Math.round(n*list.getResources().getDisplayMetrics().density);}
        boolean armed,dragging,blocked,swallow;
        float downX,downY,lastX,lastY;
        String startUri="";
        final Runnable autoScroll=new Runnable(){
            @Override public void run(){
                if(!dragging||!selecting.getAsBoolean()||!active.getAsBoolean()){stop();return;}
                int step=edgeStep();
                if(step==0)return;
                if(!list.canScrollVertically(step>0?1:-1))return;
                list.scrollListBy(step);
                mark(lastX,lastY,lastX,lastY);
                list.postOnAnimation(this);
            }
        };
        LumenSelectionDrag(AbsListView list,java.util.function.BooleanSupplier active,java.util.function.BooleanSupplier selecting,java.util.function.Function<View,java.util.List<View>> tiles,java.util.function.Consumer<java.util.Collection<String>> add,Runnable cancelMotion){this.list=list;this.active=active;this.selecting=selecting;this.tiles=tiles;this.add=add;this.cancelMotion=cancelMotion;slop=ViewConfiguration.get(list.getContext()).getScaledTouchSlop();}
        void stop(){boolean wasDragging=dragging;armed=false;dragging=false;blocked=false;startUri="";list.removeCallbacks(autoScroll);if(wasDragging&&list.getParent()!=null)list.getParent().requestDisallowInterceptTouchEvent(false);}
        int edgeStep(){
            float edge=Math.min(dp(64),list.getHeight()/4f);
            if(edge<=0)return 0;
            float strength=lastY<edge?-(edge-lastY)/edge:lastY>list.getHeight()-edge?(lastY-(list.getHeight()-edge))/edge:0;
            return Math.round(Math.max(-1f,Math.min(1f,strength))*dp(18));
        }
        private boolean hit(float x1,float y1,float x2,float y2,RectF r){
            float dx=x2-x1,dy=y2-y1,t0=0f,t1=1f;
            if(Math.abs(dx)<0.001f){if(x1<r.left||x1>=r.right)return false;}
            else{float a=(r.left-x1)/dx,b=(r.right-x1)/dx;t0=Math.max(t0,Math.min(a,b));t1=Math.min(t1,Math.max(a,b));}
            if(Math.abs(dy)<0.001f){if(y1<r.top||y1>=r.bottom)return false;}
            else{float a=(r.top-y1)/dy,b=(r.bottom-y1)/dy;t0=Math.max(t0,Math.min(a,b));t1=Math.min(t1,Math.max(a,b));}
            return t0<=t1;
        }
        private LinkedHashSet<String> intersect(float x1,float y1,float x2,float y2){
            LinkedHashSet<String> found=new LinkedHashSet<>();
            for(int n=0;n<list.getChildCount();n++){
                View row=list.getChildAt(n);
                for(View tile:tiles.apply(row))collectHit(row,tile,x1,y1,x2,y2,found);
            }
            return found;
        }
        private void collectHit(View row,View tile,float x1,float y1,float x2,float y2,LinkedHashSet<String> found){
            if(!(tile.getTag() instanceof String))return;
            String uri=(String)tile.getTag();if(uri.isEmpty())return;
            float left=row.getLeft()+tile.getLeft(),top=row.getTop()+tile.getTop();
            RectF r=new RectF(left,top,left+tile.getWidth(),top+tile.getHeight());
            if(!r.intersect(0f,0f,list.getWidth(),list.getHeight()))return;
            if(hit(x1,y1,x2,y2,r))found.add(uri);
        }
        private void mark(float x1,float y1,float x2,float y2){
            if(!selecting.getAsBoolean()||!active.getAsBoolean())return;
            add.accept(intersect(x1,y1,x2,y2));
        }
        boolean handle(MotionEvent event,java.util.function.Predicate<MotionEvent> dispatch){
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                stop();swallow=false;downX=lastX=event.getX();downY=lastY=event.getY();
                if(active.getAsBoolean()){
                    LinkedHashSet<String> initial=intersect(downX,downY,downX,downY);
                    if(!initial.isEmpty()){startUri=initial.iterator().next();armed=true;}
                }
                return false;
            }
            if(swallow){
                if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){swallow=false;stop();if(list.getParent()!=null)list.getParent().requestDisallowInterceptTouchEvent(false);}
                return true;
            }
            if(event.getPointerCount()>1){
                blocked=true;
                if(dragging){stop();swallow=true;return true;}
                return false;
            }
            if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP){
                boolean consumed=dragging;stop();if(consumed)if(list.getParent()!=null)list.getParent().requestDisallowInterceptTouchEvent(false);return consumed;
            }
            if(action!=MotionEvent.ACTION_MOVE||blocked||!armed||!selecting.getAsBoolean()||!active.getAsBoolean())return false;
            float x=event.getX(),y=event.getY();
            if(!dragging){
                if(Math.hypot(x-downX,y-downY)<slop)return false;
                dragging=true;
                MotionEvent cancel=MotionEvent.obtain(event);cancel.setAction(MotionEvent.ACTION_CANCEL);dispatch.test(cancel);cancel.recycle();
                list.getParent().requestDisallowInterceptTouchEvent(true);
                cancelMotion.run();
                if(!startUri.isEmpty())add.accept(java.util.Collections.singleton(startUri));
            }
            for(int i=0;i<event.getHistorySize();i++){
                float hx=event.getHistoricalX(i),hy=event.getHistoricalY(i);mark(lastX,lastY,hx,hy);lastX=hx;lastY=hy;
            }
            mark(lastX,lastY,x,y);lastX=x;lastY=y;
            list.removeCallbacks(autoScroll);if(edgeStep()!=0)list.postOnAnimation(autoScroll);
            return true;
        }
    }
