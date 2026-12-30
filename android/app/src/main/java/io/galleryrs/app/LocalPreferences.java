package io.galleryrs.app;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.ContentResolver;
import android.net.Uri;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.util.*;

final class LocalPreferences {
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("lumen_ui",Context.MODE_PRIVATE);}
    static Map<String,Object> read(Context c){
        Map<String,Object> defaults=LocalPreferenceRules.defaults(),out=new LinkedHashMap<>();
        Map<String,?> existing=prefs(c).getAll();
        for(String key:LocalPreferenceRules.KEYS)out.put(key,existing.containsKey(key)?existing.get(key):defaults.get(key));
        if(!existing.containsKey("vault_density"))out.put("vault_density",out.get("timeline_density"));
        try{return LocalPreferenceRules.normalize(out);}catch(IllegalArgumentException e){return LocalPreferenceRules.normalize(defaults);}
    }
    static boolean save(Context c,Map<String,?> values){
        Map<String,Object> valid=LocalPreferenceRules.normalize(values);SharedPreferences.Editor e=prefs(c).edit();
        for(Map.Entry<String,Object> v:valid.entrySet()){
            Object x=v.getValue();if(x instanceof String)e.putString(v.getKey(),(String)x);
            else if(x instanceof Integer)e.putInt(v.getKey(),(Integer)x);else e.putBoolean(v.getKey(),(Boolean)x);
        }
        return e.commit();
    }
    static void write(ContentResolver resolver,Uri uri,Map<String,?> values)throws Exception{
        if(!"content".equals(uri.getScheme()))throw new IOException("Unsupported URI");
        JSONObject root=new JSONObject();root.put("format","gallery-rs-preferences");root.put("version",LocalPreferenceRules.SCHEMA);root.put("preferences",new JSONObject(LocalPreferenceRules.normalize(values)));
        byte[] bytes=root.toString(2).getBytes(StandardCharsets.UTF_8);
        try(OutputStream out=resolver.openOutputStream(uri,"wt")){if(out==null)throw new IOException("No output");out.write(bytes);out.flush();}
    }
    static Map<String,Object> load(ContentResolver resolver,Uri uri)throws Exception{
        if(!"content".equals(uri.getScheme()))throw new IOException("Unsupported URI");
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] buffer=new byte[4096];
        try(InputStream in=resolver.openInputStream(uri)){
            if(in==null)throw new IOException("No input");for(int n;(n=in.read(buffer))!=-1;){
                if(Thread.currentThread().isInterrupted()||n>LocalPreferenceRules.MAX_BYTES-bytes.size())throw new IOException("Too large or cancelled");
                bytes.write(buffer,0,n);
            }
        }
        String json=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes.toByteArray())).toString();
        // Streaming, strict reader; no recursive parsing, unknown/duplicate fields or coercion.
        try(android.util.JsonReader reader=new android.util.JsonReader(new StringReader(json))){
            reader.setLenient(false);Set<String> rootKeys=new HashSet<>();Map<String,Object> map=null;
            String format=null;Integer version=null;
            reader.beginObject();
            while(reader.hasNext()){
                String key=reader.nextName();if(!rootKeys.add(key))throw new IOException("Duplicate field");
                switch(key){
                    case "format":
                        require(reader,android.util.JsonToken.STRING);format=reader.nextString();break;
                    case "version":
                        version=integer(reader);break;
                    case "preferences":
                        map=new LinkedHashMap<>();reader.beginObject();
                        while(reader.hasNext()){
                            String name=reader.nextName();
                            if(!Arrays.asList(LocalPreferenceRules.KEYS).contains(name)||map.containsKey(name))throw new IOException("Invalid preference key");
                            switch(name){
                                case "timeline_density":case "vault_density":map.put(name,integer(reader));break;
                                case "featured_photo":require(reader,android.util.JsonToken.BOOLEAN);map.put(name,reader.nextBoolean());break;
                                default:require(reader,android.util.JsonToken.STRING);map.put(name,reader.nextString());
                            }
                        }
                        reader.endObject();break;
                    default:throw new IOException("Unknown field");
                }
            }
            reader.endObject();require(reader,android.util.JsonToken.END_DOCUMENT);
            if(rootKeys.size()!=3||!"gallery-rs-preferences".equals(format)||!Integer.valueOf(LocalPreferenceRules.SCHEMA).equals(version)||map==null)throw new IOException("Unsupported format");
            return LocalPreferenceRules.normalize(map);
        }
    }
    private static void require(android.util.JsonReader reader,android.util.JsonToken token)throws IOException{if(reader.peek()!=token)throw new IOException("Unexpected JSON type");}
    private static int integer(android.util.JsonReader reader)throws IOException{
        require(reader,android.util.JsonToken.NUMBER);String value=reader.nextString();
        if(!value.matches("-?(0|[1-9][0-9]*)"))throw new IOException("Expected integer");
        try{return Integer.parseInt(value);}catch(NumberFormatException e){throw new IOException("Integer out of range",e);}
    }
    private LocalPreferences(){}
}
