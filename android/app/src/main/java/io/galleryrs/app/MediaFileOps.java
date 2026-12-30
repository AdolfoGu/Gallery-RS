package io.galleryrs.app;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import org.json.JSONObject;
import android.provider.MediaStore;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/** Scoped MediaStore mutations. Never deletes or writes the source during a copy. */
final class MediaFileOps {
    static final class OperationException extends Exception {
        OperationException(String message){super(message);}
    }
    static final class Rename {
        final Uri uri;final String expectedName,mime,newName,scope;final MediaIdentity identity;
        Rename(MediaIdentity identity,String newName,String scope){
            this.identity=identity;this.uri=Uri.parse(identity.uri);this.expectedName=identity.name;this.mime=identity.mime;this.newName=newName;this.scope=scope;
        }
    }
    private static final class Metadata {
        final String name,mime,path,volume;
        Metadata(String name,String mime,String path,String volume){this.name=name;this.mime=mime;this.path=path;this.volume=volume;}
    }
    static MediaIdentity snapshot(JSONObject item){
        return new MediaIdentity(item.optString("uri"),item.optString("name"),item.optString("mime"),item.optString("relative_path"),
            item.optString("volume"),item.optLong("size",-1),item.optLong("modified",-1),item.optLong("generation",-1));
    }
    static MediaIdentity snapshot(ContentResolver resolver,Uri uri)throws OperationException{
        if(!"content".equals(uri.getScheme())||!"media".equals(uri.getAuthority())||uri.getPathSegments().size()!=4)throw new OperationException("Archivo no autorizado.");
        java.util.List<String> parts=uri.getPathSegments();
        if(!("images".equals(parts.get(1))||"video".equals(parts.get(1)))||!"media".equals(parts.get(2)))throw new OperationException("Archivo no autorizado.");
        try{if(Long.parseLong(parts.get(3))<=0)throw new NumberFormatException();}catch(NumberFormatException e){throw new OperationException("Identificador inválido.");}
        String[] projection=Build.VERSION.SDK_INT>=30?
            new String[]{"_display_name","mime_type","relative_path","volume_name","_size","date_modified","generation_modified","is_trashed","is_pending"}:
            new String[]{"_display_name","mime_type","relative_path","volume_name","_size","date_modified","is_pending"};
        try(Cursor c=resolver.query(uri,projection,null,null,null)){
            if(c==null||!c.moveToFirst())throw new OperationException("Archivo no disponible.");
            String name=c.getString(0),mime=c.getString(1),path=c.getString(2),volume=c.getString(3);
            if(name==null||mime==null||volume==null||!volume.equals(parts.get(0))||!("images".equals(parts.get(1))?mime.startsWith("image/"):mime.startsWith("video/")))throw new OperationException("Archivo no autorizado.");
            boolean unavailable;
            if(Build.VERSION.SDK_INT>=30)unavailable=c.getInt(7)!=0||c.getInt(8)!=0;
            else unavailable=c.getInt(6)!=0;
            if(unavailable)throw new OperationException("El archivo ya no está disponible en la galería.");
            MediaIdentity result=new MediaIdentity(uri.toString(),name,mime,path,volume,c.isNull(4)?-1:c.getLong(4),c.getLong(5),Build.VERSION.SDK_INT>=30&&!c.isNull(6)?c.getLong(6):-1);
            if(c.moveToNext())throw new OperationException("Identidad no verificable.");
            return result;
        }
    }
    static void verifySnapshot(ContentResolver resolver,MediaIdentity expected)throws OperationException{
        if(!expected.matches(snapshot(resolver,Uri.parse(expected.uri))))throw new OperationException("El archivo cambió. Actualiza la biblioteca e inténtalo nuevamente.");
    }
    static void verifyIdentity(ContentResolver resolver,Uri uri,String expectedName,String expectedMime)throws OperationException{
        Metadata m=metadata(resolver,uri);
        if(!m.name.equals(expectedName)||!m.mime.equals(expectedMime))throw new OperationException("El archivo cambió.");
    }
    static boolean validName(String value){
        if(value==null||value.isEmpty()||value.startsWith(".")||value.endsWith(".")||!value.equals(value.trim())||value.getBytes(StandardCharsets.UTF_8).length>200)return false;
        for(int i=0;i<value.length();i++){
            char c=value.charAt(i);
            if(Character.isISOControl(c)||"/\\:*?\"<>|".indexOf(c)>=0)return false;
        }
        return true;
    }
    private static Metadata metadata(ContentResolver resolver,Uri uri)throws OperationException{
        if(!"content".equals(uri.getScheme())||!"media".equals(uri.getAuthority()))throw new OperationException("Archivo no autorizado.");
        String[] projection={MediaStore.MediaColumns.DISPLAY_NAME,MediaStore.MediaColumns.MIME_TYPE,MediaStore.MediaColumns.RELATIVE_PATH,MediaStore.MediaColumns.VOLUME_NAME};
        try(Cursor c=resolver.query(uri,projection,null,null,null)){
            if(c==null||!c.moveToFirst())throw new OperationException("El archivo ya no está disponible.");
            String name=c.getString(0),mime=c.getString(1),path=c.getString(2),volume=c.getString(3);
            if(name==null||mime==null||volume==null||!(mime.startsWith("image/")||mime.startsWith("video/")))throw new OperationException("Formato no compatible.");
            return new Metadata(name,mime,path,volume);
        }
    }
    private static Metadata checked(ContentResolver resolver,Uri uri,String expectedName,String expectedMime)throws OperationException{
        Metadata current=metadata(resolver,uri);
        if(!current.name.equals(expectedName)||!current.mime.equals(expectedMime))throw new OperationException("El archivo cambió. Actualiza la biblioteca e inténtalo nuevamente.");
        return current;
    }
    private static Uri collection(Metadata item){
        return item.mime.startsWith("image/")?MediaStore.Images.Media.getContentUri(item.volume):MediaStore.Video.Media.getContentUri(item.volume);
    }
    static String rename(ContentResolver resolver,Rename request)throws OperationException{
        if(!validName(request.newName))throw new OperationException("Nombre inválido.");
        verifySnapshot(resolver,request.identity);
        Metadata source=checked(resolver,request.uri,request.expectedName,request.mime);
        if(source.path==null)throw new OperationException("No se puede comprobar el álbum del archivo.");
        try(Cursor c=resolver.query(collection(source),new String[]{MediaStore.MediaColumns._ID},
            MediaStore.MediaColumns.RELATIVE_PATH+"=? AND "+MediaStore.MediaColumns.DISPLAY_NAME+"=? COLLATE NOCASE",
            new String[]{source.path,request.newName},null)){
            if(c==null)throw new OperationException("No se pudo comprobar el nombre.");
            while(c.moveToNext()){
                if(!Long.toString(c.getLong(0)).equals(request.uri.getLastPathSegment()))throw new OperationException("Ya existe un archivo con ese nombre.");
            }
        }
        verifySnapshot(resolver,request.identity);
        ContentValues values=new ContentValues();values.put(MediaStore.MediaColumns.DISPLAY_NAME,request.newName);
        if(resolver.update(request.uri,values,null,null)!=1)throw new OperationException("No se pudo confirmar el cambio de nombre.");
        return metadata(resolver,request.uri).name;
    }
    static boolean compatiblePath(String path,String mime){
        if(path==null||!path.endsWith("/")||path.startsWith("/")||path.indexOf('\\')>=0)return false;
        String[] parts=path.substring(0,path.length()-1).split("/",-1);
        for(String part:parts)if(!validName(part))return false;
        String root=parts[0].toLowerCase(Locale.ROOT);
        return root.equals("dcim")||root.equals("pictures")||(mime.startsWith("video/")&&root.equals("movies"));
    }
    static void move(ContentResolver resolver,Uri uri,String name,String mime,String expectedPath,String volume,String destination,BooleanSupplier allowed)throws Exception{
        requireRunning(allowed);
        Metadata source=checked(resolver,uri,name,mime);
        if(!source.volume.equals(volume)||!java.util.Objects.equals(source.path,expectedPath))throw new OperationException("El archivo cambió de álbum.");
        if(!compatiblePath(destination,mime)||source.path==null||source.path.equals(destination))throw new OperationException("Destino no compatible o igual al origen.");
        try(Cursor c=resolver.query(collection(source),new String[]{MediaStore.MediaColumns._ID},
            MediaStore.MediaColumns.RELATIVE_PATH+"=? AND "+MediaStore.MediaColumns.DISPLAY_NAME+"=? COLLATE NOCASE",
            new String[]{destination,source.name},null)){
            if(c==null)throw new OperationException("No se pudo comprobar el destino.");
            if(c.moveToFirst())throw new OperationException("Ya existe un archivo con ese nombre en el álbum de destino.");
        }
        requireRunning(allowed);
        ContentValues values=new ContentValues();values.put(MediaStore.MediaColumns.RELATIVE_PATH,destination);
        if(resolver.update(uri,values,null,null)!=1)throw new OperationException("No se pudo confirmar el movimiento. Revisa ambos álbumes.");
        Metadata result=metadata(resolver,uri);
        if(!destination.equals(result.path)||!source.volume.equals(result.volume)||!source.mime.equals(result.mime))throw new OperationException("No se pudo verificar el destino final. Revisa ambos álbumes.");
        // MediaStore owns the relocation and resolves non-visible filename conflicts.
        // No source deletion, copying, or direct file-system writes.
    }
    private static void requireRunning(BooleanSupplier allowed)throws OperationException{
        if(Thread.currentThread().isInterrupted()||!allowed.getAsBoolean())throw new OperationException("Operación cancelada.");
    }
    static void copy(ContentResolver resolver,Uri sourceUri,String name,String mime,String destination,String volume,BooleanSupplier allowed)throws Exception{
        if(!compatiblePath(destination,mime))throw new OperationException("Álbum de destino no compatible.");
        requireRunning(allowed);
        Metadata source=checked(resolver,sourceUri,name,mime);
        boolean image=source.mime.startsWith("image/");
        Uri collection=image?MediaStore.Images.Media.getContentUri(volume):MediaStore.Video.Media.getContentUri(volume);
        int dot=source.name.lastIndexOf('.');
        String stem=dot>0?source.name.substring(0,dot):source.name,extension=dot>0?source.name.substring(dot):"";
        String proposed=stem+" - copia "+UUID.randomUUID().toString().substring(0,8)+extension;
        if(!validName(proposed))throw new OperationException("El nombre de la copia no es válido o es demasiado largo.");
        ContentValues values=new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME,proposed);
        values.put(MediaStore.MediaColumns.MIME_TYPE,source.mime);
        values.put(MediaStore.MediaColumns.RELATIVE_PATH,destination);
        values.put(MediaStore.MediaColumns.IS_PENDING,1);
        Uri created=null;boolean published=false,publicationAttempted=false;
        try{
            requireRunning(allowed);
            created=resolver.insert(collection,values);
            if(created==null||created.equals(sourceUri))throw new OperationException("No se pudo crear una copia independiente.");
            MessageDigest sourceHash=MessageDigest.getInstance("SHA-256");
            long bytes=0;byte[] buffer=new byte[128*1024];
            try(InputStream in=resolver.openInputStream(sourceUri);OutputStream out=resolver.openOutputStream(created,"w")){
                if(in==null||out==null)throw new OperationException("No se pudo abrir el archivo.");
                int count;while((count=in.read(buffer))!=-1){
                    requireRunning(allowed);if(count==0)continue;
                    out.write(buffer,0,count);sourceHash.update(buffer,0,count);bytes+=count;
                }
                out.flush();
            }
            if(bytes<=0)throw new OperationException("Archivo vacío. No se publicó la copia.");
            MessageDigest copyHash=MessageDigest.getInstance("SHA-256");long checkedBytes=0;
            try(InputStream in=resolver.openInputStream(created)){
                if(in==null)throw new OperationException("No se pudo verificar la copia.");
                int count;while((count=in.read(buffer))!=-1){requireRunning(allowed);if(count==0)continue;copyHash.update(buffer,0,count);checkedBytes+=count;}
            }
            if(bytes!=checkedBytes||!Arrays.equals(sourceHash.digest(),copyHash.digest()))throw new OperationException("La verificación de integridad falló.");
            requireRunning(allowed);
            ContentValues ready=new ContentValues();ready.put(MediaStore.MediaColumns.IS_PENDING,0);
            publicationAttempted=true;
            if(resolver.update(created,ready,null,null)!=1)throw new OperationException("No se pudo confirmar la publicación. Revisa el álbum de destino.");
            published=true;
        }finally{
            // Clean up only the new, unpublished row. Never touch sourceUri.
            if(created!=null&&!created.equals(sourceUri)&&!published&&!publicationAttempted){
                try{resolver.delete(created,null,null);}catch(RuntimeException ignored){/* Pending item expires through MediaStore. */}
            }
        }
    }
}
