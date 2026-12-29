package io.galleryrs.app;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.net.Uri;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import javax.crypto.Cipher;
import androidx.annotation.OptIn;
import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.ByteArrayDataSource;
import androidx.media3.datasource.FileDataSource;
import androidx.media3.datasource.DataSource;
import java.io.File;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;
import androidx.media3.ui.PlayerView;

@OptIn(markerClass=UnstableApi.class)
public final class VaultActivity extends Activity {
    private VaultStore store;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private volatile int epoch=0;
    private volatile boolean resumed=false;
    private boolean busy=false, authenticating=false;
    private byte[] key, enrollmentKey, videoBytes, pendingUnlock;
    private String pendingAuthMessage;
    private CancellationSignal authSignal;
    private Dialog preview;
    private AlertDialog actionDialog;
    private ExoPlayer player;
    private PlayerView playerView;
    private ImageView previewImage;
    private LinearLayout root;
    private ArrayList<String> imports=new ArrayList<>();
    private static final int AUTH=BiometricManager.Authenticators.BIOMETRIC_STRONG|BiometricManager.Authenticators.DEVICE_CREDENTIAL;
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        store=new VaultStore(this);
        ArrayList<String> requested=getIntent().getStringArrayListExtra("import_uris");
        if(requested!=null&&requested.size()<=VaultStore.MAX_BATCH)imports=new ArrayList<>(requested);
        lockedScreen();
    }
    @Override protected void onResume(){super.onResume();resumed=true;
        if(pendingUnlock!=null){byte[] result=pendingUnlock;pendingUnlock=null;acceptKey(result);}
        if(pendingAuthMessage!=null){String message=pendingAuthMessage;pendingAuthMessage=null;if(key==null)lockedScreen();notice(message);}
    }
    @Override protected void onPause(){resumed=false;if(!authenticating)lock();else closePreview();super.onPause();}
    @Override protected void onStop(){cancelAuth();lock();super.onStop();}
    @Override protected void onDestroy(){cancelAuth();lock();worker.shutdownNow();super.onDestroy();}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView text(String value,int size){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(0xffeef1f8);t.setPadding(0,dp(8),0,dp(8));return t;
    }
    private Button button(String label,Runnable action){
        Button b=new Button(this);b.setAllCaps(false);b.setText(label);b.setOnClickListener(v->action.run());return b;
    }
    private void page(String title){
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(20),dp(18),dp(20),dp(18));root.setBackgroundColor(0xff111318);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            if(Build.VERSION.SDK_INT>=30){android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());root.setPadding(dp(20)+i.left,dp(18)+i.top,dp(20)+i.right,dp(18)+i.bottom);}
            else root.setPadding(dp(20),dp(18)+insets.getSystemWindowInsetTop(),dp(20),dp(18)+insets.getSystemWindowInsetBottom());
            return insets;
        });
        setContentView(root);root.addView(text(title,25));
    }
    private EditText pinField(String hint){
        EditText e=new EditText(this);e.setTextColor(0xffeef1f8);e.setHintTextColor(0xffb9c2d0);e.setHint(hint);
        e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(12)});
        e.setSingleLine(true);e.setSaveEnabled(false);e.setLongClickable(false);e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        return e;
    }
    private int authStatus(int authenticators){
        if(Build.VERSION.SDK_INT<30)return -1;
        BiometricManager bm=getSystemService(BiometricManager.class);
        return bm==null?-1:bm.canAuthenticate(authenticators);
    }
    private boolean phoneAvailable(){return authStatus(AUTH)==BiometricManager.BIOMETRIC_SUCCESS;}
    private boolean fingerprintAvailable(){return authStatus(BiometricManager.Authenticators.BIOMETRIC_STRONG)==BiometricManager.BIOMETRIC_SUCCESS;}
    private boolean credentialAvailable(){return authStatus(BiometricManager.Authenticators.DEVICE_CREDENTIAL)==BiometricManager.BIOMETRIC_SUCCESS;}
    private void authNotice(String message){
        if(resumed){if(key==null)lockedScreen();notice(message);}
        else pendingAuthMessage=message;
    }
    private void lockedScreen(){
        page("Bóveda privada");root.addView(text("Archivos privados · Solo en este dispositivo",14));
        boolean create=!store.configured();
        if(create&&store.hasRecords()){root.addView(text("No se encontró la configuración de la bóveda. No se crearán claves nuevas ni se eliminarán archivos.",15));root.addView(button("Volver",this::finish));return;}
        if(create)root.addView(text("Crea un PIN de 6 a 12 dígitos. Si pierdes el PIN y el acceso del teléfono, no podremos recuperar las copias. Desinstalar o borrar datos elimina la bóveda.",14));
        EditText pin=pinField(create?"Nuevo PIN":"PIN de la bóveda");root.addView(pin);
        EditText repeat=create?pinField("Repite el PIN"):null;if(repeat!=null)root.addView(repeat);
        root.addView(button(create?"Crear bóveda":"Desbloquear",()->{
            if(busy||authenticating||!resumed)return;
            if(!create&&store.waitMillis()>0){notice("Espera "+((store.waitMillis()+999)/1000)+" segundos antes de volver a intentar.");return;}
            char[] value=pin.getText().toString().toCharArray();char[] confirmation=repeat==null?null:repeat.getText().toString().toCharArray();
            pin.setText("");if(repeat!=null)repeat.setText("");
            boolean valid=VaultStore.validPin(value)&&(confirmation==null||Arrays.equals(value,confirmation));
            if(confirmation!=null)Arrays.fill(confirmation,'\0');
            if(!valid){Arrays.fill(value,'\0');notice("Comprueba el PIN de 6 a 12 dígitos.");return;}
            busy=true;final int token=epoch;
            worker.submit(()->{
                byte[] unlocked=null;try{unlocked=create?store.setup(value):store.unlock(value);}catch(Exception ignored){}finally{Arrays.fill(value,'\0');}
                byte[] result=unlocked;
                ui.post(()->{if(token!=epoch||!resumed){VaultStore.wipe(result);return;}busy=false;if(result==null)notice("PIN incorrecto o acceso no disponible.");else acceptKey(result);});
            });
        }));
        if(!create&&store.bioConfigured()){
            if(fingerprintAvailable())root.addView(button("Desbloquear con huella",()->authenticate(false,true)));
            if(credentialAvailable())root.addView(button("Usar bloqueo del teléfono",()->authenticate(false,false)));
        }
        root.addView(button("Volver",this::finish));
    }
    private void acceptKey(byte[] master){VaultStore.wipe(key);key=master;showContents();}
    private void notice(String message){if(resumed&&!isFinishing())Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
    private void closePreview(){
        if(playerView!=null){playerView.setPlayer(null);playerView=null;}
        if(player!=null){player.release();player=null;}
        if(previewImage!=null){previewImage.setImageDrawable(null);previewImage=null;}
        VaultStore.wipe(videoBytes);videoBytes=null;
        if(preview!=null){Dialog d=preview;preview=null;d.setOnDismissListener(null);d.dismiss();}
    }
    private void showActionDialog(AlertDialog dialog){
        if(actionDialog!=null)actionDialog.dismiss();
        actionDialog=dialog;
        dialog.setOnDismissListener(d->{if(actionDialog==dialog)actionDialog=null;});
        if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
    }
    private void lock(){
        if(actionDialog!=null){AlertDialog old=actionDialog;actionDialog=null;old.dismiss();}
        ++epoch;busy=false;closePreview();VaultStore.wipe(key);key=null;VaultStore.wipe(pendingUnlock);pendingUnlock=null;pendingAuthMessage=null;
        if(!isFinishing()&&store!=null)lockedScreen();
    }
    private void cancelAuth(){
        authenticating=false;
        if(authSignal!=null){authSignal.cancel();authSignal=null;}VaultStore.wipe(enrollmentKey);enrollmentKey=null;
    }
    private void authenticate(boolean enroll,boolean fingerprint){
        if(Build.VERSION.SDK_INT<Build.VERSION_CODES.R)return;
        if(!resumed||busy||authenticating)return;
        final int mode=fingerprint?BiometricManager.Authenticators.BIOMETRIC_STRONG:BiometricManager.Authenticators.DEVICE_CREDENTIAL;
        int status=authStatus(mode);
        if(status!=BiometricManager.BIOMETRIC_SUCCESS){notice("Método no disponible en Android (código "+status+"). Usa el PIN de la bóveda.");return;}
        try{
            if(enroll){
                if(key==null)return;
                enrollmentKey=key.clone();lock();
            }
            Cipher operation=enroll?store.biometricEnrollCipher():store.biometricUnlockCipher();
            authenticating=true;authSignal=new CancellationSignal();final CancellationSignal request=authSignal;final int token=epoch;
            BiometricPrompt.Builder builder=new BiometricPrompt.Builder(this).setTitle("Bóveda LUMEN")
                .setSubtitle(enroll?"Autorizar acceso con el teléfono":"Desbloquear archivos privados").setAllowedAuthenticators(mode);
            if(fingerprint)builder.setNegativeButton("Usar PIN de la bóveda",getMainExecutor(),(dialog,which)->{if(authSignal==request){cancelAuth();authNotice("Usa el PIN de la bóveda.");}});
            BiometricPrompt prompt=builder.build();
            prompt.authenticate(new BiometricPrompt.CryptoObject(operation),request,getMainExecutor(),new BiometricPrompt.AuthenticationCallback(){
                @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result){
                    // The system dialog may return before the Activity resumes. Do not show
                    // decrypted content until onResume, and discard everything on onStop.
                    if(!authenticating||authSignal!=request||token!=epoch)return;
                    try{
                        Cipher c=result.getCryptoObject()==null?null:result.getCryptoObject().getCipher();
                        if(c==null)throw new IllegalStateException("Cipher unavailable");
                        if(enroll){
                            store.saveBiometric(c,enrollmentKey);cancelAuth();authNotice("Acceso configurado. Desbloquea la bóveda.");
                        }else{
                            byte[] master=store.finishBiometric(c);cancelAuth();
                            if(resumed)acceptKey(master);
                            else{VaultStore.wipe(pendingUnlock);pendingUnlock=master;}
                        }
                    }catch(Exception e){cancelAuth();authNotice("No se pudo completar la autenticación ("+e.getClass().getSimpleName()+"). Usa el PIN.");}
                }
                @Override public void onAuthenticationError(int code,CharSequence error){
                    if(authenticating&&authSignal==request&&token==epoch){cancelAuth();authNotice("Android: "+error+" (código "+code+").");}
                }
            });
        }catch(Exception e){cancelAuth();authNotice("No se pudo iniciar la autenticación ("+e.getClass().getSimpleName()+"). Usa el PIN.");}
    }
    private void showContents(){
        if(key==null||!resumed)return;
        page("Bóveda privada");LinearLayout actions=new LinearLayout(this);
        actions.addView(button("Bloquear",this::lock),new LinearLayout.LayoutParams(0,-2,1));actions.addView(button("Volver",this::finish),new LinearLayout.LayoutParams(0,-2,1));root.addView(actions);
        if(fingerprintAvailable())root.addView(button(store.bioConfigured()?"Volver a configurar huella":"Activar huella dactilar",()->authenticate(true,true)));
        if(credentialAvailable())root.addView(button("Configurar bloqueo del teléfono",()->authenticate(true,false)));
        if(!phoneAvailable()&&Build.VERSION.SDK_INT>=30)root.addView(text("Autenticación segura del teléfono no disponible (código "+authStatus(AUTH)+").",13));
        root.addView(text("Almacenamiento privado sin cifrado adicional para nuevas copias. Los originales permanecen en la galería. Puedes recuperar una copia al álbum que elijas.",14));
        if(!imports.isEmpty()){
            root.addView(button("Guardar "+imports.size()+" copias privadas",this::confirmImport));
            root.addView(button("Cancelar importación",()->{imports.clear();showContents();}));
        }
        TextView status=text("Leyendo archivos…",14);root.addView(status);
        ListView list=new ListView(this);root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        final int token=epoch;byte[] session=key.clone();busy=true;
        worker.submit(()->{
            List<VaultStore.Entry> entries=null;try{entries=store.entries(session);}catch(Exception ignored){}finally{VaultStore.wipe(session);}
            List<VaultStore.Entry> result=entries;
            ui.post(()->{
                if(token!=epoch||key==null||!resumed)return;busy=false;
                if(result==null){status.setText("No se pudieron verificar los archivos de la bóveda. No se eliminó nada.");return;}
                status.setText(result.size()+" archivos privados");
                ArrayList<String> labels=new ArrayList<>();for(VaultStore.Entry e:result)labels.add((e.mime.startsWith("video/")?"Video · ":"Foto · ")+e.name);
                list.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,labels){
                    @Override public View getView(int p,View row,android.view.ViewGroup parent){TextView t=(TextView)super.getView(p,row,parent);t.setTextColor(0xffeef1f8);return t;}
                });
                list.setOnItemClickListener((a,v,p,id)->openEntry(result.get(p)));
                list.setOnItemLongClickListener((a,v,p,id)->{chooseRecovery(result.get(p));return true;});
            });
        });
    }
    private void confirmImport(){
        if(key==null||busy||imports.isEmpty())return;
        showActionDialog(new AlertDialog.Builder(this).setTitle("Guardar copias privadas").setMessage("Los archivos nuevos no tendrán cifrado adicional. Los originales NO se ocultarán ni se borrarán todavía. Usa archivos de prueba. La bóveda es local y no tiene respaldo.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Guardar",(d,w)->importFiles()).create());
    }
    private void importFiles(){
        if(key==null||busy||!resumed)return;
        busy=true;final int token=epoch;byte[] session=key.clone();ArrayList<String> requested=new ArrayList<>(imports);imports.clear();
        page("Guardando copias privadas");root.addView(text("Verificando integridad. Los originales permanecen intactos.",15));root.addView(button("Cancelar y bloquear",this::lock));
        worker.submit(()->{
            int count=0;String failure="";
            try{for(String uri:requested){if(token!=epoch||!resumed)break;store.importCopy(Uri.parse(uri),session,()->token==epoch&&resumed);count++;}}
            catch(Exception|OutOfMemoryError e){failure=e instanceof java.io.IOException?e.getMessage():"No se pudo completar la copia.";}finally{VaultStore.wipe(session);}
            final int done=count;final String error=failure;ui.post(()->{if(token!=epoch||key==null||!resumed)return;busy=false;showContents();notice(done+" de "+requested.size()+" copias verificadas. Los originales se conservan."+(error.isEmpty()?"":" "+error));});
        });
    }
    private void chooseRecovery(VaultStore.Entry entry){
        if(key==null||busy||!resumed)return;
        closePreview();busy=true;final int token=epoch;
        worker.submit(()->{
            List<String> choices=null;try{choices=store.recoveryDestinations(entry,()->token==epoch&&resumed);}catch(Exception ignored){}
            List<String> result=choices;
            ui.post(()->{
                if(token!=epoch||key==null||!resumed)return;busy=false;
                if(result==null){notice("No se pudieron consultar los álbumes.");return;}
                ArrayList<String> labels=new ArrayList<>();labels.add("+ Crear álbum nuevo");labels.addAll(result);
                showActionDialog(new AlertDialog.Builder(this).setTitle("Recuperar copia a álbum").setItems(labels.toArray(new String[0]),(d,n)->{
                    if(token!=epoch||key==null||!resumed)return;
                    if(n==0)askRecoveryAlbum(entry);else confirmRecovery(entry,result.get(n-1));
                }).setNegativeButton("Cancelar",null).create());
            });
        });
    }
    private void askRecoveryAlbum(VaultStore.Entry entry){
        if(key==null||busy||!resumed)return;
        EditText field=new EditText(this);field.setSingleLine(true);field.setText("Gallery RS Recuperados");field.setSelectAllOnFocus(true);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Crear álbum").setView(field).setNegativeButton("Cancelar",null).setPositiveButton("Continuar",null).create();
        final int token=epoch;
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(token!=epoch||key==null||!resumed){dialog.dismiss();return;}
            String name=field.getText().toString().trim();
            if(!MediaFileOps.validName(name)){field.setError("Nombre inválido");return;}
            dialog.dismiss();confirmRecovery(entry,(entry.mime.startsWith("image/")?"Pictures/":"Movies/")+name+"/");
        }));showActionDialog(dialog);
    }
    private void confirmRecovery(VaultStore.Entry entry,String path){
        if(key==null||busy||!resumed)return;final int token=epoch;
        showActionDialog(new AlertDialog.Builder(this).setTitle("Recuperar copia").setMessage("Se publicará una copia en "+path+" del almacenamiento interno. Será visible en otras galerías. La copia privada se conserva.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Recuperar",(d,n)->{if(token==epoch)recover(entry,path);}).create());
    }
    private void recover(VaultStore.Entry entry,String path){
        if(key==null||busy||!resumed)return;
        busy=true;final int token=epoch;byte[] session=key.clone();
        page("Recuperando archivo");root.addView(text("Copiando y verificando SHA-256. El archivo privado se conserva.",15));root.addView(button("Cancelar y bloquear",this::lock));
        worker.submit(()->{
            String message;
            try{store.recoverCopy(entry,session,path,()->token==epoch&&resumed);message="Copia recuperada y verificada.";}
            catch(Exception|OutOfMemoryError e){message="No se pudo completar la recuperación. El archivo privado se conserva.";}
            finally{VaultStore.wipe(session);}
            final String result=message;
            ui.post(()->{if(token!=epoch||key==null||!resumed)return;busy=false;showContents();notice(result);});
        });
    }
    private void openEntry(VaultStore.Entry entry){
        if(key==null||busy||!resumed)return;
        busy=true;final int token=epoch;byte[] session=key.clone();
        worker.submit(()->{
            byte[] bytes=null;Bitmap bitmap=null;File privateFile=null;
            try{
                if(entry.privateFile)privateFile=store.privateMedia(entry,session);else bytes=store.read(entry,session);
                if(entry.mime.startsWith("image/")){
                    ImageDecoder.Source source=privateFile!=null?ImageDecoder.createSource(privateFile):ImageDecoder.createSource(java.nio.ByteBuffer.wrap(bytes));
                    bitmap=ImageDecoder.decodeBitmap(source,(decoder,info,src)->{
                        int w=info.getSize().getWidth(),h=info.getSize().getHeight();double r=Math.min(1d,Math.min(2048d/Math.max(w,h),Math.sqrt(4000000d/((double)w*h))));
                        decoder.setTargetSize(Math.max(1,(int)(w*r)),Math.max(1,(int)(h*r)));
                    });VaultStore.wipe(bytes);bytes=null;
                }
            }catch(Exception|OutOfMemoryError e){VaultStore.wipe(bytes);bytes=null;bitmap=null;privateFile=null;}finally{VaultStore.wipe(session);}
            byte[] data=bytes;Bitmap image=bitmap;File file=privateFile;
            ui.post(()->{if(token!=epoch||key==null||!resumed){VaultStore.wipe(data);return;}busy=false;if(data==null&&image==null&&file==null){notice("No se pudo abrir el archivo.");return;}showPreview(entry,data,image,file);});
        });
    }
    private void showPreview(VaultStore.Entry entry,byte[] data,Bitmap image,File file){
        closePreview();Dialog dialog=new Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen);preview=dialog;
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setBackgroundColor(Color.BLACK);
        panel.addView(button("Volver a la bóveda",this::closePreview));
        panel.addView(button("Recuperar copia a álbum",()->chooseRecovery(entry)));
        if(image!=null){previewImage=new ImageView(this);previewImage.setScaleType(ImageView.ScaleType.FIT_CENTER);previewImage.setImageBitmap(image);panel.addView(previewImage,new LinearLayout.LayoutParams(-1,0,1));}
        else{
            videoBytes=data;playerView=new PlayerView(this);panel.addView(playerView,new LinearLayout.LayoutParams(-1,0,1));
            try{player=new ExoPlayer.Builder(this).build();playerView.setPlayer(player);
                DataSource.Factory factory=file!=null?FileDataSource::new:()->new ByteArrayDataSource(data);
                Uri source=file!=null?Uri.fromFile(file):Uri.parse("memory://lumen/private");
                player.setMediaSource(new ProgressiveMediaSource.Factory(factory).createMediaSource(MediaItem.fromUri(source)));
                player.prepare();player.setPlayWhenReady(false);
            }catch(RuntimeException e){closePreview();notice("Video no compatible.");return;}
        }
        dialog.setContentView(panel);dialog.setOnDismissListener(d->closePreview());
        if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        if(dialog.getWindow()!=null)dialog.getWindow().setLayout(-1,-1);
    }
}
