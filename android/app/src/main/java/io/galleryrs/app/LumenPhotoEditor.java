package io.galleryrs.app;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.BooleanSupplier;

/** Preview-only editor. It does not own or write the source, and never persists edits. */
final class LumenPhotoEditor extends Dialog {
    private final Bitmap bitmap;
    private final android.net.Uri source;
    private PhotoMetadataPolicy.Mode metadataMode=PhotoMetadataPolicy.Mode.STRIP;
    private final java.util.concurrent.ExecutorService metadataWorker=java.util.concurrent.Executors.newSingleThreadExecutor();
    private java.util.concurrent.Future<?> metadataTask;
    private android.app.AlertDialog metadataDialog;
    private LumenExif.Result metadata;
    private boolean stopped;
    private final BooleanSupplier authorized;
    private final PhotoTransform transform=new PhotoTransform();
    private final PhotoCrop crop=new PhotoCrop();
    private LumenCropView preview;
    private Button reset,ratioButton,previewButton;
    private boolean croppedPreview;
    private final int[] ratios={R.string.lumen_crop_free,R.string.lumen_crop_original,R.string.lumen_crop_square,R.string.lumen_crop_4_3,R.string.lumen_crop_3_4,R.string.lumen_crop_16_9,R.string.lumen_crop_9_16};
    LumenPhotoEditor(Context context,Bitmap bitmap,android.net.Uri source,BooleanSupplier authorized){
        super(context,android.R.style.Theme_Material_NoActionBar_Fullscreen);
        this.bitmap=bitmap;this.source=source;this.authorized=authorized;
    }
    private int dp(float n){return LumenUi.dp(getContext(),n);}
    private String tr(int id){return getContext().getString(id);}
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        Context c=getContext();
        Window window=getWindow();
        if(window!=null){
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            window.setStatusBarColor(Color.BLACK);window.setNavigationBarColor(Color.BLACK);
        }
        LinearLayout root=new LinearLayout(c);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(Color.BLACK);
        root.setOnApplyWindowInsetsListener((view,insets)->{
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                view.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            }else view.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        LinearLayout top=new LinearLayout(c);top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(LumenUi.icon(c,R.drawable.ic_lumen_back,tr(R.string.lumen_editor_close),this::dismiss,Color.WHITE,LumenPalette.MEDIA_RIPPLE),new LinearLayout.LayoutParams(dp(48),dp(48)));
        TextView title=LumenUi.heading(c,tr(R.string.lumen_editor_title),Color.WHITE);
        top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        top.addView(LumenUi.icon(c,R.drawable.ic_lumen_info,tr(R.string.lumen_exif_title),this::showMetadata,Color.WHITE,LumenPalette.MEDIA_RIPPLE),new LinearLayout.LayoutParams(dp(48),dp(48)));
        root.addView(top,new LinearLayout.LayoutParams(-1,-2));
        boolean landscape=c.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout body=new LinearLayout(c);body.setOrientation(landscape?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        preview=new LumenCropView(c,bitmap,transform,crop,authorized,this::updateControls);
        body.addView(preview,landscape?new LinearLayout.LayoutParams(0,-1,1):new LinearLayout.LayoutParams(-1,0,1));
        android.widget.ScrollView scroll=new android.widget.ScrollView(c){
            @Override protected void onMeasure(int widthSpec,int heightSpec){
                if(!landscape){
                    int limit=Math.max(dp(96),Math.round(getContext().getResources().getDisplayMetrics().heightPixels*0.46f));
                    int available=View.MeasureSpec.getMode(heightSpec)==View.MeasureSpec.UNSPECIFIED?limit:Math.min(limit,View.MeasureSpec.getSize(heightSpec));
                    heightSpec=View.MeasureSpec.makeMeasureSpec(available,View.MeasureSpec.AT_MOST);
                }
                super.onMeasure(widthSpec,heightSpec);
            }
        };
        LinearLayout controls=new LinearLayout(c);controls.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(controls,new android.widget.ScrollView.LayoutParams(-1,-2));
        body.addView(scroll,landscape?new LinearLayout.LayoutParams(dp(280),-1):new LinearLayout.LayoutParams(-1,-2));
        TextView note=new TextView(c);note.setText(tr(R.string.lumen_crop_hint));note.setTextColor(0xffb9c2d0);note.setTextSize(13);note.setGravity(Gravity.CENTER);note.setPadding(dp(12),dp(6),dp(12),dp(6));controls.addView(note,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout cropActions=new LinearLayout(c);cropActions.setGravity(Gravity.CENTER);
        ratioButton=addAction(cropActions,R.string.lumen_crop_free,this::chooseRatio);
        previewButton=addAction(cropActions,R.string.lumen_crop_show,()->{croppedPreview=!croppedPreview;preview.showCropped(croppedPreview);});
        controls.addView(cropActions,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout rotations=new LinearLayout(c);rotations.setGravity(Gravity.CENTER);
        addAction(rotations,R.string.lumen_editor_left,()->{transform.rotateLeft();crop.rotateLeft();});
        addAction(rotations,R.string.lumen_editor_right,()->{transform.rotateRight();crop.rotateRight();});
        controls.addView(rotations,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout flips=new LinearLayout(c);flips.setGravity(Gravity.CENTER);
        addAction(flips,R.string.lumen_editor_horizontal,()->{transform.flipHorizontal();crop.flipHorizontal();});
        addAction(flips,R.string.lumen_editor_vertical,()->{transform.flipVertical();crop.flipVertical();});
        controls.addView(flips,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout metadataActions=new LinearLayout(c);
        addAction(metadataActions,R.string.lumen_exif_policy,this::chooseMetadataPolicy);
        controls.addView(metadataActions,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout footer=new LinearLayout(c);footer.setGravity(Gravity.CENTER);
        reset=addAction(footer,R.string.lumen_editor_reset,()->{transform.reset();crop.reset();croppedPreview=false;preview.showCropped(false);});
        Button close=new Button(c);close.setAllCaps(false);close.setText(R.string.lumen_editor_close);close.setMinHeight(dp(48));close.setOnClickListener(v->dismiss());footer.addView(close,new LinearLayout.LayoutParams(0,-2,1));
        controls.addView(footer,new LinearLayout.LayoutParams(-1,-2));
        setContentView(root);root.requestApplyInsets();
        if(!authorized.getAsBoolean()){dismiss();return;}
        updatePreview();
    }
    private Button addAction(LinearLayout row,int label,Runnable action){
        Button b=new Button(getContext());b.setAllCaps(false);b.setText(label);b.setMinHeight(dp(48));b.setOnClickListener(v->{
            if(!authorized.getAsBoolean()){dismiss();return;}
            action.run();updatePreview();
        });
        row.addView(b,new LinearLayout.LayoutParams(0,-2,1));return b;
    }
    private void chooseRatio(){
        String[] labels=new String[ratios.length];for(int i=0;i<labels.length;i++)labels[i]=tr(ratios[i]);
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(getContext()).setTitle(R.string.lumen_crop_ratio)
            .setSingleChoiceItems(labels,crop.mode(),(d,i)->{
                d.dismiss();if(!authorized.getAsBoolean()){dismiss();return;}
                crop.choose(i,transform.width(bitmap.getWidth(),bitmap.getHeight()),transform.height(bitmap.getWidth(),bitmap.getHeight()));
                croppedPreview=false;preview.showCropped(false);updatePreview();
            }).setNegativeButton(R.string.lumen_text_044,null).create();
        ratioDialog=dialog;dialog.setOnDismissListener(d->{if(ratioDialog==dialog)ratioDialog=null;});dialog.show();
    }
    private void chooseMetadataPolicy(){
        if(stopped||!authorized.getAsBoolean())return;
        String[] labels={tr(R.string.lumen_exif_strip),tr(R.string.lumen_exif_keep)};
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(getContext())
            .setTitle(R.string.lumen_exif_policy).setSingleChoiceItems(labels,metadataMode.ordinal(),(d,i)->{
                if(authorized.getAsBoolean()&&!stopped)metadataMode=PhotoMetadataPolicy.Mode.values()[i];
                d.dismiss();
            }).setNegativeButton(R.string.lumen_text_044,null).create();
        metadataDialog=dialog;dialog.setOnDismissListener(d->{if(metadataDialog==dialog)metadataDialog=null;});dialog.show();
    }
    private void showMetadata(){
        if(stopped||!authorized.getAsBoolean()||metadataDialog!=null)return;
        TextView text=new TextView(getContext());text.setTextSize(15);text.setPadding(dp(20),dp(12),dp(20),dp(12));
        text.setText(R.string.lumen_exif_loading);
        android.widget.ScrollView scroll=new android.widget.ScrollView(getContext());scroll.addView(text);
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(getContext()).setTitle(R.string.lumen_exif_title)
            .setView(scroll).setPositiveButton(R.string.lumen_text_045,null).create();
        metadataDialog=dialog;dialog.setOnDismissListener(d->{if(metadataDialog==dialog){metadataDialog=null;if(metadataTask!=null){metadataTask.cancel(true);metadataTask=null;}}});
        dialog.show();
        if(metadata!=null){text.setText(metadataText(metadata));return;}
        android.content.ContentResolver resolver=getContext().getContentResolver();
        metadataTask=metadataWorker.submit(()->{
            LumenExif.Result result=null;
            try{result=LumenExif.read(resolver,source);}catch(Exception|OutOfMemoryError ignored){}
            final LumenExif.Result decoded=result;
            text.post(()->{
                if(stopped||metadataDialog!=dialog||!dialog.isShowing()||!authorized.getAsBoolean())return;
                metadata=decoded;
                text.setText(decoded==null?tr(R.string.lumen_exif_unavailable):metadataText(decoded));
            });
        });
    }
    private String metadataText(LumenExif.Result result){
        int[] labels={R.string.lumen_exif_make,R.string.lumen_exif_model,R.string.lumen_exif_date,R.string.lumen_exif_aperture,R.string.lumen_exif_iso,R.string.lumen_exif_exposure,R.string.lumen_exif_focal,R.string.lumen_exif_lens};
        StringBuilder out=new StringBuilder();
        for(int i=0;i<labels.length;i++){
            String value=result.camera.get(PhotoMetadataPolicy.TAGS[i]);
            out.append(tr(labels[i])).append(": ").append(value==null?tr(R.string.lumen_exif_unknown):value).append('\n');
        }
        out.append(tr(R.string.lumen_exif_dimensions)).append(": ").append(result.width.isEmpty()||result.height.isEmpty()?tr(R.string.lumen_exif_unknown):result.width+" × "+result.height+" px").append('\n');
        out.append(tr(R.string.lumen_exif_orientation)).append(": ").append(result.orientation.isEmpty()?tr(R.string.lumen_exif_unknown):result.orientation).append('\n');
        out.append(tr(R.string.lumen_exif_gps)).append(": ").append(tr(result.gpsVisible?R.string.lumen_exif_gps_visible:R.string.lumen_exif_gps_unknown)).append("\n\n");
        out.append(tr(R.string.lumen_exif_privacy));
        return out.toString();
    }
    private android.app.AlertDialog ratioDialog;
    private void updateControls(){
        if(reset!=null)reset.setEnabled(!transform.identity()||!crop.full()||crop.mode()!=PhotoCrop.FREE);
        if(ratioButton!=null)ratioButton.setText(ratios[crop.mode()]);
        if(previewButton!=null)previewButton.setText(croppedPreview?R.string.lumen_crop_adjust:R.string.lumen_crop_show);
    }
    private void updatePreview(){
        if(!authorized.getAsBoolean()){dismiss();return;}
        updateControls();if(preview!=null)preview.invalidate();
    }
    @Override protected void onStop(){
        stopped=true;
        if(metadataTask!=null){metadataTask.cancel(true);metadataTask=null;}
        if(metadataDialog!=null){metadataDialog.dismiss();metadataDialog=null;}
        metadataWorker.shutdownNow();metadata=null;metadataMode=PhotoMetadataPolicy.Mode.STRIP;
        if(ratioDialog!=null){ratioDialog.dismiss();ratioDialog=null;}
        if(preview!=null)preview.clear();transform.reset();crop.reset();super.onStop();
    }
}
