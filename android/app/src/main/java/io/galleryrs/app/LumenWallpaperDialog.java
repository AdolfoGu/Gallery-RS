package io.galleryrs.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.WallpaperManager;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.graphics.Rect;
import android.net.Uri;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;
import org.json.JSONObject;

/** Explicit, local-only wallpaper operation on public still images. No original writes or wallpaper reads. */
final class LumenWallpaperDialog {
    private final Activity activity;
    private final JSONObject item;
    private final Uri uri;
    private final BooleanSupplier authorized;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final LumenPalette palette;
    private AlertDialog dialog;
    private ImageView preview;
    private RadioGroup destinations;
    private TextView status;
    private Bitmap bitmap;
    private Rect crop;
    private volatile boolean closed;
    private boolean applying;
    private final int[] flags={WallpaperManager.FLAG_SYSTEM,WallpaperManager.FLAG_LOCK,WallpaperManager.FLAG_SYSTEM|WallpaperManager.FLAG_LOCK};
    private final int[] optionIds={android.view.View.generateViewId(),android.view.View.generateViewId(),android.view.View.generateViewId()};
    LumenWallpaperDialog(Activity activity,JSONObject item,BooleanSupplier authorized){
        this.activity=activity;this.item=item;this.uri=Uri.parse(item.optString("uri"));this.authorized=authorized;palette=LumenUi.palette(activity);
    }
    private int dp(float n){return LumenUi.dp(activity,n);}
    private boolean allowed(){return !closed&&authorized.getAsBoolean()&&"content".equals(uri.getScheme())&&"media".equals(uri.getAuthority())&&item.optString("mime").startsWith("image/");}
    private boolean supported(WallpaperManager manager){return manager.isWallpaperSupported()&&manager.isSetWallpaperAllowed();}
    static Rect centerCrop(int width,int height,int screenWidth,int screenHeight){
        if(width<=0||height<=0||screenWidth<=0||screenHeight<=0)throw new IllegalArgumentException("Invalid bounds");
        double aspect=screenWidth/(double)screenHeight;
        int w=width,h=height;
        if(width/(double)height>aspect)w=Math.max(1,(int)Math.round(height*aspect));
        else h=Math.max(1,(int)Math.round(width/aspect));
        int left=(width-w)/2,top=(height-h)/2;
        return new Rect(left,top,left+w,top+h);
    }
    void show(Runnable dismissed){
        if(!allowed()){close();dismissed.run();return;}
        LinearLayout content=new LinearLayout(activity);content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20),dp(10),dp(20),dp(12));content.setGravity(Gravity.CENTER_HORIZONTAL);
        preview=new ImageView(activity);preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        preview.setBackground(LumenUi.shape(activity,palette.surface,18,palette.controlOutline));preview.setClipToOutline(true);
        preview.setContentDescription(activity.getString(R.string.lumen_wallpaper_preview));
        android.util.DisplayMetrics metrics=new android.util.DisplayMetrics();
        activity.getWindowManager().getDefaultDisplay().getRealMetrics(metrics);
        final int sw=Math.max(1,metrics.widthPixels),sh=Math.max(1,metrics.heightPixels);
        final double aspect=sw/(double)sh;
        int pw=Math.min(dp(224),Math.max(dp(1),metrics.widthPixels-dp(96)));
        int ph=Math.max(1,(int)Math.round(pw/aspect));
        if(ph>dp(240)){ph=dp(240);pw=Math.max(1,(int)Math.round(ph*aspect));}
        content.addView(preview,new LinearLayout.LayoutParams(pw,ph));
        status=new TextView(activity);status.setTextColor(palette.secondary);status.setTextSize(14);status.setPadding(0,dp(12),0,dp(8));
        status.setText(R.string.lumen_wallpaper_loading);status.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
        content.addView(status,new LinearLayout.LayoutParams(-1,-2));
        destinations=new RadioGroup(activity);destinations.setOrientation(RadioGroup.VERTICAL);
        int[] labels={R.string.lumen_wallpaper_home,R.string.lumen_wallpaper_lock,R.string.lumen_wallpaper_both};
        for(int i=0;i<labels.length;i++){
            RadioButton button=new RadioButton(activity);button.setId(optionIds[i]);button.setText(labels[i]);button.setTextColor(palette.foreground);
            button.setMinHeight(dp(48));button.setButtonTintList(android.content.res.ColorStateList.valueOf(palette.accent));
            destinations.addView(button,new RadioGroup.LayoutParams(-1,-2));
        }
        content.addView(destinations,new LinearLayout.LayoutParams(-1,-2));
        ScrollView scroll=new ScrollView(activity);scroll.addView(content);
        dialog=new AlertDialog.Builder(activity).setTitle(R.string.lumen_wallpaper_title).setView(scroll)
            .setNegativeButton(R.string.lumen_text_044,null).setPositiveButton(R.string.lumen_wallpaper_apply,null).create();
        dialog.setOnDismissListener(d->{closed=true;worker.shutdownNow();preview.setImageDrawable(null);bitmap=null;dismissed.run();});
        if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->apply());
        destinations.setOnCheckedChangeListener((g,id)->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(bitmap!=null&&!applying&&id!=-1&&allowed()));
        worker.submit(()->{
            Bitmap decoded=null;Rect resultCrop=null;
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
                resultCrop=centerCrop(decoded.getWidth(),decoded.getHeight(),sw,sh);
                MediaFileOps.verifySnapshot(activity.getContentResolver(),MediaFileOps.snapshot(item));
            }catch(Exception|OutOfMemoryError e){decoded=null;}
            final Bitmap ready=decoded;final Rect bounds=resultCrop;
            activity.runOnUiThread(()->{
                if(!allowed()||!dialog.isShowing())return;
                if(ready==null){status.setText(R.string.lumen_wallpaper_unavailable);return;}
                bitmap=ready;crop=bounds;preview.setImageBitmap(ready);status.setText(R.string.lumen_wallpaper_note);
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(destinations.getCheckedRadioButtonId()!=-1);
            });
        });
    }
    private void apply(){
        if(applying||bitmap==null||!allowed())return;
        int selected=-1;for(int i=0;i<optionIds.length;i++)if(destinations.getCheckedRadioButtonId()==optionIds[i])selected=i;
        if(selected<0)return;
        final int target=flags[selected];final Bitmap image=bitmap;final Rect hint=new Rect(crop);
        applying=true;dialog.setCancelable(false);dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
        for(int i=0;i<destinations.getChildCount();i++)destinations.getChildAt(i).setEnabled(false);
        status.setText(R.string.lumen_wallpaper_applying);
        worker.submit(()->{
            boolean success=false;
            try{
                WallpaperManager manager=WallpaperManager.getInstance(activity);
                if(allowed()&&supported(manager)){
                    MediaFileOps.verifySnapshot(activity.getContentResolver(),MediaFileOps.snapshot(item));
                    if(allowed()&&!Thread.currentThread().isInterrupted())success=manager.setBitmap(image,hint,false,target)!=0;
                }
            }catch(Exception|OutOfMemoryError ignored){}
            final boolean done=success;
            activity.runOnUiThread(()->{
                if(closed||!dialog.isShowing())return;
                if(!allowed()){close();return;}
                if(done){Toast.makeText(activity,R.string.lumen_wallpaper_success,Toast.LENGTH_SHORT).show();close();return;}
                applying=false;dialog.setCancelable(true);dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(true);
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                for(int i=0;i<destinations.getChildCount();i++)destinations.getChildAt(i).setEnabled(true);
                status.setText(R.string.lumen_wallpaper_failure);
            });
        });
    }
    void close(){closed=true;worker.shutdownNow();if(dialog!=null&&dialog.isShowing())dialog.dismiss();}
}
