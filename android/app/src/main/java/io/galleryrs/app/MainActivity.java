package io.galleryrs.app;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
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
    private static final int BG=0xff111318, FG=0xffeef1f8, PANEL=0xff242830;
    private LinearLayout root;
    private TextView status;
    private GridView grid;
    private EditText search;
    private Spinner albums, kinds, sorts;
    private JSONArray items = new JSONArray();
    private String rawJson="[]", albumsFor;
    private int rawCount=0;
    private String publishedScope="";
    private int restorePosition=-1, restoreTop=0;
    private final List<String> albumKeys = new ArrayList<>();
    private String album="", kind="", sort="newest";
    private boolean initialized=false, updatingAlbums=false, scanning=false;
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
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        if(state!=null){
            album=state.getString("album","");
            kind=state.getString("kind","");
            sort=state.getString("sort","newest");
            restorePosition=state.getInt("grid_position",-1);
            restoreTop=state.getInt("grid_top",0);
        }
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(BG);
        root.setPadding(dp(12),dp(8),dp(12),dp(8)); setContentView(root);
        root.setOnApplyWindowInsetsListener((v,insets)->{v.setPadding(dp(12)+insets.getSystemWindowInsetLeft(),dp(8)+insets.getSystemWindowInsetTop(),dp(12)+insets.getSystemWindowInsetRight(),dp(8)+insets.getSystemWindowInsetBottom());return insets.consumeSystemWindowInsets();});
        root.requestApplyInsets();
        TextView title=new TextView(this);title.setText("Gallery RS");title.setTextSize(26);title.setTextColor(FG);title.setPadding(0,dp(4),0,dp(8));root.addView(title);
        LinearLayout actions=new LinearLayout(this);
        Button access=new Button(this);access.setText("Gestionar acceso");access.setOnClickListener(v->requestAccess());actions.addView(access,new LinearLayout.LayoutParams(0,-2,1));
        Button refresh=new Button(this);refresh.setText("Actualizar");refresh.setOnClickListener(v->scan());actions.addView(refresh,new LinearLayout.LayoutParams(0,-2,1));root.addView(actions);
        search=new EditText(this);search.setSingleLine(true);search.setHint("Buscar fotos y videos");search.setTextColor(FG);root.addView(search,new LinearLayout.LayoutParams(-1,-2));
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){search.removeCallbacks(searchAction);search.postDelayed(searchAction,250);}public void afterTextChanged(Editable e){}});
        albums=new Spinner(this); albumKeys.add(""); albums.setAdapter(spinnerAdapter(Collections.singletonList("Todos los álbumes")));root.addView(albums,new LinearLayout.LayoutParams(-1,dp(48)));
        albums.setOnItemSelectedListener(listener(p->{if(!foreground||scanning||updatingAlbums||p>=albumKeys.size())return;String selected=albumKeys.get(p);if(!album.equals(selected)){album=selected;renderCatalog(false);}}));
        LinearLayout filters=new LinearLayout(this);kinds=new Spinner(this);sorts=new Spinner(this);
        kinds.setAdapter(spinnerAdapter(Arrays.asList("Todo","Fotos","Videos")));sorts.setAdapter(spinnerAdapter(Arrays.asList("Recientes","Antiguos","Nombre")));
        filters.addView(kinds,new LinearLayout.LayoutParams(0,dp(48),1));filters.addView(sorts,new LinearLayout.LayoutParams(0,dp(48),1));root.addView(filters);
        kinds.setOnItemSelectedListener(listener(p->{String next=new String[]{"","image","video"}[p];if(!next.equals(kind)){kind=next;renderCatalog(false);}}));
        sorts.setOnItemSelectedListener(listener(p->{String next=new String[]{"newest","oldest","name"}[p];if(!next.equals(sort)){sort=next;renderCatalog(false);}}));
        status=new TextView(this);status.setTextColor(0xffc3cad9);status.setPadding(0,dp(8),0,dp(8));root.addView(status);
        grid=new GridView(this);grid.setNumColumns(3);grid.setHorizontalSpacing(dp(4));grid.setVerticalSpacing(dp(4));grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);grid.setAdapter(new MediaAdapter());root.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
        grid.setRecyclerListener(v->{if(v instanceof LinearLayout&&((LinearLayout)v).getChildCount()>0&&((LinearLayout)v).getChildAt(0) instanceof ImageView)cancelThumb((ImageView)((LinearLayout)v).getChildAt(0));});
        grid.setOnItemClickListener((a,v,pos,id)->{JSONObject item=items.optJSONObject(pos);if(item!=null)open(item);});
        if(state!=null){
            search.setText(state.getString("search",""));
            kinds.setSelection("image".equals(kind)?1:"video".equals(kind)?2:0);
            sorts.setSelection("oldest".equals(sort)?1:"name".equals(sort)?2:0);
        }
        initialized=true;
    }
    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
        out.putString("album",album);out.putString("kind",kind);out.putString("sort",sort);
        out.putString("search",search.getText().toString());
        if(grid.getChildCount()>0){
            out.putInt("grid_position",grid.getFirstVisiblePosition());
            out.putInt("grid_top",grid.getChildAt(0).getTop());
        }else{
            out.putInt("grid_position",restorePosition);out.putInt("grid_top",restoreTop);
        }
    }
    interface Selection {void select(int position);}
    private AdapterView.OnItemSelectedListener listener(Selection s){return new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> a,View v,int p,long id){if(initialized)s.select(p);}public void onNothingSelected(AdapterView<?> a){}};}
    private ArrayAdapter<String> spinnerAdapter(List<String> data){ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,data);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);return adapter;}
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
        rawJson="[]";rawCount=0;items=new JSONArray();albumsFor=null;publishedScope="";
        updatingAlbums=true;albumKeys.clear();albumKeys.add("");
        albums.setAdapter(spinnerAdapter(Collections.singletonList("Todos los álbumes")));
        updatingAlbums=false;
        for(ThumbRequest request:new ArrayList<>(pendingThumbs.values()))request.cancel();
        pendingThumbs.clear();thumbs.getQueue().clear();
        synchronized(cache){cache.evictAll();}
        if(activeViewer!=null){activeViewer.dismiss();activeViewer=null;}
        ((BaseAdapter)grid.getAdapter()).notifyDataSetChanged();
    }
    private void resetAlbums(){
        updatingAlbums=true;album="";albumKeys.clear();albumKeys.add("");
        albums.setAdapter(spinnerAdapter(Collections.singletonList("Todos los álbumes")));
        updatingAlbums=false;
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
        final int token=++queryGeneration;final String scope=accessSnapshot();final String data=rawJson;final String requestedAlbum=album;final String text=search.getText().toString(), k=kind, order=sort;
        cancelCatalogTask(pendingQuery);
        pendingQuery=catalogWorker.submit(()->{try{
            if(destroyed||!foreground||token!=queryGeneration)return;
            long started=SystemClock.elapsedRealtime();
            JSONObject q=new JSONObject();q.put("text",text);q.put("album",requestedAlbum);q.put("kind",k);q.put("sort",order);
            JSONObject result=new JSONObject(NativeCore.catalog(data,q.toString()));
            runOnUiThread(()->{if(destroyed||!foreground||token!=queryGeneration)return;
                if(!scope.equals(accessSnapshot())){scan();return;}
                if(refreshAlbums || albumsFor!=data){albumsFor=data;JSONArray a=result.optJSONArray("albums");List<String> labels=new ArrayList<>();albumKeys.clear();albumKeys.add("");labels.add("Todos los álbumes");if(a!=null)for(int i=0;i<a.length();i++){JSONObject obj=a.optJSONObject(i);if(obj==null)continue;String name=obj.optString("name"), volume=obj.optString("volume");albumKeys.add(obj.optString("id",name));labels.add(name+("external_primary".equals(volume)||volume.isEmpty()?"":" · "+volume)+" ("+obj.optInt("count")+")");}
                    updatingAlbums=true;int selected=albumKeys.indexOf(album);albums.setAdapter(spinnerAdapter(labels));albums.setSelection(Math.max(selected,0));updatingAlbums=false;if(selected<0){album="";restorePosition=-1;renderCatalog(false);return;}}
                items=result.optJSONArray("items");if(items==null)items=new JSONArray();publishedScope=scope;((BaseAdapter)grid.getAdapter()).notifyDataSetChanged();
                if(restorePosition>=0&&items.length()>0){grid.setSelectionFromTop(Math.min(restorePosition,items.length()-1),restoreTop);restorePosition=-1;}
                status.setText(items.length()+" archivos · "+accessLabel()+(items.length()==0?(rawCount==0?" · Biblioteca vacía":" · Sin resultados"):""));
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
    private class MediaAdapter extends BaseAdapter{
        public int getCount(){return items.length();}public Object getItem(int pos){return items.optJSONObject(pos);}public long getItemId(int pos){return pos;}
        public View getView(int pos,View recycled,ViewGroup parent){
            LinearLayout cell;ImageView image;TextView name;
            if(recycled==null){cell=new LinearLayout(MainActivity.this);cell.setOrientation(LinearLayout.VERTICAL);cell.setBackgroundColor(PANEL);image=new ImageView(MainActivity.this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);cell.addView(image,new LinearLayout.LayoutParams(-1,dp(104)));name=new TextView(MainActivity.this);name.setTextColor(FG);name.setTextSize(11);name.setSingleLine(true);name.setEllipsize(android.text.TextUtils.TruncateAt.END);name.setPadding(dp(4),dp(3),dp(4),dp(3));cell.addView(name);cell.setLayoutParams(new AbsListView.LayoutParams(-1,-2));}else{cell=(LinearLayout)recycled;image=(ImageView)cell.getChildAt(0);name=(TextView)cell.getChildAt(1);}
            cancelThumb(image);
            JSONObject o=items.optJSONObject(pos);if(o==null){name.setText("");return cell;}
            final int generation=scanGeneration;String uri=o.optString("uri"), key=uri+":"+o.optLong("modified")+":"+generation;name.setText((o.optString("mime").startsWith("video/")?"▶ ":"")+o.optString("name"));image.setContentDescription(o.optString("name"));image.setTag(key);image.setImageDrawable(null);Bitmap hit=cache.get(key);
            if(hit!=null)image.setImageBitmap(hit);else if(foreground&&!destroyed)requestThumb(image,key,uri,generation);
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
