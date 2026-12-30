package io.galleryrs.app;

import android.app.*;
import android.content.*;
import android.content.res.*;
import android.database.ContentObserver;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.text.TextUtils;
import android.util.*;
import android.view.*;
import android.widget.*;
import android.annotation.TargetApi;
import java.util.*;
import java.util.concurrent.*;

/** Separate public-trash surface. State never crosses into the authenticated vault. */
// Android may instantiate this registered Activity on API 29, including task restoration.
// onCreate exits before creating the API-30 store or UI; callbacks also guard that state.
@TargetApi(Build.VERSION_CODES.R)
public final class TrashActivity extends Activity{
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final ThreadPoolExecutor thumbs=new ThreadPoolExecutor(2,2,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(48),new ThreadPoolExecutor.AbortPolicy());
    private final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>((int)Math.max(4L*1024*1024,Math.min(16L*1024*1024,Runtime.getRuntime().maxMemory()/16))){@Override protected int sizeOf(String k,Bitmap b){return b.getAllocationByteCount();}};
    private final IdentityHashMap<ImageView,Thumb> requests=new IdentityHashMap<>();
    private final ArrayList<TrashStore.Entry> entries=new ArrayList<>();
    private final LinkedHashSet<String> selected=new LinkedHashSet<>();
    private TrashStore store;
    private LinearLayout root,normalBar,selectionBar,trashSettings;
    private Switch trashSwitch;
    private TextView trashSettingDetail;
    private boolean syncingTrashSwitch;
    private TextView status,empty,selectionTitle;
    private ImageButton all,more;
    private TextView restore,delete;
    private LinearLayout selectionActions;
    private TrashGrid grid;
    private BaseAdapter adapter;
    private boolean light,foreground,loading,pendingConsent,observerRegistered;
    private volatile int generation;
    private volatile boolean destroyed;
    private String scope="",message="",anchorId="";
    private int anchorPosition=-1,anchorTop;
    private CancellationSignal signal;
    private AlertDialog dialog;
    private LumenPalette lumen;
    private int BG=0xff111318,FG=0xffeef1f8,PANEL=0xff1b1f27,ACCENT=0xffa9c7ff,SECONDARY=0xffb9c2d0;
    private static final int RESTORE=101,DELETE=102;
    private final Runnable refreshLater=()->{if(foreground&&!loading&&!pendingConsent)refresh();};
    private final ContentObserver observer=new ContentObserver(ui){
        @Override public void onChange(boolean selfChange){ui.removeCallbacks(refreshLater);ui.postDelayed(refreshLater,450);}
    };
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void palette(){
        lumen=LumenUi.palette(this);light=lumen.light;
        BG=lumen.background;FG=lumen.foreground;PANEL=lumen.surface;ACCENT=lumen.accent;SECONDARY=lumen.secondary;LumenUi.applyTheme(this,lumen);
    }
    private GradientDrawable rounded(int color,int radius){return LumenUi.shape(this,color,radius,0);}
    private TextView text(String value,int size,int color){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);return t;}
    private ImageButton icon(int res,String label,Runnable action){
        return LumenUi.icon(this,res,label,action,FG,lumen.ripple);
    }
    private void addIcon(LinearLayout bar,ImageButton b){bar.addView(b,new LinearLayout.LayoutParams(dp(48),dp(48)));}
    private LinearLayout bar(){LinearLayout b=new LinearLayout(this);b.setGravity(Gravity.CENTER_VERTICAL);b.setPadding(dp(4),0,dp(4),0);return b;}
    @Override protected void attachBaseContext(android.content.Context base){super.attachBaseContext(LumenLocale.wrap(base));}
    private String tr(int id){return getString(id);}
    @Override protected void onCreate(Bundle state){
        palette();super.onCreate(state);
        if(Build.VERSION.SDK_INT<30){finish();return;}
        store=new TrashStore(this);
        pendingConsent=state!=null&&state.getBoolean("pending_consent");
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(BG);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(light?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0);
        normalBar=bar();addIcon(normalBar,icon(R.drawable.ic_lumen_back,tr(R.string.lumen_text_014),this::finish));
        TextView heading=LumenUi.heading(this,tr(R.string.lumen_text_081),FG);normalBar.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        more=icon(R.drawable.ic_lumen_more,tr(R.string.lumen_text_201),this::menu);addIcon(normalBar,more);root.addView(normalBar,new LinearLayout.LayoutParams(-1,dp(LumenPalette.BAR)));
        selectionBar=bar();selectionBar.setBackgroundColor(PANEL);addIcon(selectionBar,icon(R.drawable.ic_lumen_close,tr(R.string.lumen_text_018),this::clearSelection));
        selectionTitle=text("",18,FG);selectionTitle.setSingleLine(true);selectionTitle.setEllipsize(TextUtils.TruncateAt.END);selectionBar.addView(selectionTitle,new LinearLayout.LayoutParams(0,-2,1));
        all=icon(R.drawable.ic_lumen_select_all,tr(R.string.lumen_text_019),this::selectAll);addIcon(selectionBar,all);
        selectionActions=new LinearLayout(this);
        selectionActions.setPadding(dp(10),dp(6),dp(10),dp(6));
        selectionActions.setBackgroundColor(PANEL);
        selectionActions.setVisibility(View.GONE);
        restore=LumenUi.pill(this,tr(R.string.lumen_text_026),()->confirm(snapshot(),false,false),lumen,false);
        restore.setTextColor(ACCENT);
        delete=LumenUi.pill(this,tr(R.string.lumen_text_040),()->confirm(snapshot(),true,false),lumen,false);
        delete.setTextColor(lumen.destructive());
        selectionActions.addView(restore,new LinearLayout.LayoutParams(0,-2,1));
        selectionActions.addView(delete,new LinearLayout.LayoutParams(0,-2,1));
        root.addView(selectionBar,new LinearLayout.LayoutParams(-1,dp(LumenPalette.BAR)));
        trashSettings=new LinearLayout(this);trashSettings.setOrientation(LinearLayout.VERTICAL);trashSettings.setPadding(dp(14),dp(6),dp(14),dp(10));trashSettings.setBackground(LumenUi.shape(this,PANEL,16,lumen.outline));
        trashSwitch=new Switch(this);trashSwitch.setText(tr(R.string.lumen_text_200));trashSwitch.setTextColor(FG);trashSwitch.setTextSize(16);trashSwitch.setMinHeight(dp(48));trashSwitch.setSaveEnabled(false);
        trashSwitch.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{ACCENT,SECONDARY}));
        trashSwitch.setTrackTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{light?0xffafc6ed:0xff405777,light?0xffdce2ed:0xff414650}));
        trashSettings.addView(trashSwitch,new LinearLayout.LayoutParams(-1,-2));
        trashSettingDetail=text("",12,SECONDARY);trashSettings.addView(trashSettingDetail,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout.LayoutParams settingParams=new LinearLayout.LayoutParams(-1,-2);settingParams.setMargins(dp(8),dp(4),dp(8),dp(4));root.addView(trashSettings,settingParams);
        trashSwitch.setOnCheckedChangeListener((button,checked)->{if(!syncingTrashSwitch)changeTrashSetting(checked);});
        syncTrashSetting();
        status=text(tr(R.string.lumen_text_202),13,SECONDARY);status.setPadding(dp(12),dp(8),dp(12),dp(8));root.addView(status);
        FrameLayout body=new FrameLayout(this);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        root.addView(selectionActions,new LinearLayout.LayoutParams(-1,-2));
        grid=new TrashGrid();grid.setNumColumns(GridView.AUTO_FIT);grid.setColumnWidth(dp(120));grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);grid.setHorizontalSpacing(dp(3));grid.setVerticalSpacing(dp(8));grid.setPadding(dp(4),0,dp(4),dp(4));grid.setClipToPadding(false);grid.setSaveEnabled(false);
        adapter=new TrashAdapter();grid.setAdapter(adapter);grid.setRecyclerListener(this::clearImages);
        grid.setOnItemClickListener((p,v,pos,id)->{if(!ready()||pos>=entries.size())return;TrashStore.Entry e=entries.get(pos);if(!selected.isEmpty())toggle(e);else details(e);});
        grid.setOnItemLongClickListener((p,v,pos,id)->{if(!ready()||pos>=entries.size())return false;toggle(entries.get(pos));return true;});
        body.addView(grid,new FrameLayout.LayoutParams(-1,-1));
        empty=text("",16,SECONDARY);empty.setGravity(Gravity.CENTER);empty.setPadding(dp(24),dp(24),dp(24),dp(24));body.addView(empty,new FrameLayout.LayoutParams(-1,-1));empty.setVisibility(View.GONE);
        root.setOnApplyWindowInsetsListener((v,insets)->{Insets b=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(b.left,b.top,b.right,b.bottom);return insets.consumeSystemWindowInsets();});
        setContentView(root);root.requestApplyInsets();updateSelection();
    }
    @Override protected void onSaveInstanceState(Bundle out){out.putBoolean("pending_consent",pendingConsent);super.onSaveInstanceState(out);}
    @Override protected void onResume(){
        super.onResume();if(Build.VERSION.SDK_INT<30||store==null)return;foreground=true;
        try{getContentResolver().registerContentObserver(Uri.parse("content://media/"),true,observer);observerRegistered=true;}catch(RuntimeException ignored){}
        if(!message.isEmpty()){Toast.makeText(this,message,Toast.LENGTH_LONG).show();message="";}
        if(pendingConsent){status.setText(tr(R.string.lumen_text_205));updateSelection();}else refresh();
    }
    @Override protected void onPause(){
        foreground=false;ui.removeCallbacks(refreshLater);
        if(observerRegistered){getContentResolver().unregisterContentObserver(observer);observerRegistered=false;}
        if(dialog!=null){dialog.dismiss();dialog=null;}
        if(grid!=null)invalidate();super.onPause();
    }
    @Override protected void onDestroy(){
        destroyed=true;ui.removeCallbacks(refreshLater);if(grid!=null)invalidate();worker.shutdownNow();thumbs.shutdownNow();super.onDestroy();
    }
    @Override public void onBackPressed(){if(!selected.isEmpty()){clearSelection();return;}super.onBackPressed();}
    private boolean ready(){return foreground&&!destroyed&&!loading&&!pendingConsent&&store!=null&&store.access()&&scope.equals(store.scope());}
    private void invalidate(){
        if(grid!=null&&grid.getChildCount()>0&&!entries.isEmpty()&&store!=null&&scope.equals(store.scope())){
            int pos=grid.getFirstVisiblePosition();if(pos>=0&&pos<entries.size()){anchorPosition=pos;anchorId=entries.get(pos).id();anchorTop=grid.getChildAt(0).getTop();}
        }
        generation++;if(signal!=null){signal.cancel();signal=null;}loading=false;
        grid.drag.stop();selected.clear();
        for(Thumb t:new ArrayList<>(requests.values()))t.cancel();requests.clear();thumbs.getQueue().clear();cache.evictAll();
        clearImages(grid);entries.clear();scope="";adapter.notifyDataSetChanged();updateSelection();
    }
    private void refresh(){
        if(Build.VERSION.SDK_INT<30||store==null||grid==null||!foreground||destroyed||pendingConsent)return;
        invalidate();
        if(!store.access()){anchorId="";anchorPosition=-1;status.setText(tr(R.string.lumen_text_114));showEmpty(tr(R.string.lumen_text_206));return;}
        final String expected=store.scope();final int token=generation;final CancellationSignal task=new CancellationSignal();signal=task;loading=true;
        status.setText(tr(R.string.lumen_text_203));showEmpty(tr(R.string.lumen_text_204));updateSelection();
        worker.submit(()->{
            List<TrashStore.Entry> result=null;
            try{result=store.list(expected,task);}catch(Exception ignored){}
            final List<TrashStore.Entry> loaded=result;
            ui.post(()->{
                if(token!=generation||!foreground||destroyed)return;loading=false;signal=null;
                if(!expected.equals(store.scope())){refresh();return;}
                if(loaded==null){status.setText(tr(R.string.lumen_text_207));showEmpty(tr(R.string.lumen_text_208));updateSelection();return;}
                entries.addAll(loaded);scope=expected;adapter.notifyDataSetChanged();
                long total=0;int photos=0;for(TrashStore.Entry e:entries){total=CleanerRules.plus(total,e.size);if(e.mime.startsWith("image/"))photos++;}
                status.setText(getString(R.string.lumen_rc81_trash_status,getString(R.string.lumen_rc5_trash_summary,entries.size(),android.text.format.Formatter.formatFileSize(this,total),photos,entries.size()-photos),store.accessLabel(),tr(R.string.lumen_rc5_expiry_order)));
                if(entries.isEmpty())showEmpty(tr(R.string.lumen_text_209));else{empty.setVisibility(View.GONE);grid.setVisibility(View.VISIBLE);
                    if(anchorPosition>=0){int pos=Math.min(anchorPosition,entries.size()-1);for(int i=0;i<entries.size();i++)if(entries.get(i).id().equals(anchorId)){pos=i;break;}grid.setSelectionFromTop(pos,anchorTop);}
                }
                anchorId="";anchorPosition=-1;updateSelection();
            });
        });
    }
    private void showEmpty(String value){empty.setText(value);empty.setVisibility(View.VISIBLE);grid.setVisibility(View.GONE);}
    private boolean useTrash(){return getSharedPreferences("lumen_ui",MODE_PRIVATE).getBoolean("public_trash_enabled",true);}
    private boolean canChangeTrashSetting(){return foreground&&!destroyed&&!loading&&!pendingConsent&&selected.isEmpty();}
    private void syncTrashSetting(){
        if(trashSwitch==null)return;
        boolean enabled=useTrash();syncingTrashSwitch=true;
        try{trashSwitch.setChecked(enabled);}finally{syncingTrashSwitch=false;}
        trashSwitch.setEnabled(canChangeTrashSetting());
        trashSettingDetail.setText(enabled?tr(R.string.lumen_text_210):tr(R.string.lumen_text_211));
        trashSettings.setVisibility(selected.isEmpty()?View.VISIBLE:View.GONE);
    }
    private void changeTrashSetting(boolean enabled){
        // Keep the visual switch consistent with the saved preference until confirmed.
        syncTrashSetting();
        if(!canChangeTrashSetting()||enabled==useTrash())return;
        if(enabled){saveTrashSetting(true);return;}
        showDialog(new AlertDialog.Builder(this).setTitle(tr(R.string.lumen_text_212))
            .setMessage(tr(R.string.lumen_text_251))
            .setNegativeButton(tr(R.string.lumen_text_044),null).setPositiveButton(tr(R.string.lumen_text_213),(d,n)->saveTrashSetting(false)).create());
    }
    private void saveTrashSetting(boolean enabled){
        if(!canChangeTrashSetting())return;
        getSharedPreferences("lumen_ui",MODE_PRIVATE).edit().putBoolean("public_trash_enabled",enabled).apply();
        syncTrashSetting();
        Toast.makeText(this,enabled?tr(R.string.lumen_text_214):tr(R.string.lumen_text_215),Toast.LENGTH_SHORT).show();
    }
    private void menu(){
        if(!foreground||pendingConsent)return;
        PopupMenu p=new PopupMenu(this,more);p.getMenu().add(0,1,0,tr(R.string.lumen_text_078)).setEnabled(!loading);
        p.getMenu().add(0,2,1,tr(entries.size()>StorageBatch.LIMIT?R.string.lumen_rc5_empty_partial:R.string.experience_empty_trash)).setEnabled(ready()&&!entries.isEmpty());
        p.setOnMenuItemClickListener(item->{if(item.getItemId()==1)refresh();else if(ready())confirm(StorageBatch.first(entries),true,true);return true;});p.show();
    }
    private String expires(TrashStore.Entry e){
        if(e.expires<=0||e.expires>Long.MAX_VALUE/1000L)return "Caducidad no disponible";
        return "Vence: "+java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(new Date(e.expires*1000L));
    }
    private void showDialog(AlertDialog value){
        if(dialog!=null)dialog.dismiss();dialog=value;value.setOnDismissListener(d->{if(dialog==value)dialog=null;});value.show();
    }
    private void details(TrashStore.Entry e){
        if(!ready())return;
        ArrayList<TrashStore.Entry> one=new ArrayList<>();one.add(e);
        showDialog(new AlertDialog.Builder(this).setTitle(e.name).setMessage(e.mime+"\n"+android.text.format.Formatter.formatFileSize(this,e.size)+"\n"+expires(e)+(e.path.isEmpty()?"":"\nÁlbum: "+e.path))
            .setNeutralButton(tr(R.string.lumen_text_044),null).setPositiveButton(tr(R.string.lumen_text_042),(d,n)->confirm(one,false,false)).setNegativeButton(tr(R.string.lumen_text_038),(d,n)->confirm(one,true,false)).create());
    }
    private void confirm(ArrayList<TrashStore.Entry> list,boolean permanent,boolean emptyAll){
        if(!ready()||list.isEmpty())return;
        int limit=StorageBatch.LIMIT;
        if(list.size()>limit){Toast.makeText(this,getString(R.string.lumen_rc7_limit,limit),Toast.LENGTH_LONG).show();return;}
        final int token=generation;final String expected=scope;
        String title=emptyAll?tr(entries.size()>StorageBatch.LIMIT?R.string.lumen_rc5_empty_partial:R.string.experience_empty_trash):permanent?tr(R.string.lumen_text_040):tr(R.string.lumen_text_043);
        String detail=permanent?getString(R.string.lumen_rc7_trash_delete,list.size()):getString(R.string.lumen_rc7_restore,list.size());
        if(emptyAll)detail+="\n\n"+getString(R.string.lumen_rc5_empty_batch,list.size(),Math.max(0,entries.size()-list.size()));
        showDialog(new AlertDialog.Builder(this).setTitle(title).setMessage(detail).setNegativeButton(tr(R.string.lumen_text_044),null)
            .setPositiveButton(permanent?tr(R.string.lumen_text_040):tr(R.string.lumen_text_042),(d,n)->{if(token==generation&&ready()&&expected.equals(scope))request(list,permanent,expected);}).create());
    }
    private void request(ArrayList<TrashStore.Entry> list,boolean permanent,String expected){
        if(!ready())return;
        final int token=generation;CancellationSignal task=new CancellationSignal();signal=task;loading=true;updateSelection();status.setText(tr(R.string.lumen_text_216));
        worker.submit(()->{
            PendingIntent request=null;
            try{request=store.request(list,permanent,expected,task);}catch(Exception ignored){}
            final PendingIntent consent=request;
            ui.post(()->{
                if(token!=generation||!foreground||destroyed)return;
                signal=null;loading=false;
                if(consent==null||!expected.equals(store.scope())){Toast.makeText(this,"La selección cambió o no está disponible. Actualiza y vuelve a intentar.",Toast.LENGTH_LONG).show();refresh();return;}
                try{
                    pendingConsent=true;updateSelection();status.setText(tr(R.string.lumen_text_205));
                    startIntentSenderForResult(consent.getIntentSender(),permanent?DELETE:RESTORE,null,0,0,0);
                }catch(Exception e){pendingConsent=false;Toast.makeText(this,tr(R.string.lumen_rc7_consent_failed),Toast.LENGTH_LONG).show();refresh();}
            });
        });
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(Build.VERSION.SDK_INT<30||store==null||grid==null||(request!=RESTORE&&request!=DELETE))return;
        pendingConsent=false;
        message=result==RESULT_OK?(request==RESTORE?tr(R.string.lumen_text_219):tr(R.string.lumen_text_220)):tr(R.string.lumen_text_217);
        if(foreground){Toast.makeText(this,message,Toast.LENGTH_LONG).show();message="";refresh();}
    }
    private void toggle(TrashStore.Entry e){if(!ready())return;if(!selected.remove(e.id())&&!StorageBatch.add(selected,e.id()))Toast.makeText(this,R.string.lumen_rc5_batch_limit,Toast.LENGTH_SHORT).show();updateSelection();}
    private void clearSelection(){selected.clear();grid.drag.stop();updateSelection();}
    private void selectAll(){if(!ready())return;if(selected.size()==Math.min(entries.size(),StorageBatch.LIMIT))clearSelection();else{for(TrashStore.Entry e:entries)StorageBatch.add(selected,e.id());if(entries.size()>StorageBatch.LIMIT)Toast.makeText(this,R.string.lumen_rc5_batch_limit,Toast.LENGTH_SHORT).show();updateSelection();}}
    private ArrayList<TrashStore.Entry> snapshot(){
        ArrayList<TrashStore.Entry> list=new ArrayList<>();if(!ready())return list;
        for(TrashStore.Entry e:entries)if(selected.contains(e.id()))list.add(e);
        if(list.size()!=selected.size())list.clear();return list;
    }
    private void addDrag(Collection<String> ids){if(ready()&&!selected.isEmpty()&&StorageBatch.addAll(selected,ids))updateSelection();}
    private java.util.List<View> tiles(View row){
        if(row instanceof LinearLayout&&((LinearLayout)row).getChildCount()>0)return Collections.singletonList(((LinearLayout)row).getChildAt(0));
        return Collections.emptyList();
    }
    private void updateSelection(){
        boolean selecting=!selected.isEmpty(),enabled=ready()&&selecting;
        normalBar.setVisibility(selecting?View.GONE:View.VISIBLE);selectionBar.setVisibility(selecting?View.VISIBLE:View.GONE);selectionTitle.setText(getString(R.string.lumen_rc5_selection,selected.size(),StorageBatch.LIMIT));
        selectionActions.setVisibility(selecting?View.VISIBLE:View.GONE);
        for(View b:new View[]{restore,delete,all}){b.setEnabled(enabled);b.setAlpha(enabled?1f:0.4f);}
        all.setColorFilter(selecting&&selected.size()==Math.min(entries.size(),StorageBatch.LIMIT)?ACCENT:FG);
        syncTrashSetting();
        if(grid!=null)for(int i=0;i<grid.getChildCount();i++)for(View v:tiles(grid.getChildAt(i)))if(v instanceof FrameLayout&&v.getTag() instanceof String)decorate((FrameLayout)v,(String)v.getTag());
    }
    private void decorate(FrameLayout tile,String id){
        tile.setTag(id);boolean checked=selected.contains(id);GradientDrawable border=rounded(light?0x22345da8:0x33a9c7ff,0);border.setStroke(dp(3),ACCENT);tile.setForeground(checked?border:null);
        TextView mark=tile.findViewWithTag("trash_mark");mark.setVisibility(selected.isEmpty()?View.GONE:View.VISIBLE);mark.setText(checked?"✓":"");mark.setTextColor(light?Color.WHITE:BG);
        GradientDrawable dot=rounded(checked?ACCENT:0x66000000,20);if(!checked)dot.setStroke(dp(2),Color.WHITE);mark.setBackground(dot);
    }
    private final class TrashGrid extends GridView{
        final LumenSelectionDrag drag=new LumenSelectionDrag(this,TrashActivity.this::ready,()->!selected.isEmpty(),TrashActivity.this::tiles,TrashActivity.this::addDrag,()->{});
        TrashGrid(){super(TrashActivity.this);}
        @Override public boolean dispatchTouchEvent(MotionEvent event){if(drag.handle(event,e->super.dispatchTouchEvent(e)))return true;return super.dispatchTouchEvent(event);}
    }
    private final class Square extends FrameLayout{
        Square(){super(TrashActivity.this);}
        @Override protected void onMeasure(int w,int h){super.onMeasure(w,MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(w),MeasureSpec.EXACTLY));}
    }
    private final class TrashAdapter extends BaseAdapter{
        public int getCount(){return entries.size();}
        public Object getItem(int pos){return entries.get(pos);}
        public long getItemId(int pos){return pos;}
        public View getView(int pos,View recycled,ViewGroup parent){
            LinearLayout cell;FrameLayout tile;ImageView image;TextView badge,name,date;
            if(recycled==null){
                cell=new LinearLayout(TrashActivity.this);cell.setOrientation(LinearLayout.VERTICAL);tile=new Square();tile.setBackgroundColor(PANEL);
                image=new ImageView(TrashActivity.this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);tile.addView(image,new FrameLayout.LayoutParams(-1,-1));
                badge=text("▶",13,Color.WHITE);badge.setGravity(Gravity.CENTER);badge.setBackground(rounded(0xaa000000,8));FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(dp(28),dp(22),Gravity.BOTTOM|Gravity.END);bp.setMargins(0,0,dp(4),dp(4));tile.addView(badge,bp);
                TextView mark=text("",16,Color.WHITE);mark.setTag("trash_mark");mark.setGravity(Gravity.CENTER);mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);FrameLayout.LayoutParams mp=new FrameLayout.LayoutParams(dp(26),dp(26),Gravity.TOP|Gravity.END);mp.setMargins(0,dp(4),dp(4),0);tile.addView(mark,mp);
                cell.addView(tile,new LinearLayout.LayoutParams(-1,-2));name=text("",14,FG);name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.END);name.setPadding(dp(4),dp(3),dp(4),0);cell.addView(name);
                date=text("",13,SECONDARY);date.setMaxLines(2);date.setEllipsize(TextUtils.TruncateAt.END);date.setPadding(dp(4),0,dp(4),dp(4));cell.addView(date);cell.setLayoutParams(new AbsListView.LayoutParams(-1,-2));
            }else{cell=(LinearLayout)recycled;tile=(FrameLayout)cell.getChildAt(0);image=(ImageView)tile.getChildAt(0);badge=(TextView)tile.getChildAt(1);name=(TextView)cell.getChildAt(1);date=(TextView)cell.getChildAt(2);}
            TrashStore.Entry e=entries.get(pos);cancelThumb(image);
            name.setText(e.name);date.setText(expires(e));boolean video=e.mime.startsWith("video/");badge.setVisibility(video?View.VISIBLE:View.GONE);tile.setContentDescription(e.name+", "+expires(e));
            decorate(tile,e.id());image.setImageResource(video?R.drawable.ic_lumen_play:R.drawable.ic_lumen_photos);image.setColorFilter(SECONDARY);image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            requestThumb(e,image);return cell;
        }
    }
    private void clearImages(View view){if(view instanceof ImageView)cancelThumb((ImageView)view);else if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)clearImages(group.getChildAt(i));}}
    private void cancelThumb(ImageView image){Thumb old=requests.remove(image);if(old!=null)old.cancel();image.setTag(null);image.setImageDrawable(null);}
    private void displayThumb(ImageView image,Bitmap bitmap){image.clearColorFilter();image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setImageBitmap(bitmap);}
    private void requestThumb(TrashStore.Entry e,ImageView image){
        if(!ready())return;String id=e.id()+":"+e.generation;image.setTag(id);Bitmap hit=cache.get(id);if(hit!=null){displayThumb(image,hit);return;}
        Thumb task=new Thumb(e,image,id,generation);requests.put(image,task);try{thumbs.execute(task);}catch(RejectedExecutionException ignored){requests.remove(image);task.cancel();}
    }
    private final class Thumb implements Runnable{
        final TrashStore.Entry entry;final ImageView image;final String id;final int token;final CancellationSignal cancel=new CancellationSignal();
        Thumb(TrashStore.Entry e,ImageView image,String id,int token){entry=e;this.image=image;this.id=id;this.token=token;}
        void cancel(){cancel.cancel();thumbs.remove(this);}
        public void run(){
            Bitmap bitmap=null;try{if(!cancel.isCanceled()&&token==generation&&!destroyed)bitmap=getContentResolver().loadThumbnail(entry.uri,new Size(240,240),cancel);}catch(Exception|OutOfMemoryError ignored){}
            final Bitmap result=bitmap;ui.post(()->{if(requests.get(image)!=this)return;requests.remove(image);if(result!=null&&ready()&&token==generation&&!cancel.isCanceled()&&id.equals(image.getTag())){cache.put(id,result);displayThumb(image,result);}});
        }
    }
}
