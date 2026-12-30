package io.galleryrs.app;
import java.io.*;
import java.security.MessageDigest;
import java.util.function.BooleanSupplier;

/** Exact streaming SHA-256 of the bytes supplied by a provider. */
final class CleanerRules {
    static final int MAX_SELECTION=100;
    static String hash(InputStream in,long expected,BooleanSupplier cancelled)throws Exception{
        if(in==null||expected<=0)throw new IOException("Unknown size");
        MessageDigest md=MessageDigest.getInstance("SHA-256");byte[] buffer=new byte[128*1024];long total=0;
        for(;;){
            if(cancelled.getAsBoolean()||Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            int n=in.read(buffer);if(n<0)break;if(n==0)continue;
            if(n>expected-total)throw new IOException("Size changed");md.update(buffer,0,n);total+=n;
        }
        if(total!=expected||cancelled.getAsBoolean())throw new IOException("Size changed or cancelled");
        byte[] bytes=md.digest();char[] hex="0123456789abcdef".toCharArray(),out=new char[bytes.length*2];
        for(int i=0;i<bytes.length;i++){int b=bytes[i]&255;out[2*i]=hex[b>>>4];out[2*i+1]=hex[b&15];}
        return new String(out);
    }
    static boolean canSelect(int selectedTotal,int groupSize,int groupSelected){
        return selectedTotal<MAX_SELECTION&&(groupSize<2||groupSelected<groupSize-1);
    }
    /** Groups are ordered oldest catalog addition first. Never auto-select favorites.
     * If no favorite is present, retain the first member; this is not proof of originality. */
    static final class Bulk {
        final java.util.ArrayList<String> selected=new java.util.ArrayList<>();
        int eligible;
    }
    static Bulk bulk(java.util.List<? extends java.util.List<String>> groups,java.util.Set<String> favorites){
        Bulk result=new Bulk();
        for(java.util.List<String> group:groups){
            if(group.size()<2)continue;
            String keep=group.get(0);
            for(String uri:group)if(favorites.contains(uri)){keep=uri;break;}
            for(String uri:group){
                if(uri.equals(keep)||favorites.contains(uri))continue;
                if(result.eligible<Integer.MAX_VALUE)result.eligible++;
                if(result.selected.size()<MAX_SELECTION)result.selected.add(uri);
            }
        }
        return result;
    }
    static long plus(long a,long b){return b>0&&a>Long.MAX_VALUE-b?Long.MAX_VALUE:a+Math.max(0,b);}
    private CleanerRules(){}
}
