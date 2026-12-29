package io.galleryrs.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.OpenableColumns;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.JSONObject;
import java.io.*;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.*;
import java.util.function.BooleanSupplier;
import javax.crypto.*;
import javax.crypto.spec.*;

/** Versioned private encrypted records. No plaintext files, MediaStore entries or exported providers. */
final class VaultStore {
    static final int LIMIT=24*1024*1024, MAX_BATCH=20;
    private static final int ITER=600000;
    private static final String DEVICE="lumen.vault.device.v1", BIO="lumen.vault.auth.v1";
    private static final SecureRandom RANDOM=new SecureRandom();
    private final Context context;
    private final SharedPreferences prefs;
    private final File dir;
    VaultStore(Context context){
        this.context=context.getApplicationContext();
        prefs=context.getSharedPreferences("lumen_vault_v1",Context.MODE_PRIVATE);
        dir=new File(context.getNoBackupFilesDir(),"lumen-vault-v1");
    }
    boolean configured(){return prefs.contains("pin_wrap");}
    boolean bioConfigured(){return prefs.contains("bio_wrap");}
    boolean hasRecords(){String[] names=dir.list((d,n)->n.endsWith(".vlt"));return names!=null&&names.length>0;}
    static byte[] random(int count){byte[] b=new byte[count];RANDOM.nextBytes(b);return b;}
    static void wipe(byte[] b){if(b!=null)Arrays.fill(b,(byte)0);}
    static boolean validPin(char[] pin){if(pin.length<6||pin.length>12)return false;for(char c:pin)if(c<'0'||c>'9')return false;return true;}
    private static String b64(byte[] b){return Base64.encodeToString(b,Base64.NO_WRAP);}
    private static byte[] un64(String s){return Base64.decode(s,Base64.NO_WRAP);}
    private SecretKey keystoreKey(String alias,boolean create,boolean auth)throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(ks.containsAlias(alias))return (SecretKey)ks.getKey(alias,null);
        if(!create)throw new IOException("Clave del dispositivo no disponible");
        KeyGenParameterSpec.Builder spec=new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256);
        if(auth){
            if(Build.VERSION.SDK_INT<30)throw new IOException("Requiere Android 11");
            spec.setUserAuthenticationRequired(true).setUserAuthenticationParameters(0,KeyProperties.AUTH_BIOMETRIC_STRONG|KeyProperties.AUTH_DEVICE_CREDENTIAL);
        }
        KeyGenerator generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        generator.init(spec.build());return generator.generateKey();
    }
    private static Cipher cipher(int mode,SecretKey key,byte[] iv)throws Exception{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        if(mode==Cipher.ENCRYPT_MODE)c.init(mode,key);
        else c.init(mode,key,new GCMParameterSpec(128,iv));
        return c;
    }
    private static byte[] aad(String label){return ("GalleryRS:vault:v1:"+label).getBytes(java.nio.charset.StandardCharsets.UTF_8);}
    private static byte[] pack(Cipher c,byte[] plain,String label)throws Exception{
        c.updateAAD(aad(label));byte[] body=c.doFinal(plain),iv=c.getIV();
        if(iv.length!=12)throw new IOException("IV no compatible");
        byte[] out=new byte[12+body.length];System.arraycopy(iv,0,out,0,12);System.arraycopy(body,0,out,12,body.length);return out;
    }
    private static byte[] unpack(SecretKey key,byte[] value,String label)throws Exception{
        if(value.length<28)throw new IOException("Registro inválido");
        Cipher c=cipher(Cipher.DECRYPT_MODE,key,Arrays.copyOf(value,12));c.updateAAD(aad(label));return c.doFinal(value,12,value.length-12);
    }
    private static byte[] derive(char[] pin,byte[] salt)throws Exception{
        PBEKeySpec spec=new PBEKeySpec(pin,salt,ITER,256);
        try{return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}
        finally{spec.clearPassword();}
    }
    synchronized byte[] setup(char[] pin)throws Exception{
        if(configured()||hasRecords()||!validPin(pin))throw new IOException("No se puede crear otra bóveda");
        byte[] master=random(32),salt=random(16),derived=derive(pin,salt);
        boolean ok=false;
        try{
            byte[] inner=pack(cipher(Cipher.ENCRYPT_MODE,new SecretKeySpec(derived,"AES"),null),master,"pin");
            byte[] outer=pack(cipher(Cipher.ENCRYPT_MODE,keystoreKey(DEVICE,true,false),null),inner,"device");
            if(!prefs.edit().putString("salt",b64(salt)).putString("pin_wrap",b64(outer)).putInt("attempts",0).putLong("until",0).commit())throw new IOException("No se guardó la configuración");
            ok=true;return master;
        }finally{wipe(derived);if(!ok)wipe(master);}
    }
    long waitMillis(){return Math.max(0L,prefs.getLong("until",0)-System.currentTimeMillis());}
    synchronized byte[] unlock(char[] pin)throws Exception{
        if(!configured()||!validPin(pin)||waitMillis()>0)throw new IOException("PIN no disponible o espera activa");
        int attempts=prefs.getInt("attempts",0)+1;
        long delay=attempts<5?0:Math.min(300000L,30000L*(attempts-4));
        if(!prefs.edit().putInt("attempts",Math.min(100,attempts)).putLong("until",System.currentTimeMillis()+delay).commit())throw new IOException("No se guardó el contador");
        byte[] derived=null,inner=null;
        try{
            inner=unpack(keystoreKey(DEVICE,false,false),un64(prefs.getString("pin_wrap","")),"device");
            derived=derive(pin,un64(prefs.getString("salt","")));
            byte[] key=unpack(new SecretKeySpec(derived,"AES"),inner,"pin");
            if(key.length!=32){wipe(key);throw new IOException("Clave inválida");}
            prefs.edit().putInt("attempts",0).putLong("until",0).commit();
            return key;
        }finally{wipe(derived);wipe(inner);}
    }
    Cipher biometricEnrollCipher()throws Exception{
        if(Build.VERSION.SDK_INT<30)throw new IOException("No disponible");
        // The PIN-authorized enrollment may replace an invalidated authentication key.
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        prefs.edit().remove("bio_wrap").commit();
        if(ks.containsAlias(BIO))ks.deleteEntry(BIO);
        return cipher(Cipher.ENCRYPT_MODE,keystoreKey(BIO,true,true),null);
    }
    void saveBiometric(Cipher c,byte[] master)throws Exception{
        if(!prefs.edit().putString("bio_wrap",b64(pack(c,master,"biometric"))).commit())throw new IOException("No se guardó el acceso");
    }
    Cipher biometricUnlockCipher()throws Exception{
        byte[] stored=un64(prefs.getString("bio_wrap",""));
        if(stored.length<28)throw new IOException("No configurado");
        // Do not submit any cryptographic data until BiometricPrompt authorizes this operation.
        return cipher(Cipher.DECRYPT_MODE,keystoreKey(BIO,false,true),Arrays.copyOf(stored,12));
    }
    byte[] finishBiometric(Cipher c)throws Exception{
        byte[] stored=un64(prefs.getString("bio_wrap",""));
        c.updateAAD(aad("biometric"));
        byte[] master=c.doFinal(stored,12,stored.length-12);
        if(master.length!=32){wipe(master);throw new IOException("Clave inválida");}return master;
    }
    static final class Entry {
        final String id,name,mime;final long size;
        Entry(String id,String name,String mime,long size){this.id=id;this.name=name;this.mime=mime;this.size=size;}
    }
    private static byte[] readLimited(InputStream in,int max,BooleanSupplier allowed)throws Exception{
        class WipeableBuffer extends ByteArrayOutputStream { void erase(){VaultStore.wipe(buf);reset();} }
        WipeableBuffer out=new WipeableBuffer();byte[] buffer=new byte[65536];
        try{
            int n,total=0;while((n=in.read(buffer))!=-1){
                if(!allowed.getAsBoolean()||Thread.currentThread().isInterrupted())throw new IOException("Cancelado");
                if(n==0)continue;if(n>max-total)throw new IOException("Archivo supera 24 MiB");
                out.write(buffer,0,n);total+=n;
            }
            return out.toByteArray();
        }finally{wipe(buffer);out.erase();}
    }
    private static byte[] readPart(DataInputStream in,int max)throws IOException{
        int length=in.readInt();if(length<28||length>max)throw new IOException("Registro inválido");
        byte[] b=new byte[length];in.readFully(b);return b;
    }
    private File file(String id)throws IOException{
        if(!id.matches("[0-9a-f-]{36}"))throw new IOException("Identificador inválido");
        return new File(dir,id+".vlt");
    }
    private Entry metadata(String id,byte[] encrypted,byte[] key)throws Exception{
        byte[] plain=unpack(new SecretKeySpec(key,"AES"),encrypted,id+":meta");
        try{
            JSONObject o=new JSONObject(new String(plain,java.nio.charset.StandardCharsets.UTF_8));
            return new Entry(id,o.getString("name"),o.getString("mime"),o.getLong("size"));
        }finally{wipe(plain);}
    }
    List<Entry> entries(byte[] key)throws Exception{
        ArrayList<Entry> result=new ArrayList<>();
        File[] files=dir.listFiles((d,n)->n.endsWith(".vlt"));if(files==null)return result;
        for(File f:files){
            String id=f.getName().substring(0,f.getName().length()-4);
            try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(file(id))))){
                if(in.readInt()!=0x4c565431)throw new IOException("Versión inválida");
                result.add(metadata(id,readPart(in,65536),key));
            }
        }
        result.sort(Comparator.comparing(e->e.name,String.CASE_INSENSITIVE_ORDER));return result;
    }
    byte[] read(Entry entry,byte[] key)throws Exception{
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(file(entry.id))))){
            if(in.readInt()!=0x4c565431)throw new IOException("Versión inválida");
            Entry actual=metadata(entry.id,readPart(in,65536),key);
            byte[] encrypted=readPart(in,LIMIT+28);
            if(in.read()!=-1)throw new IOException("Registro inválido");
            byte[] plain=unpack(new SecretKeySpec(key,"AES"),encrypted,entry.id+":data");
            if(plain.length!=actual.size||!actual.mime.equals(entry.mime)){wipe(plain);throw new IOException("Integridad inválida");}
            return plain;
        }
    }
    void importCopy(Uri uri,byte[] key,BooleanSupplier allowed)throws Exception{
        if(!allowed.getAsBoolean()||!"content".equals(uri.getScheme())||!"media".equals(uri.getAuthority()))throw new IOException("Origen inválido");
        String mime=context.getContentResolver().getType(uri);
        if(mime==null||!(mime.startsWith("image/")||mime.startsWith("video/")))throw new IOException("Formato no compatible");
        String name="Archivo";
        try(Cursor c=context.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE},null,null,null)){
            if(c==null||!c.moveToFirst())throw new IOException("Archivo no disponible");
            if(!c.isNull(0))name=c.getString(0);if(!c.isNull(1)&&c.getLong(1)>LIMIT)throw new IOException("Archivo supera 24 MiB");
        }
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("No se pudo crear almacenamiento privado");
        byte[] plain=null,meta=null,verified=null;
        String id=UUID.randomUUID().toString();File tmp=new File(dir,id+".tmp"),target=file(id);
        try{
            try(InputStream in=context.getContentResolver().openInputStream(uri)){
                if(in==null)throw new IOException("Archivo no disponible");plain=readLimited(in,LIMIT,allowed);
            }
            if(plain.length==0)throw new IOException("Archivo vacío");
            JSONObject o=new JSONObject();o.put("name",name);o.put("mime",mime);o.put("size",plain.length);
            meta=o.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            byte[] header=pack(cipher(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"),null),meta,id+":meta");
            byte[] body=pack(cipher(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"),null),plain,id+":data");
            try(FileOutputStream fos=new FileOutputStream(tmp);DataOutputStream out=new DataOutputStream(new BufferedOutputStream(fos))){
                out.writeInt(0x4c565431);out.writeInt(header.length);out.write(header);out.writeInt(body.length);out.write(body);out.flush();fos.getFD().sync();
            }
            try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(tmp)))){
                if(in.readInt()!=0x4c565431)throw new IOException("Versión inválida");
                Entry actual=metadata(id,readPart(in,65536),key);
                verified=unpack(new SecretKeySpec(key,"AES"),readPart(in,LIMIT+28),id+":data");
                if(in.read()!=-1||actual.size!=plain.length||!actual.name.equals(name)||!actual.mime.equals(mime)||!java.security.MessageDigest.isEqual(plain,verified))throw new IOException("Verificación fallida");
            }
            if(!allowed.getAsBoolean()||target.exists()||!tmp.renameTo(target))throw new IOException("No se pudo publicar la copia");
        }finally{wipe(plain);wipe(meta);wipe(verified);if(tmp.exists())tmp.delete();}
    }
}
