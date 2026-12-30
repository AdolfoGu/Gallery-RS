package io.galleryrs.app;

import android.app.Dialog;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.*;
import android.text.format.Formatter;
import android.view.*;
import android.widget.*;
import android.util.LruCache;
import android.util.Size;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Explicit user-selected cleanup, no write or deletion capability in the scanner. */
final class LumenCleanerDialog extends Dialog {
    private final String catalog;
    private final BooleanSupplier authorized;
    private final Consumer<ArrayList<CleanerScan.Entry>> onApproved;
    private final Runnable onClosed;
    private final boolean trash;
    private final Set<String> favorites;
    private Button bulkButton;
    private TextView bulkHint;
    private CleanerRules.Bulk bulkPlan;
    private final Map<String,CleanerScan.Entry> bulkEntries=new HashMap<>();
    private final LumenPalette palette;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final ThreadPoolExecutor thumbnailWorker=new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,new LinkedBlockingQueue<>(24),new ThreadPoolExecutor.AbortPolicy());
    private final CancellationSignal thumbSignal=new CancellationSignal();
    private final LruCache<String,Bitmap> thumbnails=new LruCache<>(32);
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final LinkedHashMap<String,CleanerScan.Entry> selected=new LinkedHashMap<>();
    private final ArrayList<Row> rows=new ArrayList<>();
    private volatile boolean closed;
    private boolean busy,largeMode;
    private volatile int operationSerial;
    private Future<?> operation;
    private Button cancelButton;
    private CleanerScan.Result result;
    private TextView summary,selectionText,status;
    private Button scanButton,duplicatesTab,largeTab,thresholdButton,cleanButton;
    private ProgressBar progress;
    private ListView list;
    private RowAdapter adapter;
    private AlertDialog confirmation;
    private int threshold=100;
    private static final int[] THRESHOLDS={25,50,100,250,500};
    private static final class Row {
        final String header;final CleanerScan.Entry entry;final List<CleanerScan.Entry> group;
        Row(String header,CleanerScan.Entry e){this(header,e,Collections.emptyList());}
        Row(String header,CleanerScan.Entry e,List<CleanerScan.Entry> group){this.header=header;entry=e;this.group=group;}
    }
    LumenCleanerDialog(Context c,String catalog,BooleanSupplier authorized,boolean trash,Set<String> favorites,Consumer<ArrayList<CleanerScan.Entry>> onApproved,Runnable onClosed){
        super(c,android.R.style.Theme_Material_NoActionBar);
        this.catalog=catalog;this.authorized=authorized;this.trash=trash;this.favorites=new HashSet<>(favorites);this.onApproved=onApproved;this.onClosed=onClosed;palette=LumenUi.palette(c);
    }
    private int dp(float n){return LumenUi.dp(getContext(),n);}
    private String tr(int id){return getContext().getString(id);}
    private String fmt(int id,Object... args){return getContext().getString(id,args);}
    private String bytes(long value){return Formatter.formatFileSize(getContext(),value);}
    private TextView label(String text,int size,int color){TextView v=new TextView(getContext());v.setText(text);v.setTextSize(size);v.setTextColor(color);return v;}
    private Button button(int id,Runnable action,boolean primary){
        Button b=new Button(getContext());b.setText(id);b.setAllCaps(false);b.setMinHeight(dp(48));b.setMinimumWidth(0);b.setMinWidth(0);b.setTextSize(14);
        b.setTextColor(primary?palette.onAccent:palette.foreground);b.setBackgroundTintList(null);
        b.setBackground(LumenUi.controlRipple(getContext(),primary?palette.accent:palette.surface,14,primary?0:palette.controlOutline,primary?palette.onAccent:palette.accent,palette.ripple));
        b.setPadding(dp(10),dp(6),dp(10),dp(6));b.setOnClickListener(v->{if(!authorized.getAsBoolean()){dismiss();return;}action.run();});return b;
    }
    private void addWeighted(LinearLayout row,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(3),dp(3),dp(3),dp(3));row.addView(v,p);}
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);Context c=getContext();Window w=getWindow();
        if(w!=null){w.addFlags(WindowManager.LayoutParams.FLAG_SECURE);w.setStatusBarColor(palette.background);w.setNavigationBarColor(palette.background);if(palette.light)w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);}
        LinearLayout root=new LinearLayout(c);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(palette.background);root.setPadding(dp(12),dp(8),dp(12),dp(8));
        root.setOnApplyWindowInsetsListener((v,insets)->{
            if(Build.VERSION.SDK_INT>=30){android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(dp(12)+bars.left,dp(8)+bars.top,dp(12)+bars.right,dp(8)+bars.bottom);}
            else v.setPadding(dp(12)+insets.getSystemWindowInsetLeft(),dp(8)+insets.getSystemWindowInsetTop(),dp(12)+insets.getSystemWindowInsetRight(),dp(8)+insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        LinearLayout top=new LinearLayout(c);top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(LumenUi.icon(c,R.drawable.ic_lumen_back,tr(R.string.lumen_editor_close),this::dismiss,palette.foreground,palette.ripple),new LinearLayout.LayoutParams(dp(48),dp(48)));
        TextView title=LumenUi.heading(c,tr(R.string.lumen_cleaner_title),palette.foreground);top.addView(title,new LinearLayout.LayoutParams(0,-2,1));root.addView(top);
        // Keep the results and review actions reachable on short screens.
        android.widget.ScrollView optionScroll=new android.widget.ScrollView(c){
            @Override protected void onMeasure(int widthSpec,int heightSpec){
                int limit=Math.round(getResources().getDisplayMetrics().heightPixels*.38f);
                int available=View.MeasureSpec.getMode(heightSpec)==View.MeasureSpec.UNSPECIFIED
                        ?limit:Math.min(limit,View.MeasureSpec.getSize(heightSpec));
                super.onMeasure(widthSpec,View.MeasureSpec.makeMeasureSpec(available,View.MeasureSpec.AT_MOST));
            }
        };
        LinearLayout filters=new LinearLayout(c);filters.setOrientation(LinearLayout.VERTICAL);
        optionScroll.addView(filters);
        root.addView(optionScroll,new LinearLayout.LayoutParams(-1,-2));
        summary=label(tr(R.string.lumen_cleaner_intro),14,palette.secondary);summary.setPadding(dp(6),dp(8),dp(6),dp(8));filters.addView(summary);
        LinearLayout navigation=new LinearLayout(c);duplicatesTab=button(R.string.lumen_cleaner_duplicates,()->switchMode(false),false);largeTab=button(R.string.lumen_cleaner_large,()->switchMode(true),false);
        addWeighted(navigation,duplicatesTab);addWeighted(navigation,largeTab);filters.addView(navigation);
        LinearLayout options=new LinearLayout(c);scanButton=button(R.string.lumen_cleaner_scan,this::startScan,false);thresholdButton=button(R.string.lumen_cleaner_threshold,this::chooseThreshold,false);addWeighted(options,scanButton);addWeighted(options,thresholdButton);filters.addView(options);
        LinearLayout bulkRow=new LinearLayout(c);bulkButton=button(R.string.lumen_cleaner_bulk,this::selectBulk,false);addWeighted(bulkRow,bulkButton);filters.addView(bulkRow);
        bulkHint=label("",12,palette.secondary);bulkHint.setPadding(dp(5),0,dp(5),dp(5));filters.addView(bulkHint);
        status=label(tr(R.string.lumen_cleaner_ready),13,palette.secondary);status.setPadding(dp(5),dp(4),dp(5),dp(4));root.addView(status);
        progress=new ProgressBar(c,null,android.R.attr.progressBarStyleHorizontal);progress.setIndeterminate(true);progress.setVisibility(View.GONE);root.addView(progress,new LinearLayout.LayoutParams(-1,dp(8)));
        list=new ListView(c);list.setDivider(null);list.setCacheColorHint(android.graphics.Color.TRANSPARENT);list.setChoiceMode(ListView.CHOICE_MODE_NONE);
        adapter=new RowAdapter();list.setAdapter(adapter);list.setOnItemClickListener((parent,view,position,id)->{if(position>=0&&position<rows.size()&&rows.get(position).entry!=null&&Build.VERSION.SDK_INT>=30)toggle(rows.get(position).entry);});root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout footer=new LinearLayout(c);footer.setOrientation(LinearLayout.VERTICAL);
        selectionText=label("",14,palette.foreground);selectionText.setPadding(dp(4),dp(4),dp(4),dp(4));footer.addView(selectionText);
        LinearLayout buttons=new LinearLayout(c);addWeighted(buttons,button(R.string.lumen_cleaner_clear,()->{if(!busy){selected.clear();refreshSelection();adapter.notifyDataSetChanged();}},false));
        cleanButton=button(R.string.experience_review,this::confirmCleanup,true);addWeighted(buttons,cleanButton);footer.addView(buttons);
        cancelButton=button(R.string.lumen_rc5_cancel_analysis,this::cancelOperation,false);cancelButton.setVisibility(View.GONE);footer.addView(cancelButton,new LinearLayout.LayoutParams(-1,-2));root.addView(footer);
        setContentView(root);root.requestApplyInsets();switchMode(false);refreshSelection();
        setOnDismissListener(d->{closeResources();onClosed.run();});
    }
    @Override public void show(){super.show();Window w=getWindow();if(w!=null)w.setLayout(-1,-1);}
    private void secure(Dialog d){if(d.getWindow()!=null)d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);}
    private void closeResources(){
        if(closed)return;closed=true;++operationSerial;if(operation!=null)operation.cancel(true);worker.shutdownNow();thumbSignal.cancel();thumbnailWorker.shutdownNow();thumbnails.evictAll();ui.removeCallbacksAndMessages(null);
        if(confirmation!=null){confirmation.dismiss();confirmation=null;}selected.clear();rows.clear();result=null;bulkPlan=null;bulkEntries.clear();
    }
    @Override protected void onStop(){closeResources();super.onStop();}
    private boolean stopped(){return closed||Thread.currentThread().isInterrupted()||!authorized.getAsBoolean();}
    private void cancelOperation(){
        if(!busy||closed)return;++operationSerial;if(operation!=null){operation.cancel(true);operation=null;}
        busy=false;progress.setVisibility(View.GONE);status.setText(R.string.lumen_rc5_cancelled);refreshSelection();adapter.notifyDataSetChanged();
    }
    private boolean currentOperation(int token){return !closed&&token==operationSerial&&authorized.getAsBoolean();}
    private void startScan(){
        if(busy||closed)return;busy=true;selected.clear();rows.clear();result=null;bulkPlan=null;bulkEntries.clear();adapter.notifyDataSetChanged();refreshSelection();progress.setIndeterminate(true);progress.setVisibility(View.VISIBLE);status.setText(R.string.lumen_cleaner_scanning);
        summary.setText(R.string.lumen_cleaner_intro);
        summary.setTextColor(palette.secondary);
        summary.setTypeface(android.graphics.Typeface.DEFAULT);
        final android.content.ContentResolver resolver=getContext().getContentResolver();
        final int token=++operationSerial;
        operation=worker.submit(()->{
            try{
                final long[] last={0};
                // CleanerScan reports a zero at the start of each pass.
                final int[] pass={0};
                CleanerScan.Result found=CleanerScan.scan(resolver,catalog,()->stopped()||token!=operationSerial,(done,total)->{
                    if(done==0)pass[0]++;
                    final int phase=pass[0];
                    long now=SystemClock.elapsedRealtime();
                    if(done!=0&&now-last[0]<200&&done!=total)return;
                    last[0]=now;
                    ui.post(()->{
                        if(!currentOperation(token)||!busy)return;
                        progress.setIndeterminate(total<=0);
                        if(total>0){progress.setMax(total);progress.setProgress(done);}
                        status.setText(fmt(R.string.lumen_rc81_detail_mode,tr(phase>1?R.string.experience_matching:R.string.experience_listing),fmt(R.string.lumen_cleaner_progress,done,total)));
                    });
                });
                ui.post(()->{
                    if(!currentOperation(token))return;operation=null;result=found;buildBulkPlan();busy=false;progress.setVisibility(View.GONE);
                    summary.setTextColor(palette.accent);
                    summary.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                    summary.setText(fmt(R.string.lumen_cleaner_summary,found.scanned,found.groups.size(),bytes(found.duplicateBytes)));
                    status.setText(fmt(R.string.lumen_cleaner_report,found.hashed,found.skipped));rebuild();
                });
            }catch(Exception|OutOfMemoryError ex){ui.post(()->{if(currentOperation(token)){operation=null;busy=false;progress.setVisibility(View.GONE);status.setText(R.string.lumen_cleaner_failed);refreshSelection();}});}
        });
    }
    private void switchMode(boolean large){
        if(busy)return;largeMode=large;
        duplicatesTab.setSelected(!large);largeTab.setSelected(large);
        duplicatesTab.setBackground(LumenUi.controlRipple(getContext(),!large?palette.selected:palette.surface,14,!large?palette.accent:palette.controlOutline,palette.accent,palette.ripple));
        largeTab.setBackground(LumenUi.controlRipple(getContext(),large?palette.selected:palette.surface,14,large?palette.accent:palette.controlOutline,palette.accent,palette.ripple));
        thresholdButton.setVisibility(large?View.VISIBLE:View.GONE);thresholdButton.setText(fmt(R.string.lumen_cleaner_minimum,threshold));
        rebuild();
    }
    private void chooseThreshold(){
        if(busy)return;String[] labels=new String[THRESHOLDS.length];int checked=0;for(int i=0;i<labels.length;i++){labels[i]=THRESHOLDS[i]+" MiB";if(THRESHOLDS[i]==threshold)checked=i;}
        AlertDialog d=new AlertDialog.Builder(getContext()).setTitle(R.string.lumen_cleaner_threshold).setSingleChoiceItems(labels,checked,(dialog,index)->{threshold=THRESHOLDS[index];dialog.dismiss();switchMode(true);}).setNegativeButton(R.string.lumen_text_044,null).create();
        confirmation=d;d.setOnDismissListener(x->{if(confirmation==d)confirmation=null;});secure(d);d.show();
    }
    private void rebuild(){
        rows.clear();
        if(result!=null){
            if(largeMode){
                long min=threshold*1024L*1024;int count=0;long total=0;for(CleanerScan.Entry e:result.large)if(e.identity.size>=min){count++;total=CleanerRules.plus(total,e.identity.size);}
                rows.add(new Row(getContext().getResources().getQuantityString(R.plurals.lumen_cleaner_large_header,count,count,bytes(total)),null));
                for(CleanerScan.Entry e:result.large)if(e.identity.size>=min)rows.add(new Row(null,e));
            }else{
                int index=0;for(List<CleanerScan.Entry> group:result.groups){
                    rows.add(new Row(getContext().getResources().getQuantityString(R.plurals.lumen_cleaner_group,group.size(),++index,group.size(),bytes(group.get(0).identity.size)),null,group));
                    for(CleanerScan.Entry e:group)rows.add(new Row(null,e));
                }
            }
            if(rows.isEmpty())rows.add(new Row(tr(R.string.lumen_cleaner_empty),null));
        }
        adapter.notifyDataSetChanged();list.setSelection(0);refreshSelection();
    }
    private void buildBulkPlan(){
        bulkEntries.clear();
        List<List<String>> groups=new ArrayList<>();
        Set<String> protectedUris=new HashSet<>();
        if(result!=null)for(List<CleanerScan.Entry> group:result.groups){
            List<String> uris=new ArrayList<>();
            for(CleanerScan.Entry e:group){
                uris.add(e.uri());bulkEntries.put(e.uri(),e);
                if(favorites.contains(OrganizationStore.key(e.item)))protectedUris.add(e.uri());
            }
            groups.add(uris);
        }
        bulkPlan=CleanerRules.bulk(groups,protectedUris);
    }
    private void selectBulk(){
        if(busy||largeMode||bulkPlan==null||bulkPlan.selected.isEmpty()||Build.VERSION.SDK_INT<30||!authorized.getAsBoolean())return;
        final Runnable apply=()->{
            if(busy||largeMode||bulkPlan==null||!authorized.getAsBoolean())return;
            selected.clear();
            for(String uri:bulkPlan.selected){CleanerScan.Entry entry=bulkEntries.get(uri);if(entry!=null)selected.put(uri,entry);}
            refreshSelection();adapter.notifyDataSetChanged();
        };
        if(selected.isEmpty()){apply.run();return;}
        AlertDialog dialog=new AlertDialog.Builder(getContext()).setTitle(R.string.lumen_cleaner_bulk)
            .setMessage(R.string.lumen_cleaner_bulk_replace).setNegativeButton(R.string.lumen_text_044,null)
            .setPositiveButton(R.string.lumen_cleaner_bulk,(x,which)->apply.run()).create();
        confirmation=dialog;dialog.setOnDismissListener(x->{if(confirmation==dialog)confirmation=null;});secure(dialog);dialog.show();
    }
    private void toggle(CleanerScan.Entry e){
        if(busy||!authorized.getAsBoolean())return;
        if(selected.containsKey(e.uri()))selected.remove(e.uri());
        else{
            int groupSelected=0;for(CleanerScan.Entry other:e.group)if(selected.containsKey(other.uri()))groupSelected++;
            if(!CleanerRules.canSelect(selected.size(),e.group.size(),groupSelected)){
                Toast.makeText(getContext(),selected.size()>=CleanerRules.MAX_SELECTION?R.string.lumen_cleaner_limit:R.string.lumen_cleaner_keep,Toast.LENGTH_SHORT).show();adapter.notifyDataSetChanged();return;
            }
            selected.put(e.uri(),e);
        }
        refreshSelection();adapter.notifyDataSetChanged();
    }
    private void refreshSelection(){
        long total=0;for(CleanerScan.Entry e:selected.values())total=CleanerRules.plus(total,e.identity.size);
        selectionText.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        selectionText.setText(fmt(R.string.lumen_cleaner_selected,selected.size(),bytes(total)));
        cleanButton.setEnabled(!busy&&!selected.isEmpty()&&Build.VERSION.SDK_INT>=30);cleanButton.setAlpha(cleanButton.isEnabled()?1f:.45f);
        cancelButton.setVisibility(busy?View.VISIBLE:View.GONE);
        scanButton.setEnabled(!busy);duplicatesTab.setEnabled(!busy);largeTab.setEnabled(!busy);thresholdButton.setEnabled(!busy);
        boolean available=!largeMode&&bulkPlan!=null&&bulkPlan.eligible>0&&Build.VERSION.SDK_INT>=30;
        bulkButton.setVisibility(available?View.VISIBLE:View.GONE);bulkButton.setEnabled(available&&!busy);
        bulkHint.setVisibility(available?View.VISIBLE:View.GONE);
        if(available){bulkButton.setText(getContext().getResources().getQuantityString(R.plurals.lumen_cleaner_bulk_count,bulkPlan.selected.size(),bulkPlan.selected.size()));
            bulkHint.setText(fmt(R.string.lumen_cleaner_bulk_hint,bulkPlan.eligible,Math.max(0,bulkPlan.eligible-bulkPlan.selected.size())));}
    }
    private void confirmCleanup(){
        if(busy||selected.isEmpty()||Build.VERSION.SDK_INT<30)return;
        final ArrayList<CleanerScan.Entry> chosen=new ArrayList<>(selected.values());
        long total=0;for(CleanerScan.Entry e:chosen)total=CleanerRules.plus(total,e.identity.size);
        StringBuilder message=new StringBuilder(getContext().getResources().getQuantityString(trash?R.plurals.lumen_cleaner_confirm_trash:R.plurals.lumen_cleaner_confirm_delete,chosen.size(),chosen.size(),bytes(total)));
        message.append("\n\n").append(tr(R.string.lumen_cleaner_readable_warning)).append("\n\n");
        for(CleanerScan.Entry e:chosen)message.append("• ").append(e.identity.name).append(favorites.contains(OrganizationStore.key(e.item))?" · "+tr(R.string.lumen_cleaner_bulk_favorite):"").append(" · ").append(bytes(e.identity.size)).append("\n").append(e.identity.path).append("\n\n");
        AlertDialog d=new AlertDialog.Builder(getContext()).setTitle(trash?R.string.lumen_cleaner_trash:R.string.lumen_cleaner_delete).setMessage(message.toString()).setNegativeButton(R.string.lumen_text_044,null)
            .setPositiveButton(R.string.lumen_cleaner_review_confirm,(dialog,which)->verifyAndApprove(chosen)).create();
        confirmation=d;d.setOnDismissListener(x->{if(confirmation==d)confirmation=null;});secure(d);d.show();
    }
    private void verifyAndApprove(ArrayList<CleanerScan.Entry> chosen){
        if(busy||closed||!authorized.getAsBoolean())return;
        busy=true;refreshSelection();progress.setIndeterminate(true);progress.setVisibility(View.VISIBLE);status.setText(R.string.lumen_cleaner_verifying);
        final android.content.ContentResolver resolver=getContext().getContentResolver();
        final int token=++operationSerial;
        operation=worker.submit(()->{
            try{CleanerScan.verifySelection(resolver,chosen,()->stopped()||token!=operationSerial);ui.post(()->{
                if(!currentOperation(token))return;operation=null;busy=false;refreshSelection();onApproved.accept(chosen);
            });}
            catch(Exception|OutOfMemoryError ex){ui.post(()->{if(currentOperation(token)){operation=null;busy=false;progress.setVisibility(View.GONE);status.setText(R.string.lumen_cleaner_changed);selected.clear();refreshSelection();adapter.notifyDataSetChanged();}});}
        });
    }
    private final class RowAdapter extends BaseAdapter {
        public int getCount(){return rows.size();}
        public Object getItem(int position){return rows.get(position);}
        public long getItemId(int position){return position;}
        public int getViewTypeCount(){return 2;}
        public int getItemViewType(int position){return rows.get(position).entry==null?0:1;}
        public boolean isEnabled(int position){return !busy&&rows.get(position).entry!=null&&Build.VERSION.SDK_INT>=30;}
        public View getView(int position,View convert,ViewGroup parent){
            Row row=rows.get(position);
            if(row.entry==null){
                TextView t=convert instanceof TextView?(TextView)convert:label("",14,palette.accent);
                t.setAccessibilityHeading(true);int removing=0;for(CleanerScan.Entry e:row.group)if(selected.containsKey(e.uri()))removing++;
                t.setText(row.group.isEmpty()?row.header:row.header+"\n"+fmt(R.string.lumen_rc5_group_review,row.group.size()-removing,removing));t.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);t.setPadding(dp(6),dp(12),dp(6),dp(6));return t;
            }
            Holder holder;
            if(convert==null){
                LinearLayout item=new LinearLayout(getContext());item.setGravity(Gravity.CENTER_VERTICAL);item.setPadding(dp(6),dp(6),dp(6),dp(6));item.setBackground(LumenUi.shape(getContext(),palette.surface,12,0));
                ImageView thumb=new ImageView(getContext());thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);item.addView(thumb,new LinearLayout.LayoutParams(dp(56),dp(56)));
                LinearLayout texts=new LinearLayout(getContext());texts.setOrientation(LinearLayout.VERTICAL);texts.setPadding(dp(10),0,dp(4),0);
                TextView title=label("",14,palette.foreground),detail=label("",13,palette.secondary);title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);detail.setMaxLines(4);detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
                texts.addView(title);texts.addView(detail);item.addView(texts,new LinearLayout.LayoutParams(0,-2,1));
                CheckBox box=new CheckBox(getContext());box.setButtonTintList(android.content.res.ColorStateList.valueOf(palette.accent));box.setMinWidth(dp(48));box.setMinHeight(dp(48));item.addView(box);
                holder=new Holder(thumb,title,detail,box);item.setTag(holder);convert=item;
            }else holder=(Holder)convert.getTag();
            CleanerScan.Entry e=row.entry;holder.title.setText(e.identity.name);holder.detail.setText(fmt(R.string.lumen_rc81_cleaner_detail,bytes(e.identity.size),e.identity.mime,e.identity.path,(e.group.isEmpty()?"":"\n"+tr(selected.containsKey(e.uri())?R.string.lumen_rc5_remove_copy:R.string.lumen_rc5_keep_copy)),(favorites.contains(OrganizationStore.key(e.item))?" · "+tr(R.string.lumen_cleaner_bulk_favorite):"")));
            holder.box.setOnCheckedChangeListener(null);holder.box.setChecked(selected.containsKey(e.uri()));holder.box.setEnabled(!busy&&Build.VERSION.SDK_INT>=30);holder.box.setContentDescription(e.identity.name+", "+tr(selected.containsKey(e.uri())?R.string.lumen_rc5_remove_copy:R.string.lumen_rc5_keep_copy));
            holder.box.setOnCheckedChangeListener((button,checked)->toggle(e));
            bindThumb(holder.thumb,e);return convert;
        }
    }
    private static final class Holder {
        final ImageView thumb;final TextView title,detail;final CheckBox box;
        Holder(ImageView t,TextView a,TextView b,CheckBox c){thumb=t;title=a;detail=b;box=c;}
    }
    private void bindThumb(ImageView view,CleanerScan.Entry e){
        String uri=e.uri();if(uri.equals(view.getTag())&&view.getDrawable()!=null)return;view.setTag(uri);view.setImageDrawable(null);view.setBackgroundColor(palette.outline);
        Bitmap hit=thumbnails.get(uri);if(hit!=null){view.setImageBitmap(hit);return;}
        try{thumbnailWorker.execute(()->{
            if(stopped())return;
            try{
                Bitmap b=getContext().getContentResolver().loadThumbnail(Uri.parse(uri),new Size(96,96),thumbSignal);
                ui.post(()->{if(!closed&&authorized.getAsBoolean()){thumbnails.put(uri,b);if(uri.equals(view.getTag()))view.setImageBitmap(b);}});
            }catch(Exception|OutOfMemoryError ignored){}
        });}catch(RejectedExecutionException ignored){}
    }
}
