package io.galleryrs.app;
import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import java.io.IOException;
import java.util.function.BooleanSupplier;

/** Fresh authorized public media census. No filenames, vault traversal, or persistent report. */
final class LocalStorageStats {
    long photos,videos,photoBytes,videoBytes,unknown,internalTotal,internalFree,indexBytes,thumbnailBytes;
    int failedCollections;
    boolean fullPhotos,fullVideos,selected;
    static boolean granted(Context c,String p){return c.checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED;}
    static String scope(Context c){
        boolean photos=granted(c,Build.VERSION.SDK_INT>=33?Manifest.permission.READ_MEDIA_IMAGES:Manifest.permission.READ_EXTERNAL_STORAGE);
        boolean videos=granted(c,Build.VERSION.SDK_INT>=33?Manifest.permission.READ_MEDIA_VIDEO:Manifest.permission.READ_EXTERNAL_STORAGE);
        boolean selected=Build.VERSION.SDK_INT>=34&&granted(c,Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED);
        return photos+":"+videos+":"+selected;
    }
    static LocalStorageStats read(Context c,CancellationSignal signal,BooleanSupplier valid)throws Exception{
        LocalStorageStats s=new LocalStorageStats();
        String[] scope=scope(c).split(":");s.fullPhotos=Boolean.parseBoolean(scope[0]);s.fullVideos=Boolean.parseBoolean(scope[1]);s.selected=Boolean.parseBoolean(scope[2]);
        StatFs fs=new StatFs(c.getFilesDir().getAbsolutePath());s.internalTotal=fs.getTotalBytes();s.internalFree=fs.getAvailableBytes();
        s.indexBytes=SmartIndex.storageBytes(c);s.thumbnailBytes=SmartIndex.thumbnailBytes();
        if(s.fullPhotos||s.fullVideos||s.selected){
            for(String volume:MediaStore.getExternalVolumeNames(c)){
                if(s.fullPhotos||s.selected)s.collect(c,MediaStore.Images.Media.getContentUri(volume),true,signal,valid);
                if(s.fullVideos||s.selected)s.collect(c,MediaStore.Video.Media.getContentUri(volume),false,signal,valid);
            }
        }
        signal.throwIfCanceled();if(!valid.getAsBoolean())throw new IOException("Access changed");return s;
    }
    private void collect(Context c,Uri uri,boolean image,CancellationSignal signal,BooleanSupplier valid)throws Exception{
        long count=0,bytes=0,missing=0;
        try(Cursor cursor=c.getContentResolver().query(uri,new String[]{"_size"},null,null,null,signal)){
            if(cursor==null){failedCollections++;return;}
            while(cursor.moveToNext()){
                signal.throwIfCanceled();if((count&127)==0&&!valid.getAsBoolean())throw new OperationCanceledException();
                count++;if(cursor.isNull(0)||cursor.getLong(0)<0)missing++;else bytes=LocalPreferenceRules.plus(bytes,cursor.getLong(0));
            }
        }catch(RuntimeException e){signal.throwIfCanceled();if(!valid.getAsBoolean())throw new OperationCanceledException();failedCollections++;return;}
        if(image){photos=LocalPreferenceRules.plus(photos,count);photoBytes=LocalPreferenceRules.plus(photoBytes,bytes);}
        else{videos=LocalPreferenceRules.plus(videos,count);videoBytes=LocalPreferenceRules.plus(videoBytes,bytes);}
        unknown=LocalPreferenceRules.plus(unknown,missing);
    }
}
