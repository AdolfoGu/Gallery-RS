package io.galleryrs.app;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.app.AlertDialog;
import android.app.RecoverableSecurityException;
import android.content.ContentValues;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.WindowInsets;
import android.view.Window;
import android.view.WindowInsetsController;
import android.provider.OpenableColumns;
import android.text.format.Formatter;
import android.view.inputmethod.InputMethodManager;
import android.content.ContentUris;
import android.content.Intent;
import android.content.ClipData;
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
import android.graphics.drawable.Drawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.AnimatedImageDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.LruCache;
import android.util.Size;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.ViewTreeObserver;
import android.view.animation.PathInterpolator;
import android.view.ScaleGestureDetector;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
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
    private final ThreadPoolExecutor viewerWorker = new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,new LinkedBlockingQueue<>());
    private final ThreadPoolExecutor thumbs = new ThreadPoolExecutor(3,3,0,TimeUnit.SECONDS,new LinkedBlockingQueue<>(64),new ThreadPoolExecutor.AbortPolicy());
    private final IdentityHashMap<ImageView, ThumbRequest> pendingThumbs=new IdentityHashMap<>();
    private volatile LruCache<String,Bitmap> cache=SmartIndex.newThumbnailCache();
    private static final String ACCESS_PREFS="gallery_access";
    private static final String INITIAL_ACCESS_HANDLED="initial_access_handled";
    private LumenPalette lumen;
    private Map<String,Object> appliedAppearance;
    private Map<String,Object> currentAppearance(){Map<String,Object> p=new LinkedHashMap<>(LocalPreferences.read(this));p.remove("vault_density");return p;}
    private int BG=0xff111318, FG=0xffeef1f8, PANEL=0xff1b1f27, ACCENT=0xffa9c7ff, SECONDARY=0xffb9c2d0, SELECTED=0xff28436a;
    private boolean landscape, wideMosaic, sideNavigation, featuredPhoto=true, light, albumScreen=false, favoritesScreen=false, searchVisible=false;
    private OrganizationStore organization;
    private FrameLayout libraryBody;
    private LinearLayout libraryState;
    private ProgressBar libraryProgress;
    private TextView libraryMessage,libraryTitle;
    private ImageView libraryIcon;
    private LinearLayout root, searchRow, normalBar, selectionBar;
    private TextView selectionTitle;
    private ImageButton selectionAll, selectionShare, selectionDelete, selectionActions;
    private final ExecutorService fileWorker=Executors.newSingleThreadExecutor();
    private volatile boolean copyCancelled=false;
    private boolean copying=false;
    private AlertDialog copyDialog;
    private MediaFileOps.Rename pendingRename;
    private boolean renameApproved=false;
    private static final int RENAME_CONSENT=84, MEDIA_METADATA_CONSENT=85, MOVE_CONSENT=86, TRASH_CONSENT=87, DIRECT_DELETE_CONSENT=88;
    private boolean pendingTrash=false;
    private String pendingTrashMessage="";
    private String trashViewerOriginal="",trashViewerNext="";
    private Transfer pendingMove;
    private boolean moveApproved=false;
    private String renameViewerUri="";
    private long renameViewerPosition;
    private final LinkedHashSet<String> selectedUris=new LinkedHashSet<>();
    private boolean selecting=false;
    private boolean sharePending=false,retainingShareFrame=false;
    private ZoomPhotoView activePhotoView;
    private static final int MAX_SHARE_ITEMS=100;
    private TextView status, title, photosTab, albumsTab, favoritesTab;
    private TextView mediaFilter;
    private int albumGroup=0,pinnedCount=0,otherCount=0,albumReturnPosition=-1,albumReturnTop=0;
    private String albumReturnSearch="",albumAnchorId="";
    private boolean albumReturnSearchVisible=false;
    private ImageView horizon;
    private ImageButton backButton, filterButton;
    private SelectionGrid grid;
    private TimelineList timeline;
    private final ArrayList<LumenMosaic.Row> timelineRows=new ArrayList<>();
    private int density=4,restoreMedia=-1;
    private static final int MIN_DENSITY=2,MAX_DENSITY=6;
    private boolean timelineMode(){return !albumScreen&&album.isEmpty();}
    private EditText search;
    private PagedCatalog items=PagedCatalog.empty();
    private String rawJson="[]";
    private SmartIndex.Snapshot verifiedSnapshot;
    private SmartIndex.Snapshot bitmapSnapshot;
    private PagedCatalog defaultCatalog;
    private int rawCount=0;
    private String publishedScope="";
    private int restorePosition=-1, restoreTop=0;
    private JSONArray albumCards=new JSONArray(), destinationAlbums=new JSONArray();
    private String albumTitle="";
    private String album="", kind="", sort="newest";
    private int dateFilter=0,sizeFilter=0,formatFilter=0;
    private static final String[] DATE_FILTERS={"Cualquier fecha","Hoy","Últimos 7 días","Últimos 30 días","Este año"};
    private static final String[] SIZE_FILTERS={"Cualquier tamaño","Menos de 1 MiB","1 a menos de 10 MiB","10 a menos de 100 MiB","100 MiB o más"};
    private static final String[] FORMAT_LABELS={"Cualquier formato","JPEG / JPG","PNG","WebP","GIF","HEIC / HEIF","AVIF","BMP","TIFF","DNG","MP4 / M4V","MOV","MKV","WebM","AVI","3GP / 3G2","MPEG","WMV"};
    private static final String[] FORMAT_MIMES={"","image/jpeg|image/jpg|image/pjpeg","image/png|image/x-png","image/webp","image/gif","image/heic|image/heif|image/heic-sequence|image/heif-sequence","image/avif|image/avif-sequence","image/bmp|image/x-ms-bmp|image/x-bmp","image/tiff|image/x-tiff","image/x-adobe-dng|image/dng","video/mp4|video/x-m4v|video/m4v","video/quicktime","video/x-matroska|video/matroska","video/webm","video/x-msvideo|video/avi|video/msvideo","video/3gpp|video/3gpp2","video/mpeg","video/x-ms-wmv"};
    private static final long MIB=1024L*1024L;
    private boolean advancedActive(){return dateFilter!=0||sizeFilter!=0||formatFilter!=0;}
    private boolean initialized=false, scanning=false;
    private long scanStartedAt;
    private int firstThumbGeneration=-1;
    private volatile boolean destroyed=false, foreground=false;
    private volatile int scanGeneration=0, queryGeneration=0;
    private CancellationSignal scanSignal;
    private Dialog activeViewer;
    private LumenPhotoEditor activePhotoEditor;
    private AlertDialog exportStatusDialog;
    private LumenCleanerDialog activeCleaner;
    private void closeCleaner(){if(activeCleaner!=null){LumenCleanerDialog current=activeCleaner;activeCleaner=null;current.dismiss();}}
    private boolean cleanerAllowed(int generation,String scope){
        return !destroyed&&foreground&&generation==scanGeneration&&scope.equals(accessSnapshot())&&scope.equals(publishedScope)&&access();
    }
    private boolean cleanerIdle(){
        return !scanning&&!copying&&!pendingTrash&&pendingRename==null&&pendingMove==null&&activeViewer==null;
    }
    private void openCleaner(){
        if(activeCleaner!=null)return;
        final int generation=scanGeneration;final String scope=accessSnapshot();
        if(!cleanerIdle()||!cleanerAllowed(generation,scope)){Toast.makeText(this,R.string.lumen_cleaner_not_ready,Toast.LENGTH_LONG).show();return;}
        final boolean trash=useTrash();
        LumenCleanerDialog cleaner=new LumenCleanerDialog(this,rawJson,()->cleanerAllowed(generation,scope),trash,organization.favoriteKeys(),
            chosen->requestCleanerConsent(chosen,generation,scope,trash),()->activeCleaner=null);
        activeCleaner=cleaner;cleaner.show();
    }
    private void requestCleanerConsent(ArrayList<CleanerScan.Entry> chosen,int generation,String scope,boolean trash){
        if(Build.VERSION.SDK_INT<30||activeCleaner==null||!cleanerAllowed(generation,scope)||!cleanerIdle()||trash!=useTrash()||chosen.isEmpty()||chosen.size()>MAX_SHARE_ITEMS){
            closeCleaner();Toast.makeText(this,R.string.lumen_cleaner_changed,Toast.LENGTH_LONG).show();return;
        }
        ArrayList<Uri> uris=new ArrayList<>();Set<String> unique=new HashSet<>();
        for(CleanerScan.Entry entry:chosen){if(!unique.add(entry.uri())){closeCleaner();return;}uris.add(Uri.parse(entry.uri()));}
        // Cleaner has performed identity and byte revalidation off the UI thread. Only Android
        // receives the explicitly selected URIs; no direct resolver.delete call is used here.
        try{
            android.app.PendingIntent consent=trash?MediaStore.createTrashRequest(getContentResolver(),uris,true):MediaStore.createDeleteRequest(getContentResolver(),uris);
            closeCleaner();pendingTrash=true;updateSelectionChrome();
            startIntentSenderForResult(consent.getIntentSender(),trash?TRASH_CONSENT:DIRECT_DELETE_CONSENT,null,0,0,0);
        }catch(Exception e){closeCleaner();pendingTrash=false;updateSelectionChrome();Toast.makeText(this,R.string.lumen_cleaner_request_failed,Toast.LENGTH_LONG).show();}
    }
    private LumenMediaInspector activeInspector;
    private LumenWallpaperDialog activeWallpaper;
    private void closeWallpaper(){if(activeWallpaper!=null){LumenWallpaperDialog current=activeWallpaper;activeWallpaper=null;current.close();}}
    private void showWallpaper(JSONObject item){
        if(activeWallpaper!=null||activeInspector!=null||activePhotoEditor!=null||activePhotoView==null||activeViewer==null||item==null||!fileActionsAvailable(item))return;
        if(!item.optString("mime").startsWith("image/")||activePhotoView.hasAnimation()||!(activePhotoView.getDrawable() instanceof BitmapDrawable))return;
        final int generation=scanGeneration;final String scope=accessSnapshot(),source=item.optString("uri");
        if(!source.equals(activePhotoUri)||!viewerCurrent(activeViewer,generation))return;
        LumenWallpaperDialog wallpaper=new LumenWallpaperDialog(this,item,()->!destroyed&&foreground&&generation==scanGeneration&&scope.equals(accessSnapshot())&&access());
        activeWallpaper=wallpaper;wallpaper.show(()->{if(activeWallpaper==wallpaper)activeWallpaper=null;});
    }
    private final ExecutorService inspectorWorker=Executors.newSingleThreadExecutor();
    private void closeInspector(){if(activeInspector!=null){LumenMediaInspector current=activeInspector;activeInspector=null;current.close();}}
    private void showMediaInspector(JSONObject item,Dialog viewer,int generation){
        if(item==null||activeInspector!=null||!viewerCurrent(viewer,generation)||!access()||!item.optString("uri").equals(activePhotoUri))return;
        final String source=item.optString("uri");
        LumenMediaInspector inspector=new LumenMediaInspector(this,item,()->viewerCurrent(viewer,generation)&&access()&&source.equals(activePhotoUri),inspectorWorker);
        activeInspector=inspector;inspector.show(()->{if(activeInspector==inspector)activeInspector=null;});
    }
    private void closePhotoEditor(){if(activePhotoEditor!=null){LumenPhotoEditor editor=activePhotoEditor;activePhotoEditor=null;editor.dismiss();}}
    private String activePhotoUri="",pausedPhotoUri="",restorePhotoUri="";
    private long pausedVideoPosition=0L,restoreVideoPosition=0L;
    private boolean pausedVideoMuted=false,pausedVideoPlaying=false,restoreVideoMuted=false,restoreVideoPlaying=false;
    private void cancelViewerTask(){if(pendingViewer!=null){pendingViewer.cancel(true);if(pendingViewer instanceof Runnable)viewerWorker.remove((Runnable)pendingViewer);pendingViewer=null;}}
    private boolean observerRegistered=false;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Runnable mediaChanged=this::refreshObservedMedia;
    private void refreshObservedMedia(){
        if(!foreground||destroyed)return;
        if(activePhotoEditor!=null&&activePhotoEditor.isSaving()){ui.postDelayed(mediaChanged,450);return;}
        scan("observer");
    }
    private final ContentObserver observer=new ContentObserver(ui){
        @Override public void onChange(boolean selfChange, Uri uri){
            if(!foreground||destroyed)return;
            ui.removeCallbacks(mediaChanged);ui.postDelayed(mediaChanged,450);
        }
    };
    private final Runnable searchAction=()->renderCatalog(false);
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void applyPalette(){
        lumen=LumenUi.palette(this);light=lumen.light;
        BG=lumen.background;FG=lumen.foreground;PANEL=lumen.surface;ACCENT=lumen.accent;SECONDARY=lumen.secondary;SELECTED=lumen.selected;
        LumenUi.applyTheme(this,lumen);
    }
    private GradientDrawable rounded(int color,int radius){return LumenUi.shape(this,color,radius,0);}
    private RippleDrawable ripple(int color,int radius){return LumenUi.ripple(this,color,radius,0,lumen.ripple);}
    private ImageButton iconButton(int icon,String label,Runnable action){return LumenUi.icon(this,icon,label,action,FG,lumen.ripple);}
    private TextView navTab(String label,int icon,Runnable action){return LumenUi.navTab(this,label,icon,action,lumen);}
    private void refreshChrome(){
        horizon.setVisibility(!albumScreen&&!favoritesScreen&&album.isEmpty()
                &&getResources().getConfiguration().screenWidthDp>=360
                &&getResources().getConfiguration().fontScale<=1.15f?View.VISIBLE:View.GONE);
        title.setText(albumScreen?tr(R.string.lumen_text_002):favoritesScreen?tr(R.string.lumen_text_003):album.isEmpty()?"Gallery RS":albumTitle);
        backButton.setVisibility(!albumScreen&&!album.isEmpty()?View.VISIBLE:View.GONE);
        filterButton.setVisibility(albumScreen?View.GONE:View.VISIBLE);filterButton.setColorFilter(advancedActive()||!kind.isEmpty()?ACCENT:FG);filterButton.setContentDescription(advancedActive()?tr(R.string.lumen_text_011):tr(R.string.lumen_text_010));filterButton.setTooltipText(filterButton.getContentDescription());
        updateMediaFilter();
        search.setHint(albumScreen?tr(R.string.lumen_text_006):tr(R.string.lumen_text_007));
        searchRow.setVisibility(searchVisible?View.VISIBLE:View.GONE);
        for(TextView tab:new TextView[]{photosTab,albumsTab,favoritesTab}){
            boolean active=tab==favoritesTab?favoritesScreen:tab==albumsTab?albumScreen||!album.isEmpty():!albumScreen&&!favoritesScreen&&album.isEmpty();
            LumenUi.selectTab(tab,active,lumen);
        }
        grid.setColumnWidth(dp(albumScreen?(wideMosaic?184:154):(wideMosaic?128:108)));
        grid.setVisibility(timelineMode()?View.GONE:View.VISIBLE);
        timeline.setVisibility(timelineMode()?View.VISIBLE:View.GONE);
        updateSelectionChrome();
    }
    private boolean selectionAccess(){
        return !albumScreen&&foreground&&!destroyed&&!scanning&&!pendingTrash&&access()&&publishedScope.equals(accessSnapshot());
    }
    private JSONObject findCurrentMedia(String uri){
        if(uri==null||uri.isEmpty())return null;
        return items.find(uri);
    }
    private boolean shareable(JSONObject item){
        if(item==null)return false;
        String mime=item.optString("mime"),value=item.optString("uri");
        return !value.isEmpty()&&"content".equals(Uri.parse(value).getScheme())&&(mime.startsWith("image/")||mime.startsWith("video/"));
    }
    private void updateSelectionChrome(){
        if(selectionBar==null)return;
        normalBar.setVisibility(selecting?View.GONE:View.VISIBLE);
        selectionBar.setVisibility(selecting?View.VISIBLE:View.GONE);
        searchRow.setVisibility(!selecting&&searchVisible?View.VISIBLE:View.GONE);
        mediaFilter.setVisibility(!selecting?View.VISIBLE:View.GONE);
        selectionTitle.setText(getString(R.string.lumen_rc81_selected,selectedUris.size()));
        selectionShare.setEnabled(!selectedUris.isEmpty());selectionShare.setAlpha(selectedUris.isEmpty()?0.4f:1f);
        boolean canMutate=!selectedUris.isEmpty()&&!copying&&pendingRename==null&&pendingMove==null&&!pendingTrash;
        selectionActions.setEnabled(canMutate);
        selectionDelete.setEnabled(canMutate&&selectionAccess()&&Build.VERSION.SDK_INT>=30);
        selectionDelete.setAlpha(selectionDelete.isEnabled()?1f:0.4f);
        selectionDelete.setContentDescription(useTrash()?tr(R.string.lumen_text_023):tr(R.string.lumen_text_024));
        boolean all=items.length()>0&&selectedUris.size()==items.length();
        selectionAll.setContentDescription(all?tr(R.string.lumen_text_020):tr(R.string.lumen_text_019));
        selectionAll.setSelected(all);selectionAll.setColorFilter(all?ACCENT:FG);
    }
    private void decorateSelection(FrameLayout tile,String uri){
        tile.setTag(uri);
        boolean selected=selecting&&selectedUris.contains(uri);
        tile.setSelected(selected);
        GradientDrawable border=new GradientDrawable();
        border.setColor(selected?(light?0x22345da8:0x33a9c7ff):Color.TRANSPARENT);
        border.setStroke(selected?dp(3):0,ACCENT);
        tile.setForeground(selected?border:null);
        TextView mark=(TextView)tile.findViewWithTag("lumen_selection_mark");
        if(mark==null){
            mark=new TextView(this);mark.setTag("lumen_selection_mark");mark.setGravity(Gravity.CENTER);mark.setTextSize(16);
            mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(26),dp(26),Gravity.TOP|Gravity.END);
            lp.setMargins(0,dp(5),dp(5),0);tile.addView(mark,lp);
        }
        mark.setVisibility(selecting&&!uri.isEmpty()?View.VISIBLE:View.GONE);
        mark.setText(selected?"✓":"");mark.setTextColor(light?Color.WHITE:0xff111318);
        GradientDrawable dot=rounded(selected?ACCENT:0x66000000,20);
        if(!selected)dot.setStroke(dp(2),Color.WHITE);
        mark.setBackground(dot);
        if(tile.getChildCount()>0&&tile.getChildAt(0) instanceof ImageView){
            ImageView img=(ImageView)tile.getChildAt(0);
            img.setSelected(selected);
        }
    }
    private void refreshSelection(){
        updateSelectionChrome();
        if(grid!=null)for(int i=0;i<grid.getChildCount();i++){
            View child=grid.getChildAt(i);
            if(child instanceof LinearLayout&&((LinearLayout)child).getChildCount()>0){
                View tile=((LinearLayout)child).getChildAt(0);
                if(tile instanceof FrameLayout&&tile.getTag() instanceof String)decorateSelection((FrameLayout)tile,(String)tile.getTag());
            }
        }
        if(timeline!=null)for(int i=0;i<timeline.getChildCount();i++){
            View row=timeline.getChildAt(i);
            if(row instanceof TimelineBlock){
                TimelineBlock block=(TimelineBlock)row;
                for(int k=0;k<block.getChildCount();k++){
                    View tile=block.getChildAt(k);
                    if(tile instanceof FrameLayout&&tile.getTag() instanceof String)decorateSelection((FrameLayout)tile,(String)tile.getTag());
                }
            }
        }
    }
    private void exitSelection(){
        if(!selecting&&selectedUris.isEmpty())return;
        selecting=false;selectedUris.clear();
        if(grid!=null)grid.drag.stop();if(timeline!=null)timeline.drag.stop();
        refreshSelection();
    }
    private boolean toggleSelected(JSONObject item){
        if(!selectionAccess()||!shareable(item))return false;
        String uri=item.optString("uri");
        if(!selecting){selecting=true;hideKeyboard();}
        if(!selectedUris.add(uri))selectedUris.remove(uri);
        if(selectedUris.isEmpty())selecting=false;
        refreshSelection();return true;
    }
    private void selectAllMedia(){
        if(!selecting||!selectionAccess())return;
        if(selectedUris.size()==items.length()){exitSelection();return;}
        selectedUris.clear();
        for(int i=0;i<items.length();i++)selectedUris.add(items.uri(i));
        if(selectedUris.isEmpty())selecting=false;
        refreshSelection();
    }
    private ArrayList<JSONObject> selectedMediaSnapshot(){
        ArrayList<JSONObject> list=new ArrayList<>();
        if(!selecting||!selectionAccess())return list;
        for(String uri:selectedUris){
            JSONObject item=findCurrentMedia(uri);
            if(!shareable(item)){list.clear();break;}
            list.add(item);
        }
        return list;
    }
    private void openFileActions(View anchor){
        if(!selectionAccess()||!selecting||selectedUris.isEmpty()||copying||pendingRename!=null||pendingMove!=null||pendingTrash)return;
        PopupMenu menu=new PopupMenu(this,anchor);
        menu.getMenu().add(0,1,0,tr(R.string.lumen_text_029)).setEnabled(selectedUris.size()==1);
        menu.getMenu().add(0,7,6,tr(R.string.lumen_text_052));menu.getMenu().add(0,8,7,tr(R.string.lumen_text_053));
        menu.getMenu().add(0,2,1,tr(R.string.lumen_text_031));
        if(Build.VERSION.SDK_INT>=30)menu.getMenu().add(0,3,2,tr(R.string.lumen_text_032));
        menu.getMenu().add(0,4,3,tr(R.string.lumen_text_033));
        if(Build.VERSION.SDK_INT>=30)menu.getMenu().add(0,5,4,tr(R.string.lumen_text_034));
        if(Build.VERSION.SDK_INT>=30)menu.getMenu().add(0,6,5,useTrash()?tr(R.string.lumen_text_038):tr(R.string.lumen_text_040));
        menu.setOnMenuItemClickListener(item->{
            if(item.getItemId()==1){ArrayList<JSONObject> list=selectedMediaSnapshot();if(list.size()==1)askRename(list.get(0));}
            else if(selectedUris.size()>MAX_SHARE_ITEMS)Toast.makeText(this,tr(R.string.lumen_text_236),Toast.LENGTH_LONG).show();
            else if(item.getItemId()==7||item.getItemId()==8)setFavorites(selectedMediaSnapshot(),item.getItemId()==7);
            else if(item.getItemId()==6)askTrash(selectedMediaSnapshot());
            else if(item.getItemId()==4||item.getItemId()==5)openVault(selectedMediaSnapshot(),item.getItemId()==5);
            else chooseDestination(selectedMediaSnapshot(),item.getItemId()==3);
            return true;
        });menu.show();
    }
    private void openVault(ArrayList<JSONObject> list){openVault(list,false);}
    private void openVault(ArrayList<JSONObject> list,boolean move){
        if(!foreground||destroyed||copying||pendingRename!=null||pendingMove!=null||pendingTrash)return;
        if(list.size()>20){Toast.makeText(this,tr(R.string.lumen_text_237),Toast.LENGTH_LONG).show();return;}
        ArrayList<String> uris=new ArrayList<>();
        for(JSONObject item:list){if(!fileActionsAvailable(item))return;uris.add(item.optString("uri"));}
        Intent intent=new Intent(this,VaultActivity.class);
        intent.putStringArrayListExtra("import_uris",uris);
        intent.putExtra("move_into_vault",move);
        startActivity(intent);
    }
    private boolean fileActionsAvailable(JSONObject item){
        return selectionAccess()&&!copying&&pendingRename==null&&pendingMove==null&&!pendingTrash&&shareable(item)&&findCurrentMedia(item.optString("uri"))!=null;
    }
    private boolean viewerFavoriteAvailable(JSONObject item){
        if(!fileActionsAvailable(item))return false;
        String key=OrganizationStore.key(item);
        return !key.isEmpty()&&key.equals(OrganizationStore.key(findCurrentMedia(item.optString("uri"))));
    }
    private boolean toggleViewerFavorite(JSONObject item){
        if(!viewerFavoriteAvailable(item))return false;
        boolean add=!organization.favorite(item);
        organization.setFavorites(Collections.singleton(OrganizationStore.key(item)),add);
        Toast.makeText(this,tr(add?R.string.lumen_favorite_added:R.string.lumen_favorite_removed),Toast.LENGTH_SHORT).show();
        return true;
    }
    private void refreshAfterViewerFavorites(int generation,boolean changed){
        if(!changed||destroyed||!foreground||scanning||generation!=scanGeneration||!publishedScope.equals(accessSnapshot())||!access())return;
        if(timelineMode())restoreMedia=firstTimelineMedia();
        else if(grid.getChildCount()>0){restorePosition=grid.getFirstVisiblePosition();restoreTop=grid.getChildAt(0).getTop();}
        renderCatalog(false);
    }
    private void openViewerFileActions(View anchor,JSONObject item,Runnable onFavoriteChanged){
        if(!fileActionsAvailable(item))return;
        PopupMenu menu=new PopupMenu(this,anchor);
        menu.getMenu().add(0,1,0,tr(R.string.lumen_text_029));
        menu.getMenu().add(0,7,6,organization.favorite(item)?tr(R.string.lumen_text_053):tr(R.string.lumen_text_052)).setEnabled(viewerFavoriteAvailable(item));
        if(item.optString("mime").startsWith("image/")&&activePhotoView!=null&&!activePhotoView.hasAnimation()&&activePhotoView.getDrawable() instanceof BitmapDrawable)
            menu.getMenu().add(0,8,7,tr(R.string.lumen_wallpaper_title));
        menu.getMenu().add(0,2,1,tr(R.string.lumen_text_031));
        if(Build.VERSION.SDK_INT>=30)menu.getMenu().add(0,3,2,tr(R.string.lumen_text_032));
        menu.getMenu().add(0,4,3,tr(R.string.lumen_text_033));
        if(Build.VERSION.SDK_INT>=30)menu.getMenu().add(0,5,4,tr(R.string.lumen_text_034));
        if(Build.VERSION.SDK_INT>=30)menu.getMenu().add(0,6,5,useTrash()?tr(R.string.lumen_text_038):tr(R.string.lumen_text_040));
        menu.setOnMenuItemClickListener(choice->{
            if(!fileActionsAvailable(item))return true;
            if(choice.getItemId()==1)askRename(item);
            else if(choice.getItemId()==7){if(toggleViewerFavorite(item))onFavoriteChanged.run();}
            else if(choice.getItemId()==8)showWallpaper(item);
            else{ArrayList<JSONObject> one=new ArrayList<>();one.add(item);if(choice.getItemId()==6)askTrash(one);else if(choice.getItemId()==4||choice.getItemId()==5)openVault(one,choice.getItemId()==5);else chooseDestination(one,choice.getItemId()==3);}
            return true;
        });menu.show();
    }
    private void setFavorites(ArrayList<JSONObject> list,boolean value){
        if(list.isEmpty()||list.size()>MAX_SHARE_ITEMS)return;
        ArrayList<String> keys=new ArrayList<>();
        for(JSONObject item:list){
            if(!fileActionsAvailable(item))return;
            String key=OrganizationStore.key(item);
            if(key.isEmpty()){Toast.makeText(this,"No se pudo identificar uno de los archivos para favoritos.",Toast.LENGTH_LONG).show();return;}
            keys.add(key);
        }
        organization.setFavorites(keys,value);
        if(favoritesScreen&&!value&&activeViewer!=null)activeViewer.dismiss();
        if(timelineMode())restoreMedia=firstTimelineMedia();
        else if(grid.getChildCount()>0){restorePosition=grid.getFirstVisiblePosition();restoreTop=grid.getChildAt(0).getTop();}
        exitSelection();renderCatalog(false);
        Toast.makeText(this,tr(value?R.string.lumen_favorite_added:R.string.lumen_favorite_removed),Toast.LENGTH_SHORT).show();
    }
    private void toggleAlbumPin(String id){
        if(!albumScreen||!foreground||destroyed||scanning||!access()||!publishedScope.equals(accessSnapshot())||id.isEmpty())return;
        for(int i=0;i<albumCards.length();i++){
            JSONObject card=albumCards.optJSONObject(i);
            if(card!=null&&id.equals(card.optString("id"))){
                organization.setPinned(id,!organization.pinned(id));
                rememberAlbumAnchor();renderCatalog(false);
                return;
            }
        }
    }
    private boolean albumActions(View anchor,JSONObject item){
        if(!albumScreen||item==null||!foreground||destroyed||scanning||!access()||!publishedScope.equals(accessSnapshot()))return false;
        final String id=item.optString("id");if(id.isEmpty())return false;
        PopupMenu menu=new PopupMenu(this,anchor);
        boolean pinned=organization.pinned(id);
        menu.getMenu().add(0,1,0,pinned?tr(R.string.lumen_text_056):tr(R.string.lumen_text_055));
        menu.setOnMenuItemClickListener(choice->{toggleAlbumPin(id);return true;});
        menu.show();return true;
    }
    private void organizationBadge(FrameLayout tile,boolean visible,String symbol,String description){
        boolean pin="pin".equals(symbol);
        View mark=tile.findViewWithTag("organization_badge");
        if(!visible){if(mark!=null)mark.setVisibility(View.GONE);return;}
        if(mark!=null&&(pin!=(mark instanceof ImageView))){tile.removeView(mark);mark=null;}
        if(mark==null){
            if(pin){
                ImageView icon=new ImageView(this);icon.setImageResource(R.drawable.ic_lumen_pin);icon.setScaleType(ImageView.ScaleType.FIT_CENTER);icon.setPadding(dp(5),dp(3),dp(5),dp(3));mark=icon;
            }else{
                TextView heart=new TextView(this);heart.setTextColor(Color.WHITE);heart.setTextSize(15);heart.setGravity(Gravity.CENTER);mark=heart;
            }
            mark.setTag("organization_badge");mark.setBackground(rounded(0xaa000000,10));
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(28),dp(24),Gravity.TOP|Gravity.START);lp.setMargins(dp(6),dp(6),0,0);tile.addView(mark,lp);
        }
        if(mark instanceof TextView)((TextView)mark).setText(symbol);
        mark.setContentDescription(description);mark.setVisibility(View.VISIBLE);
    }
    private void trashSelected(){
        if(Build.VERSION.SDK_INT<30||!selecting||!selectionAccess()||copying||pendingRename!=null||pendingMove!=null||pendingTrash)return;
        if(selectedUris.size()>MAX_SHARE_ITEMS){Toast.makeText(this,tr(R.string.lumen_text_236),Toast.LENGTH_LONG).show();return;}
        askTrash(selectedMediaSnapshot());
    }
    // This preference only controls future public-gallery deletions.
    private boolean useTrash(){return getSharedPreferences("lumen_ui",MODE_PRIVATE).getBoolean("public_trash_enabled",true);}
    private void askTrash(ArrayList<JSONObject> list){
        if(Build.VERSION.SDK_INT<30||list.isEmpty()||list.size()>MAX_SHARE_ITEMS||pendingTrash)return;
        for(JSONObject item:list)if(!fileActionsAvailable(item))return;
        final String scope=accessSnapshot();
        final boolean trash=useTrash();
        final int count=list.size();
        new AlertDialog.Builder(this).setTitle(trash?(count==1?tr(R.string.lumen_text_039):"Eliminar "+count+tr(R.string.lumen_text_128)):(count==1?tr(R.string.lumen_text_040):"Eliminar definitivamente "+count+tr(R.string.lumen_text_128)))
            .setMessage(trash?tr(R.string.lumen_text_250):getResources().getQuantityString(R.plurals.lumen_rc7_direct_delete,count,count))
            .setNegativeButton(tr(R.string.lumen_text_044),null).setPositiveButton(trash?tr(R.string.lumen_text_041):tr(R.string.lumen_text_040),(d,n)->requestTrash(list,scope,trash)).show();
    }
    private void requestTrash(ArrayList<JSONObject> list,String scope,boolean trash){
        if(Build.VERSION.SDK_INT<30||pendingTrash||!scope.equals(accessSnapshot())||list.isEmpty()||list.size()>MAX_SHARE_ITEMS)return;
        if(trash!=useTrash()){Toast.makeText(this,tr(R.string.lumen_rc7_trash_changed),Toast.LENGTH_LONG).show();return;}
        ArrayList<Uri> uris=new ArrayList<>();
        try{
            for(JSONObject item:list){
                if(!fileActionsAvailable(item))throw new IllegalStateException();
                Uri uri=Uri.parse(item.optString("uri"));
                MediaFileOps.verifySnapshot(getContentResolver(),MediaFileOps.snapshot(item));
                uris.add(uri);
            }
            if(uris.isEmpty())return;
            android.app.PendingIntent consent=trash?MediaStore.createTrashRequest(getContentResolver(),uris,true):MediaStore.createDeleteRequest(getContentResolver(),uris);
            trashViewerOriginal="";trashViewerNext="";
            if(list.size()==1&&activePhotoView!=null&&activePhotoUri.equals(list.get(0).optString("uri"))){
                List<JSONObject> photos=items.photos();int at=items.photoOrdinal(activePhotoUri);
                trashViewerOriginal=activePhotoUri;
                if(at>=0){int neighbor=at+1<photos.size()?at+1:at-1;
                    if(neighbor>=0){JSONObject row=photos.get(neighbor);if(row!=null)trashViewerNext=row.optString("uri");}}
            }
            pendingTrash=true;updateSelectionChrome();
            startIntentSenderForResult(consent.getIntentSender(),trash?TRASH_CONSENT:DIRECT_DELETE_CONSENT,null,0,0,0);
        }catch(Exception e){trashViewerOriginal="";trashViewerNext="";pendingTrash=false;updateSelectionChrome();Toast.makeText(this,tr(R.string.lumen_rc7_delete_failed),Toast.LENGTH_LONG).show();}
    }
    private void askRename(JSONObject item){
        if(!fileActionsAvailable(item))return;
        String oldName=item.optString("name");
        int dot=oldName.lastIndexOf('.');
        String extension=dot>0?oldName.substring(dot):"";
        EditText input=new EditText(this);input.setSingleLine(true);input.setText(dot>0?oldName.substring(0,dot):oldName);input.setSelectAllOnFocus(true);
        LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(dp(20),dp(8),dp(20),0);content.addView(input);
        if(!extension.isEmpty()){TextView label=new TextView(this);label.setText(getString(R.string.lumen_rc81_extension,extension));label.setTextColor(SECONDARY);content.addView(label);}
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(tr(R.string.lumen_text_030)).setView(content).setNegativeButton(tr(R.string.lumen_text_044),null).setPositiveButton(tr(R.string.lumen_text_029),null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String stem=input.getText().toString().trim();
            String newName=stem+extension;
            if(!MediaFileOps.validName(stem)||!MediaFileOps.validName(newName)){input.setError("Escribe un nombre válido, sin barras ni caracteres reservados.");return;}
            if(newName.equals(oldName)){dialog.dismiss();return;}
            if(!fileActionsAvailable(item)){dialog.dismiss();return;}
            dialog.dismiss();
            MediaFileOps.Rename operation=new MediaFileOps.Rename(MediaFileOps.snapshot(item),newName,accessSnapshot());
            beginRename(operation);
        }));dialog.show();
    }
    private void beginRename(MediaFileOps.Rename operation){
        if(!selectionAccess()||copying||pendingRename!=null||pendingMove!=null||pendingTrash||!operation.scope.equals(accessSnapshot())||findCurrentMedia(operation.uri.toString())==null)return;
        renameViewerUri=activePhotoUri;renameViewerPosition=activeViewer instanceof LumenVideoDialog?((LumenVideoDialog)activeViewer).position():0L;
        pendingRename=operation;renameApproved=false;updateSelectionChrome();
        // Already writable (own media or existing URI grant): no permission activity.
        // Otherwise ask Android through its supported per-item write request.
        performRename(false);
    }
    private void performRename(boolean alreadyApproved){
        MediaFileOps.Rename operation=pendingRename;
        if(operation==null)return;
        if(!foreground||!access()||!operation.scope.equals(accessSnapshot())){finishRename(tr(R.string.lumen_text_246),false);return;}
        try{
            String actual=MediaFileOps.rename(getContentResolver(),operation);
            finishRename(tr(R.string.lumen_text_243)+actual,true);
        }catch(RecoverableSecurityException e){
            if(!alreadyApproved&&Build.VERSION.SDK_INT>=30)requestRenameWrite(operation);
            else if(Build.VERSION.SDK_INT==29&&!alreadyApproved){
                try{startIntentSenderForResult(e.getUserAction().getActionIntent().getIntentSender(),RENAME_CONSENT,null,0,0,0);}
                catch(Exception ex){finishRename(tr(R.string.lumen_text_238),false);}
            }else finishRename(tr(R.string.lumen_text_239),false);
        }catch(SecurityException e){
            if(!alreadyApproved&&Build.VERSION.SDK_INT>=30)requestRenameWrite(operation);
            else finishRename(tr(R.string.lumen_text_239),false);
        }catch(MediaFileOps.OperationException e){finishRename(e.getMessage(),false);}
        catch(Exception e){finishRename("No se pudo confirmar el cambio de nombre. Revisa el archivo.",false);}
    }
    private void requestRenameWrite(MediaFileOps.Rename operation){
        if(Build.VERSION.SDK_INT<30||!foreground||pendingRename!=operation||!operation.scope.equals(accessSnapshot())){finishRename(tr(R.string.lumen_text_238),false);return;}
        try{
            // MANAGE_MEDIA does not grant direct write access. The OS still issues the grant;
            // on supported devices with the user's special access and metadata grant, no confirmation is shown.
            android.app.PendingIntent consent=MediaStore.createWriteRequest(getContentResolver(),Collections.singletonList(operation.uri));
            startIntentSenderForResult(consent.getIntentSender(),RENAME_CONSENT,null,0,0,0);
        }catch(Exception e){finishRename(tr(R.string.lumen_text_238),false);}
    }
    private void finishRename(String message,boolean changed){
        pendingRename=null;renameApproved=false;
        if(!destroyed&&foreground){
            Toast.makeText(this,message,Toast.LENGTH_LONG).show();
            if(changed||activeViewer==null&&!renameViewerUri.isEmpty()){
                if(!renameViewerUri.isEmpty()){restorePhotoUri=renameViewerUri;restoreVideoPosition=renameViewerPosition;}
                scan();
            }else updateSelectionChrome();
        }else if(!destroyed&&!renameViewerUri.isEmpty()){restorePhotoUri=renameViewerUri;restoreVideoPosition=renameViewerPosition;}
        renameViewerUri="";renameViewerPosition=0L;
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==TRASH_CONSENT||request==DIRECT_DELETE_CONSENT){
            pendingTrash=false;
            if(!trashViewerOriginal.isEmpty()){
                restorePhotoUri=result==RESULT_OK?trashViewerNext:trashViewerOriginal;
                trashViewerOriginal="";trashViewerNext="";
            }
            if(!destroyed){pendingTrashMessage=result==RESULT_OK?(request==TRASH_CONSENT?tr(R.string.lumen_text_221):tr(R.string.lumen_text_220)):tr(R.string.lumen_text_218);if(foreground){Toast.makeText(this,pendingTrashMessage,Toast.LENGTH_LONG).show();pendingTrashMessage="";scan();}}
            return;
        }
        if(request==MOVE_CONSENT){
            if(pendingMove==null)return;
            if(result==RESULT_OK){moveApproved=true;if(foreground)executeApprovedMove();}
            else{Transfer cancelled=pendingMove;pendingMove=null;moveApproved=false;if(!cancelled.viewerUri.isEmpty()){restorePhotoUri=cancelled.viewerUri;restoreVideoPosition=cancelled.viewerPosition;}if(foreground){updateSelectionChrome();Toast.makeText(this,"Movimiento cancelado.",Toast.LENGTH_SHORT).show();if(!restorePhotoUri.isEmpty())scan();}}
            return;
        }
        if(request!=RENAME_CONSENT||pendingRename==null)return;
        if(result==RESULT_OK){renameApproved=true;if(foreground){renameApproved=false;performRename(true);}}
        else finishRename("Cambio de nombre cancelado.",false);
    }
    private static final class Transfer{
        final ArrayList<JSONObject> items;final String path,volume,scope,viewerUri;final boolean move;final long viewerPosition;
        Transfer(ArrayList<JSONObject> items,String path,String volume,String scope,boolean move,String viewerUri,long viewerPosition){
            this.items=new ArrayList<>(items);this.path=path;this.volume=volume;this.scope=scope;this.move=move;this.viewerUri=viewerUri;this.viewerPosition=viewerPosition;
        }
    }
    private boolean destinationCompatible(ArrayList<JSONObject> list,String path,String volume,boolean move){
        if(!MediaStore.getExternalVolumeNames(this).contains(volume))return false;
        for(JSONObject item:list){
            if(!MediaFileOps.compatiblePath(path,item.optString("mime")))return false;
            if(move&&(!volume.equals(item.optString("volume"))||path.equals(item.optString("album"))))return false;
        }
        return true;
    }
    private void chooseDestination(ArrayList<JSONObject> list,boolean move){
        if(list.isEmpty()||list.size()>MAX_SHARE_ITEMS||copying||pendingRename!=null||pendingMove!=null||pendingTrash)return;
        for(JSONObject item:list)if(!fileActionsAvailable(item))return;
        if(move&&Build.VERSION.SDK_INT<30)return;
        String scope=accessSnapshot();
        if(move){String volume=list.get(0).optString("volume");for(JSONObject item:list)if(!volume.equals(item.optString("volume"))){Toast.makeText(this,"Elige archivos del mismo almacenamiento para moverlos.",Toast.LENGTH_LONG).show();return;}}
        ArrayList<JSONObject> choices=new ArrayList<>();
        for(int i=0;i<destinationAlbums.length();i++){
            JSONObject card=destinationAlbums.optJSONObject(i);
            if(card!=null&&destinationCompatible(list,card.optString("name"),card.optString("volume"),move))choices.add(card);
        }
        choices.sort(Comparator.comparing(card->card.optString("name").toLowerCase(Locale.ROOT)));
        ArrayList<String> labels=new ArrayList<>();labels.add(tr(R.string.lumen_text_222));
        for(JSONObject card:choices)labels.add(albumLabel(card)+" · "+card.optString("name"));
        new AlertDialog.Builder(this).setTitle(move?tr(R.string.lumen_text_032):tr(R.string.lumen_text_031))
            .setItems(labels.toArray(new String[0]),(d,which)->{
                if(which==0)askNewAlbum(list,scope,move);
                else{
                    JSONObject card=choices.get(which-1);
                    confirmTransfer(list,card.optString("name"),card.optString("volume"),scope,move);
                }
            }).setNegativeButton(tr(R.string.lumen_text_044),null).show();
    }
    private void askNewAlbum(ArrayList<JSONObject> list,String scope,boolean move){
        String volume=move?list.get(0).optString("volume"):MediaStore.VOLUME_EXTERNAL_PRIMARY;
        boolean hasImage=false;
        for(JSONObject item:list){
            hasImage|=item.optString("mime").startsWith("image/");
            if(move&&!volume.equals(item.optString("volume"))){Toast.makeText(this,"Elige archivos del mismo almacenamiento para moverlos.",Toast.LENGTH_LONG).show();return;}
        }
        final String root=hasImage?"Pictures/":"Movies/";
        EditText input=new EditText(this);input.setSingleLine(true);input.setHint(tr(R.string.lumen_text_223));input.setText(R.string.lumen_rc81_default_album);input.setSelectAllOnFocus(true);
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(20),dp(8),dp(20),0);
        TextView note=new TextView(this);note.setText(getString(R.string.lumen_compat_destination,root,MediaStore.VOLUME_EXTERNAL_PRIMARY.equals(volume)?tr(R.string.lumen_compat_internal_storage):volume));note.setTextColor(FG);box.addView(note);box.addView(input);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(tr(R.string.lumen_text_224)).setView(box).setNegativeButton(tr(R.string.lumen_text_044),null).setPositiveButton(tr(R.string.lumen_text_047),null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{
            String folder=input.getText().toString().trim();
            if(!MediaFileOps.validName(folder)){input.setError("Escribe un nombre de álbum válido.");return;}
            dialog.dismiss();confirmTransfer(list,root+folder+"/",volume,scope,move);
        }));dialog.show();
    }
    private void confirmTransfer(ArrayList<JSONObject> list,String path,String volume,String scope,boolean move){
        if(!scope.equals(accessSnapshot())||!destinationCompatible(list,path,volume,move)){Toast.makeText(this,"El destino no es compatible con todos los archivos.",Toast.LENGTH_LONG).show();return;}
        for(JSONObject item:list)if(!fileActionsAvailable(item))return;
        new AlertDialog.Builder(this).setTitle(move?tr(R.string.lumen_text_227):tr(R.string.lumen_text_228))
            .setMessage(list.size()+" archivos → "+path+"\n"+(move?tr(R.string.lumen_text_248):tr(R.string.lumen_text_247)))
            .setNegativeButton(tr(R.string.lumen_text_044),null).setPositiveButton(move?tr(R.string.lumen_text_226):tr(R.string.lumen_text_225),(d,w)->{
                if(!scope.equals(accessSnapshot())||!destinationCompatible(list,path,volume,move))return;
                for(JSONObject item:list)if(!fileActionsAvailable(item))return;
                Transfer plan=new Transfer(list,path,volume,scope,move,activePhotoUri,activeViewer instanceof LumenVideoDialog?((LumenVideoDialog)activeViewer).position():0L);
                if(move)requestMove(plan);else startTransfer(plan);
            }).show();
    }
    private void requestMove(Transfer plan){
        if(Build.VERSION.SDK_INT<30||pendingMove!=null||copying)return;
        ArrayList<Uri> uris=new ArrayList<>();
        for(JSONObject item:plan.items)uris.add(Uri.parse(item.optString("uri")));
        pendingMove=plan;moveApproved=false;updateSelectionChrome();
        try{
            android.app.PendingIntent consent=MediaStore.createWriteRequest(getContentResolver(),uris);
            startIntentSenderForResult(consent.getIntentSender(),MOVE_CONSENT,null,0,0,0);
        }catch(Exception e){pendingMove=null;moveApproved=false;updateSelectionChrome();Toast.makeText(this,tr(R.string.lumen_text_238),Toast.LENGTH_LONG).show();}
    }
    private void executeApprovedMove(){
        if(!foreground||!moveApproved||pendingMove==null)return;
        Transfer plan=pendingMove;pendingMove=null;moveApproved=false;
        if(!access()||!plan.scope.equals(accessSnapshot())){updateSelectionChrome();Toast.makeText(this,"El acceso cambió. No se movió ningún archivo.",Toast.LENGTH_LONG).show();return;}
        startTransfer(plan);
    }
    private void startTransfer(Transfer plan){
        if(copying||pendingRename!=null||pendingMove!=null||pendingTrash||!foreground||!access()||!plan.scope.equals(accessSnapshot()))return;
        if(!destinationCompatible(plan.items,plan.path,plan.volume,plan.move)){updateSelectionChrome();Toast.makeText(this,"El destino ya no está disponible.",Toast.LENGTH_LONG).show();return;}
        copying=true;copyCancelled=false;updateSelectionChrome();
        if(activeViewer!=null)activeViewer.dismiss();
        copyDialog=new AlertDialog.Builder(this).setTitle(plan.move?tr(R.string.lumen_text_229):tr(R.string.lumen_text_230))
            .setMessage("0 de "+plan.items.size()+"…").setCancelable(false).setNegativeButton(tr(R.string.lumen_text_044),null).create();
        copyDialog.setOnShowListener(d->copyDialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(w->{copyCancelled=true;copyDialog.setMessage("Cancelando de forma segura…");copyDialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);}));
        copyDialog.show();
        fileWorker.submit(()->{
            int done=0;String failure="";
            try{
                for(JSONObject item:plan.items){
                    java.util.function.BooleanSupplier allowed=()->!copyCancelled&&!destroyed&&foreground&&plan.scope.equals(accessSnapshot());
                    if(!allowed.getAsBoolean())throw new MediaFileOps.OperationException(tr(R.string.lumen_text_217));
                    Uri uri=Uri.parse(item.optString("uri"));
                    MediaFileOps.verifySnapshot(getContentResolver(),MediaFileOps.snapshot(item));
                    if(plan.move)MediaFileOps.move(getContentResolver(),uri,item.optString("name"),item.optString("mime"),item.optString("relative_path"),plan.volume,plan.path,allowed);
                    else MediaFileOps.copy(getContentResolver(),uri,item.optString("name"),item.optString("mime"),plan.path,plan.volume,allowed);
                    done++;
                    final int progress=done;
                    ui.post(()->{if(!destroyed&&copyDialog!=null&&copyDialog.isShowing()&&!copyCancelled)copyDialog.setMessage(progress+" de "+plan.items.size()+" archivos "+(plan.move?"movidos.":"copiados y verificados."));});
                }
            }catch(Exception e){failure=e instanceof MediaFileOps.OperationException?e.getMessage():"No se pudo completar la operación. Revisa los álbumes.";}
            final int completed=done;final String error=failure;
            ui.post(()->{
                copying=false;
                if(copyDialog!=null){copyDialog.dismiss();copyDialog=null;}
                if(destroyed||!foreground)return;
                String message=completed+" de "+plan.items.size()+" archivos "+(plan.move?"movidos.":"copiados y verificados.")+(error.isEmpty()?"":"\n"+error);
                new AlertDialog.Builder(this).setTitle(completed==plan.items.size()?tr(R.string.lumen_text_231):tr(R.string.lumen_text_232)).setMessage(message).setPositiveButton(tr(R.string.lumen_text_045),null).show();
                scan();
            });
        });
    }
    private void shareSelected(){
        if(!selecting||!selectionAccess()||selectedUris.isEmpty())return;
        if(selectedUris.size()>MAX_SHARE_ITEMS){
            new AlertDialog.Builder(this).setTitle(tr(R.string.lumen_text_240))
                .setMessage("Por estabilidad, comparte hasta "+MAX_SHARE_ITEMS+" archivos por envío. No se enviará ninguno hasta reducir la selección.")
                .setPositiveButton(tr(R.string.lumen_text_045),null).show();return;
        }
        ArrayList<JSONObject> list=new ArrayList<>();
        for(String uri:selectedUris){
            JSONObject item=findCurrentMedia(uri);
            if(!shareable(item)){exitSelection();Toast.makeText(this,tr(R.string.lumen_text_245),Toast.LENGTH_SHORT).show();return;}
            list.add(item);
        }
        shareMedia(list);
    }
    private void shareMedia(ArrayList<JSONObject> list){
        if(!selectionAccess()||list.isEmpty()||list.size()>MAX_SHARE_ITEMS)return;
        ArrayList<Uri> uris=new ArrayList<>();
        boolean photos=false,videos=false;
        for(JSONObject item:list){
            if(!shareable(item))return;
            String mime=item.optString("mime");
            photos|=mime.startsWith("image/");videos|=mime.startsWith("video/");
            uris.add(Uri.parse(item.optString("uri")));
        }
        String type=uris.size()==1?list.get(0).optString("mime"):photos&&videos?"*/*":photos?"image/*":"video/*";
        Intent intent=new Intent(uris.size()==1?Intent.ACTION_SEND:Intent.ACTION_SEND_MULTIPLE);
        intent.setType(type);
        if(uris.size()==1)intent.putExtra(Intent.EXTRA_STREAM,uris.get(0));
        else intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM,uris);
        ClipData clip=new ClipData(tr(R.string.lumen_text_241),new String[]{type},new ClipData.Item(uris.get(0)));
        for(int n=1;n<uris.size();n++)clip.addItem(new ClipData.Item(uris.get(n)));
        intent.setClipData(clip);intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{
            Intent chooser=Intent.createChooser(intent,tr(R.string.lumen_text_051));
            chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            sharePending=true;
            startActivity(chooser);
        }catch(RuntimeException e){sharePending=false;Toast.makeText(this,tr(R.string.lumen_text_242),Toast.LENGTH_SHORT).show();}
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
    private void switchSection(boolean showAlbums,String selected,String label){switchSection(showAlbums,selected,label,false);}
    private void switchSection(boolean showAlbums,String selected,String label,boolean showFavorites){
        if(albumScreen==showAlbums&&favoritesScreen==showFavorites&&album.equals(selected)){exitSelection();return;}
        boolean openingAlbum=albumScreen&&!showAlbums&&!selected.isEmpty();
        boolean returningToAlbums=showAlbums&&!albumScreen&&!album.isEmpty();
        if(openingAlbum){albumReturnPosition=grid.getFirstVisiblePosition();albumReturnTop=grid.getChildCount()>0?grid.getChildAt(0).getTop():0;albumReturnSearch=search.getText().toString();albumReturnSearchVisible=searchVisible;}
        else if(showAlbums&&!returningToAlbums){albumGroup=0;albumReturnPosition=-1;albumReturnSearch="";albumReturnSearchVisible=false;}
        albumAnchorId="";
        exitSelection();
        ++queryGeneration;cancelCatalogTask(pendingQuery);pendingQuery=null;
        albumScreen=showAlbums;favoritesScreen=showFavorites;album=selected;albumTitle=label;restorePosition=-1;restoreTop=0;restoreMedia=-1;
        items=PagedCatalog.empty();albumCards=new JSONArray();destinationAlbums=new JSONArray();clearTimeline();search.removeCallbacks(searchAction);search.setText("");search.removeCallbacks(searchAction);searchVisible=false;hideKeyboard();
        if(returningToAlbums){restorePosition=albumReturnPosition;restoreTop=albumReturnTop;searchVisible=albumReturnSearchVisible;search.setText(albumReturnSearch);search.removeCallbacks(searchAction);}
        refreshChrome();((BaseAdapter)grid.getAdapter()).notifyDataSetChanged();grid.setSelection(0);
        if(access()&&!scanning){renderCatalog(true);}
    }
    private void rememberAlbumAnchor(){
        if(!albumScreen||grid.getChildCount()==0)return;
        restorePosition=grid.getFirstVisiblePosition();restoreTop=grid.getChildAt(0).getTop();
        JSONObject anchor=albumCards.optJSONObject(restorePosition);
        albumAnchorId=anchor==null?"":anchor.optString("id");
    }
    private String[] albumGroupLabels(){
        return new String[]{getString(R.string.lumen_rc2_all_albums,pinnedCount+otherCount),getString(R.string.lumen_rc2_pinned,pinnedCount),getString(R.string.lumen_rc2_other,otherCount)};
    }
    private void selectAlbumGroup(int group){
        if(!albumScreen||albumGroup==group)return;
        albumGroup=group;albumAnchorId="";restorePosition=0;restoreTop=0;updateMediaFilter();renderCatalog(false);
    }
    private void chooseAlbumGroup(){
        new AlertDialog.Builder(this).setTitle(R.string.lumen_text_002).setSingleChoiceItems(albumGroupLabels(),albumGroup,(d,n)->{selectAlbumGroup(n);d.dismiss();})
            .setNegativeButton(R.string.lumen_text_044,null).show();
    }
    private void chooseMonth(){
        if(!timelineMode()||scanning||!foreground||!access()||!publishedScope.equals(accessSnapshot()))return;
        ArrayList<String> labels=new ArrayList<>();ArrayList<Integer> positions=new ArrayList<>();
        for(int i=0;i<timelineRows.size();i++){
            LumenMosaic.Row row=timelineRows.get(i);
            if(row.label!=null){labels.add(row.label);positions.add(i>0&&timelineRows.get(i-1).hero?i-1:i);}
        }
        if(labels.isEmpty())return;
        final int generation=queryGeneration;
        new AlertDialog.Builder(this).setTitle(R.string.lumen_rc2_jump_month).setItems(labels.toArray(new String[0]),(d,n)->{
            if(generation==queryGeneration&&foreground&&!destroyed&&publishedScope.equals(accessSnapshot())&&timelineMode()&&positions.get(n)<timelineRows.size()){
                timeline.cancelMotion();timeline.setSelectionFromTop(positions.get(n),0);
            }
        }).setNegativeButton(R.string.lumen_text_044,null).show();
    }
    private void updateMediaFilter(){
        if(albumScreen){
            String label=albumGroupLabels()[albumGroup];mediaFilter.setText(getString(R.string.lumen_rc81_dropdown,label));mediaFilter.setContentDescription(tr(R.string.lumen_text_002)+": "+label);
            mediaFilter.setTextColor(albumGroup==0?FG:ACCENT);mediaFilter.setBackground(LumenUi.controlRipple(this,albumGroup==0?PANEL:SELECTED,16,albumGroup==0?lumen.controlOutline:lumen.accent,lumen.accent,lumen.ripple));return;
        }
        filterButton.setColorFilter(advancedActive()||!kind.isEmpty()?ACCENT:FG);
        String label="image".equals(kind)?tr(R.string.lumen_text_001):"video".equals(kind)?tr(R.string.lumen_text_005):tr(R.string.lumen_text_004);
        int activeCount=(dateFilter==0?0:1)+(sizeFilter==0?0:1)+(formatFilter==0?0:1);
        mediaFilter.setText(activeCount>0?getString(R.string.lumen_rc81_dropdown_count,label,activeCount):getString(R.string.lumen_rc81_dropdown,label));mediaFilter.setContentDescription(tr(R.string.lumen_text_134)+label+(advancedActive()?tr(R.string.lumen_text_135):""));
        mediaFilter.setTextColor(kind.isEmpty()?FG:ACCENT);
        mediaFilter.setBackground(LumenUi.controlRipple(this,kind.isEmpty()?PANEL:SELECTED,16,kind.isEmpty()?lumen.controlOutline:lumen.accent,lumen.accent,lumen.ripple));
    }
    private void selectMediaKind(String value){
        if(kind.equals(value))return;
        exitSelection();
        kind=value;restorePosition=-1;restoreMedia=-1;updateMediaFilter();
        items=PagedCatalog.empty();clearTimeline();clearTileImages(grid);
        ((BaseAdapter)grid.getAdapter()).notifyDataSetChanged();
        if(!access()){status.setText(tr(R.string.lumen_text_115));return;}
        status.setText(getString(R.string.lumen_rc81_refresh,accessLabel()));
        renderCatalog(false);
    }
    private void chooseMediaKind(){
        new AlertDialog.Builder(this).setTitle(tr(R.string.lumen_text_084))
            .setSingleChoiceItems(new String[]{tr(R.string.lumen_text_004),tr(R.string.lumen_text_085),tr(R.string.lumen_text_086)},"image".equals(kind)?1:"video".equals(kind)?2:0,
                (d,pos)->{selectMediaKind(new String[]{"","image","video"}[pos]);d.dismiss();})
            .setNegativeButton(tr(R.string.lumen_text_044),null).show();
    }
    private void openFilters(View anchor){
        PopupMenu menu=new PopupMenu(this,anchor);
        menu.getMenu().add(0,1,0,tr(R.string.lumen_text_087));
        menu.getMenu().add(0,2,1,tr(R.string.lumen_text_088));
        menu.getMenu().add(0,4,3,advancedActive()?tr(R.string.lumen_text_083):tr(R.string.lumen_text_082));
        if(advancedActive()||!kind.isEmpty())menu.getMenu().add(0,5,4,tr(R.string.lumen_text_050));
        if(timelineMode())menu.getMenu().add(0,3,2,tr(R.string.lumen_text_069));
        if(timelineMode()&&!"name".equals(sort))menu.getMenu().add(0,6,5,tr(R.string.lumen_rc2_jump_month));
        if(dateFilter!=0)menu.getMenu().add(0,7,6,getString(R.string.lumen_rc2_remove_filter,tr(R.string.lumen_text_093)));
        if(sizeFilter!=0)menu.getMenu().add(0,8,7,getString(R.string.lumen_rc2_remove_filter,tr(R.string.lumen_text_094)));
        if(formatFilter!=0)menu.getMenu().add(0,9,8,getString(R.string.lumen_rc2_remove_filter,tr(R.string.lumen_text_095)));
        if(!kind.isEmpty())menu.getMenu().add(0,10,9,getString(R.string.lumen_rc2_remove_filter,tr(R.string.lumen_text_084)));
        menu.setOnMenuItemClickListener(i->{
            if(i.getItemId()==1)chooseMediaKind();
            else if(i.getItemId()==2)new AlertDialog.Builder(this).setTitle(tr(R.string.lumen_text_088)).setSingleChoiceItems(new String[]{tr(R.string.lumen_text_090),tr(R.string.lumen_text_091),tr(R.string.lumen_text_092)},"oldest".equals(sort)?1:"name".equals(sort)?2:0,(d,pos)->{sort=new String[]{"newest","oldest","name"}[pos];restorePosition=-1;restoreMedia=-1;renderCatalog(false);d.dismiss();}).setNegativeButton(tr(R.string.lumen_text_044),null).show();
            else if(i.getItemId()==4)chooseAdvancedFilters();
            else if(i.getItemId()==5){kind="";applyAdvancedFilters(0,0,0);}
            else if(i.getItemId()==6)chooseMonth();
            else if(i.getItemId()==7)applyAdvancedFilters(0,sizeFilter,formatFilter);
            else if(i.getItemId()==8)applyAdvancedFilters(dateFilter,0,formatFilter);
            else if(i.getItemId()==9)applyAdvancedFilters(dateFilter,sizeFilter,0);
            else if(i.getItemId()==10)selectMediaKind("");
            else chooseDensity();
            return true;
        });menu.show();
    }
    private void applyAdvancedFilters(int date,int size,int format){
        exitSelection();dateFilter=date;sizeFilter=size;formatFilter=format;restoreMedia=-1;restorePosition=-1;restoreTop=0;
        refreshChrome();renderCatalog(false);
    }
    private void chooseAdvancedFilters(){
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(24),dp(8),dp(24),dp(8));
        TextView dateLabel=new TextView(this);dateLabel.setText(tr(R.string.lumen_text_093));dateLabel.setTextColor(FG);form.addView(dateLabel);
        Spinner dates=new Spinner(this);ArrayAdapter<String> dateOptions=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{tr(R.string.lumen_text_096),tr(R.string.lumen_text_097),tr(R.string.lumen_text_098),tr(R.string.lumen_text_099),tr(R.string.lumen_text_100)});dates.setAdapter(dateOptions);dates.setSelection(dateFilter);dates.setId(View.generateViewId());dateLabel.setLabelFor(dates.getId());dates.setContentDescription(dateLabel.getText());dates.setMinimumHeight(dp(48));form.addView(dates,new LinearLayout.LayoutParams(-1,-2));
        TextView sizeLabel=new TextView(this);sizeLabel.setText(tr(R.string.lumen_text_094));sizeLabel.setTextColor(FG);form.addView(sizeLabel);
        Spinner sizes=new Spinner(this);ArrayAdapter<String> sizeOptions=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{tr(R.string.lumen_text_101),tr(R.string.lumen_text_102),tr(R.string.lumen_text_103),tr(R.string.lumen_text_104),tr(R.string.lumen_text_105)});sizes.setAdapter(sizeOptions);sizes.setSelection(sizeFilter);sizes.setId(View.generateViewId());sizeLabel.setLabelFor(sizes.getId());sizes.setContentDescription(sizeLabel.getText());sizes.setMinimumHeight(dp(48));form.addView(sizes,new LinearLayout.LayoutParams(-1,-2));
        TextView formatLabel=new TextView(this);formatLabel.setText(tr(R.string.lumen_text_095));formatLabel.setTextColor(FG);form.addView(formatLabel);
        Spinner formats=new Spinner(this);ArrayAdapter<String> formatOptions=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{tr(R.string.lumen_text_106),"JPEG / JPG","PNG","WebP","GIF","HEIC / HEIF","AVIF","BMP","TIFF","DNG","MP4 / M4V","MOV","MKV","WebM","AVI","3GP / 3G2","MPEG","WMV"});formats.setAdapter(formatOptions);formats.setSelection(formatFilter);formats.setId(View.generateViewId());formatLabel.setLabelFor(formats.getId());formats.setContentDescription(formatLabel.getText());formats.setMinimumHeight(dp(48));form.addView(formats,new LinearLayout.LayoutParams(-1,-2));
        TextView note=new TextView(this);note.setText(tr(R.string.lumen_text_107));note.setTextColor(SECONDARY);note.setTextSize(13);form.addView(note);
        ScrollView scroll=new ScrollView(this);scroll.addView(form);
        new AlertDialog.Builder(this).setTitle(tr(R.string.lumen_text_082)).setView(scroll).setNegativeButton(tr(R.string.lumen_text_044),null).setNeutralButton(tr(R.string.lumen_text_049),(d,w)->applyAdvancedFilters(0,0,0)).setPositiveButton(tr(R.string.lumen_text_048),(d,w)->applyAdvancedFilters(dates.getSelectedItemPosition(),sizes.getSelectedItemPosition(),formats.getSelectedItemPosition())).show();
    }
    private void openMenu(View anchor){
        PopupMenu menu=new PopupMenu(this,anchor);menu.getMenu().add(0,1,0,tr(R.string.lumen_text_077));menu.getMenu().add(0,2,1,tr(R.string.lumen_text_078));menu.getMenu().add(0,3,2,tr(R.string.lumen_local_title));
        if(Build.VERSION.SDK_INT>=31)menu.getMenu().add(0,4,3,tr(R.string.lumen_text_079));
        menu.getMenu().add(0,5,4,tr(R.string.lumen_text_080));
        if(Build.VERSION.SDK_INT>=30)menu.getMenu().add(0,6,5,tr(R.string.lumen_text_081));
        menu.getMenu().add(0,7,6,tr(R.string.lumen_cleaner_title));
        menu.getMenu().add(0,8,7,tr(R.string.lumen_rc43_jobs));
        menu.setOnMenuItemClickListener(i->{if(i.getItemId()==1)requestAccess();else if(i.getItemId()==2)scan();else if(i.getItemId()==3)openLocalSettings();else if(i.getItemId()==4)showAdvancedMediaAccess();else if(i.getItemId()==7)openCleaner();else if(i.getItemId()==8)showExportStatus();else if(i.getItemId()==6){if(Build.VERSION.SDK_INT>=30&&foreground&&!copying&&!pendingTrash&&pendingRename==null&&pendingMove==null)startActivity(new Intent(this,TrashActivity.class));}else openVault(new ArrayList<>());return true;});menu.show();
    }
    void offerExportNotifications(){
        if(Build.VERSION.SDK_INT<33||!foreground||destroyed||granted(Manifest.permission.POST_NOTIFICATIONS))return;
        android.content.SharedPreferences prefs=getSharedPreferences("lumen_export_ui",MODE_PRIVATE);
        if(prefs.getBoolean("notification_asked",false))return;
        prefs.edit().putBoolean("notification_asked",true).apply();
        try{requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},431);}catch(RuntimeException ignored){}
    }
    private void closeExportStatus(){if(exportStatusDialog!=null){AlertDialog old=exportStatusDialog;exportStatusDialog=null;old.dismiss();}}
    private void showExportStatus(){
        if(!foreground||destroyed)return;closeExportStatus();
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(tr(R.string.lumen_rc43_jobs))
            .setMessage(LumenExportService.status(this,LumenExportService.current()))
            .setPositiveButton(tr(R.string.lumen_rc43_hide),null)
            .setNegativeButton(tr(R.string.lumen_text_044),null).create();
        exportStatusDialog=dialog;dialog.setOnDismissListener(d->{if(exportStatusDialog==dialog)exportStatusDialog=null;});dialog.show();
        Runnable poll=new Runnable(){@Override public void run(){
            if(exportStatusDialog!=dialog||!dialog.isShowing()||!foreground||destroyed)return;
            LumenExportService.Job job=LumenExportService.current();
            dialog.setMessage(LumenExportService.status(MainActivity.this,job));
            Button cancel=dialog.getButton(android.content.DialogInterface.BUTTON_NEGATIVE);
            cancel.setEnabled(job!=null&&job.active()&&!job.cancelled.get());
            cancel.setOnClickListener(v->{if(job!=null)job.cancel();cancel.setEnabled(false);});
            ui.postDelayed(this,500);
        }};poll.run();
    }
    private void showAdvancedMediaAccess(){
        if(Build.VERSION.SDK_INT<31)return;
        boolean manage=MediaStore.canManageMedia(this);
        boolean metadata=granted(Manifest.permission.ACCESS_MEDIA_LOCATION);
        String message="Reduce las confirmaciones de Android al modificar fotos y videos.\n\n"
            +"Administración multimedia: "+(manage?"Autorizada":"No autorizada")+"\n"
            +"Metadatos de ubicación: "+(metadata?"Autorizados":"No autorizados")+"\n\n"
            +"Android requiere ambos accesos para evitar la confirmación de escritura cuando el dispositivo lo permite. "
            +"El segundo permite leer ubicación incrustada en archivos, no la ubicación actual del teléfono. Gallery RS no consulta coordenadas ni las envía a nadie. "
            +"Puedes mantener el modo normal y revocar estos accesos desde Ajustes. No se solicita acceso a todos los archivos.";
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(tr(R.string.lumen_text_079)).setMessage(message)
            .setNegativeButton(tr(R.string.lumen_text_046),null);
        if(!manage||!metadata)dialog.setPositiveButton("Configurar",(d,w)->{
            if(!access()){Toast.makeText(this,"Primero concede acceso a fotos o videos.",Toast.LENGTH_LONG).show();return;}
            if(!metadata)requestPermissions(new String[]{Manifest.permission.ACCESS_MEDIA_LOCATION},MEDIA_METADATA_CONSENT);
            else openManageMediaSettings();
        });
        if(manage)dialog.setNeutralButton("Ajustes",(d,w)->openManageMediaSettings());
        dialog.show();
    }
    private void openManageMediaSettings(){
        if(Build.VERSION.SDK_INT<31)return;
        String action=android.provider.Settings.ACTION_REQUEST_MANAGE_MEDIA;
        try{startActivity(new Intent(action,Uri.parse("package:"+getPackageName())));}
        catch(RuntimeException e){
            try{startActivity(new Intent(action));}
            catch(RuntimeException ignored){Toast.makeText(this,"Tu dispositivo no ofrece estos ajustes. Se mantiene la autorización normal.",Toast.LENGTH_LONG).show();}
        }
    }
    private void openLocalSettings(){
        if(!foreground||destroyed||copying||pendingTrash||pendingRename!=null||pendingMove!=null||activeViewer!=null||activeCleaner!=null)return;
        startActivity(new Intent(this,LocalSettingsActivity.class));
    }
    @Override protected void attachBaseContext(android.content.Context base){super.attachBaseContext(LumenLocale.wrap(base));}
    private String tr(int id){return getString(id);}
    @Override public void onCreate(Bundle state){
        final long launchStarted=SystemClock.elapsedRealtime();
        applyPalette();super.onCreate(state);appliedAppearance=currentAppearance();
        organization=new OrganizationStore(this);
        Configuration configuration=getResources().getConfiguration();
        landscape=configuration.orientation==Configuration.ORIENTATION_LANDSCAPE;
        android.content.SharedPreferences appearance=getSharedPreferences("lumen_ui",MODE_PRIVATE);
        wideMosaic=LumenCustomization.wideMosaic(configuration.screenWidthDp,landscape);
        sideNavigation=LumenCustomization.sideNavigation(appearance.getString("navigation_mode","auto"),configuration.screenWidthDp,landscape);
        featuredPhoto=appearance.getBoolean("featured_photo",true);
        density=LumenCustomization.density(appearance.getInt("timeline_density",4));
        if(state==null){
            String start=appearance.getString("start_section","photos");
            albumScreen="albums".equals(start);favoritesScreen="favorites".equals(start);
        }
        if(state!=null){
            albumGroup=Math.max(0,Math.min(2,state.getInt("album_group",0)));albumReturnPosition=state.getInt("album_return_position",-1);albumReturnTop=state.getInt("album_return_top",0);albumReturnSearch=state.getString("album_return_search","");albumReturnSearchVisible=state.getBoolean("album_return_search_visible",false);
            album=state.getString("album","");albumTitle=state.getString("album_title","");albumScreen=state.getBoolean("album_screen",false);favoritesScreen=state.getBoolean("favorites_screen",false)&&!albumScreen&&album.isEmpty();searchVisible=state.getBoolean("search_visible",false);
            kind=state.getString("kind","");sort=state.getString("sort","newest");dateFilter=Math.max(0,Math.min(DATE_FILTERS.length-1,state.getInt("date_filter",0)));sizeFilter=Math.max(0,Math.min(SIZE_FILTERS.length-1,state.getInt("size_filter",0)));formatFilter=Math.max(0,Math.min(FORMAT_LABELS.length-1,state.getInt("format_filter",0)));restorePosition=state.getInt("grid_position",-1);restoreTop=state.getInt("grid_top",0);restoreMedia=state.getInt("timeline_media",-1);restorePhotoUri=state.getString("viewer_uri","");restoreVideoPosition=state.getLong("viewer_video_ms",0L);restoreVideoMuted=state.getBoolean("viewer_video_muted",false);restoreVideoPlaying=state.getBoolean("viewer_video_playing",false);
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
        LinearLayout shell=new LinearLayout(this);shell.setOrientation(sideNavigation?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);root.addView(shell,new LinearLayout.LayoutParams(-1,-1));
        LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);
        LinearLayout nav=new LinearLayout(this);nav.setOrientation(sideNavigation?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);nav.setGravity(Gravity.CENTER);nav.setBackgroundColor(PANEL);nav.setPadding(dp(6),dp(4),dp(6),dp(4));
        photosTab=navTab(tr(R.string.lumen_text_001),R.drawable.ic_lumen_photos,()->switchSection(false,"",""));
        albumsTab=navTab(tr(R.string.lumen_text_002),R.drawable.ic_lumen_albums,()->switchSection(true,"",""));
        favoritesTab=navTab(tr(R.string.lumen_text_003),R.drawable.ic_lumen_favorite,()->switchSection(false,"","",true));
        if(sideNavigation){nav.addView(photosTab,new LinearLayout.LayoutParams(-1,-2));nav.addView(albumsTab,new LinearLayout.LayoutParams(-1,-2));nav.addView(favoritesTab,new LinearLayout.LayoutParams(-1,-2));shell.addView(nav,new LinearLayout.LayoutParams(dp(Math.min(144,Math.round((wideMosaic?88:76)*Math.max(1f,getResources().getConfiguration().fontScale)))),-1));shell.addView(content,new LinearLayout.LayoutParams(0,-1,1));}
        else {nav.addView(photosTab,new LinearLayout.LayoutParams(0,-2,1));nav.addView(albumsTab,new LinearLayout.LayoutParams(0,-2,1));nav.addView(favoritesTab,new LinearLayout.LayoutParams(0,-2,1));shell.addView(content,new LinearLayout.LayoutParams(-1,0,1));shell.addView(nav,new LinearLayout.LayoutParams(-1,-2));}
        LinearLayout bar=new LinearLayout(this);normalBar=bar;bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(8),0,dp(4),0);
        backButton=iconButton(R.drawable.ic_lumen_back,tr(R.string.lumen_text_013),()->switchSection(true,"",""));
        bar.addView(backButton,new LinearLayout.LayoutParams(dp(48),dp(48)));
        horizon=new ImageView(this);
        horizon.setImageResource(R.drawable.lumen_horizon_foreground);
        horizon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        horizon.setScaleX(1.4f);horizon.setScaleY(1.4f);
        horizon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        bar.addView(horizon,new LinearLayout.LayoutParams(dp(36),dp(36)));
        title=LumenUi.heading(this,"",FG);bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        ImageButton find=iconButton(R.drawable.ic_lumen_search,tr(R.string.lumen_text_009),()->toggleSearch());bar.addView(find,new LinearLayout.LayoutParams(dp(48),dp(48)));
        filterButton=iconButton(R.drawable.ic_lumen_filter,tr(R.string.lumen_text_010),()->openFilters(filterButton));bar.addView(filterButton,new LinearLayout.LayoutParams(dp(48),dp(48)));
        ImageButton more=iconButton(R.drawable.ic_lumen_more,tr(R.string.lumen_text_012),()->{});more.setOnClickListener(v->openMenu(v));bar.addView(more,new LinearLayout.LayoutParams(dp(48),dp(48)));
        bar.setMinimumHeight(dp(LumenPalette.BAR));content.addView(bar,new LinearLayout.LayoutParams(-1,-2));
        selectionBar=new LinearLayout(this);selectionBar.setGravity(Gravity.CENTER_VERTICAL);selectionBar.setBackgroundColor(PANEL);selectionBar.setPadding(dp(4),0,dp(4),0);
        ImageButton selectionClose=iconButton(R.drawable.ic_lumen_close,tr(R.string.lumen_text_018),this::exitSelection);selectionBar.addView(selectionClose,new LinearLayout.LayoutParams(dp(48),dp(48)));
        selectionTitle=new TextView(this);selectionTitle.setTextColor(FG);selectionTitle.setTextSize(18);selectionTitle.setMaxLines(LumenUi.largeText(this)?3:1);selectionTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);selectionBar.addView(selectionTitle,new LinearLayout.LayoutParams(0,-2,1));
        selectionAll=iconButton(R.drawable.ic_lumen_select_all,tr(R.string.lumen_text_019),this::selectAllMedia);selectionBar.addView(selectionAll,new LinearLayout.LayoutParams(dp(48),dp(48)));
        selectionShare=iconButton(R.drawable.ic_lumen_share,tr(R.string.lumen_text_021),this::shareSelected);selectionBar.addView(selectionShare,new LinearLayout.LayoutParams(dp(48),dp(48)));
        selectionDelete=iconButton(R.drawable.ic_lumen_delete,tr(R.string.lumen_text_022),this::trashSelected);
        selectionDelete.setVisibility(Build.VERSION.SDK_INT>=30?View.VISIBLE:View.GONE);
        selectionBar.addView(selectionDelete,new LinearLayout.LayoutParams(dp(48),dp(48)));
        selectionActions=iconButton(R.drawable.ic_lumen_more,tr(R.string.lumen_text_027),()->openFileActions(selectionActions));selectionBar.addView(selectionActions,new LinearLayout.LayoutParams(dp(48),dp(48)));
        selectionBar.setVisibility(View.GONE);selectionBar.setMinimumHeight(dp(LumenPalette.BAR));content.addView(selectionBar,new LinearLayout.LayoutParams(-1,-2));
        searchRow=new LinearLayout(this);searchRow.setGravity(Gravity.CENTER_VERTICAL);searchRow.setPadding(dp(12),0,dp(12),0);
        search=new EditText(this);LumenUi.search(search,FG,SECONDARY,PANEL);search.setContentDescription(tr(R.string.lumen_text_009));
        searchRow.addView(search,new LinearLayout.LayoutParams(0,-2,1));
        searchRow.addView(iconButton(R.drawable.ic_lumen_close,tr(R.string.lumen_text_018),this::toggleSearch),
                new LinearLayout.LayoutParams(dp(48),dp(48)));
        content.addView(searchRow,new LinearLayout.LayoutParams(-1,-2));
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){search.removeCallbacks(searchAction);search.postDelayed(searchAction,250);}public void afterTextChanged(Editable e){}});
        LinearLayout summary=new LinearLayout(this);summary.setOrientation(LumenUi.largeText(this)?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);summary.setGravity(Gravity.CENTER_VERTICAL);summary.setPadding(dp(8),0,dp(8),0);
        status=new TextView(this);status.setTextColor(SECONDARY);status.setTextSize(13);status.setPadding(dp(4),dp(3),dp(8),dp(5));summary.addView(status,LumenUi.largeText(this)?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(0,-2,1));status.setOnClickListener(v->{if(!(photosAccess()&&videosAccess()))requestAccess();});
        mediaFilter=new TextView(this);mediaFilter.setTextSize(13);mediaFilter.setGravity(Gravity.CENTER);mediaFilter.setPadding(dp(12),0,dp(12),0);mediaFilter.setMinWidth(dp(84));mediaFilter.setMinHeight(dp(LumenPalette.TOUCH));mediaFilter.setMaxLines(2);mediaFilter.setClickable(true);mediaFilter.setFocusable(true);mediaFilter.setOnClickListener(v->{if(albumScreen)chooseAlbumGroup();else chooseMediaKind();});
        summary.addView(mediaFilter,new LinearLayout.LayoutParams(LumenUi.largeText(this)?-1:-2,-2));content.addView(summary,new LinearLayout.LayoutParams(-1,-2));
        libraryBody=new FrameLayout(this);content.addView(libraryBody,new LinearLayout.LayoutParams(-1,0,1));
        grid=new SelectionGrid();grid.setNumColumns(GridView.AUTO_FIT);grid.setHorizontalSpacing(dp(3));grid.setVerticalSpacing(dp(3));grid.setPadding(dp(4),0,dp(4),dp(4));grid.setClipToPadding(false);grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);grid.setAdapter(new MediaAdapter());libraryBody.addView(grid,new FrameLayout.LayoutParams(-1,-1));
        grid.setRecyclerListener(v->{if(v instanceof LinearLayout&&((LinearLayout)v).getChildCount()>0&&((LinearLayout)v).getChildAt(0) instanceof FrameLayout){View child=((FrameLayout)((LinearLayout)v).getChildAt(0)).getChildAt(0);if(child instanceof ImageView)cancelThumb((ImageView)child);}});
        grid.setOnItemClickListener((adapter,v,pos,id)->{
            JSONObject item=albumScreen?albumCards.optJSONObject(pos):items.optJSONObject(pos);if(item==null||!foreground||!publishedScope.equals(accessSnapshot()))return;
            if(albumScreen)switchSection(false,item.optString("id"),albumLabel(item));else if(selecting)toggleSelected(item);else open(item);
        });
        grid.setOnItemLongClickListener((adapter,v,pos,id)->albumScreen?albumActions(v,albumCards.optJSONObject(pos)):toggleSelected(items.optJSONObject(pos)));
        timeline=new TimelineList();timeline.setItemsCanFocus(true);timeline.setClipChildren(false);timeline.setDivider(null);timeline.setDividerHeight(0);timeline.setPadding(dp(3),0,dp(3),dp(4));timeline.setClipToPadding(false);timeline.setAdapter(new TimelineAdapter());timeline.setRecyclerListener(v->{if(v instanceof TimelineBlock){TimelineBlock block=(TimelineBlock)v;for(int i=0;i<block.getChildCount();i++)timeline.resetTile(block.getChildAt(i));}clearTileImages(v);});libraryBody.addView(timeline,new FrameLayout.LayoutParams(-1,-1));
        libraryState=new LinearLayout(this);libraryState.setOrientation(LinearLayout.VERTICAL);libraryState.setGravity(Gravity.CENTER);libraryState.setPadding(dp(28),dp(24),dp(28),dp(24));libraryState.setBackgroundColor(BG);
        libraryProgress=new ProgressBar(this);libraryProgress.setIndeterminateTintList(ColorStateList.valueOf(ACCENT));libraryState.addView(libraryProgress,new LinearLayout.LayoutParams(dp(32),dp(32)));
        libraryIcon=new ImageView(this);libraryIcon.setImageResource(R.drawable.ic_lumen_favorite);libraryIcon.setColorFilter(ACCENT);libraryIcon.setPadding(dp(16),dp(16),dp(16),dp(16));libraryIcon.setBackground(LumenUi.shape(this,PANEL,22,lumen.outline));libraryIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);libraryState.addView(libraryIcon,new LinearLayout.LayoutParams(dp(64),dp(64)));
        libraryTitle=new TextView(this);libraryTitle.setText(tr(R.string.lumen_text_108));libraryTitle.setTextSize(20);libraryTitle.setTextColor(FG);libraryTitle.setGravity(Gravity.CENTER);libraryTitle.setTypeface(android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL));libraryTitle.setPadding(0,dp(14),0,0);libraryState.addView(libraryTitle,new LinearLayout.LayoutParams(-1,-2));
        libraryMessage=new TextView(this);libraryMessage.setTextColor(SECONDARY);libraryMessage.setTextSize(15);libraryMessage.setGravity(Gravity.CENTER);libraryMessage.setPadding(0,dp(16),0,0);libraryState.addView(libraryMessage,new LinearLayout.LayoutParams(-1,-2));
        libraryBody.addView(libraryState,new FrameLayout.LayoutParams(-1,-1));libraryState.setOnClickListener(v->{if(!access()&&foreground)requestAccess();});
        showLibraryState(tr(R.string.lumen_text_110),true);
        root.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
            public boolean onPreDraw(){root.getViewTreeObserver().removeOnPreDrawListener(this);Log.d("GalleryRSPerf","first_frame_ready_ms="+(SystemClock.elapsedRealtime()-launchStarted));return true;}
        });
        if(state!=null)search.setText(state.getString("search",""));
        refreshChrome();initialized=true;
    }
    private void showLibraryState(String message,boolean loading){showLibraryState(message,loading,false);}
    private void showLibraryState(String message,boolean loading,boolean favoriteEmpty){
        if(libraryState==null)return;
        libraryState.setVisibility(message==null?View.GONE:View.VISIBLE);
        libraryProgress.setVisibility(loading?View.VISIBLE:View.GONE);
        libraryIcon.setVisibility(favoriteEmpty?View.VISIBLE:View.GONE);libraryTitle.setVisibility(favoriteEmpty?View.VISIBLE:View.GONE);
        libraryMessage.setText(message==null?"":message);
        libraryState.setClickable(message!=null&&!loading&&!access());
    }
    @Override public void onBackPressed(){
        if(selecting){exitSelection();return;}
        if(searchVisible){toggleSearch();return;}
        if(!albumScreen&&!album.isEmpty()){switchSection(true,"","");return;}
        if(albumScreen||favoritesScreen){switchSection(false,"","");return;}
        super.onBackPressed();
    }
    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
        out.putString("viewer_uri",!activePhotoUri.isEmpty()?activePhotoUri:!restorePhotoUri.isEmpty()?restorePhotoUri:pausedPhotoUri);
        out.putLong("viewer_video_ms",activeViewer instanceof LumenVideoDialog?((LumenVideoDialog)activeViewer).position():!restorePhotoUri.isEmpty()?restoreVideoPosition:pausedVideoPosition);
        out.putBoolean("viewer_video_muted",activeViewer instanceof LumenVideoDialog?((LumenVideoDialog)activeViewer).isMuted():!restorePhotoUri.isEmpty()?restoreVideoMuted:pausedVideoMuted);
        out.putBoolean("viewer_video_playing",activeViewer instanceof LumenVideoDialog?((LumenVideoDialog)activeViewer).wantsPlayback():!restorePhotoUri.isEmpty()?restoreVideoPlaying:pausedVideoPlaying);
        out.putInt("album_group",albumGroup);out.putInt("album_return_position",albumReturnPosition);out.putInt("album_return_top",albumReturnTop);out.putString("album_return_search",albumReturnSearch);out.putBoolean("album_return_search_visible",albumReturnSearchVisible);
        out.putString("album",album);out.putString("album_title",albumTitle);out.putBoolean("album_screen",albumScreen);out.putBoolean("favorites_screen",favoritesScreen);out.putBoolean("search_visible",searchVisible);
        out.putString("kind",kind);out.putString("sort",sort);out.putInt("date_filter",dateFilter);out.putInt("size_filter",sizeFilter);out.putInt("format_filter",formatFilter);out.putString("search",search.getText().toString());
        if(timelineMode()){out.putInt("timeline_media",firstTimelineMedia());out.putInt("grid_top",0);out.putInt("grid_position",-1);}
        else if(grid.getChildCount()>0){out.putInt("grid_position",grid.getFirstVisiblePosition());out.putInt("grid_top",grid.getChildAt(0).getTop());}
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
        if(photos&&videos)return tr(R.string.lumen_compat_access_full);
        if(selected)return tr(R.string.lumen_compat_access_partial);
        if(photos)return tr(R.string.lumen_compat_access_photos);
        if(videos)return tr(R.string.lumen_text_086);
        return tr(R.string.lumen_text_114);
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
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==7&&foreground)scan();
        if(request==MEDIA_METADATA_CONSENT&&Build.VERSION.SDK_INT>=31){
            if(granted(Manifest.permission.ACCESS_MEDIA_LOCATION)){
                if(!MediaStore.canManageMedia(this))openManageMediaSettings();
                else Toast.makeText(this,"Accesos configurados.",Toast.LENGTH_SHORT).show();
            }else Toast.makeText(this,"Se mantendrán las confirmaciones de Android cuando sean necesarias.",Toast.LENGTH_LONG).show();
        }
    }
    @Override protected void onResume(){
        super.onResume();foreground=true;
        if(appliedAppearance!=null&&!appliedAppearance.equals(currentAppearance())){foreground=false;recreate();return;}
        if(!pendingTrashMessage.isEmpty()){Toast.makeText(this,pendingTrashMessage,Toast.LENGTH_LONG).show();pendingTrashMessage="";}
        if(sharePending&&!pausedPhotoUri.isEmpty()&&access())restorePhotoUri=pausedPhotoUri;
        sharePending=false;retainingShareFrame=false;pausedPhotoUri="";pausedVideoPosition=0L;
        if(!initialized)return;
        try{
            getContentResolver().registerContentObserver(Uri.parse("content://media/"),true,observer);
            observerRegistered=true;
        }catch(RuntimeException ignored){/* Manual refresh and onResume remain available. */}
        scan("resume");
        if(renameApproved&&pendingRename!=null){renameApproved=false;performRename(true);}
        if(moveApproved&&pendingMove!=null)executeApprovedMove();
        requestInitialAccessIfNeeded();
    }
    @Override protected void onPause(){
        copyCancelled=true;
        pausedPhotoUri=activePhotoUri;pausedVideoPosition=activeViewer instanceof LumenVideoDialog?((LumenVideoDialog)activeViewer).position():0L;
        pausedVideoMuted=activeViewer instanceof LumenVideoDialog&&((LumenVideoDialog)activeViewer).isMuted();pausedVideoPlaying=activeViewer instanceof LumenVideoDialog&&((LumenVideoDialog)activeViewer).wantsPlayback();
        if(timelineMode()){int first=firstTimelineMedia();if(first>=0)restoreMedia=first;}
        else if(grid.getChildCount()>0){restorePosition=grid.getFirstVisiblePosition();restoreTop=grid.getChildAt(0).getTop();}
        foreground=false;closeExportStatus();closeCleaner();closeInspector();closeWallpaper();closePhotoEditor();
        ui.removeCallbacks(mediaChanged);search.removeCallbacks(searchAction);
        if(observerRegistered){getContentResolver().unregisterContentObserver(observer);observerRegistered=false;}
        if(sharePending&&!scanning&&access()&&publishedScope.equals(accessSnapshot()))freezeShareFrame();
        else invalidateMedia();
        super.onPause();
    }
    // A translucent system chooser may pause this activity without hiding it.
    // Keep only already rendered pixels; suspend all work. Full stop/re-entry still invalidates and rescans.
    private void freezeShareFrame(){
        retainingShareFrame=true;
        ++scanGeneration;++queryGeneration;
        if(scanSignal!=null){scanSignal.cancel();scanSignal=null;}
        cancelCatalogTask(pendingScan);pendingScan=null;
        cancelCatalogTask(pendingQuery);pendingQuery=null;
        cancelViewerTask();
        grid.drag.stop();timeline.drag.stop();timeline.cancelMotion();
        for(ThumbRequest request:new ArrayList<>(pendingThumbs.values()))request.cancel();
        pendingThumbs.clear();thumbs.getQueue().clear();
        if(activePhotoView!=null)activePhotoView.suspendForShare();
    }
    @Override protected void onStop(){
        if(retainingShareFrame){retainingShareFrame=false;invalidateMedia();}
        super.onStop();
    }
    private void cancelCatalogTask(Future<?> task){
        if(task!=null){task.cancel(false);if(task instanceof Runnable)catalogWorker.remove((Runnable)task);}
    }
    private void invalidateMedia(){
        closeCleaner();closeInspector();closePhotoEditor();retainingShareFrame=false;
        exitSelection();
        ++scanGeneration;++queryGeneration;
        if(scanSignal!=null){scanSignal.cancel();scanSignal=null;}
        cancelCatalogTask(pendingScan);pendingScan=null;
        cancelCatalogTask(pendingQuery);pendingQuery=null;
        cancelViewerTask();
        scanning=false;
        rawJson="[]";rawCount=0;items=PagedCatalog.empty();albumCards=new JSONArray();destinationAlbums=new JSONArray();publishedScope="";
        clearTimeline();clearTileImages(grid);
        for(ThumbRequest request:new ArrayList<>(pendingThumbs.values()))request.cancel();
        pendingThumbs.clear();thumbs.getQueue().clear();
        defaultCatalog=null;verifiedSnapshot=null;
        // Detach all cached public pixels. Only an authorized snapshot can reattach its own cache.
        if(bitmapSnapshot==null||!photosAccess()||!videosAccess()){cache.evictAll();}
        bitmapSnapshot=null;cache=SmartIndex.newThumbnailCache();
        if(activeViewer!=null){activeViewer.dismiss();activeViewer=null;}
        activePhotoUri="";activePhotoView=null;
        ((BaseAdapter)grid.getAdapter()).notifyDataSetChanged();
    }
    private void resetAlbums(){
        album="";albumTitle="";albumCards=new JSONArray();destinationAlbums=new JSONArray();refreshChrome();
    }
    private void scan(){scan("explicit");}
    private void scan(String reason){
        if(!foreground||destroyed||!initialized)return;
        if(!scanning&&publishedScope.equals(accessSnapshot())){
            if(timelineMode()&&restoreMedia<0){int first=firstTimelineMedia();if(first>=0)restoreMedia=first;}
            else if(!timelineMode()&&restorePosition<0&&grid.getChildCount()>0){restorePosition=grid.getFirstVisiblePosition();restoreTop=grid.getChildAt(0).getTop();}
        }
        invalidateMedia();
        Log.d("GalleryRSPerf","scan_reason="+reason);
        final int token=scanGeneration;
        scanStartedAt=SystemClock.elapsedRealtime();
        final boolean photos=photosAccess(), videos=videosAccess(), selected=selectedAccess();
        final String scope=accessSnapshot();
        if(!photos&&!videos&&!selected){
            catalogWorker.submit(()->SmartIndex.clear(getApplicationContext()));
            restorePhotoUri="";restorePosition=-1;restoreMedia=-1;resetAlbums();status.setText(tr(R.string.lumen_text_115));showLibraryState(tr(R.string.lumen_text_116),false);return;
        }
        final CancellationSignal signal=new CancellationSignal();scanSignal=signal;scanning=true;
        status.setText(getString(R.string.lumen_rc81_loading,accessLabel()));
        showLibraryState(tr(R.string.lumen_text_111),true);
        pendingScan=catalogWorker.submit(()->{try{
            long started=SystemClock.elapsedRealtime();
            signal.throwIfCanceled();
            JSONArray data=null;SmartIndex.Snapshot indexed=null;
            // Never reuse persistent metadata for partial or single-kind access or API 29.
            if(Build.VERSION.SDK_INT>=30&&photos&&videos){
                for(int attempt=0;attempt<2;attempt++){
                    try{
                        indexed=SmartIndex.refresh(getApplicationContext(),signal,
                            ()->!destroyed&&foreground&&token==scanGeneration&&scope.equals(accessSnapshot()),
                            (collection,volume,out,fallback,where,args)->collect(collection,volume,out,fallback,signal,where,args));
                        break;
                    }catch(android.os.OperationCanceledException e){throw e;}
                    catch(SmartIndex.ChangedDuringScan e){
                        signal.throwIfCanceled();
                        Log.d("GalleryRSPerf","index_retry="+(attempt+1));
                        // Provider races are not database corruption; keep persistent metadata.
                    }catch(Exception|LinkageError e){
                        signal.throwIfCanceled();
                        SmartIndex.clear(getApplicationContext());
                        Log.d("GalleryRSPerf","index_fallback=1 reason="+e.getClass().getSimpleName());
                        break;
                    }
                }
            }else SmartIndex.clear(getApplicationContext());
            signal.throwIfCanceled();
            if(indexed==null){
                data=new JSONArray();
                for(String volume:MediaStore.getExternalVolumeNames(this)){
                    signal.throwIfCanceled();
                    if(photos||selected)collect(MediaStore.Images.Media.getContentUri(volume),volume,data,"image/*",signal);
                    if(videos||selected)collect(MediaStore.Video.Media.getContentUri(volume),volume,data,"video/*",signal);
                }
            }
            signal.throwIfCanceled();
            final SmartIndex.Snapshot authorized=indexed;
            String snapshot=authorized==null?data.toString():authorized.json;int count=authorized==null?data.length():authorized.count;
            runOnUiThread(()->{
                if(destroyed||!foreground||token!=scanGeneration)return;
                if(!scope.equals(accessSnapshot())){scan();return;}
                cache.evictAll();
                cache=authorized==null?SmartIndex.newThumbnailCache():authorized.thumbnails();
                bitmapSnapshot=authorized;verifiedSnapshot=authorized;
                Log.d("GalleryRSPerf","thumb_cache_bytes="+cache.size());
                scanning=false;rawJson=snapshot;rawCount=count;
                Log.d("GalleryRSPerf","scan_ms="+(SystemClock.elapsedRealtime()-started)+" items="+count);
                renderCatalog(true);
            });
        }catch(Exception e){runOnUiThread(()->{
            if(!destroyed&&foreground&&token==scanGeneration){
                scanning=false;resetAlbums();
                status.setText(tr(R.string.lumen_text_124));showLibraryState(tr(R.string.lumen_text_123),false);
            }
        });}});
    }
    private void collect(Uri collection,String volume,JSONArray out,String fallback,CancellationSignal signal)throws JSONException{
        collect(collection,volume,out,fallback,signal,null,null);
    }
    private void collect(Uri collection,String volume,JSONArray out,String fallback,CancellationSignal signal,String where,String[] args)throws JSONException{
        String[] projection=Build.VERSION.SDK_INT>=30?new String[]{"_id","_display_name","bucket_display_name","mime_type","date_modified","relative_path","datetaken","_size","generation_modified","date_added"}:new String[]{"_id","_display_name","bucket_display_name","mime_type","date_modified","relative_path","datetaken","_size","date_added"};
        try(Cursor c=getContentResolver().query(collection,projection,where,args,null,signal)){
            if(c==null)throw new IllegalStateException("MediaStore returned no cursor");
            while(c.moveToNext()){
                signal.throwIfCanceled();
                JSONObject o=new JSONObject();o.put("uri",ContentUris.withAppendedId(collection,c.getLong(0)).toString());o.put("name",c.isNull(1)?"Sin nombre":c.getString(1));
                String path=c.getString(5), bucket=c.getString(2);
                String name=path!=null&&!path.isEmpty()?path:(bucket==null?"Sin álbum":bucket);
                o.put("album",name);o.put("album_id",volume+"|"+name);o.put("volume",volume);
                o.put("relative_path",path==null?"":path);o.put("size",c.isNull(7)?-1L:c.getLong(7));o.put("generation",Build.VERSION.SDK_INT>=30&&!c.isNull(8)?c.getLong(8):-1L);int addedColumn=Build.VERSION.SDK_INT>=30?9:8;o.put("added",c.isNull(addedColumn)?-1L:c.getLong(addedColumn));
                long modified=c.getLong(4), taken=c.isNull(6)?0:c.getLong(6);
                long timestamp=taken>0?taken:modified>0?modified*1000L:0;
                o.put("mime",c.isNull(3)?fallback:c.getString(3));o.put("modified",modified);o.put("taken",taken);
                o.put("month",timestamp>0?YearMonth.from(Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault())).toString():"");out.put(o);
            }
        }
    }
    private void renderCatalog(boolean refreshAlbums){
        if(!initialized||destroyed||!foreground||scanning||!access())return;
        final int token=++queryGeneration;final String scope=accessSnapshot();final String data=rawJson;final boolean showAlbums=albumScreen,showFavorites=favoritesScreen;final Set<String> favoriteKeys=organization.favoriteKeys();final String requestedAlbum=album;final String text=search.getText().toString(), k=kind, order=sort;
        cancelCatalogTask(pendingQuery);
        final int date=showAlbums?0:dateFilter,size=showAlbums?0:sizeFilter,format=showAlbums?0:formatFilter;
        final ZoneId zone=ZoneId.systemDefault();final LocalDate today=LocalDate.now(zone);
        final boolean canonical=showAlbums||(!showFavorites&&requestedAlbum.isEmpty()&&text.trim().isEmpty()&&k.isEmpty()&&date==0&&size==0&&format==0&&"newest".equals(order));
        final SmartIndex.Snapshot authorized=verifiedSnapshot;
        final long started=SystemClock.elapsedRealtime();
        if(canonical&&defaultCatalog!=null&&scope.equals(publishedScope)){
            publishCatalog(defaultCatalog,token,scope,showAlbums,showFavorites,requestedAlbum,text,k,started,true);return;
        }
        pendingQuery=catalogWorker.submit(()->{try{
            if(destroyed||!foreground||token!=queryGeneration)return;
            JSONObject q=new JSONObject();q.put("text",showAlbums?"":text);q.put("album",showAlbums?"":requestedAlbum);q.put("kind",showAlbums?"":k);q.put("sort",order);q.put("albums_only",showAlbums);q.put("favorites_only",showFavorites);if(showFavorites)q.put("favorite_keys",new JSONArray(favoriteKeys));
            if(date!=0){
                LocalDate from=date==1?today:date==2?today.minusDays(6):date==3?today.minusDays(29):today.withDayOfYear(1);
                q.put("date_from_ms",from.atStartOfDay(zone).toInstant().toEpochMilli());
                q.put("date_before_ms",today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli());
            }
            if(size==1){q.put("size_min",0L);q.put("size_before",MIB);}
            else if(size==2){q.put("size_min",MIB);q.put("size_before",10*MIB);}
            else if(size==3){q.put("size_min",10*MIB);q.put("size_before",100*MIB);}
            else if(size==4){q.put("size_min",100*MIB);}
            if(format!=0)q.put("format_mimes",new JSONArray(Arrays.asList(FORMAT_MIMES[format].split("\\|"))));
            PagedCatalog result=canonical?(authorized==null?PagedCatalog.open(data,"{}"):authorized.defaultCatalog()):(authorized==null?PagedCatalog.open(data,q.toString()):authorized.query(q.toString()));
            runOnUiThread(()->publishCatalog(result,token,scope,showAlbums,showFavorites,requestedAlbum,text,k,started,canonical));
        }catch(Exception|LinkageError e){runOnUiThread(()->{if(!destroyed&&foreground&&token==queryGeneration){status.setText(tr(R.string.lumen_text_125));showLibraryState(tr(R.string.lumen_text_122),false);}});}});
    }
    private void publishCatalog(PagedCatalog result,int token,String scope,boolean showAlbums,boolean showFavorites,String requestedAlbum,String text,String k,long started,boolean canonical){
                if(destroyed||!foreground||token!=queryGeneration)return;
                if(!scope.equals(accessSnapshot())){scan();return;}
                if(canonical)defaultCatalog=result;
                JSONArray allAlbums=result.albums;albumCards=new JSONArray();destinationAlbums=allAlbums==null?new JSONArray():allAlbums;boolean exists=requestedAlbum.isEmpty();ArrayList<JSONObject> unpinned=new ArrayList<>();
                if(showAlbums){pinnedCount=0;otherCount=0;}
                if(allAlbums!=null)for(int i=0;i<allAlbums.length();i++){
                    JSONObject obj=allAlbums.optJSONObject(i);if(obj==null)continue;
                    if(obj.optString("id").equals(requestedAlbum)){exists=true;albumTitle=albumLabel(obj);}
                    if(showAlbums&&obj.optString("name").toLowerCase(Locale.ROOT).contains(text.trim().toLowerCase(Locale.ROOT))){
                         if(organization.pinned(obj.optString("id"))){pinnedCount++;if(albumGroup!=2)albumCards.put(obj);}
                         else{otherCount++;if(albumGroup!=1)unpinned.add(obj);}
                     }
                }
                for(JSONObject card:unpinned)albumCards.put(card);
                if(showAlbums&&!albumAnchorId.isEmpty()){
                    for(int i=0;i<albumCards.length();i++){JSONObject card=albumCards.optJSONObject(i);if(card!=null&&albumAnchorId.equals(card.optString("id"))){restorePosition=i;break;}}
                    albumAnchorId="";
                }
                if(!exists&&!showAlbums){restorePhotoUri="";album="";albumTitle="";restorePosition=-1;refreshChrome();renderCatalog(false);return;}
                exitSelection();
                items=showAlbums?PagedCatalog.empty():result;publishedScope=scope;
                refreshChrome();((BaseAdapter)grid.getAdapter()).notifyDataSetChanged();
                if(timelineMode()){timeline.cancelMotion();rebuildTimeline(restoreMedia);restoreMedia=-1;}
                int count=showAlbums?albumCards.length():items.length();
                if(!timelineMode()&&restorePosition>=0&&count>0){grid.setSelectionFromTop(Math.min(restorePosition,count-1),restoreTop);restorePosition=-1;}
                status.setText(getString(R.string.lumen_rc81_status,getResources().getQuantityString(showAlbums?R.plurals.lumen_rc81_albums:R.plurals.lumen_rc81_files,count,count),accessLabel(),count==0?(rawCount==0?tr(R.string.lumen_text_121):tr(R.string.lumen_text_120)):"",access()&&!(photosAccess()&&videosAccess())?" · "+tr(R.string.lumen_rc2_manage_access):""));
                boolean favoriteEmpty=count==0&&showFavorites&&text.trim().isEmpty()&&k.isEmpty()&&!advancedActive();
                showLibraryState(count>0?null:favoriteEmpty?tr(R.string.lumen_text_109):showAlbums&&albumGroup==1?tr(R.string.lumen_rc2_empty_pinned):showAlbums&&albumGroup==2?tr(R.string.lumen_rc2_empty_other):rawCount==0?tr(R.string.lumen_text_117):tr(R.string.lumen_text_118),false,favoriteEmpty);
                if(!restorePhotoUri.isEmpty()){
                    String wanted=restorePhotoUri;long videoPosition=restoreVideoPosition;boolean videoMuted=restoreVideoMuted,videoPlaying=restoreVideoPlaying;restorePhotoUri="";restoreVideoPosition=0L;restoreVideoMuted=false;restoreVideoPlaying=false;
                    if(!showAlbums&&activeViewer==null){
                        JSONObject candidate=items.find(wanted);
                        if(candidate!=null){
                            if(candidate.optString("mime").startsWith("video/"))openVideo(candidate,videoPosition,videoPlaying,videoMuted);
                            else if(candidate.optString("mime").startsWith("image/"))open(candidate);
                        }
                    }
                }
                Log.d("GalleryRSPerf","query_ms="+(SystemClock.elapsedRealtime()-started)+" results="+items.length());
    }
    // Measure actual bitmap delivery, separately from the branded first UI frame.
    private void displayThumb(ImageView image,Bitmap bitmap){
        image.setImageBitmap(bitmap);
        if(firstThumbGeneration!=scanGeneration){
            firstThumbGeneration=scanGeneration;
            Log.d("GalleryRSPerf","first_thumb_ready_ms="+(SystemClock.elapsedRealtime()-scanStartedAt));
        }
    }
    private void cancelThumb(ImageView image){
        ThumbRequest old=pendingThumbs.remove(image);
        if(old!=null)old.cancel();
        image.setTag(null);image.setImageDrawable(null);
    }
    private final class ThumbRequest implements Runnable {
        final ImageView image;final String key,uri;final int generation,size;
        final LruCache<String,Bitmap> requestCache;
        final CancellationSignal signal=new CancellationSignal();
        int retries;
        final Runnable retry=this::enqueue;
        ThumbRequest(ImageView image,String key,String uri,int generation,int size){
            this.image=image;this.key=key;this.uri=uri;this.generation=generation;this.size=size;this.requestCache=cache;
        }
        void cancel(){ui.removeCallbacks(retry);thumbs.remove(this);signal.cancel();}
        void enqueue(){
            if(pendingThumbs.get(image)!=this||destroyed||!foreground||generation!=scanGeneration||signal.isCanceled()||!key.equals(image.getTag())){if(pendingThumbs.get(image)==this)pendingThumbs.remove(image);cancel();return;}
            try{thumbs.execute(this);}catch(RejectedExecutionException e){
                if(!thumbs.isShutdown()&&retries++<8){ui.postDelayed(retry,60L+retries*25L);}
                else{if(pendingThumbs.get(image)==this)pendingThumbs.remove(image);cancel();}
            }
        }
        @Override public void run(){
            Bitmap bitmap=null;
            try{
                if(destroyed||!foreground||generation!=scanGeneration||signal.isCanceled())return;
                Bitmap cached=requestCache.get(key);
                bitmap=cached!=null?cached:getContentResolver().loadThumbnail(Uri.parse(uri),new Size(size,size),signal);
                if(bitmap!=null)synchronized(requestCache){
                    if(destroyed||!foreground||generation!=scanGeneration||signal.isCanceled())return;
                    requestCache.put(key,bitmap);
                }
            }catch(Exception ignored){}finally{
                final Bitmap result=bitmap;
                runOnUiThread(()->{
                    if(pendingThumbs.get(image)!=this)return;
                    pendingThumbs.remove(image);
                    if(result!=null&&!destroyed&&foreground&&generation==scanGeneration&&publishedScope.equals(accessSnapshot())&&!signal.isCanceled()&&key.equals(image.getTag()))displayThumb(image,result);
                });
            }
        }
    }
    private void requestThumb(ImageView image,String key,String uri,int generation){
        requestThumb(image,key,uri,generation,240);
    }
    private void requestThumb(ImageView image,String key,String uri,int generation,int size){
        ThumbRequest request=new ThumbRequest(image,key,uri,generation,size);
        pendingThumbs.put(image,request);
        request.enqueue();
    }
    private void chooseDensity(){
        new AlertDialog.Builder(this).setTitle(tr(R.string.lumen_text_069)).setSingleChoiceItems(
            new String[]{tr(R.string.lumen_text_070),tr(R.string.lumen_text_071),tr(R.string.lumen_text_072),tr(R.string.lumen_text_073),tr(R.string.lumen_text_074)},density-MIN_DENSITY,
            (dialog,index)->{changeDensity(index+MIN_DENSITY);dialog.dismiss();}).setNegativeButton(tr(R.string.lumen_text_044),null).show();
    }
    private void changeDensity(int value){
        int next=Math.max(MIN_DENSITY,Math.min(MAX_DENSITY,value));
        if(next==density||!timelineMode())return;
        timeline.transitionDensity(next,timeline.getWidth()/2f,timeline.getHeight()/2f);
    }
    private int firstTimelineMedia(){
        if(timelineRows.isEmpty()||timeline==null)return restoreMedia;
        int index=Math.max(0,Math.min(timeline.getFirstVisiblePosition(),timelineRows.size()-1));
        for(int i=index;i<timelineRows.size();i++)if(timelineRows.get(i).count>0)return timelineRows.get(i).start;
        return -1;
    }
    private void clearTileImages(View v){
        if("organization_badge".equals(v.getTag())||"album_pin_action".equals(v.getTag()))return;
        if(v instanceof ImageView){cancelThumb((ImageView)v);return;}
        if(v instanceof ViewGroup){ViewGroup group=(ViewGroup)v;for(int i=0;i<group.getChildCount();i++)clearTileImages(group.getChildAt(i));}
    }
    private void clearTimeline(){
        if(timeline!=null){timeline.cancelMotion();clearTileImages(timeline);timelineRows.clear();((BaseAdapter)timeline.getAdapter()).notifyDataSetChanged();}
    }
    private String monthLabel(String key){
        if(key.isEmpty())return tr(R.string.lumen_text_126);
        try{String label=YearMonth.parse(key).format(DateTimeFormatter.ofPattern("MMMM yyyy",LumenLocale.current(this)));
            return label.substring(0,1).toUpperCase(LumenLocale.current(this))+label.substring(1);
        }catch(Exception e){return tr(R.string.lumen_text_126);}
    }
    private String monthKey(int index){return items.month(index);}
    private void rebuildTimeline(int anchor){rebuildTimeline(anchor,Float.NaN);}
    private void rebuildTimeline(int anchor,float anchorY){
        clearTileImages(timeline);timelineRows.clear();
        boolean grouped=!"name".equals(sort);
        boolean hero=!favoritesScreen&&grouped&&"newest".equals(sort)&&search.getText().toString().trim().isEmpty()&&kind.isEmpty()&&!advancedActive()&&density<=4&&LumenCustomization.featured(featuredPhoto,getResources().getConfiguration().screenWidthDp,landscape);
        timelineRows.addAll(LumenMosaic.build(items.length(),density,wideMosaic,grouped,hero,this::monthKey,this::monthLabel,
            items::image));
        ((BaseAdapter)timeline.getAdapter()).notifyDataSetChanged();
        if(anchor>=0){
            for(int i=0;i<timelineRows.size();i++){LumenMosaic.Row row=timelineRows.get(i);
                if(row.count>0&&anchor>=row.start&&anchor<row.start+row.count){
                    int offset=0;
                    if(!Float.isNaN(anchorY)){
                        int width=Math.max(1,timeline.getWidth()-timeline.getPaddingLeft()-timeline.getPaddingRight());
                        int[] bounds=tileBounds(row,anchor-row.start,width);
                        offset=Math.round(anchorY-(bounds[1]+bounds[3])/2f)-timeline.getPaddingTop();
                    }
                    timeline.setSelectionFromTop(i,offset);return;
                }
            }
        }
        timeline.setSelectionFromTop(0,0);
    }
    private int[] tileBounds(LumenMosaic.Row row,int i,int width){
        return LumenMosaic.bounds(row,i,width,dp(3),dp(220));
    }
    private final class TimelineList extends ListView{
        private final LumenSelectionDrag drag=new LumenSelectionDrag(this,MainActivity.this::selectionAccess,()->selecting,MainActivity.this::selectionTiles,MainActivity.this::addDragSelection,this::cancelMotion);
        private final ScaleGestureDetector detector;
        private final PathInterpolator easing=new PathInterpolator(0.2f,0f,0f,1f);
        private boolean multi=false,cancelGesture=false;
        private float factor=1f,preview=1f,pivotX,pivotY;
        private ValueAnimator settle;
        private ViewTreeObserver.OnPreDrawListener pendingLayout;
        private int motionToken=0;
        TimelineList(){
            super(MainActivity.this);
            detector=new ScaleGestureDetector(MainActivity.this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
                @Override public boolean onScaleBegin(ScaleGestureDetector d){
                    if(items.length()==0||!foreground||!publishedScope.equals(accessSnapshot()))return false;
                    cancelMotion();factor=1f;pivotX=d.getFocusX();pivotY=d.getFocusY();return true;
                }
                @Override public boolean onScale(ScaleGestureDetector d){
                    float change=d.getScaleFactor();
                    if(Float.isNaN(change)||Float.isInfinite(change)||change<=0f)return false;
                    factor=Math.max(0.35f,Math.min(2.8f,factor*change));
                    pivotX=d.getFocusX();pivotY=d.getFocusY();
                    if(ValueAnimator.areAnimatorsEnabled()){
                        float lower=density==MAX_DENSITY?0.96f:0.78f,upper=density==MIN_DENSITY?1.04f:1.32f;
                        preview=Math.max(lower,Math.min(upper,factor));invalidate();
                    }
                    return true;
                }
                @Override public void onScaleEnd(ScaleGestureDetector d){
                    if(cancelGesture||!foreground||!timelineMode()){cancelMotion();return;}
                    int next=density;
                    if(factor>1.15f||factor<0.87f){
                        int steps=Math.max(1,Math.min(3,(int)Math.round(Math.abs(Math.log(factor)/Math.log(1.35)))));
                        next=Math.max(MIN_DENSITY,Math.min(MAX_DENSITY,density+(factor>1?-steps:steps)));
                    }
                    if(next==density)settlePreview();else transitionDensity(next,pivotX,pivotY);
                }
            });detector.setQuickScaleEnabled(false);detector.setStylusScaleEnabled(false);
        }
        @Override protected void dispatchDraw(Canvas canvas){
            int saved=canvas.save();
            canvas.clipRect(0,0,getWidth(),getHeight());
            if(preview!=1f)canvas.scale(preview,preview,pivotX,pivotY);
            super.dispatchDraw(canvas);canvas.restoreToCount(saved);
        }
        private RectF tileRect(View row,View tile,boolean transformed){
            RectF bounds=new RectF(row.getLeft()+tile.getLeft(),row.getTop()+tile.getTop(),row.getLeft()+tile.getRight(),row.getTop()+tile.getBottom());
            if(transformed)bounds.set(pivotX+(bounds.left-pivotX)*preview,pivotY+(bounds.top-pivotY)*preview,
                    pivotX+(bounds.right-pivotX)*preview,pivotY+(bounds.bottom-pivotY)*preview);
            return bounds;
        }
        private String tileUri(TimelineBlock block,int index){
            return items.uri(block.row.start+index);
        }
        private void resetTile(View tile){
            tile.animate().cancel();tile.setTranslationX(0);tile.setTranslationY(0);tile.setScaleX(1);tile.setScaleY(1);tile.setAlpha(1);
        }
        void cancelMotion(){
            ++motionToken;
            if(settle!=null){settle.cancel();settle=null;}
            if(pendingLayout!=null){
                if(getViewTreeObserver().isAlive())getViewTreeObserver().removeOnPreDrawListener(pendingLayout);
                pendingLayout=null;
            }
            for(int i=0;i<getChildCount();i++)if(getChildAt(i) instanceof TimelineBlock){
                TimelineBlock block=(TimelineBlock)getChildAt(i);
                for(int k=0;k<block.getChildCount();k++)resetTile(block.getChildAt(k));
            }
            preview=1f;invalidate();
        }
        private void settlePreview(){
            if(settle!=null)settle.cancel();
            if(!ValueAnimator.areAnimatorsEnabled()||Math.abs(preview-1f)<0.002f){preview=1f;invalidate();return;}
            settle=ValueAnimator.ofFloat(preview,1f);settle.setDuration(180);settle.setInterpolator(easing);
            settle.addUpdateListener(a->{preview=(float)a.getAnimatedValue();invalidate();});settle.start();
        }
        void transitionDensity(int next,float x,float y){
            if(next==density||!timelineMode())return;
            if(pendingLayout!=null)cancelMotion();
            if(settle!=null){settle.cancel();settle=null;}
            final boolean animate=ValueAnimator.areAnimatorsEnabled()&&getWidth()>0&&getHeight()>0&&foreground&&publishedScope.equals(accessSnapshot());
            final Map<String,RectF> previous=new HashMap<>();
            int anchor=firstTimelineMedia();float closest=Float.MAX_VALUE,anchorY=y;
            for(int i=0;i<getChildCount();i++){
                if(!(getChildAt(i) instanceof TimelineBlock))continue;
                TimelineBlock block=(TimelineBlock)getChildAt(i);
                for(int k=0;k<block.getChildCount();k++){
                    View tile=block.getChildAt(k);resetTile(tile);
                    if(tile.getWidth()==0||tile.getHeight()==0)continue;
                    RectF bounds=tileRect(block,tile,true);
                    if(animate)previous.put(tileUri(block,k),bounds);
                    float dx=bounds.centerX()-x,dy=bounds.centerY()-y,dist=dx*dx+dy*dy;
                    if(bounds.contains(x,y))dist=-1f;
                    if(dist<closest){closest=dist;anchor=block.row.start+k;anchorY=Math.max(0f,Math.min(getHeight(),bounds.centerY()));}
                }
            }
            density=next;updateMediaFilter();
            getSharedPreferences("lumen_ui",MODE_PRIVATE).edit().putInt("timeline_density",density).apply();
            preview=1f;
            final int token=++motionToken;
            rebuildTimeline(anchor,anchorY);
            if(!animate||previous.isEmpty())return;
            pendingLayout=new ViewTreeObserver.OnPreDrawListener(){
                @Override public boolean onPreDraw(){
                    if(getViewTreeObserver().isAlive())getViewTreeObserver().removeOnPreDrawListener(this);
                    if(pendingLayout==this)pendingLayout=null;
                    if(token!=motionToken||!foreground||!timelineMode()||!publishedScope.equals(accessSnapshot()))return true;
                    for(int i=0;i<getChildCount();i++){
                        if(!(getChildAt(i) instanceof TimelineBlock))continue;
                        TimelineBlock block=(TimelineBlock)getChildAt(i);
                        for(int k=0;k<block.getChildCount();k++){
                            View tile=block.getChildAt(k);RectF now=tileRect(block,tile,false),old=previous.get(tileUri(block,k));
                            if(now.width()<=0||now.height()<=0)continue;
                            tile.setPivotX(0f);tile.setPivotY(0f);
                            if(old!=null){
                                tile.setTranslationX(old.left-now.left);tile.setTranslationY(old.top-now.top);
                                tile.setScaleX(Math.max(0.3f,Math.min(3f,old.width()/now.width())));
                                tile.setScaleY(Math.max(0.3f,Math.min(3f,old.height()/now.height())));
                            }else{
                                tile.setAlpha(0.35f);tile.setScaleX(0.96f);tile.setScaleY(0.96f);
                            }
                            tile.animate().translationX(0f).translationY(0f).scaleX(1f).scaleY(1f).alpha(1f)
                                .setDuration(220).setInterpolator(easing).start();
                        }
                    }
                    return true;
                }
            };
            getViewTreeObserver().addOnPreDrawListener(pendingLayout);invalidate();
        }
        @Override public boolean dispatchTouchEvent(MotionEvent event){
            if(drag.handle(event,e->super.dispatchTouchEvent(e)))return true;
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){multi=false;cancelGesture=false;}
            if(action==MotionEvent.ACTION_CANCEL)cancelGesture=true;
            if(event.getPointerCount()>1&&!multi){multi=true;MotionEvent cancel=MotionEvent.obtain(event);cancel.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();getParent().requestDisallowInterceptTouchEvent(true);}
            detector.onTouchEvent(event);
            if(multi){if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){multi=false;getParent().requestDisallowInterceptTouchEvent(false);}return true;}
            return super.dispatchTouchEvent(event);
        }
    }
    private final class SelectionGrid extends GridView{
        final LumenSelectionDrag drag=new LumenSelectionDrag(this,MainActivity.this::selectionAccess,()->selecting,MainActivity.this::selectionTiles,MainActivity.this::addDragSelection,()->{});
        SelectionGrid(){super(MainActivity.this);}
        @Override public boolean dispatchTouchEvent(MotionEvent event){
            if(drag.handle(event,e->super.dispatchTouchEvent(e)))return true;
            return super.dispatchTouchEvent(event);
        }
    }
    // Shared drag selection for both layouts. Hit actual visible tile bounds, not a fixed column count.
    // Add-only gesture: crossing the same URI twice cannot deselect it.
    private java.util.List<View> selectionTiles(View row){
        ArrayList<View> result=new ArrayList<>();
        if(row instanceof TimelineBlock){ViewGroup block=(ViewGroup)row;for(int i=0;i<block.getChildCount();i++)result.add(block.getChildAt(i));}
        else if(row instanceof LinearLayout&&((LinearLayout)row).getChildCount()>0)result.add(((LinearLayout)row).getChildAt(0));
        return result;
    }
    private void addDragSelection(java.util.Collection<String> ids){if(selecting&&selectionAccess()&&selectedUris.addAll(ids))refreshSelection();}
    private final class TimelineAdapter extends BaseAdapter{
        public int getCount(){return timelineRows.size();}
        public Object getItem(int pos){return timelineRows.get(pos);}
        public long getItemId(int pos){return pos;}
        public boolean areAllItemsEnabled(){return false;}
        public boolean isEnabled(int pos){return timelineRows.get(pos).count>0;}
        public int getViewTypeCount(){return 2;}
        public int getItemViewType(int pos){return timelineRows.get(pos).count==0?0:1;}
        public View getView(int pos,View recycled,ViewGroup parent){
            LumenMosaic.Row row=timelineRows.get(pos);
            if(row.count==0){
                TextView header=recycled instanceof TextView?(TextView)recycled:new TextView(MainActivity.this);
                header.setText(row.label);header.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);header.setTextSize(19);header.setTextColor(FG);header.setBackgroundColor(BG);header.setPadding(dp(12),dp(14),dp(8),dp(12));header.setAccessibilityHeading(true);
                header.setLayoutParams(new AbsListView.LayoutParams(-1,-2));return header;
            }
            TimelineBlock view=recycled instanceof TimelineBlock?(TimelineBlock)recycled:new TimelineBlock();
            view.bind(row);return view;
        }
    }
    private final class TimelineBlock extends ViewGroup{
        private LumenMosaic.Row row;
        private int heightPx;
        TimelineBlock(){super(MainActivity.this);setClipChildren(false);setClipToPadding(false);setLayoutParams(new AbsListView.LayoutParams(-1,-2));}
        void bind(LumenMosaic.Row next){
            for(int i=0;i<getChildCount();i++)timeline.resetTile(getChildAt(i));
            clearTileImages(this);removeAllViews();row=next;
            for(int i=0;i<row.count;i++){
                JSONObject o=items.optJSONObject(row.start+i);
                FrameLayout tile=new FrameLayout(MainActivity.this);tile.setBackground(rounded(PANEL,row.hero?16:5));tile.setClipToOutline(true);
                ImageView image=new ImageView(MainActivity.this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);tile.addView(image,new FrameLayout.LayoutParams(-1,-1));
                if(o!=null){
                    if(row.hero){
                        TextView caption=new TextView(MainActivity.this);
                        caption.setText(R.string.experience_featured);
                        caption.setTextSize(16);caption.setTextColor(Color.WHITE);
                        caption.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                        caption.setPadding(dp(16),dp(28),dp(16),dp(14));
                        caption.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                        caption.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                                new int[]{0x00000000,0xd0000000}));
                        tile.addView(caption,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
                    }
                    String uri=o.optString("uri");int size=row.hero?640:row.mosaic&&i==0?384:240;
                    String key=uri+":"+o.optLong("modified")+":"+size;
                    image.setTag(key);
                    organizationBadge(tile,organization.favorite(o),"♥",tr(R.string.lumen_text_054));
                    tile.setContentDescription((row.hero?tr(R.string.experience_featured)+", ":"")+o.optString("name")+(organization.favorite(o)?tr(R.string.lumen_text_133):""));tile.setFocusable(true);tile.setClickable(true);tile.setDefaultFocusHighlightEnabled(true);tile.setOnClickListener(v->{if(!foreground||!publishedScope.equals(accessSnapshot()))return;if(selecting)toggleSelected(o);else open(o);});
                    tile.setOnLongClickListener(v->toggleSelected(o));
                    Bitmap hit=cache.get(key);
                    if(!uri.isEmpty()&&foreground&&!destroyed&&publishedScope.equals(accessSnapshot())){
                        if(hit!=null)displayThumb(image,hit);
                        else{
                            String prefix=uri+":"+o.optLong("modified")+":";
                            for(int candidate:new int[]{384,240,640}){
                                Bitmap fallback=cache.get(prefix+candidate);
                                if(fallback!=null){displayThumb(image,fallback);break;}
                            }
                            requestThumb(image,key,uri,scanGeneration,size);
                        }
                    }
                    if(o.optString("mime").startsWith("video/")){
                        TextView badge=new TextView(MainActivity.this);badge.setText("▶");badge.setTextColor(Color.WHITE);badge.setGravity(Gravity.CENTER);badge.setBackground(rounded(0xaa000000,8));
                        FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(dp(28),dp(22),Gravity.BOTTOM|Gravity.END);bp.setMargins(0,0,dp(4),dp(4));tile.addView(badge,bp);
                    }
                }
                decorateSelection(tile,o==null?"":o.optString("uri"));
                addView(tile);
            }
            requestLayout();
        }
        private int[] rect(int i,int width){return tileBounds(row,i,width);}
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            int width=View.MeasureSpec.getSize(widthSpec);
            heightPx=0;
            for(int i=0;i<getChildCount();i++){int[] b=rect(i,width);heightPx=Math.max(heightPx,b[3]);getChildAt(i).measure(View.MeasureSpec.makeMeasureSpec(Math.max(0,b[2]-b[0]),View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(Math.max(0,b[3]-b[1]),View.MeasureSpec.EXACTLY));}
            setMeasuredDimension(width,heightPx+dp(3));
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
            for(int i=0;i<getChildCount();i++){int[] a=rect(i,r-l);getChildAt(i).layout(a[0],a[1],a[2],a[3]);}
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
        private JSONObject dataItem(int pos){return albumScreen?albumCards.optJSONObject(pos):items.optJSONObject(pos);}
        public int getCount(){return albumScreen?albumCards.length():items.length();}public Object getItem(int pos){return dataItem(pos);}public long getItemId(int pos){return pos;}
        public View getView(int pos,View recycled,ViewGroup parent){
            LinearLayout cell;FrameLayout photo;ImageView image;TextView badge,name;
            if(recycled==null){
                cell=new LinearLayout(MainActivity.this);cell.setOrientation(LinearLayout.VERTICAL);
                photo=new SquareFrame();photo.setBackgroundColor(PANEL);image=new ImageView(MainActivity.this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);photo.addView(image,new FrameLayout.LayoutParams(-1,-1));
                badge=new TextView(MainActivity.this);badge.setText("▶");badge.setTextColor(Color.WHITE);badge.setTextSize(13);badge.setGravity(Gravity.CENTER);badge.setBackground(rounded(0xaa000000,8));FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(dp(28),dp(22),Gravity.BOTTOM|Gravity.END);bp.setMargins(0,0,dp(5),dp(5));photo.addView(badge,bp);
                cell.addView(photo,new LinearLayout.LayoutParams(-1,-2));name=new TextView(MainActivity.this);name.setTextColor(FG);name.setTextSize(14);name.setMaxLines(3);name.setEllipsize(android.text.TextUtils.TruncateAt.END);name.setPadding(dp(6),dp(4),dp(6),dp(6));cell.addView(name);cell.setLayoutParams(new AbsListView.LayoutParams(-1,-2));
            }else{cell=(LinearLayout)recycled;photo=(FrameLayout)cell.getChildAt(0);image=(ImageView)photo.getChildAt(0);badge=(TextView)photo.getChildAt(1);name=(TextView)cell.getChildAt(1);}
            photo.setBackground(rounded(PANEL,albumScreen?14:5));photo.setClipToOutline(true);
            View pinAction=photo.findViewWithTag("album_pin_action");
            if(pinAction!=null)photo.removeView(pinAction);
            JSONObject o=dataItem(pos);
            if(o==null){cancelThumb(image);name.setVisibility(View.GONE);badge.setVisibility(View.GONE);organizationBadge(photo,false,"","");decorateSelection(photo,"");return cell;}
            final int generation=scanGeneration;String uri=albumScreen?o.optString("cover_uri"):o.optString("uri");
            String key=uri+":"+(albumScreen?o.optLong("cover_modified"):o.optLong("modified"))+":240";
            String label=albumScreen?albumLabel(o):o.optString("name");
            boolean pinned=albumScreen&&organization.pinned(o.optString("id"));
            organizationBadge(photo,!albumScreen&&organization.favorite(o),"♥",tr(R.string.lumen_text_054));
            if(albumScreen){
                ImageButton pin=iconButton(R.drawable.ic_lumen_pin,
                        tr(pinned?R.string.lumen_text_056:R.string.lumen_text_055)+", "+label,()->{});
                pin.setTag("album_pin_action");
                pin.setFocusable(false);
                pin.setSelected(pinned);
                pin.setColorFilter(pinned?lumen.onAccent:Color.WHITE);
                pin.setBackground(new android.graphics.drawable.InsetDrawable(
                        ripple(pinned?lumen.accent:0xb8000000,20),dp(5)));
                pin.setOnClickListener(v->toggleAlbumPin(o.optString("id")));
                photo.addView(pin,new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.TOP|Gravity.END));
            }
            name.setText(albumScreen?(pinned?tr(R.string.lumen_text_058):"")+label+"\n"+o.optInt("count")+tr(R.string.lumen_text_128):label);
            name.setVisibility(albumScreen?View.VISIBLE:View.GONE);
            badge.setVisibility(!albumScreen&&o.optString("mime").startsWith("video/")?View.VISIBLE:View.GONE);
            image.setContentDescription(albumScreen?label+", "+o.optInt("count")+tr(R.string.lumen_text_128):label);
            decorateSelection(photo,albumScreen?"":uri);
            boolean allowed=!uri.isEmpty()&&foreground&&!destroyed&&publishedScope.equals(accessSnapshot());
            if(!allowed||!key.equals(image.getTag()))cancelThumb(image);
            if(allowed){
                image.setTag(key);Bitmap hit=cache.get(key);
                if(hit!=null){if(!(image.getDrawable() instanceof BitmapDrawable)||((BitmapDrawable)image.getDrawable()).getBitmap()!=hit)displayThumb(image,hit);}
                else if(image.getDrawable()==null&&!pendingThumbs.containsKey(image))requestThumb(image,key,uri,generation);
            }
            return cell;
        }
    }
    private ImageButton viewerButton(int icon,String label,Runnable action){
        return LumenUi.icon(this,icon,label,action,Color.WHITE,LumenPalette.MEDIA_RIPPLE);
    }
    private boolean viewerCurrent(Dialog dialog,int generation){
        return !destroyed&&foreground&&activeViewer==dialog&&dialog.isShowing()&&generation==scanGeneration&&publishedScope.equals(accessSnapshot());
    }
    private long localFileSize(Uri uri){
        try(Cursor cursor=getContentResolver().query(uri,new String[]{OpenableColumns.SIZE},null,null,null)){
            if(cursor!=null&&cursor.moveToFirst()&&!cursor.isNull(0))return cursor.getLong(0);
        }catch(RuntimeException ignored){}
        return -1;
    }
    private String photoDetails(JSONObject item,int width,int height,long bytes){
        long taken=item.optLong("taken"),modified=item.optLong("modified");
        long date=taken>0?taken:modified>0&&modified<=Long.MAX_VALUE/1000L?modified*1000L:0;
        String dateLabel=date>0?java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM,java.text.DateFormat.SHORT,LumenLocale.current(this)).format(new Date(date)):tr(R.string.lumen_text_127);
        String resolution=width>0&&height>0?width+" × "+height+" px":tr(R.string.lumen_text_127);
        return tr(R.string.lumen_text_136)+item.optString("name",tr(R.string.lumen_compat_unnamed))+"\n"
            +tr(R.string.lumen_text_137)+item.optString("album",tr(R.string.lumen_compat_no_album))+"\n"
            +getString(R.string.lumen_compat_format,item.optString("mime",tr(R.string.lumen_text_127)))+"\n"
            +tr(R.string.lumen_text_138)+resolution+"\n"
            +tr(R.string.lumen_text_139)+(bytes>=0?Formatter.formatFileSize(this,bytes):tr(R.string.lumen_text_127))+"\n"
            +(taken>0?getString(R.string.lumen_compat_capture,dateLabel):tr(R.string.lumen_text_140)+dateLabel);
    }
    @SuppressWarnings("deprecation")
    private void immersiveViewer(Window window){
        if(window==null)return;
        window.setStatusBarColor(Color.BLACK);window.setNavigationBarColor(Color.BLACK);
        if(Build.VERSION.SDK_INT>=30){
            window.setDecorFitsSystemWindows(false);
            WindowInsetsController controller=window.getInsetsController();
            if(controller!=null){
                controller.setSystemBarsAppearance(0,WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(WindowInsets.Type.systemBars());
            }
        }else window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }
    private void openVideo(JSONObject item,long startPosition,boolean autoplay){openVideo(item,startPosition,autoplay,false);}
    private void openVideo(JSONObject item,long startPosition,boolean autoplay,boolean muted){
        if(!foreground||!access()||!publishedScope.equals(accessSnapshot())){scan();return;}
        Uri uri=Uri.parse(item.optString("uri"));
        if(!"content".equals(uri.getScheme())||!item.optString("mime").startsWith("video/"))return;
        final int generation=scanGeneration;
        if(activeViewer!=null)activeViewer.dismiss();
        final boolean[] favoriteChanged={false};
        LumenVideoDialog dialog=new LumenVideoDialog(this,uri,item.optString("name",tr(R.string.lumen_text_143)),startPosition,autoplay,
            ()->!destroyed&&foreground&&generation==scanGeneration&&publishedScope.equals(accessSnapshot())&&access(),
            anchor->{if(!destroyed&&foreground&&generation==scanGeneration)openViewerFileActions(anchor,item,()->{
                favoriteChanged[0]=true;
                if(activeViewer instanceof LumenVideoDialog)((LumenVideoDialog)activeViewer).refreshFavoriteButton();
            });});
        dialog.setInitialMuted(muted);dialog.setInfoAction(()->showMediaInspector(item,dialog,generation));
        dialog.setFavoriteActions(()->viewerFavoriteAvailable(item),()->organization.favorite(item),()->{
            if(viewerCurrent(dialog,generation)&&toggleViewerFavorite(item))favoriteChanged[0]=true;
        });
        activeViewer=dialog;activePhotoUri=uri.toString();
        dialog.setOnDismissListener(d->{if(activeViewer==dialog){closeInspector();activeViewer=null;activePhotoUri="";refreshAfterViewerFavorites(generation,favoriteChanged[0]);}});
        dialog.show();
    }
    private void configureImageDecoder(ImageDecoder decoder,ImageDecoder.ImageInfo header,int[] original,boolean animated){
        int w=header.getSize().getWidth(),h=header.getSize().getHeight();original[0]=w;original[1]=h;
        if(w<=0||h<=0)throw new IllegalArgumentException("Invalid image size");
        double maxSide=animated?1280.0:3072.0,maxPixels=animated?1_000_000.0:6_000_000.0;
        double ratio=Math.min(1.0,Math.min(maxSide/Math.max(w,h),Math.sqrt(maxPixels/((double)w*h))));
        decoder.setTargetSize(Math.max(1,(int)(w*ratio)),Math.max(1,(int)(h*ratio)));
    }
    private Drawable decodeViewerMedia(JSONObject item,Uri uri,int[] original,boolean[] staticFallback)throws java.io.IOException{
        String mime=item.optString("mime").toLowerCase(Locale.ROOT),name=item.optString("name").toLowerCase(Locale.ROOT);
        boolean candidate=mime.equals("image/gif")||mime.equals("image/webp")||name.endsWith(".gif")||name.endsWith(".webp");
        if(candidate){
            try{
                Drawable drawable=ImageDecoder.decodeDrawable(ImageDecoder.createSource(getContentResolver(),uri),
                    (decoder,header,source)->configureImageDecoder(decoder,header,original,header.isAnimated()));
                if(drawable instanceof AnimatedImageDrawable){
                    ((AnimatedImageDrawable)drawable).setRepeatCount(AnimatedImageDrawable.REPEAT_INFINITE);
                }
                return drawable;
            }catch(java.io.IOException|RuntimeException ex){
                if(Thread.currentThread().isInterrupted())throw new java.io.IOException("Decode cancelled",ex);
                staticFallback[0]=true;
            }
        }
        Bitmap bitmap=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),
            (decoder,header,source)->configureImageDecoder(decoder,header,original,false));
        return new BitmapDrawable(getResources(),bitmap);
    }
    private android.graphics.Rect visiblePhotoBounds(View view,String prefix){
        if(view.getVisibility()!=View.VISIBLE)return null;
        if(view instanceof ImageView&&view.getTag() instanceof String&&((String)view.getTag()).startsWith(prefix)){
            android.graphics.Rect r=new android.graphics.Rect();
            if(((ImageView)view).getDrawable()!=null&&view.getGlobalVisibleRect(r)){
                int[] rootLocation=new int[2];view.getRootView().getLocationOnScreen(rootLocation);
                r.offset(rootLocation[0],rootLocation[1]);return r;
            }
        }
        if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++){android.graphics.Rect found=visiblePhotoBounds(group.getChildAt(i),prefix);if(found!=null)return found;}}
        return null;
    }
    private android.graphics.Rect visiblePhotoBounds(JSONObject item){
        return item==null?null:visiblePhotoBounds(timelineMode()?timeline:grid,item.optString("uri")+":"+item.optLong("modified")+":");
    }
    private Bitmap cachedPhotoPreview(JSONObject item){
        if(item==null)return null;
        String prefix=item.optString("uri")+":"+item.optLong("modified")+":";
        for(int size:new int[]{640,384,240}){Bitmap b=cache.get(prefix+size);if(b!=null&&!b.isRecycled())return b;}
        return null;
    }
    private void open(JSONObject item){
        if(!foreground||!access()||!publishedScope.equals(accessSnapshot())){scan();return;}
        final int generation=scanGeneration;
        Uri uri=Uri.parse(item.optString("uri"));String mime=item.optString("mime");
        if(mime.startsWith("video/")){openVideo(item,0L,true);return;}
        if(activeViewer!=null)activeViewer.dismiss();
        final List<JSONObject> photos=items.photos();
        int selected=items.photoOrdinal(uri.toString());
        if(selected<0)return;
        final int[] index={selected},request={0};
        final android.util.LruCache<Integer,Bitmap> neighborCache=new android.util.LruCache<Integer,Bitmap>((int)Math.max(4L*1024*1024,Math.min(12L*1024*1024,Runtime.getRuntime().maxMemory()/20))){@Override protected int sizeOf(Integer key,Bitmap b){return b.getAllocationByteCount();}};
        final ThreadPoolExecutor prefetch=new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,new LinkedBlockingQueue<>());
        final ArrayList<Future<?>> prefetchTasks=new ArrayList<>();
        final int[] prefetchSerial={0};
        final boolean[] switching={false},favoriteChanged={false},editable={false};
        final String name=item.optString("name",tr(R.string.lumen_text_142));
        final Runnable[] closeAnimated={null};
        Dialog dialog=new Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen){@Override public void onBackPressed(){if(closeAnimated[0]!=null)closeAnimated[0].run();else super.onBackPressed();}};
        final ViewerMotion transition=new ViewerMotion();
        final android.graphics.Rect enterBounds=visiblePhotoBounds(item);
        FrameLayout body=new FrameLayout(this);body.setBackgroundColor(Color.BLACK);
        ZoomPhotoView full=new ZoomPhotoView(this);full.setContentDescription(name+tr(R.string.lumen_text_148));full.setFocusable(true);
        body.addView(full,new FrameLayout.LayoutParams(-1,-1));
        ImageView outgoing=new ImageView(this);outgoing.setScaleType(ImageView.ScaleType.MATRIX);outgoing.setBackgroundColor(Color.BLACK);outgoing.setVisibility(View.GONE);outgoing.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);body.addView(outgoing,new FrameLayout.LayoutParams(-1,-1));
        full.setOutgoingView(outgoing);
        full.setNeighbors(new ZoomPhotoView.Neighbors(){
            public boolean exists(int direction){int i=index[0]+direction;return i>=0&&i<photos.size();}
            public Bitmap preview(int direction){return neighborCache.get(index[0]+direction);}
        });
        final Runnable prefetchNeighbors=()->{
            int serial=++prefetchSerial[0],center=index[0];
            for(Future<?> task:prefetchTasks)task.cancel(true);prefetchTasks.clear();prefetch.getQueue().clear();
            for(Integer key:new ArrayList<>(neighborCache.snapshot().keySet()))if(Math.abs(key-center)>2)neighborCache.remove(key);
            for(int delta:new int[]{1,-1,2,-2}){
                int at=center+delta;if(at<0||at>=photos.size()||neighborCache.get(at)!=null)continue;
                JSONObject row=photos.get(at);if(row==null)continue;final Uri target=Uri.parse(row.optString("uri"));
                prefetchTasks.add(prefetch.submit(()->{
                    try{
                        if(Thread.currentThread().isInterrupted()||destroyed||!foreground||generation!=scanGeneration)return;
                        Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),target),(decoder,header,source)->{
                            int w=header.getSize().getWidth(),h=header.getSize().getHeight();
                            double factor=Math.min(1d,Math.min(1280d/Math.max(w,h),Math.sqrt(800000d/((double)w*h))));
                            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);decoder.setTargetSize(Math.max(1,(int)(w*factor)),Math.max(1,(int)(h*factor)));
                        });
                        if(Thread.currentThread().isInterrupted()){b.recycle();return;}
                        ui.post(()->{if(viewerCurrent(dialog,generation)&&prefetchSerial[0]==serial)neighborCache.put(at,b);else b.recycle();});
                    }catch(Exception|OutOfMemoryError ignored){}
                }));
            }
        };
        ProgressBar loading=new ProgressBar(this);loading.setContentDescription(tr(R.string.lumen_text_144));
        body.addView(loading,new FrameLayout.LayoutParams(dp(36),dp(36),Gravity.CENTER));
        TextView error=new TextView(this);error.setTextColor(0xffeef1f8);error.setTextSize(16);error.setGravity(Gravity.CENTER);error.setPadding(dp(24),dp(12),dp(24),dp(12));error.setVisibility(View.GONE);
        body.addView(error,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));

        LinearLayout toolbar=new LinearLayout(this);toolbar.setGravity(Gravity.CENTER_VERTICAL);toolbar.setBackgroundColor(0xb8000000);toolbar.setPadding(dp(4),0,dp(4),0);
        ImageButton close=viewerButton(R.drawable.ic_lumen_back,tr(R.string.lumen_text_014),()->{if(closeAnimated[0]!=null)closeAnimated[0].run();else dialog.dismiss();});
        toolbar.addView(close,new LinearLayout.LayoutParams(dp(48),dp(48)));
        LinearLayout labels=new LinearLayout(this);labels.setOrientation(LinearLayout.VERTICAL);labels.setGravity(Gravity.CENTER_VERTICAL);
        TextView heading=new TextView(this);heading.setText(name);heading.setTextColor(Color.WHITE);heading.setTextSize(16);heading.setMaxLines(LumenUi.largeText(this)?3:1);heading.setEllipsize(android.text.TextUtils.TruncateAt.END);labels.addView(heading);
        TextView subtitle=new TextView(this);subtitle.setText(tr(R.string.lumen_text_142));subtitle.setTextColor(0xffb9c2d0);subtitle.setTextSize(12);labels.addView(subtitle);
        toolbar.addView(labels,new LinearLayout.LayoutParams(0,-2,1));

        ScrollView details=new ScrollView(this);details.setBackground(rounded(0xee1b1f27,16));details.setFillViewport(false);details.setVisibility(View.GONE);
        TextView infoText=new TextView(this);infoText.setTextColor(Color.WHITE);infoText.setTextSize(14);infoText.setPadding(dp(16),dp(14),dp(16),dp(16));
        infoText.setText(photoDetails(item,0,0,-1));infoText.setTextIsSelectable(false);details.addView(infoText,new ScrollView.LayoutParams(-1,-2));
        FrameLayout.LayoutParams detailParams=new FrameLayout.LayoutParams(-1,dp(180),Gravity.BOTTOM);detailParams.setMargins(dp(12),0,dp(12),dp(12));
        body.addView(details,detailParams);
        ImageButton info=viewerButton(R.drawable.ic_lumen_info,tr(R.string.lumen_text_146),()->{
            if(!switching[0]&&!full.isPageAnimating())showMediaInspector(photos.get(index[0]),dialog,generation);
        });
        ImageButton animationButton=viewerButton(R.drawable.ic_lumen_pause,tr(R.string.lumen_text_152),()->{});
        animationButton.setVisibility(View.GONE);
        animationButton.setOnClickListener(v->{if(!viewerCurrent(dialog,generation)||full.isPageAnimating())return;full.toggleAnimation();animationButton.setImageResource(full.isAnimationRunning()?R.drawable.ic_lumen_pause:R.drawable.ic_lumen_play);animationButton.setContentDescription(full.isAnimationRunning()?tr(R.string.lumen_text_152):tr(R.string.lumen_text_153));});
        toolbar.addView(animationButton,new LinearLayout.LayoutParams(dp(48),dp(48)));
        ImageButton sharePhoto=viewerButton(R.drawable.ic_lumen_share,tr(R.string.lumen_text_149),()->{
            if(!viewerCurrent(dialog,generation)||switching[0]||full.isPageAnimating())return;
            JSONObject current=photos.get(index[0]);
            if(current==null||findCurrentMedia(current.optString("uri"))==null)return;
            ArrayList<JSONObject> one=new ArrayList<>();one.add(current);shareMedia(one);
        });
        toolbar.addView(info,new LinearLayout.LayoutParams(dp(48),dp(48)));
        ImageButton favoriteButton=viewerButton(R.drawable.ic_lumen_favorite,tr(R.string.lumen_text_052),()->{});
        Runnable refreshFavorite=()->{
            JSONObject current=photos.get(index[0]);
            LumenUi.favoriteButton(favoriteButton,organization.favorite(current),!switching[0]&&viewerFavoriteAvailable(current));
        };
        favoriteButton.setOnClickListener(w->{
            if(!viewerCurrent(dialog,generation)||switching[0]||full.isPageAnimating())return;
            if(toggleViewerFavorite(photos.get(index[0])))favoriteChanged[0]=true;
            refreshFavorite.run();
        });
        ImageButton editPhoto=viewerButton(R.drawable.ic_lumen_edit,tr(R.string.lumen_editor_title),()->{});
        editPhoto.setEnabled(false);editPhoto.setAlpha(0.4f);
        editPhoto.setOnClickListener(w->{
            if(!editable[0]||switching[0]||full.isPageAnimating()||!viewerCurrent(dialog,generation)||!access()||activePhotoEditor!=null)return;
            if(!(full.getDrawable() instanceof BitmapDrawable))return;
            JSONObject current=photos.get(index[0]);
            if(current==null||findCurrentMedia(current.optString("uri"))==null)return;
            final String source=current.optString("uri");
            Bitmap bitmap=((BitmapDrawable)full.getDrawable()).getBitmap();
            if(bitmap==null||bitmap.isRecycled())return;
            LumenPhotoEditor editor=new LumenPhotoEditor(this,bitmap,MediaFileOps.snapshot(current),()->viewerCurrent(dialog,generation)&&access()&&source.equals(activePhotoUri),()->{
                if(!foreground||destroyed)return;
                ui.removeCallbacks(mediaChanged);scan("edited_copy");
            });
            activePhotoEditor=editor;editor.setOnDismissListener(d->{if(activePhotoEditor==editor)activePhotoEditor=null;});editor.show();
        });
        ImageButton fileActions=viewerButton(R.drawable.ic_lumen_more,tr(R.string.lumen_text_028),()->{});
        fileActions.setOnClickListener(w->{if(viewerCurrent(dialog,generation)&&!switching[0]&&!full.isPageAnimating())openViewerFileActions(w,photos.get(index[0]),()->{favoriteChanged[0]=true;refreshFavorite.run();});});
        toolbar.addView(favoriteButton,new LinearLayout.LayoutParams(dp(48),dp(48)));
        toolbar.addView(fileActions,new LinearLayout.LayoutParams(dp(48),dp(48)));
        LinearLayout navigation=new LinearLayout(this);navigation.setGravity(Gravity.CENTER_VERTICAL);navigation.setBackgroundColor(0xb8000000);
        ImageButton previous=viewerButton(R.drawable.ic_lumen_back,tr(R.string.lumen_text_150),()->{});
        ImageButton next=viewerButton(R.drawable.ic_lumen_back,tr(R.string.lumen_text_151),()->{});next.setRotation(180f);
        TextView counter=new TextView(this);counter.setTextColor(Color.WHITE);counter.setGravity(Gravity.CENTER);counter.setTextSize(13);
        navigation.addView(previous,new LinearLayout.LayoutParams(dp(48),dp(48)));navigation.addView(counter,new LinearLayout.LayoutParams(0,-2,1));navigation.addView(next,new LinearLayout.LayoutParams(dp(48),dp(48)));navigation.addView(sharePhoto,new LinearLayout.LayoutParams(dp(48),dp(48)));navigation.addView(editPhoto,new LinearLayout.LayoutParams(dp(48),dp(48)));
        body.addView(navigation,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        details.bringToFront();
        body.addView(toolbar,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
        full.setOnClickListener(v->{
            boolean show=LumenUi.touchExploration(this)||toolbar.getVisibility()!=View.VISIBLE;
            toolbar.animate().cancel();navigation.setVisibility(show?View.VISIBLE:View.GONE);
            if(show){toolbar.setAlpha(1f);toolbar.setVisibility(View.VISIBLE);
                if(ValueAnimator.areAnimatorsEnabled()){toolbar.setAlpha(0f);toolbar.animate().alpha(1f).setDuration(160).start();}
            }else{toolbar.setVisibility(View.GONE);details.setVisibility(View.GONE);}
            immersiveViewer(dialog.getWindow());
        });
        body.setOnApplyWindowInsetsListener((v,insets)->{
            int left=0,right=0,top=0,bottom=0;
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets bars=insets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                left=bars.left;right=bars.right;top=bars.top;bottom=bars.bottom;
            }else{
                left=insets.getStableInsetLeft();right=insets.getStableInsetRight();top=insets.getStableInsetTop();bottom=insets.getStableInsetBottom();
                if(insets.getDisplayCutout()!=null){
                    left=Math.max(left,insets.getDisplayCutout().getSafeInsetLeft());right=Math.max(right,insets.getDisplayCutout().getSafeInsetRight());
                    top=Math.max(top,insets.getDisplayCutout().getSafeInsetTop());bottom=Math.max(bottom,insets.getDisplayCutout().getSafeInsetBottom());
                }
            }
            body.setPadding(left,0,right,0);
            toolbar.setPadding(dp(4),top,dp(4),0);
            FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)details.getLayoutParams();
            navigation.setPadding(dp(4),0,dp(4),bottom);
            int margin=dp(60)+bottom;
            if(p.bottomMargin!=margin){p.bottomMargin=margin;details.setLayoutParams(p);}
            return insets.consumeSystemWindowInsets();
        });
        closeAnimated[0]=()->{
            if(transition.running()){dialog.dismiss();return;}
            if(!viewerCurrent(dialog,generation)||switching[0]||full.isPageAnimating()){dialog.dismiss();return;}
            boolean animated=full.isAtFit()&&transition.run(body,full,toolbar,navigation,visiblePhotoBounds(photos.get(index[0])),false,dialog::dismiss);
            if(!animated)animated=transition.fadeExit(body,full,toolbar,navigation,dialog::dismiss);
            if(!animated){dialog.dismiss();return;}
            full.setPageLoading(true);details.setVisibility(View.GONE);toolbar.setEnabled(false);navigation.setEnabled(false);
        };
        dialog.setContentView(body);activeViewer=dialog;activePhotoView=full;
        dialog.setOnDismissListener(d->{
            transition.cancel();++prefetchSerial[0];for(Future<?> task:prefetchTasks)task.cancel(true);prefetchTasks.clear();prefetch.shutdownNow();neighborCache.evictAll();
            closeInspector();closeWallpaper();closePhotoEditor();toolbar.animate().cancel();full.clearPhoto();
            if(activeViewer==dialog){activeViewer=null;activePhotoView=null;activePhotoUri="";cancelViewerTask();refreshAfterViewerFavorites(generation,favoriteChanged[0]);}
        });
        dialog.show();Window window=dialog.getWindow();
        if(window!=null){window.setLayout(-1,-1);window.setBackgroundDrawableResource(android.R.color.transparent);window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);window.setWindowAnimations(0);}
        immersiveViewer(window);body.requestApplyInsets();
        final java.util.function.IntConsumer loadPhoto=direction->{
            if(!viewerCurrent(dialog,generation)||switching[0]||full.isPageAnimating()||transition.running())return;
            int target=index[0]+direction;
            if(target<0||target>=photos.size()){full.rejectPage();return;}
            JSONObject current=photos.get(target);
            if(current==null){full.rejectPage();Toast.makeText(this,tr(R.string.lumen_text_156),Toast.LENGTH_SHORT).show();return;}
            switching[0]=true;editable[0]=false;editPhoto.setEnabled(false);editPhoto.setAlpha(0.4f);refreshFavorite.run();
            Uri currentUri=Uri.parse(current.optString("uri"));
            final int serial=++request[0];
            cancelViewerTask();full.setPageLoading(true);animationButton.setVisibility(View.GONE);error.setVisibility(View.GONE);
            previous.setEnabled(false);next.setEnabled(false);
            Bitmap previewBitmap=neighborCache.get(target);
            if(previewBitmap==null&&direction==0)previewBitmap=cachedPhotoPreview(current);
            final boolean hasPreview=previewBitmap!=null;
            if(hasPreview){full.showMedia(new BitmapDrawable(getResources(),previewBitmap),direction);
                if(direction==0&&enterBounds!=null){body.post(()->{if(viewerCurrent(dialog,generation)&&serial==request[0]){
                    full.setPageLoading(true);if(!transition.run(body,full,toolbar,navigation,enterBounds,true,()->full.setPageLoading(switching[0])))full.setPageLoading(switching[0]);
                }});}
            }
            loading.setVisibility(direction==0&&!hasPreview?View.VISIBLE:View.GONE);
            if(direction!=0&&!hasPreview)ui.postDelayed(()->{if(viewerCurrent(dialog,generation)&&serial==request[0]&&switching[0])loading.setVisibility(View.VISIBLE);},250);
            Runnable publishSelection=()->{
                index[0]=target;activePhotoUri=currentUri.toString();switching[0]=false;full.setPageLoading(transition.running());refreshFavorite.run();
                String currentName=current.optString("name",tr(R.string.lumen_text_142));
                full.setContentDescription(currentName+tr(R.string.lumen_text_148));
                heading.setText(currentName);subtitle.setText(tr(R.string.lumen_text_142));
                infoText.setText(photoDetails(current,0,0,-1));details.scrollTo(0,0);
                counter.setText(getString(R.string.lumen_rc81_counter,target+1,photos.size()));
                previous.setEnabled(target>0);previous.setAlpha(target>0?1f:0.35f);
                next.setEnabled(target+1<photos.size());next.setAlpha(target+1<photos.size()?1f:0.35f);
            };
            pendingViewer=viewerWorker.submit(()->{
                final int[] original={0,0};
                final boolean[] staticFallback={false};
                try{
                    if(Thread.currentThread().isInterrupted()||destroyed||!foreground||generation!=scanGeneration)return;
                    Drawable decoded=decodeViewerMedia(current,currentUri,original,staticFallback);
                    if(Thread.currentThread().isInterrupted())return;
                    runOnUiThread(()->{
                        if(!viewerCurrent(dialog,generation)||serial!=request[0])return;
                        loading.setVisibility(View.GONE);publishSelection.run();if(hasPreview)full.refineMedia(decoded);else full.showMedia(decoded,direction);prefetchNeighbors.run();
                        boolean animated=full.hasAnimation();
                        editable[0]=!animated&&!staticFallback[0]&&decoded instanceof BitmapDrawable;
                        editPhoto.setEnabled(editable[0]);editPhoto.setAlpha(editable[0]?1f:0.4f);
                        animationButton.setVisibility(animated?View.VISIBLE:View.GONE);
                        animationButton.setImageResource(R.drawable.ic_lumen_pause);animationButton.setContentDescription(tr(R.string.lumen_text_152));
                        String mode=animated?tr(R.string.lumen_text_154):staticFallback[0]?tr(R.string.lumen_text_155):"";
                        String resolution=getString(R.string.lumen_rc81_pixels,original[0],original[1]);subtitle.setText(mode.isEmpty()?resolution:getString(R.string.lumen_rc81_detail_mode,resolution,mode));
                        String description=photoDetails(current,original[0],original[1],-1);infoText.setText(mode.isEmpty()?description:getString(R.string.lumen_rc81_lines,description,getString(R.string.lumen_compat_view_mode,mode)));
                    });
                    if(Thread.currentThread().isInterrupted()||destroyed||!foreground||generation!=scanGeneration)return;
                    long bytes=localFileSize(currentUri);
                    runOnUiThread(()->{if(viewerCurrent(dialog,generation)&&serial==request[0]){String mode=full.hasAnimation()?tr(R.string.lumen_text_154):staticFallback[0]?tr(R.string.lumen_text_155):"";String description=photoDetails(current,original[0],original[1],bytes);infoText.setText(mode.isEmpty()?description:getString(R.string.lumen_rc81_lines,description,getString(R.string.lumen_compat_view_mode,mode)));}});
                }catch(Exception|OutOfMemoryError e){
                    runOnUiThread(()->{if(viewerCurrent(dialog,generation)&&serial==request[0]){
                        loading.setVisibility(View.GONE);publishSelection.run();full.clearPhoto();prefetchNeighbors.run();animationButton.setVisibility(View.GONE);error.setText(tr(R.string.lumen_text_157));error.setVisibility(View.VISIBLE);
                    }});
                }
            });
        };
        previous.setOnClickListener(v->loadPhoto.accept(-1));next.setOnClickListener(v->loadPhoto.accept(1));
        full.setPageListener(loadPhoto::accept);
        refreshFavorite.run();loadPhoto.accept(0);
    }
    @Override protected void onDestroy(){destroyed=true;closeExportStatus();closeCleaner();closeInspector();closeWallpaper();inspectorWorker.shutdownNow();closePhotoEditor();copyCancelled=true;pendingRename=null;pendingMove=null;fileWorker.shutdownNow();if(copyDialog!=null){copyDialog.dismiss();copyDialog=null;}if(activeViewer!=null){activeViewer.dismiss();activeViewer=null;}if(timeline!=null)timeline.cancelMotion();ui.removeCallbacks(mediaChanged);if(scanSignal!=null)scanSignal.cancel();cancelCatalogTask(pendingScan);cancelCatalogTask(pendingQuery);cancelViewerTask();for(ThumbRequest request:new ArrayList<>(pendingThumbs.values()))request.cancel();pendingThumbs.clear();search.removeCallbacks(searchAction);catalogWorker.shutdownNow();viewerWorker.shutdownNow();thumbs.shutdownNow();if(bitmapSnapshot==null)cache.evictAll();super.onDestroy();}
}
