package io.galleryrs.app;

import androidx.annotation.RequiresApi;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.util.LruCache;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Build;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.util.Log;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.IOException;
import java.time.ZoneId;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Disposable public metadata index. Never use it as a source of media authorization. */
final class SmartIndex {
    private static final Object IO=new Object();
    private static final int SCHEMA=1,PAGE=512,BATCH=200;
    private static final String FILE="lumen-public-index-v1.db";
    private static final int MAX_MEMORY_ROWS=30000;
    private static Snapshot warm;
    static LruCache<String,Bitmap> newThumbnailCache(){
        return new LruCache<String,Bitmap>((int)Math.max(4L*1024*1024,Math.min(32L*1024*1024,Runtime.getRuntime().maxMemory()/16))){
            @Override protected int sizeOf(String key,Bitmap bitmap){return bitmap.getAllocationByteCount();}
        };
    }
    static final class ChangedDuringScan extends IOException {
        ChangedDuringScan(String message){super(message);}
    }
    static final class Snapshot {
        private final Epoch epoch;
        private final Map<String,Live> live;
        final String json;
        final int count;
        private PagedCatalog defaultCatalog;
        private LruCache<String,Bitmap> thumbnails;
        private final LinkedHashMap<String,PagedCatalog> recentQueries=new LinkedHashMap<>(4,0.75f,true);
        synchronized LruCache<String,Bitmap> thumbnails(){
            if(thumbnails==null)thumbnails=newThumbnailCache();
            return thumbnails;
        }
        synchronized void dropThumbnails(){if(thumbnails!=null)thumbnails.evictAll();}
        void adoptUnchangedThumbnails(Snapshot previous){
            if(previous==null||!epoch.sameNamespace(previous.epoch))return;
            Map<String,Bitmap> entries;
            synchronized(previous){if(previous.thumbnails==null)return;entries=previous.thumbnails.snapshot();}
            LruCache<String,Bitmap> target=thumbnails();int kept=0;
            for(Map.Entry<String,Bitmap> entry:entries.entrySet()){
                String key=entry.getKey();int last=key.lastIndexOf(':'),prior=last<=0?-1:key.lastIndexOf(':',last-1);
                if(prior<=0)continue;
                String uri=key.substring(0,prior);Live old=previous.live.get(uri),now=live.get(uri);
                Bitmap b=entry.getValue();
                if(old!=null&&now!=null&&old.generation==now.generation&&b!=null&&!b.isRecycled()){
                    target.put(key,b);kept++;
                }
            }
            Log.d("GalleryRSPerf","thumbs_reused="+kept+" bytes="+target.size());
        }
        synchronized long thumbnailBytes(){return thumbnails==null?0:thumbnails.size();}
        synchronized PagedCatalog query(String request)throws Exception{
            PagedCatalog result=recentQueries.get(request);
            if(result==null){
                // Reuse only this verified, immutable snapshot. Partial access never enters SmartIndex.
                result=count<=MAX_MEMORY_ROWS?defaultCatalog().queryPrepared(request):PagedCatalog.open(json,request);
                // Bound the number and size of memoized filtered results.
                if(result.length()<=10000&&request.length()<=65536){
                    recentQueries.put(request,result);
                    while(recentQueries.size()>2)recentQueries.remove(recentQueries.keySet().iterator().next());
                }
            }
            return result;
        }
        Snapshot(Epoch epoch,Map<String,Live> live,JSONArray rows){
            this.epoch=epoch;this.live=live;json=rows.toString();count=rows.length();
        }
        boolean matches(Epoch current,Map<String,Live> rows){
            if(!epoch.sameNamespace(current)||live.size()!=rows.size())return false;
            for(Live row:rows.values()){
                Live old=live.get(row.uri);
                if(old==null||old.generation!=row.generation)return false;
            }
            return true;
        }
        synchronized PagedCatalog defaultCatalog()throws Exception{
            if(defaultCatalog==null)defaultCatalog=count<=MAX_MEMORY_ROWS?PagedCatalog.prepare(json):PagedCatalog.open(json,"{}");
            return defaultCatalog;
        }
    }
    interface Collector {
        void collect(Uri collection,String volume,JSONArray out,String fallback,String where,String[] args)throws Exception;
    }
    private static File file(Context c){return new File(c.getNoBackupFilesDir(),FILE);}
    // Delete only this disposable database and its sidecars, never vault or media files.
    static void clear(Context c){clearPublicCache(c);}
    static long storageBytes(Context c){
        synchronized(IO){
            File db=file(c);long sum=0;
            for(String suffix:new String[]{"","-journal","-wal","-shm"}){
                File part=new File(db.getPath()+suffix);if(part.isFile())sum=LocalPreferenceRules.plus(sum,part.length());
            }
            return sum;
        }
    }
    static long thumbnailBytes(){
        synchronized(IO){return warm==null?0:warm.thumbnailBytes();}
    }
    static boolean clearPublicThumbnails(){
        synchronized(IO){if(warm!=null)warm.dropThumbnails();return true;}
    }
    static boolean clearPublicCache(Context c){
        synchronized(IO){
            if(warm!=null)warm.dropThumbnails();warm=null;
            File db=file(c);
            try{SQLiteDatabase.deleteDatabase(db);
                for(String suffix:new String[]{"","-journal","-wal","-shm"})if(new File(db.getPath()+suffix).exists())return false;
                return true;
            }catch(RuntimeException ignored){return false;}
        }
    }
    private static void check(CancellationSignal signal,BooleanSupplier allowed){
        signal.throwIfCanceled();if(!allowed.getAsBoolean())throw new OperationCanceledException();
    }
    // Avoid several Android permission calls per row. Never cache authorization across scans.
    // Cancellation is still checked for every row; force a real check at transaction and publication boundaries.
    private static final class ScanGuard implements BooleanSupplier {
        private final BooleanSupplier source;
        private long nextCheck;
        ScanGuard(BooleanSupplier source){this.source=source;}
        boolean force(){
            boolean ok=source.getAsBoolean();
            nextCheck=ok?SystemClock.elapsedRealtime()+32L:0L;
            return ok;
        }
        @Override public boolean getAsBoolean(){return SystemClock.elapsedRealtime()<nextCheck||force();}
    }
    private static final class Epoch {
        final TreeMap<String,String> versions=new TreeMap<>();
        final TreeMap<String,Long> generations=new TreeMap<>();
        final String zone=ZoneId.systemDefault().getId();
        @RequiresApi(Build.VERSION_CODES.R)
        Epoch(Context context)throws IOException{
            for(String volume:MediaStore.getExternalVolumeNames(context)){
                String version=MediaStore.getVersion(context,volume);
                if(version==null||version.isEmpty())throw new IOException("Unknown provider version");
                long generation=MediaStore.getGeneration(context,volume);
                if(generation<0)throw new IOException("Unknown provider generation");
                versions.put(volume,version);generations.put(volume,generation);
            }
        }
        String fingerprint()throws Exception{
            JSONObject object=new JSONObject();object.put("zone",zone);object.put("payload_version",2);
            JSONObject volumes=new JSONObject();for(Map.Entry<String,String> e:versions.entrySet())volumes.put(e.getKey(),e.getValue());
            object.put("volumes",volumes);return object.toString();
        }
        boolean sameNamespace(Epoch other){return versions.equals(other.versions)&&zone.equals(other.zone);}
        boolean same(Epoch other){return sameNamespace(other)&&generations.equals(other.generations);}
    }
    private static final class Live {
        final Uri collection;final String volume,fallback;final long id,generation;final String uri;
        Live(Uri collection,String volume,String fallback,long id,long generation){
            this.collection=collection;this.volume=volume;this.fallback=fallback;this.id=id;this.generation=generation;uri=ContentUris.withAppendedId(collection,id).toString();
        }
    }
    private static void census(Context c,Uri collection,String volume,String fallback,Map<String,Live> live,CancellationSignal signal,BooleanSupplier allowed)throws Exception{
        try(Cursor cursor=c.getContentResolver().query(collection,new String[]{"_id","generation_modified"},null,null,null,signal)){
            if(cursor==null)throw new IOException("No live cursor");
            while(cursor.moveToNext()){
                check(signal,allowed);
                long id=cursor.getLong(0),generation=cursor.isNull(1)?-1:cursor.getLong(1);
                if(id<=0||generation<0)throw new IOException("Unknown row identity");
                Live row=new Live(collection,volume,fallback,id,generation);
                if(live.put(row.uri,row)!=null)throw new IOException("Duplicate live row");
            }
        }
    }
    private static void acceptFresh(JSONArray batch,Uri collection,Map<String,Live> live,Set<String> missing,Map<String,JSONObject> fresh,CancellationSignal signal,BooleanSupplier allowed)throws Exception{
        for(int i=0;i<batch.length();i++){
            check(signal,allowed);JSONObject row=batch.getJSONObject(i);String uri=row.getString("uri");Live expected=live.get(uri);
            if(expected==null||!missing.contains(uri)||!expected.collection.equals(collection)||row.optLong("generation",-1)!=expected.generation||fresh.put(uri,row)!=null)throw new ChangedDuringScan("Live row changed");
        }
    }
    @RequiresApi(Build.VERSION_CODES.R)
    static Snapshot refresh(Context context,CancellationSignal signal,BooleanSupplier allowed,Collector collector)throws Exception{
        synchronized(IO){
            ScanGuard guard=new ScanGuard(allowed);allowed=guard;
            check(signal,allowed);long start=SystemClock.elapsedRealtime();
            Epoch epoch=new Epoch(context);String fingerprint=epoch.fingerprint();
            LinkedHashMap<String,Live> live=new LinkedHashMap<>();
            for(String volume:epoch.versions.keySet()){
                census(context,MediaStore.Images.Media.getContentUri(volume),volume,"image/*",live,signal,allowed);
                census(context,MediaStore.Video.Media.getContentUri(volume),volume,"video/*",live,signal,allowed);
            }
            check(signal,allowed);
            if(warm!=null&&warm.matches(epoch,live)){
                signal.throwIfCanceled();
                if(!guard.force())throw new OperationCanceledException();
                if(!epoch.same(new Epoch(context)))throw new ChangedDuringScan("MediaStore changed before memory reuse");
                Log.d("GalleryRSPerf","index_memory_hit=1 index_ms="+(SystemClock.elapsedRealtime()-start)+" reused="+live.size());
                return warm;
            }
            Snapshot previous=warm;warm=null;
            File path=file(context);
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(path,null)){
                if(db.getVersion()!=0&&db.getVersion()!=SCHEMA)throw new IOException("Unsupported cache schema");
                db.execSQL("CREATE TABLE IF NOT EXISTS media (uri TEXT PRIMARY KEY NOT NULL,payload TEXT NOT NULL)");
                db.execSQL("CREATE TABLE IF NOT EXISTS meta (k TEXT PRIMARY KEY NOT NULL,v TEXT NOT NULL)");
                if(db.getVersion()==0)db.setVersion(SCHEMA);
                // A setting PRAGMA can return a result row; execute it through a cursor.
                try(Cursor pragma=db.rawQuery("PRAGMA secure_delete=ON",null)){
                    if(!pragma.moveToFirst()||pragma.getInt(0)!=1)throw new IOException("Index secure deletion unavailable");
                }
                String stored="";
                try(Cursor cur=db.rawQuery("SELECT v FROM meta WHERE k='epoch'",null)){if(cur.moveToFirst())stored=cur.getString(0);}
                boolean reuse=fingerprint.equals(stored);
                LinkedHashMap<String,JSONObject> cached=new LinkedHashMap<>();
                if(reuse){
                    String after="";
                    while(true){
                        check(signal,allowed);int count=0;
                        try(Cursor cur=db.rawQuery("SELECT uri,payload FROM media WHERE uri>? ORDER BY uri LIMIT "+PAGE,new String[]{after})){
                            while(cur.moveToNext()){
                                check(signal,allowed);after=cur.getString(0);count++;
                                // Only the current census can authorize a cached row for reuse.
                                if(!live.containsKey(after)){cached.put(after,null);continue;}
                                JSONObject row=new JSONObject(cur.getString(1));
                                if(!after.equals(row.optString("uri")))throw new IOException("Invalid cached row");
                                cached.put(after,row);
                            }
                        }
                        if(count<PAGE)break;
                    }
                }
                JSONArray liveKeys=new JSONArray(),oldRows=new JSONArray();
                for(Live row:live.values()){check(signal,allowed);JSONObject key=new JSONObject();key.put("uri",row.uri);key.put("generation",row.generation);liveKeys.put(key);}
                for(JSONObject row:cached.values())if(row!=null)oldRows.put(row);
                JSONArray planned=new JSONArray(NativeCore.indexMissing(liveKeys.toString(),oldRows.toString()));
                LinkedHashSet<String> missing=new LinkedHashSet<>();
                LinkedHashMap<String,ArrayList<Live>> groups=new LinkedHashMap<>();
                for(int i=0;i<planned.length();i++){
                    String uri=planned.getString(i);Live row=live.get(uri);
                    if(row==null||!missing.add(uri))throw new IOException("Invalid Rust index plan");
                    groups.computeIfAbsent(row.collection.toString(),k->new ArrayList<>()).add(row);
                }
                LinkedHashMap<String,JSONObject> fresh=new LinkedHashMap<>();
                HashMap<String,Integer> collectionCounts=new HashMap<>();
                for(Live row:live.values())collectionCounts.merge(row.collection.toString(),1,Integer::sum);
                for(ArrayList<Live> group:groups.values()){
                    Live representative=group.get(0);
                    if(group.size()==collectionCounts.get(representative.collection.toString())){
                        // Cold or fully changed collection: one metadata query, not N small queries.
                        check(signal,allowed);JSONArray batch=new JSONArray();
                        collector.collect(representative.collection,representative.volume,batch,representative.fallback,null,null);
                        acceptFresh(batch,representative.collection,live,missing,fresh,signal,allowed);
                        continue;
                    }
                    for(int from=0;from<group.size();from+=BATCH){
                        check(signal,allowed);int end=Math.min(group.size(),from+BATCH);
                        String[] args=new String[end-from];StringBuilder where=new StringBuilder("_id IN (");
                        for(int i=from;i<end;i++){if(i>from)where.append(',');where.append('?');args[i-from]=Long.toString(group.get(i).id);}
                        where.append(')');Live first=group.get(from);JSONArray batch=new JSONArray();
                        collector.collect(first.collection,first.volume,batch,first.fallback,where.toString(),args);
                        acceptFresh(batch,first.collection,live,missing,fresh,signal,allowed);
                    }
                }
                if(fresh.size()!=missing.size())throw new ChangedDuringScan("Live row disappeared");
                JSONArray result=new JSONArray();
                for(Live key:live.values()){
                    check(signal,allowed);JSONObject row=missing.contains(key.uri)?fresh.get(key.uri):cached.get(key.uri);
                    if(row==null||!key.uri.equals(row.optString("uri"))||key.generation!=row.optLong("generation",-1)||!key.volume.equals(row.optString("volume"))||!row.optString("mime").startsWith(key.fallback.startsWith("image")?"image/":"video/"))throw new IOException("Invalid reconciled row");
                    result.put(row);
                }
                // Reject a scan that raced a provider update, volume change or timezone change.
                signal.throwIfCanceled();if(!guard.force())throw new OperationCanceledException();
            if(!epoch.same(new Epoch(context)))throw new ChangedDuringScan("MediaStore changed during index scan");
                int removed=0;
                if(!reuse||!fresh.isEmpty()||cached.size()!=live.size()){
                db.beginTransaction();
                try{
                    if(!reuse){removed=db.delete("media",null,null);db.delete("meta",null,null);}
                    else for(String uri:cached.keySet())if(!live.containsKey(uri)){check(signal,allowed);removed+=db.delete("media","uri=?",new String[]{uri});}
                    for(Map.Entry<String,JSONObject> row:fresh.entrySet()){
                        check(signal,allowed);
                        ContentValues values=new ContentValues();values.put("uri",row.getKey());values.put("payload",row.getValue().toString());
                        if(db.insertWithOnConflict("media",null,values,SQLiteDatabase.CONFLICT_REPLACE)<0)throw new IOException("Index write failed");
                    }
                    if(!reuse){
                        ContentValues values=new ContentValues();values.put("k","epoch");values.put("v",fingerprint);
                        if(db.insertWithOnConflict("meta",null,values,SQLiteDatabase.CONFLICT_REPLACE)<0)throw new IOException("Index epoch write failed");
                    }
                    signal.throwIfCanceled();if(!guard.force())throw new OperationCanceledException();db.setTransactionSuccessful();
                }finally{db.endTransaction();}
                }
                signal.throwIfCanceled();if(!guard.force())throw new OperationCanceledException();
                if(!epoch.same(new Epoch(context)))throw new ChangedDuringScan("MediaStore changed before publication");
                Log.d("GalleryRSPerf","index_memory_hit=0 index_ms="+(SystemClock.elapsedRealtime()-start)+" reused="+(live.size()-fresh.size())+" refreshed="+fresh.size()+" removed="+removed);
                Snapshot snapshot=new Snapshot(epoch,live,result);
                snapshot.adoptUnchangedThumbnails(previous);
                if(previous!=null)previous.dropThumbnails();
                if(snapshot.count<=MAX_MEMORY_ROWS)warm=snapshot;
                return snapshot;
            }
        }
    }
}
