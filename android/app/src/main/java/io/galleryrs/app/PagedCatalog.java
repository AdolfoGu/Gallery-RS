package io.galleryrs.app;

import android.util.Log;
import android.util.LruCache;
import org.json.JSONArray;
import org.json.JSONObject;
import java.lang.ref.PhantomReference;
import java.lang.ref.ReferenceQueue;
import java.util.*;

/** An immutable Rust query result. Java keeps the navigation index and at most four decoded pages. */
final class PagedCatalog {
    static final int PAGE=128,MAX_PAGES=4;
    private static final PagedCatalog EMPTY=new PagedCatalog();
    private final long handle;
    final JSONArray albums;
    private final String[] uris,months;
    private final boolean[] images;
    private final int[] photoPositions;
    private final Map<String,Integer> positions;
    private final LruCache<Integer,JSONArray> pages=new LruCache<>(MAX_PAGES);
    // The native handle belongs to the result, not an Activity. Cached snapshots and viewers
    // may share it. The phantom reference releases it after the final Java owner disappears.
    private static final class Reaper extends PhantomReference<PagedCatalog> {
        static final ReferenceQueue<PagedCatalog> QUEUE=new ReferenceQueue<>();
        static final Set<Reaper> LIVE=Collections.synchronizedSet(new HashSet<>());
        static {
            Thread worker=new Thread(()->{
                for(;;){
                    try{
                        Reaper ref=(Reaper)QUEUE.remove();
                        LIVE.remove(ref);NativeCore.closeCatalog(ref.handle);ref.clear();
                    }catch(InterruptedException ignored){}
                }
            },"GalleryCatalogReaper");
            worker.setDaemon(true);worker.start();
        }
        final long handle;
        Reaper(PagedCatalog result,long handle){super(result,QUEUE);this.handle=handle;LIVE.add(this);}
    }
    private PagedCatalog(){
        handle=0;albums=new JSONArray();uris=new String[0];months=new String[0];images=new boolean[0];photoPositions=new int[0];positions=Collections.emptyMap();
    }
    static PagedCatalog empty(){return EMPTY;}
    static PagedCatalog open(String input,String query)throws Exception{
        return adopt(NativeCore.openCatalog(input,query));
    }
    static PagedCatalog prepare(String input)throws Exception{
        return adopt(NativeCore.openPreparedCatalog(input));
    }
    PagedCatalog queryPrepared(String query)throws Exception{
        long derived;
        try{derived=NativeCore.queryPreparedCatalog(handle,query);}
        finally{java.lang.ref.Reference.reachabilityFence(this);}
        return adopt(derived);
    }
    private static PagedCatalog adopt(long handle)throws Exception{
        if(handle==0)throw new IllegalStateException("No catalog handle");
        try{return new PagedCatalog(handle);}
        catch(Exception|Error e){NativeCore.closeCatalog(handle);throw e;}
    }
    private PagedCatalog(long handle)throws Exception{
        this.handle=handle;
        JSONObject header=new JSONObject(NativeCore.catalogHeader(handle));
        albums=header.getJSONArray("albums");JSONArray index=header.getJSONArray("index");
        int n=index.length(),photoCount=0;
        uris=new String[n];months=new String[n];images=new boolean[n];positions=new HashMap<>((int)Math.min(Integer.MAX_VALUE-8,Math.max(16L,(long)n*4/3+1)));
        int[] photos=new int[n];
        for(int i=0;i<n;i++){
            JSONArray row=index.getJSONArray(i);
            uris[i]=row.getString(0);months[i]=row.getString(1);images[i]=row.getBoolean(2);
            if(positions.put(uris[i],i)!=null)throw new IllegalStateException("Duplicate catalog URI");
            if(images[i])photos[photoCount++]=i;
        }
        photoPositions=Arrays.copyOf(photos,photoCount);
        if(n>0)loadPage(0);
        new Reaper(this,handle);
    }
    int length(){return uris.length;}
    String uri(int pos){return pos>=0&&pos<uris.length?uris[pos]:"";}
    String month(int pos){return pos>=0&&pos<months.length?months[pos]:"";}
    boolean image(int pos){return pos>=0&&pos<images.length&&images[pos];}
    int position(String uri){Integer pos=positions.get(uri);return pos==null?-1:pos;}
    int photoOrdinal(String uri){int pos=position(uri);return pos<0?-1:Arrays.binarySearch(photoPositions,pos);}
    List<JSONObject> photos(){
        return new AbstractList<JSONObject>(){
            @Override public int size(){return photoPositions.length;}
            @Override public JSONObject get(int pos){return optJSONObject(photoPositions[pos]);}
        };
    }
    JSONObject find(String uri){return optJSONObject(position(uri));}
    private synchronized JSONArray loadPage(int page)throws Exception{
        JSONArray hit=pages.get(page);if(hit!=null)return hit;
        int start=page*PAGE;
        JSONArray rows=new JSONArray(NativeCore.catalogPage(handle,start,PAGE));
        if(rows.length()!=Math.min(PAGE,length()-start))throw new IllegalStateException("Invalid page length");
        for(int i=0;i<rows.length();i++){
            if(!uris[start+i].equals(rows.getJSONObject(i).getString("uri")))throw new IllegalStateException("Invalid page identity");
        }
        pages.put(page,rows);
        Log.d("GalleryRSPerf","catalog_page="+page+" rows="+rows.length()+" cached_pages="+pages.size());
        return rows;
    }
    JSONObject optJSONObject(int pos){
        if(pos<0||pos>=length())return null;
        try{return loadPage(pos/PAGE).optJSONObject(pos%PAGE);}
        catch(Exception|LinkageError e){Log.w("GalleryRSPerf","catalog_page_failed="+e.getClass().getSimpleName());return null;}
    }
}
