package io.galleryrs.app;

import java.io.*;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

/** Sequential opaque RGB PNG writer. No full output bitmap or unbounded IDAT buffer. */
final class LumenPngRows implements AutoCloseable {
    private final DataOutputStream out;
    private final Deflater deflater=new Deflater(3);
    private final Chunks chunks;
    private final DeflaterOutputStream compressed;
    private final byte[] row;
    private final int width,height;
    private int next;
    private boolean finished,closed;
    LumenPngRows(OutputStream stream,int width,int height)throws IOException{
        if(width<=0||height<=0||width>16384||height>16384)throw new IOException("Invalid PNG size");
        this.width=width;this.height=height;row=new byte[1+3*width];out=new DataOutputStream(stream);
        chunks=new Chunks(out);compressed=new DeflaterOutputStream(chunks,deflater,32768);
        try{
            out.write(new byte[]{(byte)137,80,78,71,13,10,26,10});
            ByteArrayOutputStream header=new ByteArrayOutputStream(13);
            DataOutputStream h=new DataOutputStream(header);h.writeInt(width);h.writeInt(height);
            h.writeByte(8);h.writeByte(2);h.writeByte(0);h.writeByte(0);h.writeByte(0);
            chunk(out,"IHDR",header.toByteArray(),13);
            chunk(out,"sRGB",new byte[]{0},1);
        }catch(IOException|RuntimeException e){deflater.end();throw e;}
    }
    void write(int y,int[] stripe,int stride,int count)throws IOException{
        if(closed||finished||y!=next||stride!=width||count<=0||count>height-next||stripe.length!=(long)stride*count)throw new IOException("Invalid PNG rows");
        for(int i=0;i<count;i++){
            row[0]=1;int pr=0,pg=0,pb=0;
            for(int x=0;x<width;x++){
                int p=stripe[i*width+x],r=(p>>>16)&255,g=(p>>>8)&255,b=p&255,j=1+x*3;
                row[j]=(byte)(r-pr);row[j+1]=(byte)(g-pg);row[j+2]=(byte)(b-pb);pr=r;pg=g;pb=b;
            }
            compressed.write(row);next++;
        }
    }
    void finish()throws IOException{
        if(closed||finished||next!=height)throw new IOException("Incomplete PNG");
        compressed.finish();chunks.emit();chunk(out,"IEND",new byte[0],0);out.flush();finished=true;
    }
    @Override public void close(){if(!closed){closed=true;deflater.end();}}
    private static void chunk(DataOutputStream out,String name,byte[] data,int len)throws IOException{
        byte[] type=name.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        CRC32 crc=new CRC32();crc.update(type);crc.update(data,0,len);
        out.writeInt(len);out.write(type);out.write(data,0,len);out.writeInt((int)crc.getValue());
    }
    private static final class Chunks extends OutputStream{
        final DataOutputStream out;final byte[] buffer=new byte[65536];int size;
        Chunks(DataOutputStream out){this.out=out;}
        void emit()throws IOException{if(size>0){chunk(out,"IDAT",buffer,size);size=0;}}
        @Override public void write(int b)throws IOException{if(size==buffer.length)emit();buffer[size++]=(byte)b;}
        @Override public void write(byte[] b,int off,int len)throws IOException{
            while(len>0){int n=Math.min(len,buffer.length-size);System.arraycopy(b,off,buffer,size,n);size+=n;off+=n;len-=n;if(size==buffer.length)emit();}
        }
    }
}
