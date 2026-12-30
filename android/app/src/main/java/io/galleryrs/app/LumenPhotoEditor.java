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

/** Non-destructive editor with explicit copy export. */
final class LumenPhotoEditor extends Dialog {
    private final Bitmap bitmap;
    private final android.net.Uri source;
    private final MediaIdentity identity;
    private final Runnable onSaved;
    private final java.util.concurrent.ExecutorService exportWorker=java.util.concurrent.Executors.newSingleThreadExecutor();
    private final java.util.concurrent.atomic.AtomicBoolean exportCancelled=new java.util.concurrent.atomic.AtomicBoolean();
    private android.app.AlertDialog exportDialog;
    private Button saveButton;
    private boolean saving,superResolution;
    private LumenSuperResolutionDialog srDialog;
    private TextView srStatus;
    private Button srDisable,srPreview;
    boolean isSaving(){return saving;}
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
    private Button reset,ratioButton,previewButton,policyButton;
    private final LumenPalette editorPalette=LumenPalette.resolve("dark",true);
    private final TextView[] tabs=new TextView[8];
    private final LinearLayout[] panels=new LinearLayout[8];
    private final PhotoAdvanced advanced=new PhotoAdvanced();
    private final android.widget.SeekBar[] advancedSliders=new android.widget.SeekBar[PhotoAdvanced.COUNT];
    private final TextView[] advancedValues=new TextView[PhotoAdvanced.COUNT];
    private final android.widget.SeekBar[] curveSliders=new android.widget.SeekBar[5];
    private final TextView[] curveValues=new TextView[5];
    private final Button[] channelButtons=new Button[4];
    private LumenCurveView curveView;
    private LumenHistogramView histogram;
    private TextView previewStatus;
    private int curveChannel;
    private boolean advancedSync;
    private final android.os.Handler previewHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private final java.util.concurrent.ExecutorService previewWorker=java.util.concurrent.Executors.newSingleThreadExecutor();
    private java.util.concurrent.Future<?> previewTask;
    private volatile long previewSerial;
    private Bitmap previewSource;
    private final Runnable previewRequest=this::renderAdvancedPreview;
    private final PhotoColor color=new PhotoColor();
    private final Button[] filterButtons=new Button[PhotoColor.PRESETS];
    private final android.widget.SeekBar[] sliders=new android.widget.SeekBar[PhotoColor.COUNT];
    private final TextView[] sliderValues=new TextView[PhotoColor.COUNT];
    private android.widget.SeekBar strengthSlider;
    private TextView strengthValue;
    private Button compareButton;
    private boolean comparing,updatingColor;
    private android.widget.ScrollView toolScroll;
    private TextView dimensions;
    private int selectedTab;
    private boolean isLandscape;
    private boolean expandedCanvas;
    private LinearLayout toolPanel;
    private android.widget.ImageButton canvasButton;
    private boolean croppedPreview;
    private final int[] ratios={R.string.lumen_crop_free,R.string.lumen_crop_original,R.string.lumen_crop_square,R.string.lumen_crop_4_3,R.string.lumen_crop_3_4,R.string.lumen_crop_16_9,R.string.lumen_crop_9_16};
    LumenPhotoEditor(Context context,Bitmap bitmap,MediaIdentity identity,BooleanSupplier authorized,Runnable onSaved){
        super(context,android.R.style.Theme_Material_NoActionBar_Fullscreen);
        this.bitmap=bitmap;this.identity=identity;this.source=android.net.Uri.parse(identity.uri);this.authorized=authorized;this.onSaved=onSaved;
    }
    private int dp(float n){return LumenUi.dp(getContext(),n);}
    private String tr(int id){return getContext().getString(id);}
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        Context c=getContext();
        Window window=getWindow();
        if(window!=null){
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            window.setStatusBarColor(editorPalette.background);window.setNavigationBarColor(editorPalette.background);
        }
        LinearLayout root=new LinearLayout(c);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(editorPalette.background);
        root.setOnApplyWindowInsetsListener((view,insets)->{
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                view.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            }else view.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        LinearLayout top=new LinearLayout(c);top.setGravity(Gravity.CENTER_VERTICAL);top.setPadding(dp(8),dp(4),dp(8),dp(4));
        top.addView(LumenUi.icon(c,R.drawable.ic_lumen_back,tr(R.string.lumen_editor_close),this::dismiss,editorPalette.foreground,editorPalette.ripple),new LinearLayout.LayoutParams(dp(48),dp(48)));
        LinearLayout titleBlock=new LinearLayout(c);titleBlock.setOrientation(LinearLayout.VERTICAL);titleBlock.setPadding(dp(4),0,dp(4),0);
        TextView title=LumenUi.heading(c,tr(R.string.lumen_editor_title),editorPalette.foreground);title.setTextSize(20);title.setPadding(0,0,0,0);
        titleBlock.addView(title);
        TextView sub=new TextView(c);sub.setText(R.string.lumen_editor_safe);sub.setTextSize(12);sub.setTextColor(editorPalette.secondary);
        titleBlock.addView(sub);top.addView(titleBlock,new LinearLayout.LayoutParams(0,-2,1));
        top.addView(LumenUi.icon(c,R.drawable.ic_lumen_info,tr(R.string.lumen_exif_title),this::showMetadata,editorPalette.foreground,editorPalette.ripple),new LinearLayout.LayoutParams(dp(48),dp(48)));
        canvasButton=LumenUi.icon(c,R.drawable.ic_lumen_editor_preview,tr(R.string.lumen_rc4_expand_canvas),this::toggleCanvas,editorPalette.foreground,editorPalette.ripple);
        top.addView(canvasButton,new LinearLayout.LayoutParams(dp(48),dp(48)));
        root.addView(top,new LinearLayout.LayoutParams(-1,-2));
        isLandscape=c.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE
            ||c.getResources().getConfiguration().screenWidthDp>=600;
        LinearLayout body=new LinearLayout(c);body.setOrientation(isLandscape?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        android.widget.FrameLayout stage=new android.widget.FrameLayout(c);stage.setBackgroundColor(Color.BLACK);
        stage.setPadding(dp(4),dp(4),dp(4),dp(4));
        preview=new LumenCropView(c,bitmap,transform,crop,authorized,()->{updateControls();scheduleAdvanced();});
        stage.addView(preview,new android.widget.FrameLayout.LayoutParams(-1,-1));
        body.addView(stage,isLandscape?new LinearLayout.LayoutParams(0,-1,1):new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout panel=new LinearLayout(c);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(12),dp(8),dp(12),dp(8));
        panel.setBackground(LumenUi.shape(c,editorPalette.surface,16,editorPalette.outline));
        toolPanel=panel;
        int panelWidth=Math.max(220,Math.min(340,Math.round(c.getResources().getConfiguration().screenWidthDp*.40f)));
        body.addView(panel,isLandscape?new LinearLayout.LayoutParams(dp(panelWidth),-1):new LinearLayout.LayoutParams(-1,-2));
        LinearLayout summary=new LinearLayout(c);summary.setGravity(Gravity.CENTER_VERTICAL);
        dimensions=new TextView(c);dimensions.setTextSize(13);dimensions.setTextColor(editorPalette.secondary);
        summary.addView(dimensions,new LinearLayout.LayoutParams(0,-2,1));
        reset=addAction(summary,R.string.lumen_editor_reset,()->{transform.reset();crop.reset();color.reset();advanced.reset();superResolution=false;syncSuperResolution();comparing=false;croppedPreview=false;preview.showCropped(false);syncAdvanced();syncColorControls();});
        reset.setTextSize(12);
        LinearLayout.LayoutParams resetParams=new LinearLayout.LayoutParams(-2,-2);resetParams.setMargins(dp(4),0,0,0);reset.setLayoutParams(resetParams);
        panel.addView(summary,new LinearLayout.LayoutParams(-1,-2));
        previewStatus=addNote(panel,R.string.lumen_adv_processing);previewStatus.setVisibility(View.GONE);

        LinearLayout navigation=new LinearLayout(c);navigation.setGravity(Gravity.CENTER);
        int[] tabLabels={R.string.lumen_editor_tab_crop,R.string.lumen_editor_tab_transform,R.string.lumen_color_filters,R.string.lumen_color_adjust,R.string.lumen_adv_tools,R.string.lumen_adv_curves,R.string.lumen_editor_tab_metadata,R.string.lumen_sr_tab};
        int[] tabIcons={R.drawable.ic_lumen_editor_crop,R.drawable.ic_lumen_editor_rotate_right,R.drawable.ic_lumen_editor_filters,R.drawable.ic_lumen_editor_adjust,R.drawable.ic_lumen_editor_adjust,R.drawable.ic_lumen_editor_curve,R.drawable.ic_lumen_info,R.drawable.ic_lumen_editor_preview};
        for(int i=0;i<tabs.length;i++){
            final int tab=i;tabs[i]=LumenUi.navTab(c,tr(tabLabels[i]),tabIcons[i],()->selectTab(tab),editorPalette);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(Math.min(160,Math.round(86*c.getResources().getConfiguration().fontScale))),-2);lp.setMargins(dp(2),0,dp(2),0);navigation.addView(tabs[i],lp);
        }
        android.widget.HorizontalScrollView tabScroll=new android.widget.HorizontalScrollView(c);tabScroll.setHorizontalScrollBarEnabled(true);tabScroll.setFillViewport(true);tabScroll.addView(navigation,new android.widget.HorizontalScrollView.LayoutParams(-2,-2));
        panel.addView(tabScroll,new LinearLayout.LayoutParams(-1,-2));
        android.widget.ScrollView scroll=new android.widget.ScrollView(c){
            @Override protected void onMeasure(int widthSpec,int heightSpec){
                if(!isLandscape){
                    int limit=Math.max(dp(80),Math.round(getContext().getResources().getDisplayMetrics().heightPixels*0.19f));
                    int available=View.MeasureSpec.getMode(heightSpec)==View.MeasureSpec.UNSPECIFIED?limit:Math.min(limit,View.MeasureSpec.getSize(heightSpec));
                    heightSpec=View.MeasureSpec.makeMeasureSpec(available,View.MeasureSpec.AT_MOST);
                }
                super.onMeasure(widthSpec,heightSpec);
            }
        };
        toolScroll=scroll;scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(false);
        LinearLayout sections=new LinearLayout(c);sections.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(sections,new android.widget.ScrollView.LayoutParams(-1,-2));
        panel.addView(scroll,isLandscape?new LinearLayout.LayoutParams(-1,0,1):new LinearLayout.LayoutParams(-1,-2));
        for(int i=0;i<panels.length;i++){
            panels[i]=new LinearLayout(c);panels[i].setOrientation(LinearLayout.VERTICAL);panels[i].setPadding(0,dp(6),0,dp(4));
            sections.addView(panels[i],new LinearLayout.LayoutParams(-1,-2));
        }
        LinearLayout cropActions=new LinearLayout(c);cropActions.setGravity(Gravity.CENTER);
        ratioButton=addAction(cropActions,R.string.lumen_crop_free,this::chooseRatio);
        decorateIcon(ratioButton,R.drawable.ic_lumen_editor_crop);
        previewButton=addAction(cropActions,R.string.lumen_crop_show,()->{croppedPreview=!croppedPreview;preview.showCropped(croppedPreview);});
        decorateIcon(previewButton,R.drawable.ic_lumen_editor_preview);
        panels[0].addView(cropActions,new LinearLayout.LayoutParams(-1,-2));
        addNote(panels[0],R.string.lumen_editor_crop_help);
        addNote(panels[0],R.string.lumen_compat_crop_steps);
        LinearLayout moveX=new LinearLayout(c);
        addAction(moveX,R.string.lumen_compat_crop_left,()->nudgeCrop(-.03,0,1));
        addAction(moveX,R.string.lumen_compat_crop_right,()->nudgeCrop(.03,0,1));panels[0].addView(moveX);
        LinearLayout moveY=new LinearLayout(c);
        addAction(moveY,R.string.lumen_compat_crop_up,()->nudgeCrop(0,-.03,1));
        addAction(moveY,R.string.lumen_compat_crop_down,()->nudgeCrop(0,.03,1));panels[0].addView(moveY);
        LinearLayout scaleRow=new LinearLayout(c);
        addAction(scaleRow,R.string.lumen_compat_crop_smaller,()->nudgeCrop(0,0,.9));
        addAction(scaleRow,R.string.lumen_compat_crop_larger,()->nudgeCrop(0,0,1/.9));panels[0].addView(scaleRow);

        LinearLayout rotations=new LinearLayout(c);
        decorateIcon(addAction(rotations,R.string.lumen_editor_left,()->{transform.rotateLeft();crop.rotateLeft();}),R.drawable.ic_lumen_editor_rotate_left);
        decorateIcon(addAction(rotations,R.string.lumen_editor_right,()->{transform.rotateRight();crop.rotateRight();}),R.drawable.ic_lumen_editor_rotate_right);
        panels[1].addView(rotations,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout flips=new LinearLayout(c);
        decorateIcon(addAction(flips,R.string.lumen_editor_horizontal,()->{transform.flipHorizontal();crop.flipHorizontal();}),R.drawable.ic_lumen_editor_flip_h);
        decorateIcon(addAction(flips,R.string.lumen_editor_vertical,()->{transform.flipVertical();crop.flipVertical();}),R.drawable.ic_lumen_editor_flip_v);
        panels[1].addView(flips,new LinearLayout.LayoutParams(-1,-2));

        buildColorPanels(c);buildAdvancedPanels(c);
        LinearLayout metadataActions=new LinearLayout(c);
        decorateIcon(addAction(metadataActions,R.string.lumen_exif_title,this::showMetadata),R.drawable.ic_lumen_info);
        policyButton=addAction(metadataActions,R.string.lumen_editor_privacy,this::chooseMetadataPolicy);
        decorateIcon(policyButton,R.drawable.ic_lumen_editor_shield);
        panels[6].addView(metadataActions,new LinearLayout.LayoutParams(-1,-2));
        addNote(panels[6],R.string.lumen_editor_privacy_help);
        buildSuperResolutionPanel(c);
        LinearLayout saveRow=new LinearLayout(c);
        compareButton=addAction(saveRow,R.string.lumen_rc4_before,()->{});
        compareButton.setOnClickListener(v->{if(!saving&&!stopped&&authorized.getAsBoolean()){comparing=!comparing;syncComparison();}});
        saveButton=addAction(saveRow,R.string.lumen_export_save,this::chooseExport);
        styleButton(saveButton,true);
        panel.addView(saveRow,new LinearLayout.LayoutParams(-1,-2));
        selectTab(0);
        setContentView(root);root.requestApplyInsets();
        if(!authorized.getAsBoolean()){dismiss();return;}
        updatePreview();
    }
    private void buildSuperResolutionPanel(Context c){
        panels[7].addView(LumenUi.heading(c,tr(R.string.lumen_sr_title),editorPalette.foreground));
        addNote(panels[7],R.string.lumen_sr_help);
        srStatus=addNote(panels[7],R.string.lumen_sr_off);srStatus.setTextColor(editorPalette.accent);
        LinearLayout actions=new LinearLayout(c);
        srPreview=addAction(actions,R.string.lumen_sr_preview,this::openSuperResolution);
        srDisable=addAction(actions,R.string.lumen_sr_disable,()->{superResolution=false;syncSuperResolution();});
        panels[7].addView(actions);syncSuperResolution();
    }
    private void syncSuperResolution(){
        if(srStatus==null)return;
        boolean available=LumenSuperResolution.supported();
        srStatus.setText(!available?R.string.lumen_sr_unsupported:superResolution?R.string.lumen_sr_on:R.string.lumen_sr_off);
        srPreview.setEnabled(available&&!saving);srDisable.setEnabled(superResolution&&!saving);
    }
    private void openSuperResolution(){
        if(saving||stopped||!authorized.getAsBoolean()||srDialog!=null||!LumenSuperResolution.supported())return;
        srDialog=new LumenSuperResolutionDialog(getContext(),identity,transform.axes(),crop.rect(),color.matrix(),advanced.snapshot(),()->!stopped&&!saving&&authorized.getAsBoolean(),()->{superResolution=true;syncSuperResolution();updateControls();});
        LumenSuperResolutionDialog current=srDialog;
        current.setOnDismissListener(d->{if(srDialog==current)srDialog=null;});current.show();
        if(current.getWindow()!=null)current.getWindow().setLayout(-1,-1);
    }
    private void toggleCanvas(){
        if(saving||stopped||toolPanel==null||!authorized.getAsBoolean())return;
        expandedCanvas=!expandedCanvas;toolPanel.setVisibility(expandedCanvas?View.GONE:View.VISIBLE);
        String label=tr(expandedCanvas?R.string.lumen_rc4_show_tools:R.string.lumen_rc4_expand_canvas);
        canvasButton.setContentDescription(label);canvasButton.setTooltipText(label);canvasButton.setSelected(expandedCanvas);
        canvasButton.setColorFilter(expandedCanvas?editorPalette.accent:editorPalette.foreground);
    }
    private void syncComparison(){
        if(compareButton!=null){compareButton.setText(comparing?R.string.lumen_rc4_after:R.string.lumen_rc4_before);compareButton.setSelected(comparing);}
        if(preview!=null)preview.setCompareOriginal(comparing);
    }
    private TextView addNote(LinearLayout parent,int label){
        TextView note=new TextView(getContext());note.setText(label);note.setTextColor(editorPalette.secondary);note.setTextSize(12);
        note.setPadding(dp(6),dp(4),dp(6),dp(6));parent.addView(note,new LinearLayout.LayoutParams(-1,-2));return note;
    }
    private void selectTab(int tab){
        if(saving)return;
        selectedTab=tab;comparing=false;
        TextView active=tabs[tab];
        active.post(()->{
            if(active.isAttachedToWindow()&&selectedTab==tab)
                active.requestRectangleOnScreen(new android.graphics.Rect(0,0,active.getWidth(),active.getHeight()),true);
        });
        if(preview!=null){preview.setCropEditing(tab==0);preview.setCompareOriginal(false);}
        if(toolScroll!=null)toolScroll.scrollTo(0,0);
        syncComparison();
        if(compareButton!=null)compareButton.setVisibility(View.VISIBLE);
        for(int i=0;i<tabs.length;i++){
            LumenUi.selectTab(tabs[i],i==tab,editorPalette);panels[i].setVisibility(i==tab?View.VISIBLE:View.GONE);
        }
        scheduleAdvanced();
    }
    private void buildColorPanels(Context c){
        int[] presets={R.string.lumen_color_original,R.string.lumen_color_vivid,R.string.lumen_color_cinema,R.string.lumen_color_warm,R.string.lumen_color_cool,R.string.lumen_color_mono,R.string.lumen_color_vintage,R.string.lumen_color_soft,R.string.lumen_color_portrait};
        android.widget.HorizontalScrollView strip=new android.widget.HorizontalScrollView(c);strip.setHorizontalScrollBarEnabled(false);
        LinearLayout items=new LinearLayout(c);
        for(int i=0;i<presets.length;i++){
            final int index=i;
            Button btn=new Button(c);btn.setText(presets[i]);styleButton(btn,false);
            // Lightweight thumbnails share the source bitmap; each preview is a drawable with its own filter.
            android.graphics.drawable.BitmapDrawable thumb=new android.graphics.drawable.BitmapDrawable(c.getResources(),bitmap);
            PhotoColor sample=new PhotoColor();sample.preset(i);
            thumb.setColorFilter(new android.graphics.ColorMatrixColorFilter(sample.matrix()));
            thumb.setBounds(0,0,dp(68),dp(48));btn.setCompoundDrawables(null,thumb,null,null);btn.setCompoundDrawablePadding(dp(4));
            btn.setOnClickListener(v->{if(!authorized.getAsBoolean()||saving)return;color.preset(index);comparing=false;syncColorControls();});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(92),-2);lp.setMargins(dp(3),dp(3),dp(3),dp(3));items.addView(btn,lp);filterButtons[i]=btn;
        }
        strip.addView(items,new android.widget.HorizontalScrollView.LayoutParams(-2,-2));panels[2].addView(strip,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout strengthRow=new LinearLayout(c);strengthRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView label=new TextView(c);label.setText(R.string.lumen_color_strength);label.setTextColor(editorPalette.foreground);
        strengthRow.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        strengthValue=new TextView(c);strengthValue.setTextColor(editorPalette.accent);strengthRow.addView(strengthValue);
        panels[2].addView(strengthRow);
        strengthSlider=new android.widget.SeekBar(c);strengthSlider.setMax(100);strengthSlider.setMinHeight(dp(48));tintSlider(strengthSlider);
        strengthSlider.setContentDescription(tr(R.string.lumen_color_strength));
        strengthSlider.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(android.widget.SeekBar b){}
            public void onStopTrackingTouch(android.widget.SeekBar b){}
            public void onProgressChanged(android.widget.SeekBar b,int progress,boolean fromUser){if(!updatingColor&&fromUser&&!saving&&authorized.getAsBoolean()){color.strength(progress);comparing=false;syncColorControls();}}
        });
        panels[2].addView(strengthSlider,new LinearLayout.LayoutParams(-1,-2));
        int[] labels={R.string.lumen_color_exposure,R.string.lumen_color_brightness,R.string.lumen_color_contrast,R.string.lumen_color_saturation,R.string.lumen_color_temperature,R.string.lumen_color_tint,R.string.lumen_color_fade};
        for(int i=0;i<labels.length;i++){
            final int index=i;
            LinearLayout row=new LinearLayout(c);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(4),0,dp(4),0);
            TextView name=new TextView(c);name.setText(labels[i]);name.setTextColor(editorPalette.foreground);row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
            TextView value=new TextView(c);value.setTextColor(editorPalette.accent);row.addView(value);sliderValues[i]=value;
            panels[3].addView(row);
            android.widget.SeekBar slider=new android.widget.SeekBar(c);slider.setId(View.generateViewId());name.setLabelFor(slider.getId());slider.setContentDescription(tr(labels[i]));
            slider.setMax(i==PhotoColor.FADE?100:200);slider.setMinHeight(dp(48));tintSlider(slider);sliders[i]=slider;
            slider.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener(){
                public void onStartTrackingTouch(android.widget.SeekBar b){}
                public void onStopTrackingTouch(android.widget.SeekBar b){}
                public void onProgressChanged(android.widget.SeekBar b,int progress,boolean fromUser){
                    if(!updatingColor&&fromUser&&!saving&&authorized.getAsBoolean()){
                        color.set(index,progress-(index==PhotoColor.FADE?0:100));comparing=false;syncColorControls();
                    }
                }
            });
            panels[3].addView(slider,new LinearLayout.LayoutParams(-1,-2));
        }
        LinearLayout tools=new LinearLayout(c);
        addAction(tools,R.string.lumen_color_reset,()->{color.resetManual();comparing=false;syncColorControls();});
        panels[3].addView(tools);
        // Compare stays reachable while scrolling long color and curve panels.
        syncColorControls();
    }

    private void tintSlider(android.widget.SeekBar slider){
        android.content.res.ColorStateList tint=android.content.res.ColorStateList.valueOf(editorPalette.accent);
        slider.setThumbTintList(tint);slider.setProgressTintList(tint);
    }
    private void syncColorControls(){
        updatingColor=true;
        if(strengthSlider!=null){strengthSlider.setProgress(color.strength());strengthSlider.setEnabled(color.preset()!=0);}
        if(strengthValue!=null)strengthValue.setText(color.strength()+"%");
        for(int i=0;i<filterButtons.length;i++)if(filterButtons[i]!=null){
            Button button=filterButtons[i];boolean active=color.preset()==i;button.setSelected(active);
            button.setBackground(LumenUi.ripple(getContext(),active?editorPalette.selected:editorPalette.surface,14,active?editorPalette.accent:editorPalette.outline,editorPalette.ripple));
        }
        for(int i=0;i<sliders.length;i++)if(sliders[i]!=null){
            int value=color.value(i);sliders[i].setProgress(value+(i==PhotoColor.FADE?0:100));
            sliderValues[i].setText((value>0?"+":"")+value);
        }
        syncComparison();
        updatingColor=false;
        if(preview!=null){preview.setColor(color.matrix());preview.setCompareOriginal(comparing);}
        updateControls();scheduleAdvanced();
    }
    private void buildAdvancedPanels(Context c){
        int[] labels={R.string.lumen_adv_highlights,R.string.lumen_adv_shadows,R.string.lumen_adv_whites,R.string.lumen_adv_blacks,R.string.lumen_adv_sharp,R.string.lumen_adv_texture,R.string.lumen_adv_clarity,R.string.lumen_adv_vignette,R.string.lumen_adv_noise};
        for(int i=0;i<labels.length;i++){
            final int index=i;
            LinearLayout row=new LinearLayout(c);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(4),0,dp(4),0);
            TextView name=new TextView(c);name.setText(labels[i]);name.setTextColor(editorPalette.foreground);row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
            TextView value=new TextView(c);value.setTextColor(editorPalette.accent);row.addView(value);advancedValues[i]=value;panels[4].addView(row);
            android.widget.SeekBar slider=new android.widget.SeekBar(c);slider.setId(View.generateViewId());name.setLabelFor(slider.getId());slider.setContentDescription(tr(labels[i]));
            int offset=i==PhotoAdvanced.SHARP||i==PhotoAdvanced.NOISE?0:100;slider.setMax(100+offset);slider.setMinHeight(dp(48));tintSlider(slider);advancedSliders[i]=slider;
            slider.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener(){
                public void onStartTrackingTouch(android.widget.SeekBar b){}
                public void onStopTrackingTouch(android.widget.SeekBar b){}
                public void onProgressChanged(android.widget.SeekBar b,int progress,boolean user){if(user&&!advancedSync&&!saving&&authorized.getAsBoolean()){advanced.set(index,progress-offset);comparing=false;syncAdvanced();}}
            });panels[4].addView(slider,new LinearLayout.LayoutParams(-1,-2));
        }
        LinearLayout resetRow=new LinearLayout(c);addAction(resetRow,R.string.lumen_adv_reset,()->{advanced.reset();comparing=false;syncAdvanced();});panels[4].addView(resetRow);
        addNote(panels[5],R.string.lumen_adv_histogram);
        histogram=new LumenHistogramView(c);panels[5].addView(histogram,new LinearLayout.LayoutParams(-1,dp(76)));
        LinearLayout channels=new LinearLayout(c);int[] names={R.string.lumen_adv_rgb,R.string.lumen_adv_red,R.string.lumen_adv_green,R.string.lumen_adv_blue};
        for(int i=0;i<4;i++){final int index=i;channelButtons[i]=addAction(channels,names[i],()->{curveChannel=index;curveView.channel(index);syncAdvanced();});channelButtons[i].setTextSize(12);}
        panels[5].addView(channels);
        curveView=new LumenCurveView(c,advanced,()->!saving&&authorized.getAsBoolean(),()->{comparing=false;syncAdvanced();});panels[5].addView(curveView,new LinearLayout.LayoutParams(-1,dp(155)));
        addNote(panels[5],R.string.lumen_adv_curve_help);
        for(int i=0;i<5;i++){
            final int point=i;
            LinearLayout row=new LinearLayout(c);row.setGravity(Gravity.CENTER_VERTICAL);
            TextView name=new TextView(c);name.setText(tr(R.string.lumen_adv_point)+" "+(i+1));name.setTextColor(editorPalette.foreground);row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
            TextView value=new TextView(c);value.setTextColor(editorPalette.accent);row.addView(value);curveValues[i]=value;panels[5].addView(row);
            android.widget.SeekBar slider=new android.widget.SeekBar(c);slider.setMax(255);slider.setMinHeight(dp(48));tintSlider(slider);slider.setId(View.generateViewId());name.setLabelFor(slider.getId());
            slider.setContentDescription(name.getText());curveSliders[i]=slider;
            slider.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener(){
                public void onStartTrackingTouch(android.widget.SeekBar b){}
                public void onStopTrackingTouch(android.widget.SeekBar b){}
                public void onProgressChanged(android.widget.SeekBar b,int progress,boolean user){if(user&&!advancedSync&&!saving&&authorized.getAsBoolean()){advanced.point(curveChannel,point,progress);comparing=false;syncAdvanced();}}
            });panels[5].addView(slider,new LinearLayout.LayoutParams(-1,-2));
        }
        LinearLayout curveReset=new LinearLayout(c);addAction(curveReset,R.string.lumen_adv_reset_curve,()->{advanced.resetCurve(curveChannel);syncAdvanced();});panels[5].addView(curveReset);
        syncAdvanced();
    }
    private void syncAdvanced(){
        advancedSync=true;
        for(int i=0;i<advancedSliders.length;i++)if(advancedSliders[i]!=null){int v=advanced.value(i);advancedSliders[i].setProgress(v+(i==PhotoAdvanced.SHARP||i==PhotoAdvanced.NOISE?0:100));advancedValues[i].setText((v>0?"+":"")+v);}
        for(int i=0;i<curveSliders.length;i++)if(curveSliders[i]!=null){int v=advanced.point(curveChannel,i);curveSliders[i].setProgress(v);curveValues[i].setText(Integer.toString(v));}
        for(int i=0;i<channelButtons.length;i++)if(channelButtons[i]!=null){Button btn=channelButtons[i];btn.setSelected(i==curveChannel);btn.setBackground(LumenUi.ripple(getContext(),i==curveChannel?editorPalette.selected:editorPalette.surface,14,i==curveChannel?editorPalette.accent:editorPalette.outline,editorPalette.ripple));}
        if(curveView!=null)curveView.invalidate();advancedSync=false;
        syncComparison();
        updateControls();scheduleAdvanced();
    }
    private void scheduleAdvanced(){
        if(stopped||saving||preview==null)return;
        previewSerial++;previewHandler.removeCallbacks(previewRequest);if(previewTask!=null)previewTask.cancel(true);
        preview.setProcessed(null);
        if(histogram!=null)histogram.setBins(null);
        boolean needed=advanced.snapshot().active||selectedTab==5;
        if(previewStatus!=null){
            previewStatus.setText(needed&&selectedTab==0&&!croppedPreview?R.string.lumen_adv_crop_note:R.string.lumen_adv_processing);
            previewStatus.setVisibility(needed?View.VISIBLE:View.GONE);
        }
        if(needed)previewHandler.postDelayed(previewRequest,100);
    }
    private void renderAdvancedPreview(){
        if(stopped||saving||!authorized.getAsBoolean())return;
        final long serial=previewSerial;
        final int[] axes=transform.axes();final double[] rect=crop.rect();final float[] matrix=color.matrix();final PhotoAdvanced.Snapshot snapshot=advanced.snapshot();
        final android.content.ContentResolver resolver=getContext().getContentResolver();
        previewTask=previewWorker.submit(()->{
            Bitmap sample=null;
            try{
                if(previewSource==null){
                    MediaFileOps.verifySnapshot(resolver,identity);
                    previewSource=android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(resolver,source),(decoder,header,s)->{
                        if(header.isAnimated())throw new IllegalArgumentException("Animated");
                        int w=header.getSize().getWidth(),h=header.getSize().getHeight();
                        double ratio=Math.min(1,Math.min(960.0/Math.max(w,h),Math.sqrt(650000.0/((double)w*h))));
                        decoder.setTargetSize(Math.max(1,(int)Math.round(w*ratio)),Math.max(1,(int)Math.round(h*ratio)));
                        decoder.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE);
                        decoder.setTargetColorSpace(android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.SRGB));
                    });
                }
                LumenAdvancedRender.check(()->serial!=previewSerial);
                PhotoExportPlan plan=new PhotoExportPlan(previewSource.getWidth(),previewSource.getHeight(),axes,rect);
                sample=Bitmap.createBitmap(plan.width,plan.height,Bitmap.Config.ARGB_8888);
                android.graphics.Matrix m=new android.graphics.Matrix();m.setValues(plan.matrix);
                android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
                paint.setColorFilter(new android.graphics.ColorMatrixColorFilter(matrix));
                new android.graphics.Canvas(sample).drawBitmap(previewSource,m,paint);
                LumenAdvancedRender.apply(sample,snapshot,()->serial!=previewSerial);
                int[][] bins=LumenAdvancedRender.histogram(sample,()->serial!=previewSerial);
                final Bitmap result=sample;sample=null;
                previewHandler.post(()->{
                    if(stopped||serial!=previewSerial||!authorized.getAsBoolean()){result.recycle();return;}
                    if(snapshot.active)preview.setProcessed(result);else result.recycle();
                    if(histogram!=null)histogram.setBins(bins);
                    if(previewStatus!=null){boolean cropOnly=snapshot.active&&selectedTab==0&&!croppedPreview;previewStatus.setText(R.string.lumen_adv_crop_note);previewStatus.setVisibility(cropOnly?View.VISIBLE:View.GONE);}
                });
            }catch(Exception|OutOfMemoryError ignored){
                previewHandler.post(()->{if(!stopped&&serial==previewSerial&&previewStatus!=null){previewStatus.setText(R.string.lumen_adv_preview_error);previewStatus.setVisibility(View.VISIBLE);}});
            }finally{if(sample!=null)sample.recycle();}
        });
    }
    private void styleButton(Button b,boolean primary){
        b.setAllCaps(false);b.setTextSize(primary?15:13);b.setGravity(Gravity.CENTER);b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setMinWidth(0);b.setMinimumWidth(0);
        b.setTypeface(android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL));
        int fg=primary?editorPalette.onAccent:editorPalette.foreground;
        b.setTextColor(new android.content.res.ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{editorPalette.secondary,fg}));
        b.setBackgroundTintList(null);
        b.setBackground(LumenUi.controlRipple(getContext(),primary?editorPalette.accent:editorPalette.surface,primary?16:14,primary?0:editorPalette.controlOutline,primary?editorPalette.onAccent:editorPalette.accent,editorPalette.ripple));
        b.setPadding(dp(8),dp(8),dp(8),dp(8));b.setStateListAnimator(null);
    }
    private void decorateIcon(Button b,int resource){
        android.graphics.drawable.Drawable icon=getContext().getDrawable(resource).mutate();
        icon.setTint(editorPalette.accent);icon.setBounds(0,0,dp(20),dp(20));b.setCompoundDrawables(null,icon,null,null);b.setCompoundDrawablePadding(dp(4));
    }
    private void nudgeCrop(double dx,double dy,double factor){
        if(stopped||saving||!authorized.getAsBoolean())return;
        if(factor!=1)crop.scaleCentered(factor,transform.width(bitmap.getWidth(),bitmap.getHeight()),transform.height(bitmap.getWidth(),bitmap.getHeight()));
        else crop.move(crop.rect(),dx,dy);
        croppedPreview=false;preview.showCropped(false);
        double[] q=crop.rect();
        preview.announceForAccessibility(getContext().getString(R.string.lumen_compat_crop_state,
            Math.round(q[0]*100),Math.round(q[1]*100),Math.round((q[2]-q[0])*100),Math.round((q[3]-q[1])*100)));
    }
    private Button addAction(LinearLayout row,int label,Runnable action){
        Button b=new Button(getContext());b.setText(label);styleButton(b,false);
        b.setOnClickListener(v->{if(!authorized.getAsBoolean()){dismiss();return;}if(saving)return;action.run();updatePreview();});
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),dp(3),dp(3),dp(3));row.addView(b,lp);return b;
    }
    private void chooseExport(){
        if(stopped||saving||!authorized.getAsBoolean())return;
        Context c=getContext();
        LinearLayout content=new LinearLayout(c);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(dp(20),dp(8),dp(20),dp(8));
        TextView destination=new TextView(c);destination.setText("Pictures/Gallery RS Edited/");destination.setTextSize(14);destination.setTextColor(editorPalette.accent);
        content.addView(destination);
        addNote(content,R.string.lumen_export_note);
        if(superResolution)addNote(content,R.string.lumen_sr_export_note);
        android.widget.RadioGroup formats=new android.widget.RadioGroup(c);formats.setOrientation(LinearLayout.VERTICAL);
        android.widget.RadioButton jpeg=new android.widget.RadioButton(c),png=new android.widget.RadioButton(c);
        jpeg.setId(View.generateViewId());png.setId(View.generateViewId());jpeg.setText(R.string.lumen_export_jpeg);png.setText(R.string.lumen_export_png);
        for(android.widget.RadioButton radio:new android.widget.RadioButton[]{jpeg,png}){
            radio.setTextSize(15);radio.setTextColor(editorPalette.foreground);radio.setButtonTintList(android.content.res.ColorStateList.valueOf(editorPalette.accent));radio.setMinHeight(dp(48));formats.addView(radio,new android.widget.RadioGroup.LayoutParams(-1,-2));
        }
        content.addView(formats,new LinearLayout.LayoutParams(-1,-2));formats.check(jpeg.getId());
        TextView privacy=addNote(content,R.string.lumen_exif_strip);
        Runnable summary=()->privacy.setText(formats.getCheckedRadioButtonId()==png.getId()?R.string.lumen_export_png_strip:metadataMode==PhotoMetadataPolicy.Mode.STRIP?R.string.lumen_exif_strip:R.string.lumen_exif_keep);
        formats.setOnCheckedChangeListener((group,id)->summary.run());summary.run();
        android.widget.ScrollView scroll=new android.widget.ScrollView(c);scroll.addView(content);
        android.app.AlertDialog confirm=new android.app.AlertDialog.Builder(c).setTitle(R.string.lumen_export_save).setView(scroll)
            .setNegativeButton(R.string.lumen_text_044,null).setPositiveButton(R.string.lumen_export_save,(d,w)->startExport(formats.getCheckedRadioButtonId()==png.getId())).create();
        exportDialog=confirm;confirm.setOnDismissListener(d->{if(exportDialog==confirm)exportDialog=null;});secureDialog(confirm);confirm.show();styleDialog(confirm);
    }
    private void secureDialog(android.app.Dialog dialog){Window w=dialog.getWindow();if(w!=null)w.addFlags(WindowManager.LayoutParams.FLAG_SECURE);}
    private void styleDialog(android.app.AlertDialog dialog){
        Window w=dialog.getWindow();if(w!=null){w.addFlags(WindowManager.LayoutParams.FLAG_SECURE);w.setBackgroundDrawable(LumenUi.shape(getContext(),editorPalette.surface,24,editorPalette.outline));}
        Button positive=dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE);
        Button negative=dialog.getButton(android.content.DialogInterface.BUTTON_NEGATIVE);
        if(positive!=null){positive.setAllCaps(false);positive.setTextColor(editorPalette.accent);positive.setMinHeight(dp(48));}
        if(negative!=null){negative.setAllCaps(false);negative.setTextColor(editorPalette.secondary);negative.setMinHeight(dp(48));}
    }
    private void startExport(boolean png){
        if(stopped||saving||!authorized.getAsBoolean())return;
        final int[] axes=transform.axes();final double[] rect=crop.rect();final float[] colorMatrix=color.matrix();final PhotoAdvanced.Snapshot advancedSnapshot=advanced.snapshot();
        final int pw=bitmap.getWidth(),ph=bitmap.getHeight();final boolean neural=superResolution;
        final PhotoMetadataPolicy.Mode mode=png?PhotoMetadataPolicy.Mode.STRIP:metadataMode;
        final android.content.ContentResolver resolver=getContext().getContentResolver();
        saving=true;previewSerial++;previewHandler.removeCallbacks(previewRequest);if(previewTask!=null)previewTask.cancel(true);exportCancelled.set(false);saveButton.setEnabled(false);
        android.app.ProgressDialog progress=new android.app.ProgressDialog(getContext());
        progress.setMessage(tr(neural?R.string.lumen_sr_preparing:R.string.lumen_export_progress));progress.setIndeterminate(true);progress.setCancelable(false);
        progress.setButton(android.content.DialogInterface.BUTTON_NEGATIVE,tr(R.string.lumen_text_044),(d,w)->exportCancelled.set(true));
        secureDialog(progress);progress.show();styleDialog(progress);exportDialog=progress;
        exportWorker.submit(()->{
            int result;
            try{LumenPhotoExport.save(getContext(),resolver,identity,axes,rect,pw,ph,png,mode,colorMatrix,advancedSnapshot,exportCancelled,neural,p->previewHandler.post(()->{if(!stopped&&saving)progress.setMessage(getContext().getString(R.string.lumen_sr_progress,p));}));result=R.string.lumen_export_success;}
            catch(LumenPhotoExport.TooLarge|OutOfMemoryError e){result=neural?R.string.lumen_sr_large:R.string.lumen_export_large;}
            catch(LumenPhotoExport.PublicationUncertain e){result=R.string.lumen_export_uncertain;}
            catch(LumenSuperResolution.Unsupported e){result=R.string.lumen_sr_unsupported;}
            catch(LumenSuperResolution.ModelFailure e){result=R.string.lumen_sr_error;}
            catch(Exception e){result=exportCancelled.get()?R.string.lumen_export_cancelled:R.string.lumen_export_failed;}
            final int message=result;
            new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{
                if(stopped)return;
                saving=false;if(exportDialog==progress)exportDialog=null;progress.dismiss();
                if(!authorized.getAsBoolean()){dismiss();return;}
                saveButton.setEnabled(true);scheduleAdvanced();
                android.widget.Toast.makeText(getContext(),message,android.widget.Toast.LENGTH_LONG).show();
                if(message==R.string.lumen_export_success){dismiss();onSaved.run();}
            });
        });
    }
    private void chooseRatio(){
        String[] labels=new String[ratios.length];for(int i=0;i<labels.length;i++)labels[i]=tr(ratios[i]);
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(getContext()).setTitle(R.string.lumen_crop_ratio)
            .setSingleChoiceItems(labels,crop.mode(),(d,i)->{
                d.dismiss();if(!authorized.getAsBoolean()){dismiss();return;}
                crop.choose(i,transform.width(bitmap.getWidth(),bitmap.getHeight()),transform.height(bitmap.getWidth(),bitmap.getHeight()));
                croppedPreview=false;preview.showCropped(false);updatePreview();
            }).setNegativeButton(R.string.lumen_text_044,null).create();
        ratioDialog=dialog;dialog.setOnDismissListener(d->{if(ratioDialog==dialog)ratioDialog=null;});secureDialog(dialog);dialog.show();styleDialog(dialog);
    }
    private void chooseMetadataPolicy(){
        if(stopped||saving||!authorized.getAsBoolean())return;
        String[] labels={tr(R.string.lumen_exif_strip),tr(R.string.lumen_exif_keep)};
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(getContext())
            .setTitle(R.string.lumen_exif_policy).setSingleChoiceItems(labels,metadataMode.ordinal(),(d,i)->{
                if(authorized.getAsBoolean()&&!stopped){metadataMode=PhotoMetadataPolicy.Mode.values()[i];updateControls();}
                d.dismiss();
            }).setNegativeButton(R.string.lumen_text_044,null).create();
        metadataDialog=dialog;dialog.setOnDismissListener(d->{if(metadataDialog==dialog)metadataDialog=null;});secureDialog(dialog);dialog.show();styleDialog(dialog);
    }
    private void showMetadata(){
        if(stopped||saving||!authorized.getAsBoolean()||metadataDialog!=null)return;
        TextView text=new TextView(getContext());text.setTextSize(15);text.setPadding(dp(20),dp(12),dp(20),dp(12));
        text.setText(R.string.lumen_exif_loading);
        android.widget.ScrollView scroll=new android.widget.ScrollView(getContext());scroll.addView(text);
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(getContext()).setTitle(R.string.lumen_exif_title)
            .setView(scroll).setPositiveButton(R.string.lumen_text_045,null).create();
        metadataDialog=dialog;dialog.setOnDismissListener(d->{if(metadataDialog==dialog){metadataDialog=null;if(metadataTask!=null){metadataTask.cancel(true);metadataTask=null;}}});
        secureDialog(dialog);dialog.show();styleDialog(dialog);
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
        if(reset!=null)reset.setEnabled(!transform.identity()||!crop.full()||crop.mode()!=PhotoCrop.FREE||!color.identity()||advanced.snapshot().active||superResolution);
        if(ratioButton!=null)ratioButton.setText(ratios[crop.mode()]);
        if(previewButton!=null){previewButton.setText(croppedPreview?R.string.lumen_crop_adjust:R.string.lumen_crop_show);previewButton.setSelected(croppedPreview);}
        if(policyButton!=null)policyButton.setContentDescription(tr(R.string.lumen_editor_privacy)+": "+tr(metadataMode==PhotoMetadataPolicy.Mode.STRIP?R.string.lumen_exif_strip:R.string.lumen_exif_keep));
        if(dimensions!=null)dimensions.setText(tr(R.string.lumen_editor_preview_size)+" · "+transform.width(bitmap.getWidth(),bitmap.getHeight())+" × "+transform.height(bitmap.getWidth(),bitmap.getHeight())+" px");
    }
    private void updatePreview(){
        if(!authorized.getAsBoolean()){dismiss();return;}
        comparing=false;syncComparison();updateControls();if(preview!=null)preview.invalidate();scheduleAdvanced();
    }
    @Override protected void onStop(){
        stopped=true;if(srDialog!=null){srDialog.dismiss();srDialog=null;}previewSerial++;previewHandler.removeCallbacks(previewRequest);if(previewTask!=null)previewTask.cancel(true);previewWorker.shutdownNow();exportCancelled.set(true);exportWorker.shutdownNow();
        if(exportDialog!=null){exportDialog.dismiss();exportDialog=null;}
        if(metadataTask!=null){metadataTask.cancel(true);metadataTask=null;}
        if(metadataDialog!=null){metadataDialog.dismiss();metadataDialog=null;}
        metadataWorker.shutdownNow();metadata=null;metadataMode=PhotoMetadataPolicy.Mode.STRIP;
        if(ratioDialog!=null){ratioDialog.dismiss();ratioDialog=null;}
        if(preview!=null)preview.clear();transform.reset();crop.reset();color.reset();advanced.reset();super.onStop();
    }
}
