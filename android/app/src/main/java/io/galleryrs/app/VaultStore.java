package io.galleryrs.app;

import android.content.Context;
import android.content.ContentValues;
import android.provider.MediaStore;
import java.security.MessageDigest;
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

/** App-private media, no exported provider. Legacy encrypted records remain readable. */
final class VaultStore {
    static final int LIMIT=24*1024*1024, MAX_BATCH=20;
    private static final int ITER=600000;
    private static final String DEVICE="lumen.vault.device.v1", BIO="lumen.vault.auth.v1";
    private static final SecureRandom RANDOM=new SecureRandom();
    // AtomicFile readers and writers must not overlap, including another Activity instance.
    private static final Object RECORD_IO=new Object();
    private static final long THUMB_DISK_LIMIT=48L*1024*1024;
    private static final int THUMB_MAX_BYTES=512*1024, THUMB_MAX_FILES=1200;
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
    boolean hasRecords(){String[] names=dir.list((d,n)->n.endsWith(".vlt")||n.endsWith(".private")||n.endsWith(".retired")||n.endsWith(".staging")||n.endsWith(".vlt.bak")||n.endsWith(".vlt.new"));return names==null?dir.exists():names.length>0;}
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
            // Durable reset; fail closed if the counter could not be persisted.
            if(!prefs.edit().putInt("attempts",0).putLong("until",0).commit()){wipe(key);throw new IOException("No se guardó el contador");}
            return key;
        }finally{wipe(derived);wipe(inner);}
    }
    Cipher biometricEnrollCipher()throws Exception{
        if(Build.VERSION.SDK_INT<30)throw new IOException("No disponible");
        // The PIN-authorized enrollment may replace an invalidated authentication key.
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        // Do not replace the authentication key if the old wrapping state could not be persisted.
        if(!prefs.edit().remove("bio_wrap").commit())throw new IOException("No se guardó el acceso");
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
        final String id,name,mime;final long size,addedAt;final boolean privateFile;
        Entry(String id,String name,String mime,long size){this(id,name,mime,size,false);}
        Entry(String id,String name,String mime,long size,boolean privateFile){this(id,name,mime,size,privateFile,0L);}
        Entry(String id,String name,String mime,long size,boolean privateFile,long addedAt){this.id=id;this.name=name;this.mime=mime;this.size=size;this.privateFile=privateFile;this.addedAt=addedAt;}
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
        synchronized(RECORD_IO){return entriesLocked(key);}
    }
    private List<Entry> entriesLocked(byte[] key)throws Exception{
        requireKey(key);
        ArrayList<Entry> result=new ArrayList<>();
        recoverInterruptedRetirements();
        File[] files=dir.listFiles((d,n)->n.endsWith(".vlt")||n.endsWith(".private"));if(files==null)return result;
        for(File f:files){
            if(f.getName().endsWith(".private")){
                result.add(privateMetadata(f.getName().substring(0,f.getName().length()-8)));
                continue;
            }
            String id=f.getName().substring(0,f.getName().length()-4);
            try(DataInputStream in=new DataInputStream(new BufferedInputStream(new android.util.AtomicFile(file(id)).openRead()))){
                if(in.readInt()!=0x4c565431)throw new IOException("Versión inválida");
                Entry e=metadata(id,readPart(in,65536),key);
                result.add(new Entry(e.id,e.name,e.mime,e.size,false,f.lastModified()));
            }
        }
        result.sort(Comparator.comparing(e->e.name,String.CASE_INSENSITIVE_ORDER));return result;
    }
    byte[] read(Entry entry,byte[] key)throws Exception{
        synchronized(RECORD_IO){return readLocked(entry,key);}
    }
    private byte[] readLocked(Entry entry,byte[] key)throws Exception{
        requireKey(key);
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new android.util.AtomicFile(file(entry.id)).openRead()))){
            if(in.readInt()!=0x4c565431)throw new IOException("Versión inválida");
            Entry actual=metadata(entry.id,readPart(in,65536),key);
            byte[] encrypted=readPart(in,LIMIT+28);
            if(in.read()!=-1)throw new IOException("Registro inválido");
            byte[] plain=unpack(new SecretKeySpec(key,"AES"),encrypted,entry.id+":data");
            if(plain.length!=actual.size||!actual.mime.equals(entry.mime)){wipe(plain);throw new IOException("Integridad inválida");}
            return plain;
        }
    }
    private static void requireActive(BooleanSupplier allowed)throws IOException{
        if(Thread.currentThread().isInterrupted()||!allowed.getAsBoolean())throw new IOException("Operación cancelada");
    }
    private static void requireKey(byte[] key)throws IOException{
        if(key==null||key.length!=32)throw new IOException("Bóveda bloqueada");
    }
    private File record(String id)throws IOException{
        if(!id.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))throw new IOException("Identificador inválido");
        return new File(dir,id+".private");
    }
    private JSONObject privateInfo(String id)throws Exception{
        synchronized(RECORD_IO){return privateInfoLocked(id);}
    }
    private JSONObject privateInfoLocked(String id)throws Exception{
        File meta=new File(record(id),"meta.json");
        if(meta.length()>65536)throw new IOException("Registro inválido");
        try(InputStream in=new android.util.AtomicFile(meta).openRead()){
            byte[] b=readLimited(in,65536,()->true);
            try{return new JSONObject(new String(b,java.nio.charset.StandardCharsets.UTF_8));}
            finally{wipe(b);}
        }
    }
    private Entry privateMetadata(String id)throws Exception{
        JSONObject o=privateInfo(id);
        String mime=o.getString("mime");long size=o.getLong("size");
        File data=new File(record(id),"media");
        if(size<=0||!data.isFile()||data.length()!=size||!(mime.startsWith("image/")||mime.startsWith("video/")))throw new IOException("Archivo privado inválido");
        return new Entry(id,o.getString("name"),mime,size,true,data.lastModified());
    }
    File privateMedia(Entry entry,byte[] key)throws Exception{
        requireKey(key);
        if(!entry.privateFile)throw new IOException("Formato anterior");
        Entry current=privateMetadata(entry.id);
        if(current.size!=entry.size||!current.mime.equals(entry.mime)||!current.name.equals(entry.name))throw new IOException("Archivo cambió");
        return new File(record(entry.id),"media");
    }
    private static long stream(InputStream in,OutputStream out,MessageDigest hash,BooleanSupplier allowed)throws Exception{
        if(in==null)throw new IOException("No se pudo abrir el archivo");
        byte[] buffer=new byte[128*1024];long total=0;
        try{
            int n;while((n=in.read(buffer))!=-1){
                requireActive(allowed);if(n==0)continue;
                if(out!=null)out.write(buffer,0,n);hash.update(buffer,0,n);total+=n;
            }
            requireActive(allowed);return total;
        }finally{wipe(buffer);}
    }
    private static void syncDirectory(File folder)throws IOException{
        java.io.FileDescriptor fd=null;
        try{
            // O_DIRECTORY is not part of Android's public SDK. Check the opened descriptor instead.
            fd=android.system.Os.open(folder.getAbsolutePath(),android.system.OsConstants.O_RDONLY,0);
            if(!android.system.OsConstants.S_ISDIR(android.system.Os.fstat(fd).st_mode))throw new IOException("La ruta privada no es un directorio");
            android.system.Os.fsync(fd);
        }catch(android.system.ErrnoException e){throw new IOException("No se pudo confirmar la persistencia de la copia privada",e);}
        finally{if(fd!=null)try{android.system.Os.close(fd);}catch(android.system.ErrnoException ignored){}}
    }
    void importCopy(Uri uri,byte[] key,BooleanSupplier allowed)throws Exception{importRecord(uri,key,false,allowed);}
    Entry importRecord(Uri uri,byte[] key,boolean original,BooleanSupplier allowed)throws Exception{
        requireKey(key);requireActive(allowed);
        if(!"content".equals(uri.getScheme())||!"media".equals(uri.getAuthority()))throw new IOException("Origen inválido");
        Uri readable=original?MediaStore.setRequireOriginal(uri):uri;
        String mime=context.getContentResolver().getType(uri);
        if(mime==null||!(mime.startsWith("image/")||mime.startsWith("video/")))throw new IOException("Formato no compatible");
        String name="Archivo";long expected=-1;
        try(Cursor c=context.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE},null,null,null)){
            if(c==null||!c.moveToFirst())throw new IOException("Archivo no disponible");
            if(!c.isNull(0))name=c.getString(0);if(!c.isNull(1))expected=c.getLong(1);
        }
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("No se pudo crear almacenamiento privado");
        if(expected>0&&expected>dir.getUsableSpace())throw new IOException("Espacio insuficiente");
        String id=UUID.randomUUID().toString();File tmp=new File(dir,id+".staging"),target=record(id);
        if(!tmp.mkdir())throw new IOException("No se pudo preparar la copia");
        File data=new File(tmp,"media"),meta=new File(tmp,"meta.json");
        try{
            MessageDigest digest=MessageDigest.getInstance("SHA-256");long size;
            try(InputStream in=context.getContentResolver().openInputStream(readable);FileOutputStream out=new FileOutputStream(data)){
                size=stream(in,out,digest,allowed);out.flush();out.getFD().sync();
            }
            if(size<=0||(original&&expected>=0&&expected!=size))throw new IOException("El tamaño del original no coincide");
            byte[] sourceHash=digest.digest();MessageDigest check=MessageDigest.getInstance("SHA-256");
            try(InputStream in=new FileInputStream(data)){
                if(stream(in,null,check,allowed)!=size||!MessageDigest.isEqual(sourceHash,check.digest()))throw new IOException("Verificación fallida");
            }
            JSONObject o=new JSONObject();o.put("name",name);o.put("mime",mime);o.put("size",size);o.put("sha256",b64(sourceHash));
            try(FileOutputStream out=new FileOutputStream(meta)){out.write(o.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));out.flush();out.getFD().sync();}
            requireActive(allowed);syncDirectory(tmp);
            synchronized(RECORD_IO){
                requireActive(allowed);
                if(target.exists()||!tmp.renameTo(target))throw new IOException("No se pudo publicar la copia");
                syncDirectory(dir);syncDirectory(dir.getParentFile());
                return privateMetadata(id);
            }
        }finally{
            // Only staging data belonging to this attempted import. Never remove source or committed records.
            if(tmp.exists()){data.delete();meta.delete();tmp.delete();}
        }
    }
    void verifyOriginal(Uri uri,Entry entry,byte[] key,BooleanSupplier allowed)throws Exception{
        requireActive(allowed);File media=privateMedia(entry,key);
        byte[] expected=un64(privateInfo(entry.id).getString("sha256"));
        MessageDigest privateHash=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(media)){
            if(stream(in,null,privateHash,allowed)!=entry.size||!MessageDigest.isEqual(expected,privateHash.digest()))throw new IOException("La copia privada no coincide");
        }
        MessageDigest originalHash=MessageDigest.getInstance("SHA-256");
        try(InputStream in=context.getContentResolver().openInputStream(MediaStore.setRequireOriginal(uri))){
            if(stream(in,null,originalHash,allowed)!=entry.size||!MessageDigest.isEqual(expected,originalHash.digest()))throw new IOException("El original cambió. No se retirará.");
        }
    }
    List<String> recoveryDestinations(Entry entry,BooleanSupplier allowed)throws Exception{
        TreeSet<String> paths=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        Uri[] collections={MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)};
        for(Uri collection:collections){
            requireActive(allowed);
            try(Cursor c=context.getContentResolver().query(collection,new String[]{MediaStore.MediaColumns.RELATIVE_PATH},null,null,null)){
                if(c!=null)while(c.moveToNext()){
                    requireActive(allowed);String path=c.getString(0);
                    if(MediaFileOps.compatiblePath(path,entry.mime))paths.add(path);
                }
            }catch(SecurityException ignored){/* Only show accessible destinations. */}
        }
        return new ArrayList<>(paths);
    }
    private void recoverInterruptedRetirements()throws IOException{
        File[] retired=dir.listFiles((d,n)->n.endsWith(".retired"));
        if(retired==null)return;
        for(File pending:retired){
            String id=pending.getName().substring(0,pending.getName().length()-8);
            if(pending.isDirectory()){
                File data=new File(pending,"media"),meta=new File(pending,"meta.json");
                // If the private payload still exists, restore it instead of deleting it.
                if(data.isFile()&&meta.isFile()){
                    File original=record(id);
                    if(original.exists()||!pending.renameTo(original))throw new IOException("No se pudo recuperar un movimiento interrumpido");
                }else if(data.exists())throw new IOException("Registro privado interrumpido; se conserva su contenido");
                else{new android.util.AtomicFile(meta).delete();pending.delete();}
            }else if(pending.isFile()){
                File original=file(id);
                if(original.exists()||!pending.renameTo(original))throw new IOException("No se pudo recuperar un movimiento interrumpido");
            }
        }
    }
    // Cache only encrypted, disposable previews. Never cache original media or plaintext on disk.
    private File thumbnailDirectory(){return new File(dir,".thumbs-v2");}
    private File thumbnailFile(Entry entry)throws IOException{
        file(entry.id); // Reuse the existing strict UUID validation.
        return new File(thumbnailDirectory(),entry.id+".thumb");
    }
    private String thumbnailAad(Entry entry){return entry.id+":thumb-v2:"+entry.size;}
    byte[] readThumbnail(Entry entry,byte[] key,BooleanSupplier allowed)throws Exception{
        synchronized(RECORD_IO){
            requireKey(key);requireActive(allowed);
            File cached=thumbnailFile(entry);
            if(!cached.isFile())return null;
            byte[] encrypted=null,plain=null;
            try{
                try(InputStream in=new android.util.AtomicFile(cached).openRead()){
                    encrypted=readLimited(in,THUMB_MAX_BYTES+28,allowed);
                }
                plain=unpack(new SecretKeySpec(key,"AES"),encrypted,thumbnailAad(entry));
                requireActive(allowed);cached.setLastModified(System.currentTimeMillis());
                byte[] result=plain;plain=null;return result;
            }catch(Exception e){
                if(allowed.getAsBoolean())new android.util.AtomicFile(cached).delete();
                return null;
            }finally{wipe(encrypted);wipe(plain);}
        }
    }
    void saveThumbnail(Entry entry,byte[] key,byte[] compressed,BooleanSupplier allowed)throws Exception{
        if(compressed.length==0||compressed.length>THUMB_MAX_BYTES)return;
        synchronized(RECORD_IO){
            requireActive(allowed);currentEntryLocked(entry,key);
            File folder=thumbnailDirectory();
            if(!folder.isDirectory()&&!folder.mkdirs())return;
            byte[] encrypted=pack(cipher(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"),null),compressed,thumbnailAad(entry));
            android.util.AtomicFile atomic=new android.util.AtomicFile(thumbnailFile(entry));
            FileOutputStream out=null;
            try{
                requireActive(allowed);out=atomic.startWrite();out.write(encrypted);requireActive(allowed);atomic.finishWrite(out);out=null;
                trimThumbnailsLocked();
            }finally{if(out!=null)atomic.failWrite(out);wipe(encrypted);}
        }
    }
    private void trimThumbnailsLocked(){
        File[] files=thumbnailDirectory().listFiles((folder,name)->name.endsWith(".thumb"));
        if(files==null)return;
        long total=0;for(File f:files)total+=f.length();
        if(total<=THUMB_DISK_LIMIT&&files.length<=THUMB_MAX_FILES)return;
        Arrays.sort(files,Comparator.comparingLong(File::lastModified));int remaining=files.length;
        for(File f:files){
            if(total<=THUMB_DISK_LIMIT&&remaining<=THUMB_MAX_FILES)break;
            long bytes=f.length();new android.util.AtomicFile(f).delete();
            if(!f.exists()){total-=bytes;remaining--;}
        }
    }
    private void removeThumbnailLocked(Entry entry){
        try{new android.util.AtomicFile(thumbnailFile(entry)).delete();}catch(Exception ignored){}
    }
    private Entry currentEntry(Entry expected,byte[] key)throws Exception{
        synchronized(RECORD_IO){return currentEntryLocked(expected,key);}
    }
    private Entry currentEntryLocked(Entry expected,byte[] key)throws Exception{
        requireKey(key);Entry actual;
        if(expected.privateFile)actual=privateMetadata(expected.id);
        else try(DataInputStream in=new DataInputStream(new BufferedInputStream(new android.util.AtomicFile(file(expected.id)).openRead()))){
            if(in.readInt()!=0x4c565431)throw new IOException("Registro inválido");
            actual=metadata(expected.id,readPart(in,65536),key);
        }
        if(!actual.name.equals(expected.name)||!actual.mime.equals(expected.mime)||actual.size!=expected.size)throw new IOException("El archivo cambió. Actualiza la bóveda.");
        return actual;
    }
    void rename(Entry entry,byte[] key,String name,BooleanSupplier allowed)throws Exception{
        synchronized(RECORD_IO){renameLocked(entry,key,name,allowed);}
    }
    private void renameLocked(Entry entry,byte[] key,String name,BooleanSupplier allowed)throws Exception{
        requireActive(allowed);currentEntry(entry,key);
        if(!MediaFileOps.validName(name))throw new IOException("Nombre inválido");
        for(Entry other:entries(key)){
            requireActive(allowed);
            if(!other.id.equals(entry.id)&&other.name.equalsIgnoreCase(name))throw new IOException("Ya existe un archivo con ese nombre.");
        }
        if(entry.name.equals(name))return;
        if(entry.privateFile){
            JSONObject info=privateInfo(entry.id);info.put("name",name);
            byte[] bytes=info.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            android.util.AtomicFile atomic=new android.util.AtomicFile(new File(record(entry.id),"meta.json"));
            FileOutputStream out=null;
            try{requireActive(allowed);out=atomic.startWrite();out.write(bytes);requireActive(allowed);atomic.finishWrite(out);out=null;}
            finally{if(out!=null)atomic.failWrite(out);wipe(bytes);}
        }else{
            File source=file(entry.id);long timestamp=source.lastModified();
            byte[] encrypted=null,plain=null;
            try{
                try(DataInputStream in=new DataInputStream(new BufferedInputStream(new android.util.AtomicFile(source).openRead()))){
                    if(in.readInt()!=0x4c565431)throw new IOException("Registro inválido");
                    byte[] header=readPart(in,65536);plain=unpack(new SecretKeySpec(key,"AES"),header,entry.id+":meta");
                    encrypted=readPart(in,LIMIT+28);if(in.read()!=-1)throw new IOException("Registro inválido");
                }
                JSONObject info=new JSONObject(new String(plain,java.nio.charset.StandardCharsets.UTF_8));info.put("name",name);
                byte[] meta=info.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                byte[] header;
                try{header=pack(cipher(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"),null),meta,entry.id+":meta");}finally{wipe(meta);}
                android.util.AtomicFile atomic=new android.util.AtomicFile(source);FileOutputStream out=null;
                try{
                    requireActive(allowed);out=atomic.startWrite();DataOutputStream data=new DataOutputStream(out);data.writeInt(0x4c565431);data.writeInt(header.length);data.write(header);data.writeInt(encrypted.length);data.write(encrypted);data.flush();
                    requireActive(allowed);atomic.finishWrite(out);out=null;
                }finally{if(out!=null)atomic.failWrite(out);}
                if(timestamp>0)source.setLastModified(timestamp);
            }finally{wipe(plain);wipe(encrypted);}
        }
        Entry renamed=new Entry(entry.id,name,entry.mime,entry.size,entry.privateFile,entry.addedAt);currentEntry(renamed,key);
    }
    void delete(Entry entry,byte[] key,BooleanSupplier allowed)throws Exception{
        // Retire only the exact authenticated entry. A crash before payload removal is recoverable.
        retire(entry,key,allowed);
    }
    private void retire(Entry entry,byte[] key,BooleanSupplier allowed)throws Exception{
        synchronized(RECORD_IO){retireLocked(entry,key,allowed);}
    }
    private void retireLocked(Entry entry,byte[] key,BooleanSupplier allowed)throws Exception{
        currentEntryLocked(entry,key);requireActive(allowed);
        File source=entry.privateFile?record(entry.id):file(entry.id);
        // Callers either confirmed permanent deletion or verified a public destination.
        // Retire atomically from the index first.
        File retired=new File(dir,entry.id+".retired");
        if(retired.exists()||!source.renameTo(retired))throw new IOException("No se pudo retirar el archivo privado.");
        if(entry.privateFile){
            if(!new File(retired,"media").delete()){
                retired.renameTo(source);
                throw new IOException("No se pudo retirar el archivo privado.");
            }
            new android.util.AtomicFile(new File(retired,"meta.json")).delete();retired.delete();
        }else if(!retired.delete()){
            retired.renameTo(source);
            throw new IOException("No se pudo retirar el archivo privado.");
        }
        removeThumbnailLocked(entry);
    }
    void recoverCopy(Entry entry,byte[] key,String path,BooleanSupplier allowed)throws Exception{recover(entry,key,path,false,allowed);}
    void recover(Entry entry,byte[] key,String path,boolean move,BooleanSupplier allowed)throws Exception{
        requireKey(key);requireActive(allowed);currentEntry(entry,key);
        if(!MediaFileOps.compatiblePath(path,entry.mime))throw new IOException("Álbum no compatible");
        android.content.ContentResolver resolver=context.getContentResolver();
        Uri collection=entry.mime.startsWith("image/")?MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY):MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
        byte[] legacy=null;Uri created=null;boolean published=false,publicationAttempted=false;
        try{
            File source=entry.privateFile?privateMedia(entry,key):null;
            byte[] expectedHash=entry.privateFile?un64(privateInfo(entry.id).getString("sha256")):null;
            if(source==null)legacy=read(entry,key);
            String name=entry.name;
            if(!MediaFileOps.validName(name)){
                String ext=android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(entry.mime);
                name="Recuperado-"+entry.id.substring(0,8)+(ext==null?"":"."+ext);
            }
            ContentValues values=new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME,name);
            values.put(MediaStore.MediaColumns.MIME_TYPE,entry.mime);
            values.put(MediaStore.MediaColumns.RELATIVE_PATH,path);
            values.put(MediaStore.MediaColumns.IS_PENDING,1);
            requireActive(allowed);created=resolver.insert(collection,values);
            if(created==null)throw new IOException("No se pudo crear el destino");
            MessageDigest hash=MessageDigest.getInstance("SHA-256");long size;
            try(InputStream in=source!=null?new FileInputStream(source):new ByteArrayInputStream(legacy);OutputStream out=resolver.openOutputStream(created,"w")){
                if(out==null)throw new IOException("No se pudo escribir el destino");
                size=stream(in,out,hash,allowed);out.flush();
            }
            byte[] digest=hash.digest();
            if(size!=entry.size||(expectedHash!=null&&!MessageDigest.isEqual(digest,expectedHash)))throw new IOException("El contenido de origen no coincide");
            MessageDigest check=MessageDigest.getInstance("SHA-256");
            try(InputStream in=resolver.openInputStream(created)){
                if(stream(in,null,check,allowed)!=size||!MessageDigest.isEqual(digest,check.digest()))throw new IOException("La copia no pudo verificarse");
            }
            requireActive(allowed);ContentValues ready=new ContentValues();ready.put(MediaStore.MediaColumns.IS_PENDING,0);
            publicationAttempted=true;
            if(resolver.update(created,ready,null,null)!=1)throw new IOException("No se pudo confirmar la publicación; se conserva el archivo privado.");
            published=true;
            if(move){
                // Reopen the public row after publication before retiring the private source.
                MessageDigest finalCheck=MessageDigest.getInstance("SHA-256");
                try(InputStream in=resolver.openInputStream(created)){
                    if(stream(in,null,finalCheck,allowed)!=size||!MessageDigest.isEqual(digest,finalCheck.digest()))throw new IOException("Copia publicada; se conserva el archivo privado.");
                }
                requireActive(allowed);retire(entry,key,allowed);
            }
        }finally{
            wipe(legacy);
            if(created!=null&&!published&&!publicationAttempted)try{resolver.delete(created,null,null);}catch(RuntimeException ignored){}
        }
    }
}
