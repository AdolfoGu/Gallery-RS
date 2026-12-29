package io.galleryrs.app;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/** Scoped MediaStore mutations. Never deletes or writes the source during a copy. */
final class MediaFileOps {
    static final class OperationException extends Exception {
        OperationException(String message){super(message);}
    }
    static final class Rename {
        final Uri uri;final String expectedName,mime,newName,scope;
        Rename(Uri uri,String name,String mime,String newName,String scope){
            this.uri=uri;this.expectedName=name;this.mime=mime;this.newName=newName;this.scope=scope;
        }
    }
    private static final class Metadata {
        final String name,mime,path,volume;
        Metadata(String name,String mime,String path,String volume){this.name=name;this.mime=mime;this.path=path;this.volume=volume;}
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
        ContentValues values=new ContentValues();values.put(MediaStore.MediaColumns.DISPLAY_NAME,request.newName);
        if(resolver.update(request.uri,values,null,null)!=1)throw new OperationException("No se pudo confirmar el cambio de nombre.");
        return metadata(resolver,request.uri).name;
    }
    private static void requireRunning(BooleanSupplier allowed)throws OperationException{
        if(Thread.currentThread().isInterrupted()||!allowed.getAsBoolean())throw new OperationException("Operación cancelada.");
    }
    static void copy(ContentResolver resolver,Uri sourceUri,String name,String mime,String folder,BooleanSupplier allowed)throws Exception{
        if(!validName(folder))throw new OperationException("Nombre de álbum inválido.");
        requireRunning(allowed);
        Metadata source=checked(resolver,sourceUri,name,mime);
        boolean image=source.mime.startsWith("image/");
        String destination=(image?"Pictures/":"Movies/")+folder+"/";
        Uri collection=image?MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY):MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
        int dot=source.name.lastIndexOf('.');
        String stem=dot>0?source.name.substring(0,dot):source.name,extension=dot>0?source.name.substring(dot):"";
        String proposed=stem+" - copia "+UUID.randomUUID().toString().substring(0,8)+extension;
        if(!validName(proposed))throw new OperationException("El nombre de la copia no es válido o es demasiado largo.");
        ContentValues values=new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME,proposed);
        values.put(MediaStore.MediaColumns.MIME_TYPE,source.mime);
        values.put(MediaStore.MediaColumns.RELATIVE_PATH,destination);
        values.put(MediaStore.MediaColumns.IS_PENDING,1);
        Uri created=null;boolean published=false;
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
            if(resolver.update(created,ready,null,null)!=1)throw new OperationException("No se pudo publicar la copia.");
            published=true;
        }finally{
            // Clean up only the new, unpublished row. Never touch sourceUri.
            if(created!=null&&!created.equals(sourceUri)&&!published){
                try{resolver.delete(created,null,null);}catch(RuntimeException ignored){/* Pending item expires through MediaStore. */}
            }
        }
    }
}
