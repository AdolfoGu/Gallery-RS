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
    private Button refresh,clear,exportButton,importButton,saveButton;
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
        Spinner spinner=new Spinner(this);spinner.setId(View.generateViewId());spinner.setMinimumHeight(dp(48));spinner.setContentDescription(tr(title));label.setLabelFor(spinner.getId());
        ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,labels){
            @Override public View getView(int pos,View old,ViewGroup group){View v=super.getView(pos,old,group);if(v instanceof TextView)((TextView)v).setTextColor(palette.foreground);return v;}
        };adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);spinner.setAdapter(adapter);spinner.setSelection(index);parent.addView(spinner,new LinearLayout.LayoutParams(-1,-2));return spinner;
    }
    private void addAppearancePreview(LinearLayout parent){
        LinearLayout sample=vertical();
        sample.setPadding(dp(10),dp(10),dp(10),dp(10));
        sample.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        TextView heading=text(tr(R.string.experience_preview),14,palette.foreground);
        sample.addView(heading);
        LinearLayout tiles=new LinearLayout(this);
        tiles.setGravity(Gravity.CENTER);
        sample.addView(tiles);
        parent.addView(sample,new LinearLayout.LayoutParams(-1,-2));
        AdapterView.OnItemSelectedListener listener=new AdapterView.OnItemSelectedListener(){
            @Override public void onNothingSelected(AdapterView<?> view){}
            @Override public void onItemSelected(AdapterView<?> view,View row,int position,long id){
                int mode=themes.getSelectedItemPosition();
                int columns=density.getSelectedItemPosition()+2;
                if(mode<0||mode>=LumenCustomization.THEMES.length||columns<2)return;
                boolean night=(getResources().getConfiguration().uiMode
                        &android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                        ==android.content.res.Configuration.UI_MODE_NIGHT_YES;
                LumenPalette demo=LumenPalette.resolve(LumenCustomization.THEMES[mode],night);
                sample.setBackground(LumenUi.shape(LocalSettingsActivity.this,demo.background,16,demo.outline));
                heading.setTextColor(demo.foreground);
                tiles.removeAllViews();
                for(int i=0;i<columns;i++){
                    View tile=new View(LocalSettingsActivity.this);
                    tile.setBackground(LumenUi.shape(LocalSettingsActivity.this,i==0?demo.accent:demo.selected,6,0));
                    LinearLayout.LayoutParams layout=new LinearLayout.LayoutParams(0,dp(38),1);
                    layout.setMargins(dp(2),dp(8),dp(2),0);tiles.addView(tile,layout);
                }
            }
        };
        themes.setOnItemSelectedListener(listener);
        density.setOnItemSelectedListener(listener);
    }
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
        header.addView(LumenUi.icon(this,R.drawable.ic_lumen_back,tr(R.string.lumen_editor_close),this::finish,palette.foreground,palette.ripple),new LinearLayout.LayoutParams(dp(48),dp(48)));
        header.addView(LumenUi.heading(this,tr(R.string.lumen_local_title),palette.foreground),new LinearLayout.LayoutParams(0,-2,1));root.addView(header);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);LinearLayout body=vertical();body.setPadding(dp(12),dp(8),dp(12),dp(12));scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        Map<String,Object> p=LocalPreferences.read(this);
        LinearLayout appearance=card(body,R.string.lumen_local_appearance);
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
        LinearLayout privacy=card(body,R.string.lumen_local_privacy);
        trash=toggle(privacy,R.string.lumen_local_trash,LocalPreferences.prefs(this).getBoolean("public_trash_enabled",true));
        trash.setEnabled(Build.VERSION.SDK_INT>=30);trash.setOnClickListener(v->{if(!resumed||busy){trash.setChecked(LocalPreferences.prefs(this).getBoolean("public_trash_enabled",true));return;}changeTrash(trash.isChecked());});
        note(privacy,R.string.lumen_local_trash_note);
        action(privacy,R.string.lumen_local_permissions,()->{
            try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}catch(RuntimeException e){toast(R.string.lumen_local_failed);}
        },false);
        LinearLayout space=card(body,R.string.lumen_local_storage);
        storage=text(tr(R.string.lumen_local_loading),14,palette.foreground);storage.setPadding(0,dp(8),0,dp(8));space.addView(storage);
        refresh=action(space,R.string.lumen_local_refresh,this::refreshStats,false);
        LinearLayout caches=card(body,R.string.lumen_local_cache);
        cache=text(tr(R.string.lumen_local_loading),14,palette.foreground);cache.setPadding(0,dp(8),0,dp(8));caches.addView(cache);note(caches,R.string.lumen_local_cache_note);
        clear=action(caches,R.string.lumen_local_clear,this::confirmClear,false);
        LinearLayout backup=card(body,R.string.lumen_local_backup);
        note(backup,R.string.lumen_local_backup_note);
        exportButton=action(backup,R.string.lumen_local_export,()->pick(EXPORT),false);
        importButton=action(backup,R.string.lumen_local_import,()->pick(IMPORT),false);
        operation=text("",13,palette.secondary);backup.addView(operation);
        LinearLayout about=card(body,R.string.lumen_local_about);String version="";
        try{version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception ignored){}
        about.addView(text("Gallery RS · "+version,15,palette.foreground));note(about,R.string.lumen_local_offline);
        setContentView(root);root.requestApplyInsets();
        if(state!=null){pendingAction=state.getInt("pending_action");pendingUri=state.getParcelable("pending_uri");}
    }
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putInt("pending_action",pendingAction);out.putParcelable("pending_uri",pendingUri);}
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
    private void setBusy(boolean value){busy=value;for(Button b:new Button[]{refresh,clear,exportButton,importButton,saveButton})b.setEnabled(!value);trash.setEnabled(!value&&Build.VERSION.SDK_INT>=30);}
    private void saveAppearance(){
        Map<String,Object> p=new LinkedHashMap<>();p.put("language",LumenLanguage.MODES[languages.getSelectedItemPosition()]);p.put("theme",LumenCustomization.THEMES[themes.getSelectedItemPosition()]);
        p.put("start_section",LumenCustomization.START[starts.getSelectedItemPosition()]);p.put("navigation_mode",LumenCustomization.NAV[navs.getSelectedItemPosition()]);
        p.put("timeline_density",2+density.getSelectedItemPosition());p.put("vault_density",2+vaultDensity.getSelectedItemPosition());p.put("featured_photo",featured.isChecked());apply(p);
    }
    private void apply(Map<String,Object> p){
        if(!resumed||destroyed)return;
        if(!LocalPreferences.save(this,p)){toast(R.string.lumen_local_failed);return;}toast(R.string.lumen_local_saved);recreate();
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
        storage.setText(access+"\n\n"+getString(R.string.lumen_local_photo_stats,s.photos,size(s.photoBytes))+"\n"+getString(R.string.lumen_local_video_stats,s.videos,size(s.videoBytes))+"\n"+
            getString(R.string.lumen_local_media_total,size(LocalPreferenceRules.plus(s.photoBytes,s.videoBytes)))+"\n"+
            getString(R.string.lumen_local_unknown,s.unknown,s.failedCollections)+"\n\n"+getString(R.string.lumen_local_device_stats,size(s.internalFree),size(s.internalTotal))+"\n"+tr(R.string.lumen_local_storage_note));
        cache.setText(getString(R.string.lumen_local_index_size,size(s.indexBytes))+"\n"+getString(R.string.lumen_local_ram_size,size(s.thumbnailBytes)));
    }
    private void confirmClear(){
        showPrompt(new AlertDialog.Builder(this).setTitle(R.string.lumen_local_clear).setMessage(R.string.lumen_local_clear_confirm).setNegativeButton(R.string.lumen_text_044,null).setPositiveButton(R.string.lumen_local_clear,(d,w)->clearCache()).create());
    }
    private void clearCache(){
        if(!resumed||busy)return;generation++;if(statsSignal!=null)statsSignal.cancel();if(statsTask!=null)statsTask.cancel(true);setBusy(true);cache.setText(R.string.lumen_local_loading);
        worker.submit(()->{
            boolean ok=SmartIndex.clearPublicCache(getApplicationContext());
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
    private void confirmImport(Map<String,Object> p){
        String message=tr(R.string.lumen_local_import_confirm)+"\n\n"+
            tr(R.string.lumen_text_060)+": "+p.get("theme")+"\n"+tr(R.string.lumen_text_254)+": "+p.get("language")+"\n"+tr(R.string.lumen_text_064)+": "+p.get("start_section")+"\n"+tr(R.string.lumen_text_065)+": "+p.get("navigation_mode")+"\n"+
            tr(R.string.lumen_text_068)+": "+p.get("timeline_density")+"\n"+tr(R.string.lumen_local_vault_density)+": "+p.get("vault_density")+"\n"+tr(R.string.lumen_text_075)+": "+tr((Boolean)p.get("featured_photo")?R.string.lumen_local_yes:R.string.lumen_local_no);
        showPrompt(new AlertDialog.Builder(this).setTitle(R.string.lumen_local_import).setMessage(message).setNegativeButton(R.string.lumen_text_044,null).setPositiveButton(R.string.lumen_text_048,(d,w)->apply(p)).create());
    }
}
