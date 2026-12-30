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
                if(!fits(header.getSize().getWidth(),header.getSize().getHeight())){tooLarge[0]=true;throw new IllegalArgumentException("Too large");}
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB));
            });
            check(cancelled);int w=full.getWidth(),h=full.getHeight();
            if(pw<=0||ph<=0||Math.abs((w/(double)h)/(pw/(double)ph)-1)>0.03)throw new IOException("Preview mismatch");
            PhotoExportPlan geometry=new PhotoExportPlan(w,h,axes,crop);
            if(enhance&&!LumenSuperResolution.fits(geometry.width,geometry.height))throw new TooLarge();
            Runtime rt=Runtime.getRuntime();
            if((long)geometry.width*geometry.height*4>Math.max(0,rt.maxMemory()-(rt.totalMemory()-rt.freeMemory())-16*MIB))throw new TooLarge();
            output=Bitmap.createBitmap(geometry.width,geometry.height,Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(output);if(!png&&!enhance)canvas.drawColor(Color.WHITE);
            Matrix matrix=new Matrix();matrix.setValues(geometry.matrix);
            Paint colorPaint=new Paint();colorPaint.setColorFilter(new ColorMatrixColorFilter(color));canvas.drawBitmap(full,matrix,colorPaint);
            full.recycle();full=null;
            LumenAdvancedRender.apply(output,advanced,cancelled::get);
            int outputWidth=geometry.width,outputHeight=geometry.height;
            if(enhance){
                Bitmap neural=LumenSuperResolution.enhance(context,output,cancelled::get,progress);
                output.recycle();output=neural;outputWidth=geometry.width*2;outputHeight=geometry.height*2;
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
                if(out==null||!output.compress(png?Bitmap.CompressFormat.PNG:Bitmap.CompressFormat.JPEG,95,out))throw new IOException("Encode failed");
                out.flush();
            }
            output.recycle();output=null;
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
    /** Render the actual edited source at original scale and infer on a representative center crop. */
    static Bitmap previewRegion(ContentResolver resolver,MediaIdentity expected,int[] axes,double[] crop,float[] color,PhotoAdvanced.Snapshot advanced,AtomicBoolean cancelled)throws Exception{
        Uri source=Uri.parse(expected.uri);check(cancelled);MediaFileOps.verifySnapshot(resolver,expected);
        Bitmap full=null,edited=null;
        try{
            full=ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver,source),(decoder,header,src)->{
                if(header.isAnimated()||!fits(header.getSize().getWidth(),header.getSize().getHeight()))throw new IllegalArgumentException("Unsupported preview");
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB));
            });
            check(cancelled);
            PhotoExportPlan plan=new PhotoExportPlan(full.getWidth(),full.getHeight(),axes,crop);
            if(!LumenSuperResolution.fits(plan.width,plan.height))throw new TooLarge();
            edited=Bitmap.createBitmap(plan.width,plan.height,Bitmap.Config.ARGB_8888);
            Matrix matrix=new Matrix();matrix.setValues(plan.matrix);
            Paint paint=new Paint();paint.setColorFilter(new ColorMatrixColorFilter(color));
            new Canvas(edited).drawBitmap(full,matrix,paint);full.recycle();full=null;
            LumenAdvancedRender.apply(edited,advanced,cancelled::get);
            check(cancelled);MediaFileOps.verifySnapshot(resolver,expected);
            int w=Math.min(160,plan.width),h=Math.min(160,plan.height);
            Bitmap patch=Bitmap.createBitmap(edited,(plan.width-w)/2,(plan.height-h)/2,w,h);
            if(patch==edited)edited=null;
            return patch;
        }finally{if(full!=null)full.recycle();if(edited!=null)edited.recycle();}
    }
    private LumenPhotoExport(){}
}
