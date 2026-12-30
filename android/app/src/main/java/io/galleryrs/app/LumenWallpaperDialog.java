package io.galleryrs.app;

import android.app.Activity;
import android.app.Dialog;
import android.app.WallpaperManager;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;
import org.json.JSONObject;

/** Full-screen native LUMEN wallpaper editor; explicit apply, public still images only. */
final class LumenWallpaperDialog {
    private final Activity activity;
    private final JSONObject item;
    private final Uri uri;
    private final BooleanSupplier authorized;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final LumenPalette palette;
    private Dialog dialog;
    private Preview preview;
    private TextView status,zoomLabel,applyButton;
    private ImageButton back;
    private SeekBar zoomBar;
    private final ArrayList<TextView> destinationButtons=new ArrayList<>(),editButtons=new ArrayList<>();
    private Bitmap bitmap;
    private WallpaperCrop crop;
    private volatile boolean closed;
    private boolean applying;
    private int selected=-1;
    private final int[] flags={WallpaperManager.FLAG_SYSTEM,WallpaperManager.FLAG_LOCK,WallpaperManager.FLAG_SYSTEM|WallpaperManager.FLAG_LOCK};
    LumenWallpaperDialog(Activity activity,JSONObject item,BooleanSupplier authorized){
        this.activity=activity;this.item=item;this.uri=Uri.parse(item.optString("uri"));this.authorized=authorized;palette=LumenUi.palette(activity);
    }
    private int dp(float n){return LumenUi.dp(activity,n);}
    private String tr(int id){return activity.getString(id);}
    private boolean allowed(){return !closed&&authorized.getAsBoolean()&&"content".equals(uri.getScheme())&&"media".equals(uri.getAuthority())&&item.optString("mime").startsWith("image/");}
    private boolean supported(WallpaperManager manager){return manager.isWallpaperSupported()&&manager.isSetWallpaperAllowed();}
    private TextView text(String value,int size,int color){
        TextView t=new TextView(activity);t.setText(value);t.setTextSize(size);t.setTextColor(color);return t;
    }
    private TextView heading(int label){
        TextView t=text(tr(label),16,palette.foreground);t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));t.setAccessibilityHeading(true);return t;
    }
    private LinearLayout column(){LinearLayout l=new LinearLayout(activity);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(activity);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private TextView pill(String label,Runnable action){
        return LumenUi.pill(activity,label,action,palette,false);
    }
    private void setReady(){
        boolean ready=bitmap!=null&&crop!=null&&!applying;
        for(TextView t:destinationButtons){t.setEnabled(ready);t.setAlpha(ready?1f:.45f);}
        for(TextView t:editButtons){t.setEnabled(ready);t.setAlpha(ready?1f:.45f);}
        preview.setEnabled(ready);zoomBar.setEnabled(ready);
        boolean canApply=ready&&selected>=0;
        applyButton.setEnabled(canApply);applyButton.setAlpha(canApply?1f:.45f);
        back.setEnabled(!applying);dialog.setCancelable(!applying);
    }
    private void refreshCrop(){
        if(crop==null)return;
        zoomLabel.setText(activity.getString(R.string.lumen_wallpaper_zoom_percent,Math.round(crop.zoom()*100)));
        zoomBar.setProgress((int)Math.round((crop.zoom()-1)*100));preview.invalidate();
    }
    private void select(int target){
        if(applying||crop==null)return;
        selected=target;
        for(int i=0;i<destinationButtons.size();i++){
            TextView t=destinationButtons.get(i);boolean active=i==target;
            t.setSelected(active);t.setTextColor(active?palette.accent:palette.foreground);
            t.setBackground(LumenUi.controlRipple(activity,active?palette.selected:palette.surface,16,active?palette.accent:palette.controlOutline,palette.accent,palette.ripple));
        }
        setReady();
    }
    private void nudge(double dx,double dy){if(crop!=null&&!applying){crop.drag(dx,dy);refreshCrop();}}
    private void addDirection(LinearLayout row,String glyph,int description,double x,double y){
        TextView t=pill(glyph,()->nudge(x,y));t.setTextSize(20);t.setContentDescription(tr(description));t.setTooltipText(tr(description));
        editButtons.add(t);row.addView(t,new LinearLayout.LayoutParams(0,-2,1));
    }
    @SuppressWarnings("deprecation")
    void show(Runnable dismissed){
        if(!allowed()){close();dismissed.run();return;}
        dialog=new Dialog(activity,palette.light?android.R.style.Theme_Material_Light_NoActionBar:android.R.style.Theme_Material_NoActionBar);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        android.util.DisplayMetrics metrics=new android.util.DisplayMetrics();
        activity.getWindowManager().getDefaultDisplay().getRealMetrics(metrics);
        final int sw=Math.max(1,metrics.widthPixels),sh=Math.max(1,metrics.heightPixels);
        boolean wide=activity.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE
            ||activity.getResources().getConfiguration().screenWidthDp>=600;
        LinearLayout root=column();root.setBackgroundColor(palette.background);
        LinearLayout header=row();header.setPadding(dp(8),dp(4),dp(12),dp(4));
        back=LumenUi.icon(activity,R.drawable.ic_lumen_back,tr(R.string.lumen_text_044),this::close,palette.foreground,palette.ripple);
        header.addView(back,new LinearLayout.LayoutParams(dp(48),dp(48)));
        TextView title=LumenUi.heading(activity,tr(R.string.lumen_wallpaper_editor),palette.foreground);
        header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        root.addView(header,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout body=new LinearLayout(activity);body.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        body.setPadding(dp(12),0,dp(12),0);
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout previewPanel=column();previewPanel.setGravity(Gravity.CENTER_HORIZONTAL);
        previewPanel.setPadding(dp(8),dp(8),dp(8),dp(8));
        previewPanel.setBackground(LumenUi.shape(activity,palette.surface,24,palette.outline));
        TextView previewTitle=text(tr(R.string.lumen_wallpaper_preview),13,palette.secondary);
        previewTitle.setGravity(Gravity.CENTER);previewPanel.addView(previewTitle,new LinearLayout.LayoutParams(-1,-2));
        preview=new Preview(sw/(double)sh);
        preview.setContentDescription(tr(R.string.lumen_wallpaper_gesture_hint));
        previewPanel.addView(preview,new LinearLayout.LayoutParams(-1,0,1));
        if(wide)body.addView(previewPanel,new LinearLayout.LayoutParams(0,-1,1.15f));
        else body.addView(previewPanel,new LinearLayout.LayoutParams(-1,0,1.45f));
        ScrollView scroll=new ScrollView(activity);scroll.setFillViewport(false);scroll.setClipToPadding(false);
        LinearLayout controls=column();controls.setPadding(wide?dp(12):0,dp(8),0,dp(8));
        scroll.addView(controls,new ScrollView.LayoutParams(-1,-2));
        if(wide)body.addView(scroll,new LinearLayout.LayoutParams(0,-1,1f));
        else body.addView(scroll,new LinearLayout.LayoutParams(-1,0,1f));
        LinearLayout cropPanel=column();cropPanel.setPadding(dp(12),dp(8),dp(12),dp(8));cropPanel.setBackground(LumenUi.shape(activity,palette.surface,20,palette.outline));
        controls.addView(cropPanel,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout cropHeading=row();cropHeading.addView(heading(R.string.lumen_wallpaper_framing),new LinearLayout.LayoutParams(0,-2,1));
        TextView reset=pill(tr(R.string.lumen_wallpaper_reset),()->{if(crop!=null&&!applying){crop.reset();refreshCrop();}});
        editButtons.add(reset);cropHeading.addView(reset,new LinearLayout.LayoutParams(-2,-2));cropPanel.addView(cropHeading);
        TextView hint=text(tr(R.string.lumen_wallpaper_gesture_hint),13,palette.secondary);cropPanel.addView(hint,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout zoomRow=row();
        TextView minus=pill("−",()->{if(crop!=null){crop.zoomTo(crop.zoom()-.25,.5,.5);refreshCrop();}});
        minus.setContentDescription(tr(R.string.lumen_wallpaper_zoom_out));minus.setTooltipText(minus.getContentDescription());editButtons.add(minus);zoomRow.addView(minus,new LinearLayout.LayoutParams(dp(48),-2));
        zoomBar=new SeekBar(activity);zoomBar.setMax(400);zoomBar.setMinHeight(dp(48));zoomBar.setContentDescription(tr(R.string.lumen_wallpaper_zoom));
        zoomBar.setProgressTintList(ColorStateList.valueOf(palette.accent));zoomBar.setThumbTintList(ColorStateList.valueOf(palette.accent));
        zoomRow.addView(zoomBar,new LinearLayout.LayoutParams(0,-2,1));
        TextView plus=pill("+",()->{if(crop!=null){crop.zoomTo(crop.zoom()+.25,.5,.5);refreshCrop();}});
        plus.setContentDescription(tr(R.string.lumen_wallpaper_zoom_in));plus.setTooltipText(plus.getContentDescription());editButtons.add(plus);zoomRow.addView(plus,new LinearLayout.LayoutParams(dp(48),-2));cropPanel.addView(zoomRow);
        zoomLabel=text(activity.getString(R.string.lumen_wallpaper_zoom_percent,100L),13,palette.secondary);zoomLabel.setGravity(Gravity.CENTER);cropPanel.addView(zoomLabel);
        LinearLayout directions=row();addDirection(directions,"←",R.string.lumen_wallpaper_left,-.05,0);addDirection(directions,"↑",R.string.lumen_wallpaper_up,0,-.05);
        addDirection(directions,"↓",R.string.lumen_wallpaper_down,0,.05);addDirection(directions,"→",R.string.lumen_wallpaper_right,.05,0);cropPanel.addView(directions);
        zoomBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){}
            public void onProgressChanged(SeekBar b,int progress,boolean fromUser){if(fromUser&&crop!=null&&!applying){crop.zoomTo(1+progress/100.0,.5,.5);refreshCrop();}}
        });
        LinearLayout targets=column();targets.setPadding(dp(12),dp(10),dp(12),dp(12));targets.setBackground(LumenUi.shape(activity,palette.surface,20,palette.outline));
        LinearLayout.LayoutParams targetParams=new LinearLayout.LayoutParams(-1,-2);targetParams.bottomMargin=dp(8);controls.addView(targets,0,targetParams);
        targets.addView(heading(R.string.lumen_wallpaper_destination));
        boolean stacked=activity.getResources().getConfiguration().fontScale>1.2f||activity.getResources().getConfiguration().screenWidthDp<360||(wide&&activity.getResources().getConfiguration().screenWidthDp<760);
        LinearLayout options=new LinearLayout(activity);options.setOrientation(stacked?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        int[] labels={R.string.lumen_wallpaper_home_short,R.string.lumen_wallpaper_lock_short,R.string.lumen_wallpaper_both_short};
        int[] descriptions={R.string.lumen_wallpaper_home,R.string.lumen_wallpaper_lock,R.string.lumen_wallpaper_both};
        for(int i=0;i<labels.length;i++){
            final int target=i;TextView option=pill(tr(labels[i]),()->select(target));option.setContentDescription(tr(descriptions[i]));
            destinationButtons.add(option);LinearLayout.LayoutParams p=stacked?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(0,-2,1);
            p.setMargins(dp(2),dp(4),dp(2),dp(2));options.addView(option,p);
        }
        targets.addView(options);
        status=text(tr(R.string.lumen_wallpaper_loading),13,palette.secondary);status.setPadding(dp(4),dp(8),dp(4),dp(8));
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);controls.addView(status,1,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout footer=column();footer.setPadding(dp(16),dp(6),dp(16),dp(10));
        applyButton=text(tr(R.string.lumen_wallpaper_apply),16,palette.onAccent);applyButton.setGravity(Gravity.CENTER);
        applyButton.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));applyButton.setMinHeight(dp(52));applyButton.setFocusable(true);
        applyButton.setPadding(dp(12),dp(8),dp(12),dp(8));applyButton.setBackground(LumenUi.controlRipple(activity,palette.accent,18,0,palette.onAccent,palette.ripple));
        applyButton.setOnClickListener(v->apply());footer.addView(applyButton,new LinearLayout.LayoutParams(-1,-2));root.addView(footer,new LinearLayout.LayoutParams(-1,-2));
        dialog.setContentView(root);
        dialog.setOnDismissListener(d->{closed=true;worker.shutdownNow();bitmap=null;crop=null;preview.invalidate();dismissed.run();});
        Window window=dialog.getWindow();
        if(window!=null){window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);window.setStatusBarColor(palette.background);window.setNavigationBarColor(palette.background);
            window.getDecorView().setSystemUiVisibility(palette.light?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0);
            if(android.os.Build.VERSION.SDK_INT>=30)window.setDecorFitsSystemWindows(false);
        }
        dialog.show();if(window!=null)window.setLayout(-1,-1);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            if(android.os.Build.VERSION.SDK_INT>=30){
                android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            }
            return android.os.Build.VERSION.SDK_INT>=30?WindowInsets.CONSUMED:insets;
        });root.requestApplyInsets();
        setReady();
        worker.submit(()->{
            Bitmap decoded=null;
            try{
                WallpaperManager manager=WallpaperManager.getInstance(activity);
                if(!allowed()||!supported(manager))throw new java.io.IOException("Unavailable");
                MediaFileOps.verifySnapshot(activity.getContentResolver(),MediaFileOps.snapshot(item));
                decoded=ImageDecoder.decodeBitmap(ImageDecoder.createSource(activity.getContentResolver(),uri),(decoder,header,src)->{
                    if(header.isAnimated())throw new IllegalArgumentException("Animated wallpaper unsupported");
                    int w=header.getSize().getWidth(),h=header.getSize().getHeight();
                    if(w<=0||h<=0)throw new IllegalArgumentException("Invalid image");
                    double scale=Math.min(1.0,Math.min(4096.0/Math.max(w,h),Math.sqrt(8_000_000.0/((double)w*h))));
                    decoder.setTargetSize(Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)));
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                });
                MediaFileOps.verifySnapshot(activity.getContentResolver(),MediaFileOps.snapshot(item));
            }catch(Exception|OutOfMemoryError e){decoded=null;}
            final Bitmap ready=decoded;
            activity.runOnUiThread(()->{
                if(!allowed()||!dialog.isShowing())return;
                if(ready==null){status.setText(R.string.lumen_wallpaper_unavailable);return;}
                bitmap=ready;crop=new WallpaperCrop(ready.getWidth(),ready.getHeight(),sw,sh);
                status.setText(R.string.lumen_wallpaper_note);refreshCrop();setReady();
            });
        });
    }
    private final class Preview extends View {
        private final double aspect;
        private final RectF frame=new RectF();
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final Path clip=new Path();
        private final ScaleGestureDetector scale;
        private float lastX,lastY;
        private boolean multi,tracking;
        Preview(double aspect){
            super(activity);this.aspect=aspect;setFocusable(true);setClickable(true);
            scale=new ScaleGestureDetector(activity,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
                @Override public boolean onScaleBegin(ScaleGestureDetector d){return crop!=null&&isEnabled();}
                @Override public boolean onScale(ScaleGestureDetector d){
                    if(crop==null||frame.width()<=0||frame.height()<=0)return false;
                    crop.zoomTo(crop.zoom()*d.getScaleFactor(),(d.getFocusX()-frame.left)/frame.width(),(d.getFocusY()-frame.top)/frame.height());refreshCrop();return true;
                }
            });
            scale.setQuickScaleEnabled(false);
        }
        @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){
            float aw=Math.max(1,w-dp(12)),ah=Math.max(1,h-dp(12));
            float fw=(float)Math.min(aw,ah*aspect),fh=(float)(fw/aspect);
            frame.set((w-fw)/2,(h-fh)/2,(w+fw)/2,(h+fh)/2);
            clip.reset();clip.addRoundRect(frame,dp(22),dp(22),Path.Direction.CW);
        }
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            if(frame.isEmpty())return;
            paint.setStyle(Paint.Style.FILL);paint.setColor(palette.background);canvas.drawRoundRect(frame,dp(22),dp(22),paint);
            if(bitmap!=null&&crop!=null){
                int[] b=crop.bounds();int saved=canvas.save();canvas.clipPath(clip);
                canvas.drawBitmap(bitmap,new Rect(b[0],b[1],b[2],b[3]),frame,paint);canvas.restoreToCount(saved);
            }
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2));paint.setColor(palette.controlOutline);
            canvas.drawRoundRect(frame,dp(22),dp(22),paint);paint.setStyle(Paint.Style.FILL);
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            if(!isEnabled()||crop==null||frame.isEmpty())return false;
            int action=e.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){tracking=frame.contains(e.getX(),e.getY());multi=false;lastX=e.getX();lastY=e.getY();}
            if(!tracking)return false;
            if(e.getPointerCount()>1)multi=true;
            scale.onTouchEvent(e);
            if(action==MotionEvent.ACTION_MOVE&&!multi&&!scale.isInProgress()){
                crop.drag((e.getX()-lastX)/frame.width(),(e.getY()-lastY)/frame.height());refreshCrop();
            }
            lastX=e.getX();lastY=e.getY();
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)tracking=false;
            return true;
        }
    }
    private void apply(){
        if(applying||bitmap==null||crop==null||!allowed()||selected<0)return;
        final int target=flags[selected];final Bitmap image=bitmap;final int[] b=crop.bounds();
        applying=true;setReady();status.setText(R.string.lumen_wallpaper_applying);
        worker.submit(()->{
            boolean success=false;Bitmap cropped=null;
            try{
                WallpaperManager manager=WallpaperManager.getInstance(activity);
                if(allowed()&&supported(manager)){
                    MediaFileOps.verifySnapshot(activity.getContentResolver(),MediaFileOps.snapshot(item));
                    // Commit the very same source-space bounds used by the preview, not just a crop hint.
                    cropped=Bitmap.createBitmap(image,b[0],b[1],b[2]-b[0],b[3]-b[1]);
                    if(allowed()&&!Thread.currentThread().isInterrupted())success=manager.setBitmap(cropped,null,false,target)!=0;
                }
            }catch(Exception|OutOfMemoryError ignored){}
            finally{if(cropped!=null&&cropped!=image)cropped.recycle();}
            final boolean done=success;
            activity.runOnUiThread(()->{
                if(closed||!dialog.isShowing())return;
                if(!allowed()){close();return;}
                if(done){Toast.makeText(activity,R.string.lumen_wallpaper_success,Toast.LENGTH_SHORT).show();close();return;}
                applying=false;setReady();status.setText(R.string.lumen_wallpaper_failure);
            });
        });
    }
    void close(){closed=true;worker.shutdownNow();if(dialog!=null&&dialog.isShowing())dialog.dismiss();}
}
