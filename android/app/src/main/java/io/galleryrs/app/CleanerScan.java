package io.galleryrs.app;
import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Current public catalog only, no traversal of private paths or direct filesystem access. */
final class CleanerScan {
    static final class Entry {
        final JSONObject item;final MediaIdentity identity;final long added;
        String hash="";List<Entry> group=Collections.emptyList();
        Entry(JSONObject item){this.item=item;identity=MediaFileOps.snapshot(item);added=item.optLong("added",-1);}
        String uri(){return identity.uri;}
    }
    static final class Result {
        final ArrayList<Entry> large=new ArrayList<>();
        final ArrayList<List<Entry>> groups=new ArrayList<>();
        int scanned,hashed,skipped;long duplicateBytes;
    }
    interface Progress {void update(int done,int total);}
    static void check(BooleanSupplier cancelled)throws IOException{
        if(cancelled.getAsBoolean()||Thread.currentThread().isInterrupted())throw new InterruptedIOException();
    }
    static void verify(ContentResolver resolver,Entry e)throws Exception{
        MediaFileOps.verifySnapshot(resolver,e.identity);
        if(e.added<=0)throw new IOException("Unknown identity");
        try(Cursor c=resolver.query(Uri.parse(e.uri()),new String[]{"date_added"},null,null,null)){
            if(c==null||!c.moveToFirst()||c.isNull(0)||c.getLong(0)!=e.added||c.moveToNext())throw new IOException("Identity changed");
        }
    }
    static String hash(ContentResolver resolver,Entry e,BooleanSupplier cancelled)throws Exception{
        check(cancelled);verify(resolver,e);String digest;
        try(InputStream in=resolver.openInputStream(Uri.parse(e.uri()))){digest=CleanerRules.hash(in,e.identity.size,cancelled);}
        check(cancelled);verify(resolver,e);return digest;
    }
    static Result scan(ContentResolver resolver,String json,BooleanSupplier cancelled,Progress progress)throws Exception{
        Result result=new Result();JSONArray data=new JSONArray(json);
        Map<Long,ArrayList<Entry>> sizes=new HashMap<>();Set<String> seen=new HashSet<>();
        int total=data.length();progress.update(0,total);
        for(int i=0;i<total;i++){
            check(cancelled);JSONObject o=data.optJSONObject(i);if(o==null){result.skipped++;continue;}
            Entry e=new Entry(o);
            if(e.identity.size<=0||e.added<=0||!seen.add(e.uri())||!(e.identity.mime.startsWith("image/")||e.identity.mime.startsWith("video/"))){result.skipped++;continue;}
            try{verify(resolver,e);}catch(Exception ex){check(cancelled);result.skipped++;continue;}
            result.scanned++;
            if(e.identity.size>=25L*1024*1024)result.large.add(e);
            sizes.computeIfAbsent(e.identity.size,k->new ArrayList<>()).add(e);
            if((i+1)%64==0)progress.update(i+1,total);
        }
        progress.update(total,total);
        int candidates=0;for(ArrayList<Entry> list:sizes.values())if(list.size()>1)candidates+=list.size();
        int done=0;progress.update(0,candidates);
        for(ArrayList<Entry> list:sizes.values()){
            if(list.size()<2)continue;
            Map<String,ArrayList<Entry>> hashes=new HashMap<>();
            for(Entry e:list){
                check(cancelled);
                try{e.hash=hash(resolver,e,cancelled);result.hashed++;hashes.computeIfAbsent(e.hash,k->new ArrayList<>()).add(e);}
                catch(Exception ex){check(cancelled);result.skipped++;}
                progress.update(++done,candidates);
            }
            for(ArrayList<Entry> group:hashes.values())if(group.size()>1){
                group.sort(Comparator.comparingLong((Entry e)->e.added).thenComparing(Entry::uri));
                List<Entry> immutable=Collections.unmodifiableList(group);
                for(Entry e:group)e.group=immutable;
                result.groups.add(immutable);
                for(int i=1;i<group.size();i++)result.duplicateBytes=CleanerRules.plus(result.duplicateBytes,group.get(i).identity.size);
            }
        }
        result.groups.sort(Comparator.<List<Entry>>comparingLong(g->g.get(0).identity.size).reversed().thenComparing(g->g.get(0).uri()));
        result.large.sort(Comparator.comparingLong((Entry e)->e.identity.size).reversed().thenComparing(Entry::uri));check(cancelled);return result;
    }
    /** Revalidate every selected file and at least one retained equal-readable-bytes sibling. */
    static void verifySelection(ContentResolver resolver,List<Entry> selected,BooleanSupplier cancelled)throws Exception{
        if(selected.isEmpty()||selected.size()>CleanerRules.MAX_SELECTION)throw new IOException("Invalid selection");
        Set<String> removing=new HashSet<>();for(Entry e:selected)if(!removing.add(e.uri()))throw new IOException("Duplicate selection");
        Set<List<Entry>> groups=Collections.newSetFromMap(new IdentityHashMap<>());
        List<Entry> retained=new ArrayList<>();
        for(Entry e:selected){
            check(cancelled);verify(resolver,e);
            if(!e.group.isEmpty()){
                if(!e.hash.equals(hash(resolver,e,cancelled)))throw new IOException("Bytes changed");
                if(groups.add(e.group)){
                    Entry keep=null;for(Entry other:e.group)if(!removing.contains(other.uri())){keep=other;break;}
                    if(keep==null||!e.hash.equals(hash(resolver,keep,cancelled)))throw new IOException("No verified retained file");
                    retained.add(keep);
                }
            }
        }
        for(Entry e:retained){check(cancelled);verify(resolver,e);}
        for(Entry e:selected){check(cancelled);verify(resolver,e);}
    }
    private CleanerScan(){}
}
