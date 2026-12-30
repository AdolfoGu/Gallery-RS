package io.galleryrs.app;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.drawable.BitmapDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.BooleanSupplier;

/** Preview-only editor. It does not own or write the source, and never persists edits. */
final class LumenPhotoEditor extends Dialog {
    private final Bitmap bitmap;
    private final BooleanSupplier authorized;
    private final PhotoTransform transform=new PhotoTransform();
    private ImageView preview;
    private Button reset;
    LumenPhotoEditor(Context context,Bitmap bitmap,BooleanSupplier authorized){
        super(context,android.R.style.Theme_Material_NoActionBar_Fullscreen);
        this.bitmap=bitmap;this.authorized=authorized;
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
        root.addView(top,new LinearLayout.LayoutParams(-1,-2));
        preview=new ImageView(c);preview.setScaleType(ImageView.ScaleType.MATRIX);
        preview.setContentDescription(tr(R.string.lumen_editor_preview));preview.setImageDrawable(new BitmapDrawable(c.getResources(),bitmap));
        preview.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->updatePreview());
        root.addView(preview,new LinearLayout.LayoutParams(-1,0,1));
        TextView note=new TextView(c);note.setText(tr(R.string.lumen_editor_note));note.setTextColor(0xffb9c2d0);note.setTextSize(13);note.setGravity(Gravity.CENTER);note.setPadding(dp(12),dp(6),dp(12),dp(6));root.addView(note,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout rotations=new LinearLayout(c);rotations.setGravity(Gravity.CENTER);
        addAction(rotations,R.string.lumen_editor_left,transform::rotateLeft);
        addAction(rotations,R.string.lumen_editor_right,transform::rotateRight);
        root.addView(rotations,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout flips=new LinearLayout(c);flips.setGravity(Gravity.CENTER);
        addAction(flips,R.string.lumen_editor_horizontal,transform::flipHorizontal);
        addAction(flips,R.string.lumen_editor_vertical,transform::flipVertical);
        root.addView(flips,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout footer=new LinearLayout(c);footer.setGravity(Gravity.CENTER);
        reset=addAction(footer,R.string.lumen_editor_reset,transform::reset);
        Button close=new Button(c);close.setAllCaps(false);close.setText(R.string.lumen_editor_close);close.setMinHeight(dp(48));close.setOnClickListener(v->dismiss());footer.addView(close,new LinearLayout.LayoutParams(0,-2,1));
        root.addView(footer,new LinearLayout.LayoutParams(-1,-2));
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
    private void updatePreview(){
        if(!authorized.getAsBoolean()){dismiss();return;}
        if(reset!=null)reset.setEnabled(!transform.identity());
        if(preview==null||preview.getDrawable()==null||preview.getWidth()<=0||preview.getHeight()<=0)return;
        int w=preview.getDrawable().getIntrinsicWidth(),h=preview.getDrawable().getIntrinsicHeight();
        if(w<=0||h<=0)return;
        Matrix matrix=new Matrix();matrix.setValues(transform.fit(w,h,preview.getWidth(),preview.getHeight()));preview.setImageMatrix(matrix);
    }
    @Override protected void onStop(){if(preview!=null)preview.setImageDrawable(null);transform.reset();super.onStop();}
}
