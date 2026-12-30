package io.galleryrs.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.format.Formatter;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

/** Local settings. Files are selected explicitly through Android's document picker. */
public final class LocalSettingsActivity extends Activity {
    private static final int EXPORT=110,IMPORT=111;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private volatile boolean resumed,destroyed;
    private volatile int generation;
    private CancellationSignal statsSignal;
    private Future<?> statsTask;
    private boolean busy;
    private LumenPalette palette;
    private TextView storage,cache,operation;
    private Button refresh,clear,clearRam,exportButton,importButton,saveButton,discardButton;
    private SettingsPreview appearancePreview;
    private TextView draftStatus,previewDescription,compactPreview,widePreview;
    private boolean previewWide,skipDraftState;
    private Map<String,Object> savedAppearance;
    private Switch featured,trash;
    private Spinner themes,languages,starts,navs,density,vaultDensity;
    private Uri pendingUri;
    private int pendingAction;
    private AlertDialog prompt;
    private final Runnable refreshLater=()->{if(resumed&&!busy)refreshStats();};
    private final android.database.ContentObserver observer=new android.database.ContentObserver(ui){
        @Override public void onChange(boolean selfChange,Uri uri){if(resumed&&!busy){generation++;if(statsSignal!=null)statsSignal.cancel();if(statsTask!=null)statsTask.cancel(true);storage.setText(R.string.lumen_local_loading);ui.removeCallbacks(refreshLater);ui.postDelayed(refreshLater,350);}}
    };
    private boolean observing;
    @Override protected void attachBaseContext(Context base){super.attachBaseContext(LumenLocale.wrap(base));}
    private int dp(float n){return LumenUi.dp(this,n);}
    private String tr(int id){return getString(id);}
    private String size(long n){return Formatter.formatFileSize(this,Math.max(0,n));}
    private TextView text(String s,int sp,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);return t;}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout card(LinearLayout root,int title){
        LinearLayout l=vertical();l.setPadding(dp(16),dp(12),dp(16),dp(12));l.setBackground(LumenUi.shape(this,palette.surface,18,palette.outline));
        TextView h=text(tr(title),18,palette.accent);h.setTypeface(android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL));h.setAccessibilityHeading(true);l.addView(h);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,0,0,dp(12));root.addView(l,p);return l;
    }
    private void note(LinearLayout parent,int id){TextView t=text(tr(id),13,palette.secondary);t.setPadding(0,dp(8),0,dp(8));parent.addView(t);}
    private Button action(LinearLayout parent,int title,Runnable run,boolean primary){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(14);b.setMinHeight(dp(48));b.setTextColor(primary?palette.onAccent:palette.foreground);b.setBackgroundTintList(null);
        b.setBackground(LumenUi.controlRipple(this,primary?palette.accent:palette.background,14,primary?0:palette.controlOutline,primary?palette.onAccent:palette.accent,palette.ripple));
        b.setPadding(dp(10),dp(8),dp(10),dp(8));b.setOnClickListener(v->{if(resumed&&!busy)run.run();});
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(6),0,0);parent.addView(b,p);return b;
    }
    private Spinner choice(LinearLayout parent,int title,String[] labels,int index){
        TextView label=text(tr(title),13,palette.secondary);label.setPadding(0,dp(10),0,0);parent.addView(label);
        Spinner spinner=new Spinner(this);spinner.setId(View.generateViewId());spinner.setSaveEnabled(false);spinner.setMinimumHeight(dp(48));spinner.setContentDescription(tr(title));label.setLabelFor(spinner.getId());
        ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,labels){
            @Override public View getView(int pos,View old,ViewGroup group){View v=super.getView(pos,old,group);if(v instanceof TextView)((TextView)v).setTextColor(palette.foreground);return v;}
        };adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);spinner.setAdapter(adapter);spinner.setSelection(index);parent.addView(spinner,new LinearLayout.LayoutParams(-1,-2));return spinner;
    }
    private Map<String,Object> draft(){
        Map<String,Object> p=new LinkedHashMap<>();
        p.put("language",LumenLanguage.MODES[Math.max(0,languages.getSelectedItemPosition())]);
        p.put("theme",LumenCustomization.THEMES[Math.max(0,themes.getSelectedItemPosition())]);
        p.put("start_section",LumenCustomization.START[Math.max(0,starts.getSelectedItemPosition())]);
        p.put("navigation_mode",LumenCustomization.NAV[Math.max(0,navs.getSelectedItemPosition())]);
        p.put("timeline_density",2+Math.max(0,density.getSelectedItemPosition()));
        p.put("vault_density",2+Math.max(0,vaultDensity.getSelectedItemPosition()));p.put("featured_photo",featured.isChecked());
        return LocalPreferenceRules.normalize(p);
    }
    private boolean dirty(){return savedAppearance!=null&&!LocalPreferenceRules.changedKeys(savedAppearance,draft()).isEmpty();}
    private void setDraft(Map<String,Object> p){
        themes.setSelection(LumenCustomization.choice(LumenCustomization.THEMES,(String)p.get("theme"),2));
        languages.setSelection(LumenCustomization.choice(LumenLanguage.MODES,(String)p.get("language"),0));
        starts.setSelection(LumenCustomization.choice(LumenCustomization.START,(String)p.get("start_section"),0));
        navs.setSelection(LumenCustomization.choice(LumenCustomization.NAV,(String)p.get("navigation_mode"),0));
        density.setSelection((Integer)p.get("timeline_density")-2);vaultDensity.setSelection((Integer)p.get("vault_density")-2);
        featured.setChecked((Boolean)p.get("featured_photo"));updateDraft();
    }
    private void updateDraft(){
        if(appearancePreview==null||draftStatus==null||saveButton==null||discardButton==null)return;
        Map<String,Object> p=draft();
        boolean night=(getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;
        appearancePreview.render(p,previewWide?720:360,previewWide,night);
        final int publicColumns=(Integer)p.get("timeline_density");
        final int privateColumns=(Integer)p.get("vault_density");
        previewDescription.setText(getString(R.string.lumen_rc6_preview_description,publicColumns,privateColumns,
            tr(LumenCustomization.sideNavigation((String)p.get("navigation_mode"),previewWide?720:360,previewWide)?R.string.lumen_rc6_side:R.string.lumen_rc6_bottom)));
        for(TextView control:new TextView[]{compactPreview,widePreview}){boolean active=control==widePreview?previewWide:!previewWide;control.setSelected(active);control.setTextColor(active?palette.accent:palette.foreground);control.setBackground(LumenUi.controlRipple(this,active?palette.selected:palette.surface,16,active?palette.accent:palette.controlOutline,palette.accent,palette.ripple));control.setEnabled(!busy);}
        boolean changed=dirty();draftStatus.setText(changed?R.string.lumen_rc6_unsaved:R.string.lumen_rc6_saved);
        saveButton.setEnabled(changed&&!busy);discardButton.setEnabled(changed&&!busy);
    }
    private void addAppearancePreview(LinearLayout parent){
        note(parent,R.string.lumen_rc6_preview_note);
        LinearLayout layouts=new LinearLayout(this);
        compactPreview=LumenUi.pill(this,tr(R.string.lumen_rc6_phone),()->{if(!busy){previewWide=false;updateDraft();}},palette,false);
        widePreview=LumenUi.pill(this,tr(R.string.lumen_rc6_wide),()->{if(!busy){previewWide=true;updateDraft();}},palette,false);
        layouts.addView(compactPreview,new LinearLayout.LayoutParams(0,-2,1));layouts.addView(widePreview,new LinearLayout.LayoutParams(0,-2,1));parent.addView(layouts);
        appearancePreview=new SettingsPreview(this);parent.addView(appearancePreview,new LinearLayout.LayoutParams(-1,-2));
        previewDescription=text("",13,palette.secondary);previewDescription.setPadding(0,dp(6),0,dp(6));parent.addView(previewDescription);
        draftStatus=text("",13,palette.accent);draftStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);parent.addView(draftStatus);
        AdapterView.OnItemSelectedListener listener=new AdapterView.OnItemSelectedListener(){
            @Override public void onNothingSelected(AdapterView<?> view){}
            @Override public void onItemSelected(AdapterView<?> view,View row,int position,long id){updateDraft();}
        };
        for(Spinner spinner:new Spinner[]{themes,languages,starts,navs,density,vaultDensity})spinner.setOnItemSelectedListener(listener);
        featured.setOnCheckedChangeListener((button,checked)->updateDraft());
    }
    private void leaveSettings(){
        if(busy){toast(R.string.lumen_rc6_busy);return;}
        if(!dirty()){finish();return;}
        showPrompt(new AlertDialog.Builder(this).setTitle(R.string.lumen_rc6_unsaved).setMessage(R.string.lumen_rc6_discard_message)
            .setNegativeButton(R.string.lumen_text_044,null).setPositiveButton(R.string.lumen_rc6_discard,(d,w)->finish()).create());
    }
    @Override public void onBackPressed(){leaveSettings();}
    private Switch toggle(LinearLayout parent,int label,boolean checked){
        Switch sw=new Switch(this);sw.setText(label);sw.setTextColor(palette.foreground);sw.setMinHeight(dp(48));sw.setChecked(checked);parent.addView(sw,new LinearLayout.LayoutParams(-1,-2));return sw;
    }
    @Override public void onCreate(Bundle state){
        palette=LumenUi.palette(this);LumenUi.applyTheme(this,palette);super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);getWindow().setStatusBarColor(palette.background);getWindow().setNavigationBarColor(palette.background);
        getWindow().getDecorView().setSystemUiVisibility(palette.light?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0);
        LinearLayout root=vertical();root.setBackgroundColor(palette.background);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            if(Build.VERSION.SDK_INT>=30){android.graphics.Insets b=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(b.left,b.top,b.right,b.bottom);}
            else v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(8),dp(4),dp(8),dp(4));
        header.addView(LumenUi.icon(this,R.drawable.ic_lumen_back,tr(R.string.lumen_editor_close),this::leaveSettings,palette.foreground,palette.ripple),new LinearLayout.LayoutParams(dp(48),dp(48)));
        header.addView(LumenUi.heading(this,tr(R.string.lumen_local_title),palette.foreground),new LinearLayout.LayoutParams(0,-2,1));root.addView(header);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);LinearLayout body=vertical();body.setPadding(dp(12),dp(8),dp(12),dp(12));scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        Map<String,Object> p=LocalPreferences.read(this);savedAppearance=p;
        android.content.res.Configuration config=getResources().getConfiguration();
        boolean wide=AccessibleLayout.twoColumnSettings(config.screenWidthDp,config.fontScale);
        previewWide=LumenCustomization.wideMosaic(config.screenWidthDp,config.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE);
        LinearLayout primary=body,secondary=body;
        if(wide){LinearLayout columns=new LinearLayout(this);columns.setGravity(Gravity.TOP);body.addView(columns,new LinearLayout.LayoutParams(-1,-2));
            primary=vertical();secondary=vertical();LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,-2,1);left.setMargins(0,0,dp(6),0);columns.addView(primary,left);
            LinearLayout.LayoutParams right=new LinearLayout.LayoutParams(0,-2,1);right.setMargins(dp(6),0,0,0);columns.addView(secondary,right);}
        LinearLayout appearance=card(primary,R.string.lumen_local_appearance);
        languages=choice(appearance,R.string.lumen_text_254,new String[]{tr(R.string.lumen_text_255),tr(R.string.lumen_text_256),tr(R.string.lumen_text_257)},LumenCustomization.choice(LumenLanguage.MODES,(String)p.get("language"),0));
        themes=choice(appearance,R.string.lumen_text_060,new String[]{tr(R.string.lumen_text_061),tr(R.string.lumen_text_062),tr(R.string.lumen_text_063),"AMOLED"},LumenCustomization.choice(LumenCustomization.THEMES,(String)p.get("theme"),2));
        starts=choice(appearance,R.string.lumen_text_064,new String[]{tr(R.string.lumen_text_001),tr(R.string.lumen_text_002),tr(R.string.lumen_text_003)},LumenCustomization.choice(LumenCustomization.START,(String)p.get("start_section"),0));
        navs=choice(appearance,R.string.lumen_text_065,new String[]{tr(R.string.lumen_text_066),tr(R.string.lumen_text_067)},LumenCustomization.choice(LumenCustomization.NAV,(String)p.get("navigation_mode"),0));
        String[] densities={"2","3","4","5","6"};
        density=choice(appearance,R.string.lumen_text_068,densities,(Integer)p.get("timeline_density")-2);
        vaultDensity=choice(appearance,R.string.lumen_local_vault_density,densities,(Integer)p.get("vault_density")-2);
        featured=toggle(appearance,R.string.lumen_text_075,(Boolean)p.get("featured_photo"));
        addAppearancePreview(appearance);
        saveButton=action(appearance,R.string.lumen_text_048,this::saveAppearance,true);
        discardButton=action(appearance,R.string.lumen_rc6_discard,()->setDraft(savedAppearance),false);
        LinearLayout privacy=card(secondary,R.string.lumen_local_privacy);
        trash=toggle(privacy,R.string.lumen_local_trash,LocalPreferences.prefs(this).getBoolean("public_trash_enabled",true));
        trash.setEnabled(Build.VERSION.SDK_INT>=30);trash.setOnClickListener(v->{if(!resumed||busy){trash.setChecked(LocalPreferences.prefs(this).getBoolean("public_trash_enabled",true));return;}changeTrash(trash.isChecked());});
        note(privacy,R.string.lumen_local_trash_note);
        action(privacy,R.string.lumen_local_permissions,()->{
            try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}catch(RuntimeException e){toast(R.string.lumen_local_failed);}
        },false);
        LinearLayout space=card(secondary,R.string.lumen_local_storage);
        storage=text(tr(R.string.lumen_local_loading),14,palette.foreground);storage.setPadding(0,dp(8),0,dp(8));space.addView(storage);
        refresh=action(space,R.string.lumen_local_refresh,this::refreshStats,false);
        LinearLayout caches=card(secondary,R.string.lumen_local_cache);
        cache=text(tr(R.string.lumen_local_loading),14,palette.foreground);cache.setPadding(0,dp(8),0,dp(8));caches.addView(cache);note(caches,R.string.lumen_local_cache_note);
        note(caches,R.string.lumen_rc6_cache_scope);
        clearRam=action(caches,R.string.lumen_rc6_clear_ram,()->confirmClear(false),false);
        clear=action(caches,R.string.lumen_rc6_rebuild_index,()->confirmClear(true),false);
        LinearLayout backup=card(secondary,R.string.lumen_local_backup);
        note(backup,R.string.lumen_local_backup_note);note(backup,R.string.lumen_rc6_saved_only);
        exportButton=action(backup,R.string.lumen_local_export,()->pick(EXPORT),false);
        importButton=action(backup,R.string.lumen_local_import,()->pick(IMPORT),false);
        operation=text("",13,palette.secondary);backup.addView(operation);
        LinearLayout about=card(secondary,R.string.lumen_local_about);String version="";
        try{version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception ignored){}
        about.addView(text("Gallery RS · "+version,15,palette.foreground));note(about,R.string.lumen_local_offline);
        setContentView(root);root.requestApplyInsets();
        if(state!=null){pendingAction=state.getInt("pending_action");pendingUri=state.getParcelable("pending_uri");previewWide=state.getBoolean("preview_wide",previewWide);
            Bundle saved=state.getBundle("draft");if(saved!=null){Map<String,Object> restored=new LinkedHashMap<>();for(String key:LocalPreferenceRules.KEYS)restored.put(key,saved.get(key));try{setDraft(LocalPreferenceRules.normalize(restored));}catch(IllegalArgumentException ignored){}}}
        updateDraft();
    }
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putInt("pending_action",pendingAction);out.putParcelable("pending_uri",pendingUri);out.putBoolean("preview_wide",previewWide);
        if(!skipDraftState){Bundle state=new Bundle();for(Map.Entry<String,Object> e:draft().entrySet()){Object v=e.getValue();if(v instanceof String)state.putString(e.getKey(),(String)v);else if(v instanceof Integer)state.putInt(e.getKey(),(Integer)v);else state.putBoolean(e.getKey(),(Boolean)v);}out.putBundle("draft",state);}}
    @Override protected void onResume(){
        super.onResume();resumed=true;
        trash.setChecked(LocalPreferences.prefs(this).getBoolean("public_trash_enabled",true));
        try{getContentResolver().registerContentObserver(Uri.parse("content://media/"),true,observer);observing=true;}catch(RuntimeException ignored){}
        if(pendingUri!=null){Uri uri=pendingUri;int action=pendingAction;pendingUri=null;pendingAction=0;handleFile(action,uri);}else refreshStats();
    }
    @Override protected void onPause(){
        resumed=false;generation++;ui.removeCallbacks(refreshLater);if(statsSignal!=null)statsSignal.cancel();if(statsTask!=null)statsTask.cancel(true);
        if(observing){getContentResolver().unregisterContentObserver(observer);observing=false;}
        storage.setText(R.string.lumen_local_loading);cache.setText(R.string.lumen_local_loading);
        if(prompt!=null){prompt.dismiss();prompt=null;}
        super.onPause();
    }
    @Override protected void onDestroy(){destroyed=true;worker.shutdownNow();super.onDestroy();}
    private void toast(int id){Toast.makeText(this,id,Toast.LENGTH_LONG).show();}
    private void setBusy(boolean value){busy=value;for(View v:new View[]{refresh,clear,clearRam,exportButton,importButton,themes,languages,starts,navs,density,vaultDensity,featured})v.setEnabled(!value);trash.setEnabled(!value&&Build.VERSION.SDK_INT>=30);updateDraft();}
    private void saveAppearance(){if(dirty())apply(draft());}
    private void apply(Map<String,Object> p){
        if(!resumed||destroyed||busy)return;
        if(!LocalPreferences.save(this,p)){toast(R.string.lumen_local_failed);return;}
        savedAppearance=LocalPreferences.read(this);setDraft(savedAppearance);skipDraftState=true;toast(R.string.lumen_local_saved);recreate();
    }
    private void changeTrash(boolean enabled){
        if(Build.VERSION.SDK_INT<30)return;
        if(enabled){if(!LocalPreferences.prefs(this).edit().putBoolean("public_trash_enabled",true).commit()){trash.setChecked(false);toast(R.string.lumen_local_failed);}return;}
        trash.setChecked(true);
        showPrompt(new AlertDialog.Builder(this).setTitle(R.string.lumen_local_trash_disable).setMessage(R.string.lumen_local_trash_warning)
            .setNegativeButton(R.string.lumen_text_044,null).setPositiveButton(R.string.lumen_local_trash_disable,(d,w)->{
                if(resumed&&!busy){boolean ok=LocalPreferences.prefs(this).edit().putBoolean("public_trash_enabled",false).commit();trash.setChecked(!ok);if(!ok)toast(R.string.lumen_local_failed);}
            }).create());
    }
    private void showPrompt(AlertDialog d){if(!resumed||destroyed)return;prompt=d;d.setOnDismissListener(x->{if(prompt==d)prompt=null;});d.show();if(d.getWindow()!=null)d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);}
    private void refreshStats(){
        if(!resumed||busy)return;generation++;int token=generation;String scope=LocalStorageStats.scope(this);
        if(statsSignal!=null)statsSignal.cancel();if(statsTask!=null)statsTask.cancel(true);
        CancellationSignal signal=new CancellationSignal();statsSignal=signal;
        storage.setText(R.string.lumen_local_loading);cache.setText(R.string.lumen_local_loading);
        statsTask=worker.submit(()->{
            try{LocalStorageStats s=LocalStorageStats.read(this,signal,()->!destroyed&&resumed&&token==generation&&scope.equals(LocalStorageStats.scope(this)));
                ui.post(()->{if(!destroyed&&resumed&&token==generation&&scope.equals(LocalStorageStats.scope(this)))showStats(s);});
            }catch(Exception|OutOfMemoryError e){ui.post(()->{if(!destroyed&&resumed&&token==generation){storage.setText(R.string.lumen_local_failed);cache.setText(R.string.lumen_local_failed);}});}
        });
    }
    private void showStats(LocalStorageStats s){
        String access=!(s.fullPhotos||s.fullVideos||s.selected)?tr(R.string.lumen_local_no_access):s.fullPhotos&&s.fullVideos?tr(R.string.lumen_local_full_access):tr(R.string.lumen_local_partial_access);
        storage.setText(getString(R.string.lumen_rc81_storage,access,getString(R.string.lumen_local_photo_stats,s.photos,size(s.photoBytes)),getString(R.string.lumen_local_video_stats,s.videos,size(s.videoBytes)),
            getString(R.string.lumen_local_media_total,size(LocalPreferenceRules.plus(s.photoBytes,s.videoBytes))),
            getString(R.string.lumen_local_unknown,s.unknown,s.failedCollections),getString(R.string.lumen_local_device_stats,size(s.internalFree),size(s.internalTotal)),tr(R.string.lumen_local_storage_note)));
        cache.setText(getString(R.string.lumen_rc81_lines,getString(R.string.lumen_local_index_size,size(s.indexBytes)),getString(R.string.lumen_local_ram_size,size(s.thumbnailBytes))));
    }
    private void confirmClear(boolean index){
        int title=index?R.string.lumen_rc6_rebuild_index:R.string.lumen_rc6_clear_ram;
        showPrompt(new AlertDialog.Builder(this).setTitle(title).setMessage(index?R.string.lumen_local_clear_confirm:R.string.lumen_rc6_clear_ram_confirm).setNegativeButton(R.string.lumen_text_044,null).setPositiveButton(title,(d,w)->clearCache(index)).create());
    }
    private void clearCache(boolean index){
        if(!resumed||busy)return;generation++;if(statsSignal!=null)statsSignal.cancel();if(statsTask!=null)statsTask.cancel(true);setBusy(true);cache.setText(R.string.lumen_local_loading);
        worker.submit(()->{
            boolean ok=index?SmartIndex.clearPublicCache(getApplicationContext()):SmartIndex.clearPublicThumbnails();
            ui.post(()->{if(destroyed)return;setBusy(false);if(resumed){toast(ok?R.string.lumen_local_cleared:R.string.lumen_local_failed);refreshStats();}});
        });
    }
    private void pick(int action){
        Intent i=new Intent(action==EXPORT?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(action==EXPORT?"application/json":"*/*");
        i.putExtra(Intent.EXTRA_LOCAL_ONLY,true);
        if(action==EXPORT)i.putExtra(Intent.EXTRA_TITLE,"Gallery-RS-preferences.json");
        try{startActivityForResult(i,action);}catch(RuntimeException e){toast(R.string.lumen_local_failed);}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if((request!=EXPORT&&request!=IMPORT)||result!=RESULT_OK||data==null||data.getData()==null)return;
        pendingAction=request;pendingUri=data.getData();
        if(resumed){Uri uri=pendingUri;pendingUri=null;pendingAction=0;handleFile(request,uri);}
    }
    private void handleFile(int action,Uri uri){
        if(busy||!resumed||destroyed)return;
        generation++;if(statsSignal!=null)statsSignal.cancel();if(statsTask!=null)statsTask.cancel(true);setBusy(true);operation.setText(R.string.lumen_local_loading);
        final Map<String,Object> exported=LocalPreferences.read(this);
        worker.submit(()->{
            Map<String,Object> loaded=null;boolean ok=false;
            try{if(action==EXPORT)LocalPreferences.write(getContentResolver(),uri,exported);else if(action==IMPORT)loaded=LocalPreferences.load(getContentResolver(),uri);else throw new IllegalArgumentException();ok=true;}catch(Exception|OutOfMemoryError ignored){}
            final Map<String,Object> parsed=loaded;final boolean success=ok;
            ui.post(()->{
                if(destroyed)return;setBusy(false);
                operation.setText(success?action==EXPORT?R.string.lumen_local_exported:R.string.lumen_local_import_ready:R.string.lumen_local_file_failed);
                if(resumed){refreshStats();if(success&&action==IMPORT&&parsed!=null)confirmImport(parsed);}
                else if(action==IMPORT)operation.setText(R.string.lumen_local_import_again);
            });
        });
    }
    private String valueLabel(String key,Object value){
        switch(key){
            case "theme":return tr(new int[]{R.string.lumen_text_061,R.string.lumen_text_062,R.string.lumen_text_063,R.string.lumen_rc6_amoled}[LumenCustomization.choice(LumenCustomization.THEMES,(String)value,2)]);
            case "language":return tr(new int[]{R.string.lumen_text_255,R.string.lumen_text_256,R.string.lumen_text_257}[LumenCustomization.choice(LumenLanguage.MODES,(String)value,0)]);
            case "start_section":return tr(new int[]{R.string.lumen_text_001,R.string.lumen_text_002,R.string.lumen_text_003}[LumenCustomization.choice(LumenCustomization.START,(String)value,0)]);
            case "navigation_mode":return tr(new int[]{R.string.lumen_text_066,R.string.lumen_text_067}[LumenCustomization.choice(LumenCustomization.NAV,(String)value,0)]);
            case "featured_photo":return tr((Boolean)value?R.string.lumen_local_yes:R.string.lumen_local_no);
            default:return String.valueOf(value);
        }
    }
    private void confirmImport(Map<String,Object> p){
        Map<String,Object> before=LocalPreferences.read(this);
        int[] labels={R.string.lumen_text_060,R.string.lumen_text_254,R.string.lumen_text_064,R.string.lumen_text_065,R.string.lumen_text_068,R.string.lumen_text_075,R.string.lumen_local_vault_density};
        StringBuilder message=new StringBuilder(tr(R.string.lumen_local_import_confirm));
        if(dirty())message.append("\n\n").append(tr(R.string.lumen_rc6_import_draft));
        List<String> changes=LocalPreferenceRules.changedKeys(before,p);
        for(int i=0;i<LocalPreferenceRules.KEYS.length;i++){
            String key=LocalPreferenceRules.KEYS[i];if(!changes.contains(key))continue;
            message.append("\n\n").append(tr(labels[i])).append(": ").append(valueLabel(key,before.get(key))).append(" → ").append(valueLabel(key,p.get(key)));
        }
        if(changes.isEmpty())message.append("\n\n").append(tr(R.string.lumen_rc6_no_changes));
        showPrompt(new AlertDialog.Builder(this).setTitle(R.string.lumen_local_import).setMessage(message.toString()).setNegativeButton(R.string.lumen_text_044,null).setPositiveButton(R.string.lumen_text_048,(d,w)->apply(p)).create());
    }
}
