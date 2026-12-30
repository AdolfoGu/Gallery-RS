package io.galleryrs.app;
import java.io.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.util.Random;
import java.util.zip.CRC32;

final class LumenPngRowsTest {
    private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static void roundtrip(int w,int h,int stripeRows)throws Exception{
        int[] expected=new int[w*h];Random random=new Random(42);
        for(int i=0;i<expected.length;i++)expected[i]=0xff000000|random.nextInt(1<<24);
        ByteArrayOutputStream output=new ByteArrayOutputStream();
        try(LumenPngRows writer=new LumenPngRows(output,w,h)){
            for(int y=0;y<h;y+=stripeRows){
                int count=Math.min(stripeRows,h-y);
                writer.write(y,java.util.Arrays.copyOfRange(expected,y*w,(y+count)*w),w,count);
            }
            writer.finish();
        }
        byte[] png=output.toByteArray();BufferedImage decoded=ImageIO.read(new ByteArrayInputStream(png));
        require(decoded!=null&&decoded.getWidth()==w&&decoded.getHeight()==h,"PNG dimensions");
        require(java.util.Arrays.equals(expected,decoded.getRGB(0,0,w,h,null,0,w)),"PNG pixel integrity");
        int idat=0;boolean ended=false;
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(png))){
            in.readLong();
            while(in.available()>0){
                int n=in.readInt();byte[] type=in.readNBytes(4),data=in.readNBytes(n);int expectedCrc=in.readInt();
                CRC32 crc=new CRC32();crc.update(type);crc.update(data);require((int)crc.getValue()==expectedCrc,"chunk CRC");
                String name=new String(type,java.nio.charset.StandardCharsets.US_ASCII);
                if(name.equals("IDAT"))idat++;if(name.equals("IEND"))ended=true;
            }
        }
        require(idat>0&&ended,"PNG complete");if(w*h>100000)require(idat>1,"bounded chunks");
    }
    public static void main(String[] args)throws Exception{
        roundtrip(1,1,1);roundtrip(19,17,4);roundtrip(1025,259,128);
        try(LumenPngRows writer=new LumenPngRows(new ByteArrayOutputStream(),2,2)){
            try{writer.write(1,new int[2],2,1);throw new AssertionError("out of order accepted");}catch(IOException expected){}
            writer.write(0,new int[2],2,1);
            try{writer.finish();throw new AssertionError("partial PNG accepted");}catch(IOException expected){}
        }
        // Demonstrate bounded encoding of a 48MP output without allocating a 48MP bitmap.
        try(LumenPngRows writer=new LumenPngRows(OutputStream.nullOutputStream(),8000,6000)){
            for(int y=0;y<6000;y+=128){int n=Math.min(128,6000-y);writer.write(y,new int[8000*n],8000,n);}
            writer.finish();
        }
        System.out.println("LumenPngRows: round trips, chunk CRC, invalid rows and 48MP streaming passed");
    }
}
