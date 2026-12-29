package io.galleryrs.app;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.app.AlertDialog;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.content.ContentUris;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.os.CancellationSignal;
import android.os.SystemClock;
import android.util.Log;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.LruCache;
import android.util.Size;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;

public final class MainActivity extends Activity {
    private final ThreadPoolExecutor catalogWorker = new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,new LinkedBlockingQueue<>());
    private Future<?> pendingQuery;
    private Future<?> pendingScan;
    private Future<?> pendingViewer;
    private final ExecutorService viewerWorker = Executors.newSingleThreadExecutor();
    private final ThreadPoolExecutor thumbs = new ThreadPoolExecutor(2,2,0,TimeUnit.SECONDS,new LinkedBlockingQueue<>(64),new ThreadPoolExecutor.AbortPolicy());
    private final IdentityHashMap<ImageView, ThumbRequest> pendingThumbs=new IdentityHashMap<>();
    private final LruCache<String, Bitmap> cache = new LruCache<String,Bitmap>((int)Math.max(4L*1024*1024,Math.min(32L*1024*1024,Runtime.getRuntime().maxMemory()/16))) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getAllocationByteCount(); }
    };
    private static final String ACCESS_PREFS="gallery_access";
    private static final String INITIAL_ACCESS_HANDLED="initial_access_handled";
    private int BG=0xff111318, FG=0xffeef1f8, PANEL=0xff1b1f27, ACCENT=0xffa9c7ff, SECONDARY=0xffb9c2d0, SELECTED=0xff28436a;
    private boolean landscape, light, albumScreen=false, searchVisible=false;
    private LinearLayout root, searchRow;
    private TextView status, title, photosTab, albumsTab;
    private ImageButton backButton, filterButton;
    private GridView grid;
    private EditText search;
    private JSONArray items = new JSONArray();
    private String rawJson="[]";
    private int rawCount=0;
    private String publishedScope="";
    private int restorePosition=-1, restoreTop=0;
    private JSONArray albumCards=new JSONArray();
    private String albumTitle="";
    private String album="", kind="", sort="newest";
    private boolean initialized=false, scanning=false;
    private volatile boolean destroyed=false, foreground=false;
    private volatile int scanGeneration=0, queryGeneration=0;
    private CancellationSignal scanSignal;
    private Dialog activeViewer;
    private boolean observerRegistered=false;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Runnable mediaChanged=()->scan();
    private final ContentObserver observer=new ContentObserver(ui){
        @Override public void onChange(boolean selfChange, Uri uri){
            if(!foreground||destroyed)return;
            ui.removeCallbacks(mediaChanged);ui.postDelayed(mediaChanged,450);
        }
    };
    private final Runnable searchAction=()->renderCatalog(false);
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void applyPalette(){
        String mode=getSharedPreferences("lumen_ui",MODE_PRIVATE).getString("theme","dark");
        light="light".equals(mode)||("system".equals(mode)&&(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)!=Configuration.UI_MODE_NIGHT_YES);
        if(light){BG=0xfff8f9fc;FG=0xff171b23;PANEL=0xffffffff;ACCENT=0xff345da8;SECONDARY=0xff515a69;SELECTED=0xffd8e5ff;setTheme(R.style.LumenLight);}
        else if("amoled".equals(mode)){BG=0xff000000;PANEL=0xff101114;setTheme(R.style.LumenAmoled);}
        else setTheme(R.style.AppTheme);
    }
    private GradientDrawable rounded(int color,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;
    }
    private RippleDrawable ripple(int color,int radius){
        return new RippleDrawable(ColorStateList.valueOf(light?0x22345da8:0x33a9c7ff),rounded(color,radius),rounded(Color.WHITE,radius));
    }
    private ImageButton iconButton(int icon,String label,Runnable action){
        ImageButton b=new ImageButton(this);b.setImageResource(icon);b.setColorFilter(FG);b.setBackground(ripple(Color.TRANSPARENT,24));b.setPadding(dp(12),dp(12),dp(12),dp(12));b.setContentDescription(label);b.setOnClickListener(v->action.run());return b;
    }
    private TextView navTab(String label,int icon,Runnable action){
        TextView v=new TextView(this);v.setText(label);v.setTextSize(12);v.setGravity(Gravity.CENTER);v.setTextColor(FG);v.setPadding(dp(4),dp(4),dp(4),dp(4));
        android.graphics.drawable.Drawable d=getDrawable(icon).mutate();d.setTint(FG);d.setBounds(0,0,dp(22),dp(22));v.setCompoundDrawables(null,d,null,null);v.setCompoundDrawablePadding(dp(2));
        v.setClickable(true);v.setFocusable(true);v.setOnClickListener(w->action.run());return v;
    }
    private void refreshChrome(){
        title.setText(albumScreen?"Álbumes":album.isEmpty()?"Gallery RS":albumTitle);
        backButton.setVisibility(!albumScreen&&!album.isEmpty()?View.VISIBLE:View.GONE);
        filterButton.setVisibility(albumScreen?View.GONE:View.VISIBLE);
        search.setHint(albumScreen?"Buscar álbumes":"Buscar fotos y videos");
        searchRow.setVisibility(searchVisible?View.VISIBLE:View.GONE);
        for(TextView tab:new TextView[]{photosTab,albumsTab}){
            boolean active=tab==albumsTab?albumScreen||!album.isEmpty():!albumScreen&&album.isEmpty();
            tab.setTextColor(active?ACCENT:SECONDARY);tab.setBackground(ripple(active?SELECTED:Color.TRANSPARENT,16));tab.setSelected(active);
            for(android.graphics.drawable.Drawable d:tab.getCompoundDrawables())if(d!=null)d.setTint(active?ACCENT:SECONDARY);
        }
        grid.setColumnWidth(dp(albumScreen?154:108));
    }
    private void hideKeyboard(){
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(search.getWindowToken(),0);
        search.clearFocus();
    }
    private void toggleSearch(){
        searchVisible=!searchVisible;
        refreshChrome();
        if(searchVisible){search.requestFocus();search.post(()->((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(search,InputMethodManager.SHOW_IMPLICIT));}
        else {hideKeyboard();search.setText("");}
    }
    private void switchSection(boolean showAlbums,String selected,String label){
        if(albumScreen==showAlbums&&album.equals(selected))return;
        ++queryGeneration;cancelCatalogTask(pendingQuery);pendingQuery=null;
        albumScreen=showAlbums;album=selected;albumTitle=label;restorePosition=-1;restoreTop=0;
        items=new JSONArray();search.removeCallbacks(searchAction);search.setText("");search.removeCallbacks(searchAction);searchVisible=false;hideKeyboard();
        refreshChrome();((BaseAdapter)grid.getAdapter()).notifyDataSetChanged();grid.setSelection(0);
        if(access()&&!scanning)renderCatalog(true);
    }
    private void openFilters(View anchor){
        PopupMenu menu=new PopupMenu(this,anchor);
        menu.getMenu().add(0,1,0,"Tipo de archivo");
        menu.getMenu().add(0,2,1,"Ordenar por");
        menu.setOnMenuItemClickListener(i->{
            if(i.getItemId()==1)new AlertDialog.Builder(this).setTitle("Tipo de archivo").setSingleChoiceItems(new String[]{"Todo","Fotos","Videos"},"image".equals(kind)?1:"video".equals(kind)?2:0,(d,pos)->{kind=new String[]{"","image","video"}[pos];restorePosition=-1;renderCatalog(false);d.dismiss();}).setNegativeButton("Cancelar",null).show();
            else new AlertDialog.Builder(this).setTitle("Ordenar por").setSingleChoiceItems(new String[]{"Recientes","Antiguos","Nombre"},"oldest".equals(sort)?1:"name".equals(sort)?2:0,(d,pos)->{sort=new String[]{"newest","oldest","name"}[pos];restorePosition=-1;renderCatalog(false);d.dismiss();}).setNegativeButton("Cancelar",null).show();
            return true;
        });menu.show();
    }
    private void openMenu(View anchor){
        PopupMenu menu=new PopupMenu(this,anchor);menu.getMenu().add(0,1,0,"Gestionar acceso");menu.getMenu().add(0,2,1,"Actualizar");menu.getMenu().add(0,3,2,"Tema");
        menu.setOnMenuItemClickListener(i->{if(i.getItemId()==1)requestAccess();else if(i.getItemId()==2)scan();else chooseTheme();return true;});menu.show();
    }
    private void chooseTheme(){
        String[] modes={"system","light","dark","amoled"};
        String current=getSharedPreferences("lumen_ui",MODE_PRIVATE).getString("theme","dark");
        new AlertDialog.Builder(this).setTitle("Tema").setSingleChoiceItems(new String[]{"Sistema","Claro","Oscuro","AMOLED"},Arrays.asList(modes).indexOf(current),(dialog,index)->{
            getSharedPreferences("lumen_ui",MODE_PRIVATE).edit().putString("theme",modes[index]).apply();dialog.dismiss();if(!modes[index].equals(current))recreate();
        }).setNegativeButton("Cancelar",null).show();
    }
    @Override public void onCreate(Bundle state){
        applyPalette();super.onCreate(state);
        landscape=getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;
        if(state!=null){
            album=state.getString("album","");albumTitle=state.getString("album_title","");albumScreen=state.getBoolean("album_screen",false);searchVisible=state.getBoolean("search_visible",false);
            kind=state.getString("kind","");sort=state.getString("sort","newest");restorePosition=state.getInt("grid_position",-1);restoreTop=state.getInt("grid_top",0);
        }
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(light?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0);
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(BG);setContentView(root);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                android.graphics.Insets ime=insets.getInsets(WindowInsets.Type.ime());
                v.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,ime.bottom));
            }else v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });root.requestApplyInsets();
        LinearLayout shell=new LinearLayout(this);shell.setOrientation(landscape?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);root.addView(shell,new LinearLayout.LayoutParams(-1,-1));
        LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);
        LinearLayout nav=new LinearLayout(this);nav.setOrientation(landscape?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);nav.setGravity(Gravity.CENTER);nav.setBackgroundColor(PANEL);nav.setPadding(dp(6),dp(4),dp(6),dp(4));
        photosTab=navTab("Fotos",R.drawable.ic_lumen_photos,()->switchSection(false,"",""));
        albumsTab=navTab("Álbumes",R.drawable.ic_lumen_albums,()->switchSection(true,"",""));
        if(landscape){nav.addView(photosTab,new LinearLayout.LayoutParams(-1,dp(56)));nav.addView(albumsTab,new LinearLayout.LayoutParams(-1,dp(56)));shell.addView(nav,new LinearLayout.LayoutParams(dp(76),-1));shell.addView(content,new LinearLayout.LayoutParams(0,-1,1));}
        else {nav.addView(photosTab,new LinearLayout.LayoutParams(0,dp(52),1));nav.addView(albumsTab,new LinearLayout.LayoutParams(0,dp(52),1));shell.addView(content,new LinearLayout.LayoutParams(-1,0,1));shell.addView(nav,new LinearLayout.LayoutParams(-1,-2));}
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(8),0,dp(4),0);
        backButton=iconButton(R.drawable.ic_lumen_back,"Volver a álbumes",()->switchSection(true,"",""));
        bar.addView(backButton,new LinearLayout.LayoutParams(dp(48),dp(48)));
        title=new TextView(this);title.setTextSize(22);title.setTextColor(FG);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);title.setPadding(dp(4),0,0,0);bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        ImageButton find=iconButton(R.drawable.ic_lumen_search,"Buscar",()->toggleSearch());bar.addView(find,new LinearLayout.LayoutParams(dp(48),dp(48)));
        filterButton=iconButton(R.drawable.ic_lumen_filter,"Filtros y orden",()->openFilters(filterButton));bar.addView(filterButton,new LinearLayout.LayoutParams(dp(48),dp(48)));
        ImageButton more=iconButton(R.drawable.ic_lumen_more,"Más opciones",()->{});more.setOnClickListener(v->openMenu(v));bar.addView(more,new LinearLayout.LayoutParams(dp(48),dp(48)));
        content.addView(bar,new LinearLayout.LayoutParams(-1,dp(52)));
        searchRow=new LinearLayout(this);searchRow.setGravity(Gravity.CENTER_VERTICAL);searchRow.setPadding(dp(12),0,dp(12),0);
        search=new EditText(this);search.setSingleLine(true);search.setTextSize(16);search.setTextColor(FG);search.setHintTextColor(SECONDARY);search.setBackground(rounded(PANEL,16));search.setPadding(dp(14),0,dp(14),0);
        searchRow.addView(search,new LinearLayout.LayoutParams(-1,dp(48)));content.addView(searchRow,new LinearLayout.LayoutParams(-1,-2));
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){search.removeCallbacks(searchAction);search.postDelayed(searchAction,250);}public void afterTextChanged(Editable e){}});
        status=new TextView(this);status.setTextColor(SECONDARY);status.setTextSize(12);status.setPadding(dp(12),dp(3),dp(12),dp(5));content.addView(status,new LinearLayout.LayoutParams(-1,-2));status.setOnClickListener(v->{if(!access())requestAccess();});
        grid=new GridView(this);grid.setNumColumns(GridView.AUTO_FIT);grid.setHorizontalSpacing(dp(3));grid.setVerticalSpacing(dp(3));grid.setPadding(dp(4),0,dp(4),dp(4));grid.setClipToPadding(false);grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);grid.setAdapter(new MediaAdapter());content.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
        grid.setRecyclerListener(v->{if(v instanceof LinearLayout&&((LinearLayout)v).getChildCount()>0&&((LinearLayout)v).getChildAt(0) instanceof FrameLayout){View child=((FrameLayout)((LinearLayout)v).getChildAt(0)).getChildAt(0);if(child instanceof ImageView)cancelThumb((ImageView)child);}});
        grid.setOnItemClickListener((adapter,v,pos,id)->{
            JSONObject item=(albumScreen?albumCards:items).optJSONObject(pos);if(item==null||!foreground||!publishedScope.equals(accessSnapshot()))return;
            if(albumScreen)switchSection(false,item.optString("id"),albumLabel(item));else open(item);
        });
        if(state!=null)search.setText(state.getString("search",""));
        refreshChrome();initialized=true;
    }
    @Override public void onBackPressed(){
        if(searchVisible){toggleSearch();return;}
        if(!albumScreen&&!album.isEmpty()){switchSection(true,"","");return;}
        if(albumScreen){switchSection(false,"","");return;}
        super.onBackPressed();
    }
    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
        out.putString("album",album);out.putString("album_title",albumTitle);out.putBoolean("album_screen",albumScreen);out.putBoolean("search_visible",searchVisible);
        out.putString("kind",kind);out.putString("sort",sort);out.putString("search",search.getText().toString());
        if(grid.getChildCount()>0){out.putInt("grid_position",grid.getFirstVisiblePosition());out.putInt("grid_top",grid.getChildAt(0).getTop());}
        else{out.putInt("grid_position",restorePosition);out.putInt("grid_top",restoreTop);}
    }
    private String albumLabel(JSONObject obj){
        String name=obj.optString("name");while(name.endsWith("/")&&name.length()>1)name=name.substring(0,name.length()-1);
        int slash=name.lastIndexOf('/');if(slash>=0&&slash<name.length()-1)name=name.substring(slash+1);
        String volume=obj.optString("volume");return name+("external_primary".equals(volume)||volume.isEmpty()?"":" · "+volume);
    }
    private boolean granted(String p){return checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED;}
    private boolean selectedAccess(){return Build.VERSION.SDK_INT>=34&&granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED);}
    private boolean photosAccess(){return Build.VERSION.SDK_INT>=33?granted(Manifest.permission.READ_MEDIA_IMAGES):granted(Manifest.permission.READ_EXTERNAL_STORAGE);}
    private boolean videosAccess(){return Build.VERSION.SDK_INT>=33?granted(Manifest.permission.READ_MEDIA_VIDEO):granted(Manifest.permission.READ_EXTERNAL_STORAGE);}
    private boolean access(){return photosAccess()||videosAccess()||selectedAccess();}
    private String accessLabel(){
        boolean photos=photosAccess(), videos=videosAccess(), selected=selectedAccess();
        if(photos&&videos)return "Acceso completo";
        if(selected)return "Acceso limitado";
        if(photos)return "Solo fotos";
        if(videos)return "Solo videos";
        return "Sin acceso";
    }
    private String accessSnapshot(){return photosAccess()+":"+videosAccess()+":"+selectedAccess();}
    private void requestInitialAccessIfNeeded(){
        if(!foreground||destroyed||!initialized)return;
        android.content.SharedPreferences prefs=getSharedPreferences(ACCESS_PREFS,MODE_PRIVATE);
        if(prefs.getBoolean(INITIAL_ACCESS_HANDLED,false))return;
        if(access()){
            prefs.edit().putBoolean(INITIAL_ACCESS_HANDLED,true).apply();
            return;
        }
        requestAccess();
    }
    private void requestAccess(){
        getSharedPreferences(ACCESS_PREFS,MODE_PRIVATE).edit().putBoolean(INITIAL_ACCESS_HANDLED,true).apply();
        if(Build.VERSION.SDK_INT>=34)requestPermissions(new String[]{Manifest.permission.READ_MEDIA_IMAGES,Manifest.permission.READ_MEDIA_VIDEO,Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED},7);else if(Build.VERSION.SDK_INT>=33)requestPermissions(new String[]{Manifest.permission.READ_MEDIA_IMAGES,Manifest.permission.READ_MEDIA_VIDEO},7);else requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},7);}
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==7&&foreground)scan();}
    @Override protected void onResume(){
        super.onResume();foreground=true;
        if(!initialized)return;
        try{
            getContentResolver().registerContentObserver(Uri.parse("content://media/"),true,observer);
            observerRegistered=true;
        }catch(RuntimeException ignored){/* Manual refresh and onResume remain available. */}
        scan();
        requestInitialAccessIfNeeded();
    }
    @Override protected void onPause(){
        if(grid.getChildCount()>0){restorePosition=grid.getFirstVisiblePosition();restoreTop=grid.getChildAt(0).getTop();}
        foreground=false;
        ui.removeCallbacks(mediaChanged);search.removeCallbacks(searchAction);
        if(observerRegistered){getContentResolver().unregisterContentObserver(observer);observerRegistered=false;}
        invalidateMedia();
        super.onPause();
    }
    private void cancelCatalogTask(Future<?> task){
        if(task!=null){task.cancel(false);if(task instanceof Runnable)catalogWorker.remove((Runnable)task);}
    }
    private void invalidateMedia(){
        ++scanGeneration;++queryGeneration;
        if(scanSignal!=null){scanSignal.cancel();scanSignal=null;}
        cancelCatalogTask(pendingScan);pendingScan=null;
        cancelCatalogTask(pendingQuery);pendingQuery=null;
        if(pendingViewer!=null){pendingViewer.cancel(true);pendingViewer=null;}
        scanning=false;
        rawJson="[]";rawCount=0;items=new JSONArray();albumCards=new JSONArray();publishedScope="";
        for(ThumbRequest request:new ArrayList<>(pendingThumbs.values()))request.cancel();
        pendingThumbs.clear();thumbs.getQueue().clear();
        synchronized(cache){cache.evictAll();}
        if(activeViewer!=null){activeViewer.dismiss();activeViewer=null;}
        ((BaseAdapter)grid.getAdapter()).notifyDataSetChanged();
    }
    private void resetAlbums(){
        album="";albumTitle="";albumCards=new JSONArray();refreshChrome();
    }
    private void scan(){
        if(!foreground||destroyed||!initialized)return;
        invalidateMedia();
        final int token=scanGeneration;
        final boolean photos=photosAccess(), videos=videosAccess(), selected=selectedAccess();
        final String scope=accessSnapshot();
        if(!photos&&!videos&&!selected){restorePosition=-1;resetAlbums();status.setText("Sin acceso · Concede permisos para comenzar.");return;}
        final CancellationSignal signal=new CancellationSignal();scanSignal=signal;scanning=true;
        status.setText("Cargando archivos locales… · "+accessLabel());
        pendingScan=catalogWorker.submit(()->{try{
            long started=SystemClock.elapsedRealtime();
            signal.throwIfCanceled();
            JSONArray data=new JSONArray();
            for(String volume:MediaStore.getExternalVolumeNames(this)){
                signal.throwIfCanceled();
                if(photos||selected)collect(MediaStore.Images.Media.getContentUri(volume),volume,data,"image/*",signal);
                if(videos||selected)collect(MediaStore.Video.Media.getContentUri(volume),volume,data,"video/*",signal);
            }
            signal.throwIfCanceled();
            String snapshot=data.toString();int count=data.length();
            runOnUiThread(()->{
                if(destroyed||!foreground||token!=scanGeneration)return;
                if(!scope.equals(accessSnapshot())){scan();return;}
                scanning=false;rawJson=snapshot;rawCount=count;
                Log.d("GalleryRSPerf","scan_ms="+(SystemClock.elapsedRealtime()-started)+" items="+count);
                renderCatalog(true);
            });
        }catch(Exception e){runOnUiThread(()->{
            if(!destroyed&&foreground&&token==scanGeneration){
                scanning=false;resetAlbums();
                status.setText("No se pudo consultar la biblioteca. Revisa el acceso o pulsa Actualizar.");
            }
        });}});
    }
    private void collect(Uri collection,String volume,JSONArray out,String fallback,CancellationSignal signal)throws JSONException{
        String[] projection={"_id","_display_name","bucket_display_name","mime_type","date_modified","relative_path"};
        try(Cursor c=getContentResolver().query(collection,projection,null,null,null,signal)){
            if(c==null)throw new IllegalStateException("MediaStore returned no cursor");
            while(c.moveToNext()){
                signal.throwIfCanceled();
                JSONObject o=new JSONObject();o.put("uri",ContentUris.withAppendedId(collection,c.getLong(0)).toString());o.put("name",c.isNull(1)?"Sin nombre":c.getString(1));
                String path=c.getString(5), bucket=c.getString(2);
                String name=path!=null&&!path.isEmpty()?path:(bucket==null?"Sin álbum":bucket);
                o.put("album",name);o.put("album_id",volume+"|"+name);o.put("volume",volume);
                o.put("mime",c.isNull(3)?fallback:c.getString(3));o.put("modified",c.getLong(4));out.put(o);
            }
        }
    }
    private void renderCatalog(boolean refreshAlbums){
        if(!initialized||destroyed||!foreground||scanning||!access())return;
        final int token=++queryGeneration;final String scope=accessSnapshot();final String data=rawJson;final boolean showAlbums=albumScreen;final String requestedAlbum=album;final String text=search.getText().toString(), k=kind, order=sort;
        cancelCatalogTask(pendingQuery);
        pendingQuery=catalogWorker.submit(()->{try{
            if(destroyed||!foreground||token!=queryGeneration)return;
            long started=SystemClock.elapsedRealtime();
            JSONObject q=new JSONObject();q.put("text",showAlbums?"":text);q.put("album",showAlbums?"":requestedAlbum);q.put("kind",showAlbums?"":k);q.put("sort",order);q.put("albums_only",showAlbums);
            JSONObject result=new JSONObject(NativeCore.catalog(data,q.toString()));
            runOnUiThread(()->{if(destroyed||!foreground||token!=queryGeneration)return;
                if(!scope.equals(accessSnapshot())){scan();return;}
                JSONArray allAlbums=result.optJSONArray("albums");albumCards=new JSONArray();boolean exists=requestedAlbum.isEmpty();
                if(allAlbums!=null)for(int i=0;i<allAlbums.length();i++){
                    JSONObject obj=allAlbums.optJSONObject(i);if(obj==null)continue;
                    if(obj.optString("id").equals(requestedAlbum)){exists=true;albumTitle=albumLabel(obj);}
                    if(showAlbums&&obj.optString("name").toLowerCase(Locale.ROOT).contains(text.trim().toLowerCase(Locale.ROOT)))albumCards.put(obj);
                }
                if(!exists&&!showAlbums){album="";albumTitle="";restorePosition=-1;refreshChrome();renderCatalog(false);return;}
                items=result.optJSONArray("items");if(items==null)items=new JSONArray();publishedScope=scope;
                refreshChrome();((BaseAdapter)grid.getAdapter()).notifyDataSetChanged();
                int count=showAlbums?albumCards.length():items.length();
                if(restorePosition>=0&&count>0){grid.setSelectionFromTop(Math.min(restorePosition,count-1),restoreTop);restorePosition=-1;}
                status.setText(count+(showAlbums?" álbumes":" archivos")+" · "+accessLabel()+(count==0?(rawCount==0?" · Biblioteca vacía":" · Sin resultados"):""));
                Log.d("GalleryRSPerf","query_ms="+(SystemClock.elapsedRealtime()-started)+" results="+items.length());
            });
        }catch(Exception|LinkageError e){runOnUiThread(()->{if(!destroyed&&foreground&&token==queryGeneration)status.setText("Error en el núcleo Rust. Verifica la compilación del APK.");});}});
    }
    private void cancelThumb(ImageView image){
        ThumbRequest old=pendingThumbs.remove(image);
        if(old!=null)old.cancel();
        image.setTag(null);image.setImageDrawable(null);
    }
    private final class ThumbRequest implements Runnable {
        final ImageView image;final String key,uri;final int generation;
        final CancellationSignal signal=new CancellationSignal();
        ThumbRequest(ImageView image,String key,String uri,int generation){
            this.image=image;this.key=key;this.uri=uri;this.generation=generation;
        }
        void cancel(){thumbs.remove(this);signal.cancel();}
        @Override public void run(){
            Bitmap bitmap=null;
            try{
                if(destroyed||!foreground||generation!=scanGeneration||signal.isCanceled())return;
                Bitmap cached=cache.get(key);
                bitmap=cached!=null?cached:getContentResolver().loadThumbnail(Uri.parse(uri),new Size(240,240),signal);
                if(bitmap!=null)synchronized(cache){
                    if(destroyed||!foreground||generation!=scanGeneration||signal.isCanceled())return;
                    cache.put(key,bitmap);
                }
            }catch(Exception ignored){}finally{
                final Bitmap result=bitmap;
                runOnUiThread(()->{
                    if(pendingThumbs.get(image)!=this)return;
                    pendingThumbs.remove(image);
                    if(result!=null&&!destroyed&&foreground&&generation==scanGeneration&&publishedScope.equals(accessSnapshot())&&!signal.isCanceled()&&key.equals(image.getTag()))image.setImageBitmap(result);
                });
            }
        }
    }
    private void requestThumb(ImageView image,String key,String uri,int generation){
        ThumbRequest request=new ThumbRequest(image,key,uri,generation);
        pendingThumbs.put(image,request);
        try{thumbs.execute(request);}catch(RejectedExecutionException e){
            if(pendingThumbs.get(image)==request)pendingThumbs.remove(image);
            request.cancel();
        }
    }
    private final class SquareFrame extends FrameLayout{
        SquareFrame(){super(MainActivity.this);}
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            int width=View.MeasureSpec.getSize(widthSpec);
            super.onMeasure(widthSpec,View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY));
        }
    }
    private class MediaAdapter extends BaseAdapter{
        private JSONArray data(){return albumScreen?albumCards:items;}
        public int getCount(){return data().length();}public Object getItem(int pos){return data().optJSONObject(pos);}public long getItemId(int pos){return pos;}
        public View getView(int pos,View recycled,ViewGroup parent){
            LinearLayout cell;FrameLayout photo;ImageView image;TextView badge,name;
            if(recycled==null){
                cell=new LinearLayout(MainActivity.this);cell.setOrientation(LinearLayout.VERTICAL);
                photo=new SquareFrame();photo.setBackgroundColor(PANEL);image=new ImageView(MainActivity.this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);photo.addView(image,new FrameLayout.LayoutParams(-1,-1));
                badge=new TextView(MainActivity.this);badge.setText("▶");badge.setTextColor(Color.WHITE);badge.setTextSize(13);badge.setGravity(Gravity.CENTER);badge.setBackground(rounded(0xaa000000,8));FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(dp(28),dp(22),Gravity.BOTTOM|Gravity.END);bp.setMargins(0,0,dp(5),dp(5));photo.addView(badge,bp);
                cell.addView(photo,new LinearLayout.LayoutParams(-1,-2));name=new TextView(MainActivity.this);name.setTextColor(FG);name.setTextSize(13);name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);name.setPadding(dp(6),dp(4),dp(6),dp(6));cell.addView(name);cell.setLayoutParams(new AbsListView.LayoutParams(-1,-2));
            }else{cell=(LinearLayout)recycled;photo=(FrameLayout)cell.getChildAt(0);image=(ImageView)photo.getChildAt(0);badge=(TextView)photo.getChildAt(1);name=(TextView)cell.getChildAt(1);}
            cancelThumb(image);JSONObject o=data().optJSONObject(pos);
            if(o==null){name.setVisibility(View.GONE);badge.setVisibility(View.GONE);return cell;}
            final int generation=scanGeneration;String uri=albumScreen?o.optString("cover_uri"):o.optString("uri");
            String key=uri+":"+(albumScreen?o.optLong("cover_modified"):o.optLong("modified"))+":"+generation;
            String label=albumScreen?albumLabel(o):o.optString("name");
            name.setText(albumScreen?label+"\n"+o.optInt("count")+" archivos":label);
            name.setVisibility(albumScreen?View.VISIBLE:View.GONE);
            badge.setVisibility(!albumScreen&&o.optString("mime").startsWith("video/")?View.VISIBLE:View.GONE);
            image.setContentDescription(albumScreen?label+", "+o.optInt("count")+" archivos":label);
            image.setTag(key);Bitmap hit=cache.get(key);
            if(!uri.isEmpty()&&foreground&&!destroyed&&publishedScope.equals(accessSnapshot())){
                if(hit!=null)image.setImageBitmap(hit);else requestThumb(image,key,uri,generation);
            }
            return cell;
        }
    }
    private void open(JSONObject item){
        if(!foreground||!access()||!publishedScope.equals(accessSnapshot())){scan();return;}
        final int generation=scanGeneration;
        Uri uri=Uri.parse(item.optString("uri"));String mime=item.optString("mime");
        if(mime.startsWith("video/")){try{Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(uri,mime);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(i);}catch(Exception e){Toast.makeText(this,"No hay reproductor compatible",Toast.LENGTH_SHORT).show();}return;}
        Dialog dialog=new Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen);LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setBackgroundColor(Color.BLACK);
        Button close=new Button(this);close.setText("Cerrar · "+item.optString("name"));close.setOnClickListener(v->dialog.dismiss());body.addView(close);ImageView full=new ImageView(this);full.setScaleType(ImageView.ScaleType.FIT_CENTER);body.addView(full,new LinearLayout.LayoutParams(-1,0,1));dialog.setContentView(body);activeViewer=dialog;dialog.setOnDismissListener(d->{if(activeViewer==dialog){activeViewer=null;if(pendingViewer!=null){pendingViewer.cancel(true);pendingViewer=null;}}});dialog.show();
        if(pendingViewer!=null)pendingViewer.cancel(true);
        pendingViewer=viewerWorker.submit(()->{try{if(Thread.currentThread().isInterrupted()||destroyed||!foreground||generation!=scanGeneration)return;Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,info,source)->{int w=info.getSize().getWidth(),h=info.getSize().getHeight();double ratio=Math.min(1.0,2048.0/Math.max(w,h));decoder.setTargetSize(Math.max(1,(int)(w*ratio)),Math.max(1,(int)(h*ratio)));});runOnUiThread(()->{if(!destroyed&&foreground&&generation==scanGeneration&&publishedScope.equals(accessSnapshot())&&dialog.isShowing())full.setImageBitmap(b);});}catch(Exception e){runOnUiThread(()->{if(!destroyed&&foreground&&generation==scanGeneration&&dialog.isShowing())Toast.makeText(this,"No se pudo abrir la imagen",Toast.LENGTH_SHORT).show();});}});
    }
    @Override protected void onDestroy(){destroyed=true;ui.removeCallbacks(mediaChanged);if(scanSignal!=null)scanSignal.cancel();cancelCatalogTask(pendingScan);cancelCatalogTask(pendingQuery);if(pendingViewer!=null)pendingViewer.cancel(true);for(ThumbRequest request:new ArrayList<>(pendingThumbs.values()))request.cancel();pendingThumbs.clear();search.removeCallbacks(searchAction);catalogWorker.shutdownNow();viewerWorker.shutdownNow();thumbs.shutdownNow();cache.evictAll();super.onDestroy();}
}
