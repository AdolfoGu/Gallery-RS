package io.galleryrs.app;

import android.app.Dialog;
import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/** Matched before/after comparison on an actual original-resolution center crop. */
final class LumenSuperResolutionDialog extends Dialog {
    private final Context context;
    private final MediaIdentity identity;
    private final int[] axes;
    private final double[] crop;
    private final float[] color;
    private final PhotoAdvanced.Snapshot advanced;
    private final BooleanSupplier authorized;
    private final Runnable selected;
    private final LumenPalette palette=LumenPalette.resolve("dark",true);
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final AtomicBoolean cancelled=new AtomicBoolean();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private TextView status,compare,apply;
    private ProgressBar progress;
    private CompareView view;
    private Bitmap original,enhanced;
    private boolean closed,after=true;
    LumenSuperResolutionDialog(Context context,MediaIdentity identity,int[] axes,double[] crop,float[] color,
            PhotoAdvanced.Snapshot advanced,BooleanSupplier authorized,Runnable selected){
        super(context,android.R.style.Theme_Material_NoActionBar);
        this.context=context;this.identity=identity;this.axes=axes.clone();this.crop=crop.clone();this.color=color.clone();
        this.advanced=advanced;this.authorized=authorized;this.selected=selected;
    }
    private int dp(float n){return LumenUi.dp(context,n);}
    private String tr(int id){return context.getString(id);}
    private TextView text(int id,int size,int color){
        TextView t=new TextView(context);t.setText(id);t.setTextSize(size);t.setTextColor(color);return t;
    }
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        Window window=getWindow();
        if(window!=null){window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);window.setStatusBarColor(palette.background);window.setNavigationBarColor(palette.background);}
        LinearLayout root=new LinearLayout(context);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(palette.background);
        root.setPadding(dp(12),dp(8),dp(12),dp(12));
        LinearLayout header=new LinearLayout(context);header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(LumenUi.icon(context,R.drawable.ic_lumen_back,tr(R.string.lumen_text_044),this::dismiss,palette.foreground,palette.ripple),new LinearLayout.LayoutParams(dp(48),dp(48)));
        header.addView(LumenUi.heading(context,tr(R.string.lumen_sr_title),palette.foreground),new LinearLayout.LayoutParams(0,-2,1));
        root.addView(header);
        status=text(R.string.lumen_sr_preparing,13,palette.secondary);status.setPadding(dp(8),dp(8),dp(8),dp(8));status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(status,new LinearLayout.LayoutParams(-1,-2));
        view=new CompareView(context);view.setContentDescription(tr(R.string.lumen_sr_compare_hint));root.addView(view,new LinearLayout.LayoutParams(-1,0,1));
        progress=new ProgressBar(context,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);progress.setIndeterminate(true);progress.setProgressTintList(android.content.res.ColorStateList.valueOf(palette.accent));
        root.addView(progress,new LinearLayout.LayoutParams(-1,dp(6)));
        LinearLayout buttons=new LinearLayout(context);
        compare=LumenUi.pill(context,tr(R.string.lumen_sr_before),()->{
            if(enhanced==null)return;after=!after;compare.setText(after?R.string.lumen_sr_before:R.string.lumen_sr_after);view.invalidate();
        },palette,false);compare.setEnabled(false);buttons.addView(compare,new LinearLayout.LayoutParams(0,-2,1));
        apply=LumenUi.pill(context,tr(R.string.lumen_sr_enable),()->{
            if(closed||enhanced==null||!authorized.getAsBoolean())return;
            selected.run();dismiss();
        },palette,true);apply.setEnabled(false);buttons.addView(apply,new LinearLayout.LayoutParams(0,-2,1));
        root.addView(buttons);setContentView(root);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            if(Build.VERSION.SDK_INT>=30){android.graphics.Insets b=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(b.left+dp(12),b.top+dp(8),b.right+dp(12),b.bottom+dp(12));}
            return insets;
        });root.requestApplyInsets();
        if(window!=null)window.setLayout(-1,-1);
        worker.submit(()->{
            Bitmap a=null,b=null;
            try{
                a=LumenPhotoExport.previewRegion(context.getContentResolver(),identity,axes,crop,color,advanced,cancelled);
                b=LumenSuperResolution.enhance(context,a,cancelled::get,p->ui.post(()->{if(!closed){progress.setIndeterminate(false);progress.setProgress(p);}}));
                final Bitmap first=a,second=b;a=null;b=null;
                ui.post(()->{
                    if(closed||!authorized.getAsBoolean()){first.recycle();second.recycle();return;}
                    original=first;enhanced=second;progress.setVisibility(View.GONE);status.setText(context.getString(R.string.lumen_sr_sample,first.getWidth(),first.getHeight(),second.getWidth(),second.getHeight()));
                    compare.setEnabled(true);apply.setEnabled(true);view.invalidate();
                });
            }catch(Exception|OutOfMemoryError|LinkageError e){
                final int message=e instanceof LumenPhotoExport.TooLarge||e instanceof OutOfMemoryError?R.string.lumen_sr_preview_memory:
                    e instanceof LumenSuperResolution.Unsupported?R.string.lumen_sr_unsupported:R.string.lumen_sr_error;
                ui.post(()->{if(!closed){progress.setVisibility(View.GONE);status.setText(message);}});
            }finally{if(a!=null)a.recycle();if(b!=null)b.recycle();}
        });
    }
    @Override public void dismiss(){
        if(!closed){closed=true;cancelled.set(true);worker.shutdownNow();original=null;enhanced=null;}
        super.dismiss();
    }
    private final class CompareView extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final RectF destination=new RectF();
        private final ScaleGestureDetector scale;
        private final int slop=ViewConfiguration.get(context).getScaledTouchSlop();
        private boolean moved;
        private float downX,downY;
        private float zoom=1,dx,dy,lastX,lastY;
        CompareView(Context c){
            super(c);setBackgroundColor(Color.BLACK);setFocusable(true);
            scale=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
                @Override public boolean onScale(ScaleGestureDetector d){
                    zoom=Math.max(1,Math.min(5,zoom*d.getScaleFactor()));clamp();invalidate();return true;
                }
            });scale.setQuickScaleEnabled(false);
        }
        private void clamp(){
            if(original==null)return;
            float fit=Math.min(getWidth()/(float)original.getWidth(),getHeight()/(float)original.getHeight());
            float maxX=Math.max(0,(original.getWidth()*fit*zoom-getWidth())/2),maxY=Math.max(0,(original.getHeight()*fit*zoom-getHeight())/2);
            dx=Math.max(-maxX,Math.min(maxX,dx));dy=Math.max(-maxY,Math.min(maxY,dy));
        }
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);Bitmap b=after?enhanced:original;if(b==null)return;
            float fit=Math.min(getWidth()/(float)b.getWidth(),getHeight()/(float)b.getHeight())*zoom;
            float w=b.getWidth()*fit,h=b.getHeight()*fit,x=(getWidth()-w)/2+dx,y=(getHeight()-h)/2+dy;
            destination.set(x,y,x+w,y+h);canvas.drawBitmap(b,null,destination,paint);
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            if(!available())return false;scale.onTouchEvent(e);
            int action=e.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){lastX=e.getX();lastY=e.getY();downX=lastX;downY=lastY;moved=false;}
            if(e.getPointerCount()>1||Math.hypot(e.getX()-downX,e.getY()-downY)>slop)moved=true;
            if(action==MotionEvent.ACTION_POINTER_UP){int i=e.getActionIndex()==0?1:0;lastX=e.getX(i);lastY=e.getY(i);}
            else if(action==MotionEvent.ACTION_MOVE&&e.getPointerCount()==1&&!scale.isInProgress()){
                dx+=e.getX()-lastX;dy+=e.getY()-lastY;lastX=e.getX();lastY=e.getY();clamp();invalidate();
            }
            if(action==MotionEvent.ACTION_UP&&!moved)performClick();
            return true;
        }
        @Override public boolean performClick(){return super.performClick();}
        private boolean available(){return original!=null&&!closed&&authorized.getAsBoolean();}
        @Override public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo info){
            super.onInitializeAccessibilityNodeInfo(info);if(!available())return;
            if(Build.VERSION.SDK_INT>=30)info.setStateDescription(context.getString(R.string.lumen_rc7_zoom_state,Math.round(zoom*100)));
            if(zoom<5)info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(R.id.viewer_zoom_in,tr(R.string.lumen_rc7_zoom_in)));
            if(zoom>1){info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(R.id.viewer_zoom_out,tr(R.string.lumen_rc7_zoom_out)));info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(R.id.viewer_zoom_reset,tr(R.string.lumen_rc7_zoom_reset)));}
        }
        @Override public boolean performAccessibilityAction(int action,Bundle args){
            if(available()&&(action==R.id.viewer_zoom_in||action==R.id.viewer_zoom_out||action==R.id.viewer_zoom_reset)){
                zoom=action==R.id.viewer_zoom_reset?1:Math.max(1,Math.min(5,zoom*(action==R.id.viewer_zoom_in?1.25f:.8f)));clamp();invalidate();return true;
            }
            return super.performAccessibilityAction(action,args);
        }
    }
}
