package io.galleryrs.app;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.graphics.*;
import androidx.exifinterface.media.ExifInterface;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import java.io.*;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/** New pending MediaStore row only. No write access to source. */
final class LumenPhotoExport {
    static final String DESTINATION="Pictures/Gallery RS Edited/";
    static final class TooLarge extends IOException {}
    static final class PublicationUncertain extends IOException {}
    static final class NeuralPngRequired extends IOException {}
    private static final long MIB=1024L*1024L;
    private static void check(AtomicBoolean cancelled)throws IOException{
        if(cancelled.get()||Thread.currentThread().isInterrupted())throw new IOException("Cancelled");
    }
    private static boolean fits(int w,int h){
        long pixels=(long)w*h;Runtime rt=Runtime.getRuntime();
        long available=rt.maxMemory()-(rt.totalMemory()-rt.freeMemory());
        return w>0&&h>0&&pixels<=24_000_000L&&pixels*8L<=Math.min(160*MIB,Math.max(0,available-24*MIB));
    }
    static Uri save(ContentResolver resolver,MediaIdentity expected,int[] axes,double[] crop,int pw,int ph,
                    boolean png,PhotoMetadataPolicy.Mode mode,float[] color,PhotoAdvanced.Snapshot advanced,AtomicBoolean cancelled)throws Exception{
        return save(null,resolver,expected,axes,crop,pw,ph,png,mode,color,advanced,cancelled,false,n->{});
    }
    static Uri save(android.content.Context context,ContentResolver resolver,MediaIdentity expected,int[] axes,double[] crop,int pw,int ph,
                    boolean png,PhotoMetadataPolicy.Mode mode,float[] color,PhotoAdvanced.Snapshot advanced,AtomicBoolean cancelled,boolean enhance,java.util.function.IntConsumer progress)throws Exception{
        Uri source=Uri.parse(expected.uri);
        check(cancelled);MediaFileOps.verifySnapshot(resolver,expected);
        if(!expected.mime.startsWith("image/"))throw new IOException("Not an image");
        Map<String,String> tags=java.util.Collections.emptyMap();
        if(!png&&mode==PhotoMetadataPolicy.Mode.CAMERA_ONLY)tags=PhotoMetadataPolicy.selected(mode,LumenExif.read(resolver,source).camera);
        final boolean[] tooLarge={false};
        Bitmap full=null,output=null;Uri created=null;boolean published=false,attempted=false;
        try{
            check(cancelled);
            full=ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver,source),(decoder,header,s)->{
                if(header.isAnimated())throw new IllegalArgumentException("Animated");
                int sw=header.getSize().getWidth(),sh=header.getSize().getHeight();
                if(enhance? !LumenSuperResolution.fits(sw,sh): !fits(sw,sh)){tooLarge[0]=true;throw new IllegalArgumentException("Too large");}
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB));
            });
            check(cancelled);int w=full.getWidth(),h=full.getHeight();
            if(pw<=0||ph<=0||Math.abs((w/(double)h)/(pw/(double)ph)-1)>0.03)throw new IOException("Preview mismatch");
            PhotoExportPlan geometry=new PhotoExportPlan(w,h,axes,crop);
            if(enhance&&!LumenSuperResolution.fits(geometry.width,geometry.height))throw new TooLarge();
            if(enhance&&!png&&(long)geometry.width*geometry.height>8_000_000L)throw new NeuralPngRequired();
            final Bitmap sourceBitmap=full;
            int outputWidth=geometry.width*(enhance?2:1),outputHeight=geometry.height*(enhance?2:1);
            if(!enhance){
                Runtime rt=Runtime.getRuntime();
                if((long)geometry.width*geometry.height*4>Math.max(0,rt.maxMemory()-(rt.totalMemory()-rt.freeMemory())-16*MIB))throw new TooLarge();
                output=Bitmap.createBitmap(geometry.width,geometry.height,Bitmap.Config.ARGB_8888);
                Canvas canvas=new Canvas(output);if(!png)canvas.drawColor(Color.WHITE);
                Matrix matrix=new Matrix();matrix.setValues(geometry.matrix);
                Paint colorPaint=new Paint();colorPaint.setColorFilter(new ColorMatrixColorFilter(color));canvas.drawBitmap(full,matrix,colorPaint);
                full.recycle();full=null;
                LumenAdvancedRender.apply(output,advanced,cancelled::get);
            }
            check(cancelled);MediaFileOps.verifySnapshot(resolver,expected);
            ContentValues values=new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME,"LUMEN-"+UUID.randomUUID()+(png?".png":".jpg"));
            values.put(MediaStore.MediaColumns.MIME_TYPE,png?"image/png":"image/jpeg");
            values.put(MediaStore.MediaColumns.RELATIVE_PATH,DESTINATION);
            values.put(MediaStore.MediaColumns.IS_PENDING,1);
            created=resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),values);
            if(created==null||created.equals(source))throw new IOException("No independent destination");
            try(OutputStream out=resolver.openOutputStream(created,"w")){
                if(out==null)throw new IOException("No output stream");
                if(enhance){
                    LumenSuperResolution.TileReader reader=(l,t,tw,th)->{
                        check(cancelled);
                        Rect core=new Rect(l,t,l+tw,t+th);
                        Rect padded=pad(core,geometry,advanced.active?30:0);
                        Bitmap tile=renderRegion(sourceBitmap,0,0,geometry,padded,color,advanced,cancelled);
                        try{
                            int[] pixels=new int[tw*th];
                            tile.getPixels(pixels,0,tw,l-padded.left,t-padded.top,tw,th);return pixels;
                        }finally{tile.recycle();}
                    };
                    if(png){
                        try(LumenPngRows writer=new LumenPngRows(out,outputWidth,outputHeight)){
                            LumenSuperResolution.stream(context,geometry.width,geometry.height,reader,writer::write,cancelled::get,progress);
                            check(cancelled);writer.finish();
                        }
                    }else{
                        try{
                            output=LumenSuperResolution.enhanceBitmap(context,geometry.width,geometry.height,reader,cancelled::get,progress);
                            if(!output.compress(Bitmap.CompressFormat.JPEG,95,out))throw new IOException("Encode failed");
                        }catch(OutOfMemoryError e){throw new NeuralPngRequired();}
                    }
                }else if(!output.compress(png?Bitmap.CompressFormat.PNG:Bitmap.CompressFormat.JPEG,95,out))throw new IOException("Encode failed");
                out.flush();
            }
            if(output!=null){output.recycle();output=null;}
            if(full!=null){full.recycle();full=null;}
            check(cancelled);
            if(!png&&!tags.isEmpty()){
                try(ParcelFileDescriptor fd=resolver.openFileDescriptor(created,"rw")){
                    if(fd==null)throw new IOException("No EXIF destination");
                    ExifInterface exif=new ExifInterface(fd.getFileDescriptor());
                    for(Map.Entry<String,String> tag:tags.entrySet())exif.setAttribute(tag.getKey(),tag.getValue());
                    exif.setAttribute(ExifInterface.TAG_ORIENTATION,Integer.toString(ExifInterface.ORIENTATION_NORMAL));
                    exif.saveAttributes();
                }
            }
            check(cancelled);
            try(InputStream in=resolver.openInputStream(created)){
                if(in==null)throw new IOException("No verification stream");
                BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;BitmapFactory.decodeStream(in,null,opts);
                if(opts.outWidth!=outputWidth||opts.outHeight!=outputHeight||!(png?"image/png":"image/jpeg").equals(opts.outMimeType))throw new IOException("Output mismatch");
            }
            if(!png){
                try(InputStream in=resolver.openInputStream(created)){
                    if(in==null)throw new IOException("No EXIF verification");
                    ExifInterface exif=new ExifInterface(in);
                    if(exif.getAttribute("GPSLatitude")!=null||exif.getAttribute("GPSLongitude")!=null)throw new IOException("Unexpected GPS");
                    for(String tag:PhotoMetadataPolicy.TAGS){
                        String actual=exif.getAttribute(tag);
                        if(tags.containsKey(tag)){if(actual==null||actual.isEmpty())throw new IOException("Missing requested tag");}
                        else if(actual!=null&&!actual.isEmpty())throw new IOException("Unexpected source tag");
                    }
                }
            }
            check(cancelled);MediaFileOps.verifySnapshot(resolver,expected);check(cancelled);
            ContentValues ready=new ContentValues();ready.put(MediaStore.MediaColumns.IS_PENDING,0);
            attempted=true;
            try{if(resolver.update(created,ready,null,null)!=1)throw new PublicationUncertain();}
            catch(RuntimeException ex){throw new PublicationUncertain();}
            published=true;return created;
        }catch(IllegalArgumentException ex){if(tooLarge[0])throw new TooLarge();throw ex;}
        finally{
            if(full!=null&&!full.isRecycled())full.recycle();
            if(output!=null&&!output.isRecycled())output.recycle();
            if(created!=null&&!created.equals(source)&&!published&&!attempted){try{resolver.delete(created,null,null);}catch(RuntimeException ignored){}}
        }
    }
    private static Rect pad(Rect region,PhotoExportPlan plan,int halo){
        return new Rect(Math.max(0,region.left-halo),Math.max(0,region.top-halo),
            Math.min(plan.width,region.right+halo),Math.min(plan.height,region.bottom+halo));
    }
    /** Transform only this rectangle, retaining global crop/rotation and advanced edit coordinates. */
    private static Bitmap renderRegion(Bitmap source,int sourceLeft,int sourceTop,PhotoExportPlan plan,Rect region,float[] color,PhotoAdvanced.Snapshot advanced,AtomicBoolean cancelled)throws Exception{
        check(cancelled);
        Bitmap edited=Bitmap.createBitmap(region.width(),region.height(),Bitmap.Config.ARGB_8888);
        boolean ok=false;
        try{
            Matrix matrix=new Matrix();matrix.setValues(plan.matrix);
            matrix.preTranslate(sourceLeft,sourceTop);matrix.postTranslate(-region.left,-region.top);
            Paint paint=new Paint();paint.setColorFilter(new ColorMatrixColorFilter(color));
            new Canvas(edited).drawBitmap(source,matrix,paint);
            LumenAdvancedRender.applyRegion(edited,advanced,cancelled::get,plan.width,plan.height,region.left,region.top);
            check(cancelled);ok=true;return edited;
        }finally{if(!ok)edited.recycle();}
    }
    /** Read only a full-resolution center sample; don't reject a large source merely for preview. */
    static Bitmap previewRegion(ContentResolver resolver,MediaIdentity expected,int[] axes,double[] crop,float[] color,PhotoAdvanced.Snapshot advanced,AtomicBoolean cancelled)throws Exception{
        Uri source=Uri.parse(expected.uri);check(cancelled);MediaFileOps.verifySnapshot(resolver,expected);
        final PhotoExportPlan[] plans={null};final Rect[] cores={null},regions={null},sourceRects={null};
        Bitmap decoded=null,edited=null;
        try{
            decoded=ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver,source),(decoder,header,src)->{
                if(header.isAnimated())throw new IllegalArgumentException("Animated image");
                int sw=header.getSize().getWidth(),sh=header.getSize().getHeight();
                PhotoExportPlan plan=new PhotoExportPlan(sw,sh,axes,crop);plans[0]=plan;
                int w=Math.min(160,plan.width),h=Math.min(160,plan.height);
                int x=(plan.width-w)/2,y=(plan.height-h)/2;
                Rect core=new Rect(x,y,x+w,y+h);cores[0]=core;
                Rect region=pad(core,plan,advanced.active?30:0);regions[0]=region;
                Matrix m=new Matrix(),inverse=new Matrix();m.setValues(plan.matrix);
                if(!m.invert(inverse))throw new IllegalArgumentException("Invalid geometry");
                RectF bounds=new RectF(region);inverse.mapRect(bounds);
                Rect sourceRect=new Rect(Math.max(0,Math.round(bounds.left)),Math.max(0,Math.round(bounds.top)),
                    Math.min(sw,Math.round(bounds.right)),Math.min(sh,Math.round(bounds.bottom)));
                if(sourceRect.isEmpty())throw new IllegalArgumentException("Empty sample");
                sourceRects[0]=sourceRect;decoder.setCrop(sourceRect);
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB));
            });
            check(cancelled);
            Rect srcRect=sourceRects[0],region=regions[0],core=cores[0];
            if(decoded.getWidth()!=srcRect.width()||decoded.getHeight()!=srcRect.height())throw new IOException("Preview region mismatch");
            edited=renderRegion(decoded,srcRect.left,srcRect.top,plans[0],region,color,advanced,cancelled);
            check(cancelled);MediaFileOps.verifySnapshot(resolver,expected);
            Bitmap patch=Bitmap.createBitmap(edited,core.left-region.left,core.top-region.top,core.width(),core.height());
            if(patch==edited)edited=null;
            return patch;
        }finally{if(decoded!=null)decoded.recycle();if(edited!=null)edited.recycle();}
    }
    private LumenPhotoExport(){}
}
