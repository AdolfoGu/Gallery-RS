package io.galleryrs.app;

import android.Manifest;
import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.provider.MediaStore;
import androidx.annotation.RequiresApi;
import java.io.IOException;
import java.util.*;

/** Public, platform-owned trash only. No direct file deletion, private storage or broad grants. */
@RequiresApi(Build.VERSION_CODES.R)
final class TrashStore {
    static final int MAX_BATCH=StorageBatch.LIMIT, MAX_EMPTY=StorageBatch.LIMIT;
    private final Context context;
    private final ContentResolver resolver;
    TrashStore(Context c){context=c.getApplicationContext();resolver=context.getContentResolver();}
    private boolean granted(String p){return context.checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED;}
    boolean images(){return Build.VERSION.SDK_INT>=33?granted(Manifest.permission.READ_MEDIA_IMAGES):granted(Manifest.permission.READ_EXTERNAL_STORAGE);}
    boolean videos(){return Build.VERSION.SDK_INT>=33?granted(Manifest.permission.READ_MEDIA_VIDEO):granted(Manifest.permission.READ_EXTERNAL_STORAGE);}
    boolean partial(){return Build.VERSION.SDK_INT>=34&&granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED);}
    boolean access(){return images()||videos()||partial();}
    String scope(){return images()+":"+videos()+":"+partial();}
    String accessLabel(){return images()&&videos()?"Acceso completo":partial()?"Acceso limitado":images()?"Solo fotos":videos()?"Solo videos":"Sin acceso";}
    static final class Entry{
        final Uri uri;final String name,mime,path;final long size,expires,generation;
        Entry(Uri uri,String name,String mime,String path,long size,long expires,long generation){
            this.uri=uri;this.name=name;this.mime=mime;this.path=path;this.size=size;this.expires=expires;this.generation=generation;
        }
        String id(){return uri.toString();}
        boolean same(Entry e){return uri.equals(e.uri)&&name.equals(e.name)&&mime.equals(e.mime)&&path.equals(e.path)&&size==e.size&&expires==e.expires&&generation==e.generation;}
    }
    private static final String[] PROJECTION={MediaStore.MediaColumns._ID,MediaStore.MediaColumns.DISPLAY_NAME,MediaStore.MediaColumns.MIME_TYPE,
        MediaStore.MediaColumns.RELATIVE_PATH,MediaStore.MediaColumns.SIZE,MediaStore.MediaColumns.DATE_EXPIRES,MediaStore.MediaColumns.GENERATION_MODIFIED,MediaStore.MediaColumns.IS_TRASHED};
    private Bundle queryArgs(){
        Bundle args=new Bundle();
        args.putInt(MediaStore.QUERY_ARG_MATCH_TRASHED,MediaStore.MATCH_ONLY);
        return args;
    }
    private Entry row(Cursor c,Uri collection)throws IOException{
        String mime=c.getString(2);
        if(c.getInt(7)!=1||mime==null||!(mime.startsWith("image/")||mime.startsWith("video/")))throw new IOException("Registro no válido");
        return new Entry(ContentUris.withAppendedId(collection,c.getLong(0)),c.isNull(1)?"Sin nombre":c.getString(1),mime,c.isNull(3)?"":c.getString(3),c.getLong(4),c.getLong(5),c.getLong(6));
    }
    private void check(String expected,CancellationSignal signal)throws IOException{
        signal.throwIfCanceled();if(!access()||!scope().equals(expected))throw new IOException("Acceso cambiado");
    }
    List<Entry> list(String expected,CancellationSignal signal)throws IOException{
        check(expected,signal);
        LinkedHashMap<String,Entry> found=new LinkedHashMap<>();
        for(String volume:MediaStore.getExternalVolumeNames(context)){
            check(expected,signal);
            if(images()||partial())collect(MediaStore.Images.Media.getContentUri(volume),expected,signal,found);
            if(videos()||partial())collect(MediaStore.Video.Media.getContentUri(volume),expected,signal,found);
        }
        check(expected,signal);
        ArrayList<Entry> result=new ArrayList<>(found.values());
        result.sort(Comparator.comparingLong((Entry e)->e.expires<=0?Long.MAX_VALUE:e.expires).thenComparing(e->e.name,String.CASE_INSENSITIVE_ORDER).thenComparing(Entry::id));
        return result;
    }
    private void collect(Uri collection,String expected,CancellationSignal signal,Map<String,Entry> found)throws IOException{
        try(Cursor c=resolver.query(collection,PROJECTION,queryArgs(),signal)){
            if(c==null)throw new IOException("Papelera no disponible");
            while(c.moveToNext()){check(expected,signal);Entry e=row(c,collection);found.put(e.id(),e);}
        }
    }
    PendingIntent request(List<Entry> entries,boolean permanent,String expected,CancellationSignal signal)throws IOException{
        if(entries.isEmpty()||entries.size()>MAX_EMPTY)throw new IOException("Selección inválida");
        check(expected,signal);
        LinkedHashSet<Uri> uris=new LinkedHashSet<>();
        // Revalidate all selected rows; do not request any mutation if one changed or vanished.
        for(Entry e:entries){
            check(expected,signal);
            if(!"content".equals(e.uri.getScheme())||!"media".equals(e.uri.getAuthority())||!uris.add(e.uri))throw new IOException("Selección inválida");
            List<String> segments=e.uri.getPathSegments();
            if(segments.size()!=4)throw new IOException("URI no válida");
            Uri collection;
            if("images".equals(segments.get(1))&&"media".equals(segments.get(2))&&e.mime.startsWith("image/")&&(images()||partial()))collection=MediaStore.Images.Media.getContentUri(segments.get(0));
            else if("video".equals(segments.get(1))&&"media".equals(segments.get(2))&&e.mime.startsWith("video/")&&(videos()||partial()))collection=MediaStore.Video.Media.getContentUri(segments.get(0));
            else throw new IOException("Archivo no autorizado");
            if(!MediaStore.getExternalVolumeNames(context).contains(segments.get(0))||!ContentUris.withAppendedId(collection,ContentUris.parseId(e.uri)).equals(e.uri))throw new IOException("Volumen no disponible");
            try(Cursor c=resolver.query(e.uri,PROJECTION,queryArgs(),signal)){
                if(c==null||!c.moveToFirst()||!e.same(row(c,collection))||c.moveToNext())throw new IOException("Archivo cambiado");
            }
        }
        check(expected,signal);
        return permanent?MediaStore.createDeleteRequest(resolver,uris):MediaStore.createTrashRequest(resolver,uris,false);
    }
}
