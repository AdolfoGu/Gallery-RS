package io.galleryrs.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Build;
import ai.onnxruntime.*;
import java.io.*;
import java.nio.FloatBuffer;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Collections;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

/** Real-ESRGAN SRVGGNetCompact, CPU-only, tiled RGB inference. No interpolation fallback. */
final class LumenSuperResolution {
    static final String ASSET="models/realesr-general-x4v3.onnx";
    static final String SHA="7bc44e7f543da864a669e1840e30d82f8ae39ed213507b458415ec472e479aeb";
    static final int MAX_INPUT_PIXELS=24_000_000, MAX_SIDE=8192, TILE=64, HALO=36;
    static final class Unsupported extends IOException {}
    static final class ModelFailure extends IOException {ModelFailure(Throwable cause){super(cause);}}
    private static final java.util.concurrent.locks.ReentrantLock INFERENCE=new java.util.concurrent.locks.ReentrantLock();
    private LumenSuperResolution(){}
    static boolean supported(){
        return BuildConfig.NEURAL_MODEL_INCLUDED&&android.os.Process.is64Bit()&&Arrays.asList(Build.SUPPORTED_64_BIT_ABIS).contains("arm64-v8a");
    }
    static boolean fits(int w,int h){
        return w>0&&h>0&&(long)w*h<=MAX_INPUT_PIXELS&&w<=MAX_SIDE&&h<=MAX_SIDE;
    }
    static void check(BooleanSupplier cancelled)throws IOException{
        if(cancelled.getAsBoolean()||Thread.currentThread().isInterrupted())throw new IOException("Cancelled");
    }
    private static byte[] model(Context context)throws Exception{
        try(InputStream in=context.getAssets().open(ASSET);ByteArrayOutputStream out=new ByteArrayOutputStream(4_859_159)){
            byte[] buf=new byte[65536];int n,total=0;
            while((n=in.read(buf))!=-1){total+=n;if(total>4_859_159)throw new IOException("Model size");out.write(buf,0,n);}
            byte[] data=out.toByteArray();
            if(data.length!=4_859_159)throw new IOException("Model size");
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder hex=new StringBuilder();for(byte b:digest)hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
            if(!SHA.equals(hex.toString()))throw new IOException("Model integrity");
            return data;
        }
    }
    private static int clamp(int n,int limit){return Math.max(0,Math.min(limit-1,n));}
    private static int byteValue(float f)throws IOException{
        if(!Float.isFinite(f))throw new IOException("Invalid model output");
        return Math.round(Math.max(0f,Math.min(1f,f))*255f);
    }
    interface TileReader {int[] read(int left,int top,int width,int height)throws Exception;}
    interface RowWriter {void write(int y,int[] rows,int width,int count)throws Exception;}
    /** Small preview / optional bitmap sink. Full PNG uses streaming rows instead. */
    static Bitmap enhance(Context context,Bitmap source,BooleanSupplier cancelled,IntConsumer progress)throws Exception{
        int w=source.getWidth(),h=source.getHeight();
        return enhanceBitmap(context,w,h,(l,t,tw,th)->{
            int[] pixels=new int[tw*th];source.getPixels(pixels,0,tw,l,t,tw,th);return pixels;
        },cancelled,progress);
    }
    static Bitmap enhanceBitmap(Context context,int w,int h,TileReader reader,BooleanSupplier cancelled,IntConsumer progress)throws Exception{
        if(!fits(w,h))throw new LumenPhotoExport.TooLarge();
        // Bitmap export (JPEG) needs a contiguous output. PNG avoids that allocation.
        if((long)w*h>8_000_000L)throw new LumenPhotoExport.NeuralPngRequired();
        Bitmap result=null;boolean completed=false;
        try{
            result=Bitmap.createBitmap(w*2,h*2,Bitmap.Config.ARGB_8888);final Bitmap target=result;
            stream(context,w,h,reader,(y,rows,width,count)->target.setPixels(rows,0,width,0,y,width,count),cancelled,progress);
            completed=true;return result;
        }finally{if(!completed&&result!=null)result.recycle();}
    }
    /** Native x4 model, averaged to x2. Retain just one output stripe, never a full-size bitmap. */
    static void stream(Context context,int w,int h,TileReader reader,RowWriter writer,BooleanSupplier cancelled,IntConsumer progress)throws Exception{
        if(!supported())throw new Unsupported();
        if(!fits(w,h))throw new LumenPhotoExport.TooLarge();
        check(cancelled);
        if(!INFERENCE.tryLock())throw new ModelFailure(new IOException("Neural inference busy"));
        try{
            byte[] bytes;try{bytes=model(context);}catch(Exception e){throw new ModelFailure(e);}
            OrtEnvironment env=OrtEnvironment.getEnvironment();
            try(OrtSession.SessionOptions opts=new OrtSession.SessionOptions()){
                opts.setIntraOpNumThreads(Math.max(1,Math.min(2,Runtime.getRuntime().availableProcessors())));
                opts.setInterOpNumThreads(1);opts.setMemoryPatternOptimization(false);
                opts.setCPUArenaAllocator(false);
                try(OrtSession session=env.createSession(bytes,opts)){
                    if(!session.getInputNames().equals(Collections.singleton("input"))||!session.getOutputNames().equals(Collections.singleton("output")))throw new IOException("Model signature");
                    int total=((w+TILE-1)/TILE)*((h+TILE-1)/TILE),done=0;
                    int stride=w*2;
                    progress.accept(0);
                    for(int y=0;y<h;y+=TILE){
                        int ch=Math.min(TILE,h-y);
                        int[] stripe=new int[stride*ch*2];
                        for(int x=0;x<w;x+=TILE){
                            check(cancelled);
                            int cw=Math.min(TILE,w-x);
                            int l=Math.max(0,x-HALO),t=Math.max(0,y-HALO),r=Math.min(w,x+cw+HALO),b=Math.min(h,y+ch+HALO);
                            int tw=r-l,th=b-t,area=tw*th;
                            int[] pixels=reader.read(l,t,tw,th);
                            if(pixels==null||pixels.length!=area)throw new IOException("Tile size mismatch");
                            float[] input=new float[area*3];
                            for(int i=0;i<area;i++){
                                int p=pixels[i];
                                if((p>>>24)!=255)throw new Unsupported();
                                input[i]=((p>>>16)&255)/255f;input[area+i]=((p>>>8)&255)/255f;input[2*area+i]=(p&255)/255f;
                            }
                            try(OnnxTensor tensor=OnnxTensor.createTensor(env,FloatBuffer.wrap(input),new long[]{1,3,th,tw});
                                OrtSession.Result outputs=session.run(Collections.singletonMap("input",tensor))){
                                check(cancelled);
                                if(!(outputs.get(0) instanceof OnnxTensor))throw new IOException("Model output");
                                OnnxTensor out=(OnnxTensor)outputs.get(0);
                                int ow=tw*4,oh=th*4,plane=ow*oh;
                                if(!Arrays.equals(out.getInfo().getShape(),new long[]{1,3,oh,ow}))throw new IOException("Model output shape");
                                FloatBuffer f=out.getFloatBuffer();
                                if(f==null||f.remaining()!=plane*3)throw new IOException("Model output length");
                                for(int yy=0;yy<ch*2;yy++){
                                    check(cancelled);
                                    int sy=(y-t)*4+yy*2;
                                    for(int xx=0;xx<cw*2;xx++){
                                        int sx=(x-l)*4+xx*2,idx=sy*ow+sx;
                                        int red=average(f,idx,ow),green=average(f,plane+idx,ow),blue=average(f,2*plane+idx,ow);
                                        stripe[yy*stride+x*2+xx]=0xff000000|(red<<16)|(green<<8)|blue;
                                    }
                                }
                            }
                            progress.accept(++done*100/total);
                        }
                        check(cancelled);writer.write(y*2,stripe,stride,ch*2);
                    }
                }
            }
            check(cancelled);
        }catch(OrtException|LinkageError e){throw new ModelFailure(e);}
        finally{INFERENCE.unlock();}
    }
    private static int average(FloatBuffer f,int i,int stride)throws IOException{
        return byteValue((f.get(i)+f.get(i+1)+f.get(i+stride)+f.get(i+stride+1))*.25f);
    }
}
