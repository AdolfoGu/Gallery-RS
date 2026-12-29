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
    private volatile byte[] key;
    private byte[] enrollmentKey, videoBytes, pendingUnlock;
    private String pendingAuthMessage;
    private CancellationSignal authSignal;
    private Dialog preview;
    private AlertDialog actionDialog;
    private ExoPlayer player;
    private PlayerView playerView;
    private ImageView previewImage;
    private LinearLayout root;
    private ArrayList<String> imports=new ArrayList<>();
    private boolean moveImport=false, moveRecovery=false;
    private static final int REMOVE_ORIGINALS=92;
    private ArrayList<VaultStore.Entry> visibleEntries=new ArrayList<>();
    private ZoomPhotoView privateZoom;
    private final ThreadPoolExecutor thumbnailWorker=new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(40),new ThreadPoolExecutor.AbortPolicy());
    private final android.util.LruCache<String,Bitmap> privateThumbs=new android.util.LruCache<String,Bitmap>(8*1024*1024){@Override protected int sizeOf(String k,Bitmap b){return b.getAllocationByteCount();}};
    private GridView privateGrid;
    private int columns=4;
    private String filter="Todo", query="";
    private int background=0xff111318,foregroundColor=0xffeef1f8,surface=0xff1b1f27,accent=0xffa9c7ff;
    private static final int AUTH=BiometricManager.Authenticators.BIOMETRIC_STRONG|BiometricManager.Authenticators.DEVICE_CREDENTIAL;
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        store=new VaultStore(this);
        moveImport=getIntent().getBooleanExtra("move_into_vault",false)&&Build.VERSION.SDK_INT>=30;
        String theme=getSharedPreferences("lumen_ui",MODE_PRIVATE).getString("theme","dark");
        boolean light="light".equals(theme)||"system".equals(theme)&&(getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK)!=android.content.res.Configuration.UI_MODE_NIGHT_YES;
        if(light){background=0xfff8f9fc;foregroundColor=0xff171b24;surface=0xffffffff;accent=0xff345da8;}
        else if("amoled".equals(theme)){background=Color.BLACK;surface=0xff101114;}
        columns=Math.max(2,Math.min(6,getSharedPreferences("lumen_ui",MODE_PRIVATE).getInt("timeline_density",4)));
        ArrayList<String> requested=getIntent().getStringArrayListExtra("import_uris");
        if(state==null&&requested!=null&&requested.size()<=VaultStore.MAX_BATCH)imports=new ArrayList<>(requested);
        // Do not replay an import or removal request when the Activity is recreated.
        getIntent().removeExtra("import_uris");
        lockedScreen();
    }
    @Override protected void onResume(){super.onResume();resumed=true;
        if(pendingUnlock!=null){byte[] result=pendingUnlock;pendingUnlock=null;acceptKey(result);}
        if(pendingAuthMessage!=null){String message=pendingAuthMessage;pendingAuthMessage=null;if(key==null)lockedScreen();notice(message);}
    }
    @Override protected void onPause(){resumed=false;if(!authenticating)lock();else closePreview();super.onPause();}
    @Override protected void onStop(){cancelAuth();lock();super.onStop();}
    @Override protected void onDestroy(){cancelAuth();lock();worker.shutdownNow();thumbnailWorker.shutdownNow();super.onDestroy();}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView text(String value,int size){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(foregroundColor);t.setPadding(0,dp(8),0,dp(8));return t;
    }
    private Button button(String label,Runnable action){
        Button b=new Button(this);b.setAllCaps(false);b.setText(label);b.setOnClickListener(v->action.run());return b;
    }
    private void page(String title){
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(20),dp(18),dp(20),dp(18));root.setBackgroundColor(background);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            if(Build.VERSION.SDK_INT>=30){android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());root.setPadding(dp(20)+i.left,dp(18)+i.top,dp(20)+i.right,dp(18)+i.bottom);}
            else root.setPadding(dp(20),dp(18)+insets.getSystemWindowInsetTop(),dp(20),dp(18)+insets.getSystemWindowInsetBottom());
            return insets;
        });
        setContentView(root);root.addView(text(title,25));
    }
    private EditText pinField(String hint){
        EditText e=new EditText(this);e.setTextColor(foregroundColor);e.setHintTextColor(foregroundColor);e.setHint(hint);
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
        if(privateZoom!=null){privateZoom.clearPhoto();privateZoom=null;}
        if(playerView!=null){playerView.setPlayer(null);playerView=null;}
        if(player!=null){player.release();player=null;}
        if(previewImage!=null){previewImage.setImageDrawable(null);previewImage=null;}
        if(preview!=null){Dialog d=preview;preview=null;d.setOnDismissListener(null);d.dismiss();}
        VaultStore.wipe(videoBytes);videoBytes=null;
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
        ++epoch;busy=false;thumbnailWorker.getQueue().clear();privateThumbs.evictAll();visibleEntries.clear();if(privateGrid!=null){privateGrid.setAdapter(null);privateGrid=null;}query="";filter="Todo";closePreview();VaultStore.wipe(key);key=null;VaultStore.wipe(pendingUnlock);pendingUnlock=null;pendingAuthMessage=null;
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
    private android.graphics.drawable.GradientDrawable rounded(int color,int radius){
        android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;
    }
    private ImageButton glyph(int res,String description,Runnable action,boolean white){
        ImageButton b=new ImageButton(this);b.setImageResource(res);b.setColorFilter(white?Color.WHITE:foregroundColor);b.setContentDescription(description);
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x334f80bd),null,null));b.setPadding(dp(12),dp(12),dp(12),dp(12));b.setOnClickListener(w->action.run());return b;
    }
    private void showContents(){
        if(key==null||!resumed)return;
        page("Bóveda privada");
        LinearLayout actions=new LinearLayout(this);actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.addView(glyph(R.drawable.ic_lumen_back,"Volver",this::finish,false),new LinearLayout.LayoutParams(dp(48),dp(48)));
        TextView label=text("Archivos privados",16);actions.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        ImageButton settings=glyph(R.drawable.ic_lumen_more,"Opciones de bóveda",()->{},false);
        settings.setOnClickListener(w->{
            if(key==null||busy||!resumed)return;
            ArrayList<String> choices=new ArrayList<>();ArrayList<Runnable> run=new ArrayList<>();
            choices.add("Bloquear");run.add(this::lock);
            if(fingerprintAvailable()){choices.add("Configurar huella");run.add(()->authenticate(true,true));}
            if(credentialAvailable()){choices.add("Configurar bloqueo del teléfono");run.add(()->authenticate(true,false));}
            choices.add("Tamaño del mosaico");run.add(()->showActionDialog(new AlertDialog.Builder(this).setTitle("Columnas").setSingleChoiceItems(new String[]{"2","3","4","5","6"},columns-2,(d,n)->{columns=n+2;d.dismiss();if(privateGrid!=null){privateGrid.setNumColumns(columns);refreshPrivateGrid();}}).setNegativeButton("Cerrar",null).create()));
            showActionDialog(new AlertDialog.Builder(this).setTitle("Bóveda privada").setItems(choices.toArray(new String[0]),(d,n)->run.get(n).run()).setNegativeButton("Cancelar",null).create());
        });actions.addView(settings,new LinearLayout.LayoutParams(dp(48),dp(48)));root.addView(actions);
        if(!imports.isEmpty()){
            root.addView(button((moveImport?"Mover ":"Guardar ")+imports.size()+" archivos en bóveda",this::confirmImport));
            root.addView(button("Cancelar importación",()->{imports.clear();showContents();}));
        }
        EditText search=new EditText(this);search.setSingleLine(true);search.setHint("Buscar archivos");search.setTextColor(foregroundColor);search.setHintTextColor(foregroundColor);search.setText(query);search.setSaveEnabled(false);root.addView(search);
        LinearLayout filters=new LinearLayout(this);
        for(String kind:new String[]{"Todo","Fotos","Videos"}){
            Button b=button(kind,()->{filter=kind;refreshPrivateGrid();});
            filters.addView(b,new LinearLayout.LayoutParams(0,-2,1));
        }root.addView(filters);
        TextView status=text("Leyendo archivos…",14);root.addView(status);
        GridView grid=new GridView(this);privateGrid=grid;grid.setNumColumns(columns);grid.setHorizontalSpacing(dp(2));grid.setVerticalSpacing(dp(2));grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);root.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
        // Pinch adjusts private-grid density without affecting the public timeline.
        final boolean[] multi={false};final float[] factor={1f};
        ScaleGestureDetector pinch=new ScaleGestureDetector(this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScaleBegin(ScaleGestureDetector detector){factor[0]=1f;return key!=null&&!busy;}
            @Override public boolean onScale(ScaleGestureDetector detector){factor[0]*=detector.getScaleFactor();return true;}
            @Override public void onScaleEnd(ScaleGestureDetector detector){
                if(key==null||!resumed||privateGrid!=grid||busy)return;
                int next=Math.max(2,Math.min(6,columns+(factor[0]<0.85f?1:factor[0]>1.18f?-1:0)));
                if(next!=columns){columns=next;int anchor=grid.getFirstVisiblePosition();grid.setNumColumns(columns);refreshPrivateGrid();grid.setSelection(anchor);}
            }
        });pinch.setQuickScaleEnabled(false);pinch.setStylusScaleEnabled(false);
        grid.setOnTouchListener((w,event)->{
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN)multi[0]=false;
            if(event.getPointerCount()>1&&!multi[0]){
                multi[0]=true;MotionEvent cancel=MotionEvent.obtain(event);cancel.setAction(MotionEvent.ACTION_CANCEL);grid.onTouchEvent(cancel);cancel.recycle();
            }
            pinch.onTouchEvent(event);
            return multi[0];
        });
        final int token=epoch;byte[] session=key.clone();busy=true;
        worker.submit(()->{
            List<VaultStore.Entry> entries=null;try{entries=store.entries(session);}catch(Exception ignored){}finally{VaultStore.wipe(session);}
            List<VaultStore.Entry> result=entries;
            ui.post(()->{
                if(token!=epoch||key==null||!resumed)return;busy=false;
                if(result==null){status.setText("No se pudieron verificar los archivos de la bóveda.");return;}
                grid.setTag(result);status.setText(result.size()+" archivos privados");refreshPrivateGrid();
                search.addTextChangedListener(new android.text.TextWatcher(){
                    public void beforeTextChanged(CharSequence s,int start,int count,int after){}
                    public void onTextChanged(CharSequence s,int start,int before,int count){query=s.toString();refreshPrivateGrid();}
                    public void afterTextChanged(android.text.Editable e){}
                });
            });
        });
    }
    @SuppressWarnings("unchecked")
    private void refreshPrivateGrid(){
        if(key==null||!resumed||privateGrid==null||!(privateGrid.getTag() instanceof List))return;
        ArrayList<VaultStore.Entry> entries=new ArrayList<>();
        for(VaultStore.Entry e:(List<VaultStore.Entry>)privateGrid.getTag()){
            if("Fotos".equals(filter)&&!e.mime.startsWith("image/")||"Videos".equals(filter)&&!e.mime.startsWith("video/"))continue;
            if(e.name.toLowerCase(Locale.ROOT).contains(query.trim().toLowerCase(Locale.ROOT)))entries.add(e);
        }
        visibleEntries=entries;
        final int token=epoch;
        privateGrid.setAdapter(new BaseAdapter(){
            public int getCount(){return entries.size();}
            public Object getItem(int p){return entries.get(p);}
            public long getItemId(int p){return p;}
            public View getView(int p,View old,ViewGroup parent){
                VaultStore.Entry entry=entries.get(p);
                FrameLayout cell=new FrameLayout(VaultActivity.this);int width=Math.max(dp(64),(privateGrid.getWidth()>0?privateGrid.getWidth():getResources().getDisplayMetrics().widthPixels-dp(40))/columns-dp(2));
                cell.setLayoutParams(new AbsListView.LayoutParams(-1,width));cell.setBackgroundColor(surface);
                ImageView image=new ImageView(VaultActivity.this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setTag(entry.id);cell.addView(image,new FrameLayout.LayoutParams(-1,-1));
                TextView name=text(entry.name,11);name.setTextColor(Color.WHITE);name.setBackgroundColor(0x99000000);name.setSingleLine(true);name.setEllipsize(android.text.TextUtils.TruncateAt.END);name.setPadding(dp(4),dp(2),dp(4),dp(2));cell.addView(name,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
                if(entry.mime.startsWith("video/")){TextView badge=text("▶",15);badge.setTextColor(Color.WHITE);badge.setBackgroundColor(0x88000000);cell.addView(badge,new FrameLayout.LayoutParams(dp(26),dp(26),Gravity.TOP|Gravity.END));}
                Bitmap cached=privateThumbs.get(entry.id);
                if(cached!=null)image.setImageBitmap(cached);
                else if(entry.privateFile&&key!=null){
                    try{thumbnailWorker.execute(()->{
                        Bitmap bmp=null;byte[] session=null;
                        try{
                            byte[] current=key;if(token!=epoch||!resumed||current==null)return;
                            session=current.clone();if(token!=epoch||!resumed)return;
                            File file=store.privateMedia(entry,session);
                            if(entry.mime.startsWith("video/"))bmp=android.media.ThumbnailUtils.createVideoThumbnail(file,new android.util.Size(240,240),null);
                            else bmp=ImageDecoder.decodeBitmap(ImageDecoder.createSource(file),(decoder,info,source)->{int w=info.getSize().getWidth(),h=info.getSize().getHeight();double r=Math.min(1d,240d/Math.max(w,h));decoder.setTargetSize(Math.max(1,(int)(w*r)),Math.max(1,(int)(h*r)));});
                        }catch(Exception|OutOfMemoryError ignored){}finally{VaultStore.wipe(session);}
                        Bitmap result=bmp;ui.post(()->{if(token==epoch&&key!=null&&resumed&&result!=null){privateThumbs.put(entry.id,result);image.setImageBitmap(result);}});
                    });}catch(RejectedExecutionException ignored){/* Bounded queue; rebind on scroll. */}
                }
                cell.setContentDescription(entry.name);return cell;
            }
        });
        privateGrid.setOnItemClickListener((g,w,p,id)->openEntry(entries.get(p)));
        privateGrid.setOnItemLongClickListener((g,w,p,id)->{entryActions(entries.get(p));return true;});
    }
    private void entryActions(VaultStore.Entry entry){
        if(key==null||busy||!resumed)return;
        showActionDialog(new AlertDialog.Builder(this).setTitle(entry.name).setItems(new String[]{"Copiar a álbum","Mover fuera de la bóveda","Información"},(d,n)->{
            if(n==2){showActionDialog(new AlertDialog.Builder(this).setTitle("Información").setMessage(entry.name+"\n"+entry.mime+"\n"+android.text.format.Formatter.formatFileSize(this,entry.size)).setPositiveButton("Cerrar",null).create());}
            else{moveRecovery=n==1;chooseRecovery(entry);}
        }).setNegativeButton("Cancelar",null).create());
    }
    private void confirmImport(){
        if(key==null||busy||imports.isEmpty())return;
        showActionDialog(new AlertDialog.Builder(this).setTitle(moveImport?"Mover a bóveda":"Guardar copias privadas")
            .setMessage(moveImport?"Se verificará una copia de los bytes originales antes de solicitar a Android eliminar los originales públicos. La bóveda no cifra los archivos nuevos. Si cancelas, se conservarán ambas copias. No tiene respaldo. Usa archivos de prueba.":"Los archivos nuevos no tendrán cifrado adicional. Los originales permanecen en la galería.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Continuar",(d,w)->importFiles()).create());
    }
    private void importFiles(){
        if(key==null||busy||!resumed)return;
        busy=true;final int token=epoch;byte[] session=key.clone();ArrayList<String> requested=new ArrayList<>(imports);imports.clear();boolean move=moveImport;
        page(move?"Preparando movimiento":"Guardando copias privadas");root.addView(text("Verificando integridad. Los originales permanecen intactos.",15));root.addView(button("Cancelar y bloquear",this::lock));
        worker.submit(()->{
            int count=0;String failure="";ArrayList<Uri> originals=new ArrayList<>();ArrayList<VaultStore.Entry> records=new ArrayList<>();
            try{
                for(String value:requested){
                    if(token!=epoch||!resumed)break;Uri uri=Uri.parse(value);
                    records.add(store.importRecord(uri,session,move,()->token==epoch&&resumed));originals.add(uri);count++;
                }
                if(move&&count==requested.size())for(int i=0;i<originals.size();i++)store.verifyOriginal(originals.get(i),records.get(i),session,()->token==epoch&&resumed);
            }catch(Exception|OutOfMemoryError e){failure=e instanceof java.io.IOException?e.getMessage():"No se pudo verificar el original. Para mover, Android debe permitir leer los bytes originales (incluidos metadatos).";}
            finally{VaultStore.wipe(session);}
            final int done=count;final String error=failure;
            ui.post(()->{
                if(token!=epoch||key==null||!resumed)return;busy=false;showContents();
                if(move&&error.isEmpty()&&done==requested.size()&&!originals.isEmpty())requestRemoveOriginals(originals);
                else notice(done+" de "+requested.size()+" copias guardadas. Los originales se conservan."+(error.isEmpty()?"":" "+error));
            });
        });
    }
    private void requestRemoveOriginals(ArrayList<Uri> originals){
        if(Build.VERSION.SDK_INT<30||key==null||!resumed)return;
        try{
            PendingIntent consent=android.provider.MediaStore.createDeleteRequest(getContentResolver(),originals);
            // The system performs the deletion only after its supported consent flow.
            startIntentSenderForResult(consent.getIntentSender(),REMOVE_ORIGINALS,null,0,0,0);
        }catch(Exception e){notice("No se retiraron los originales. Las copias privadas se conservan.");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==REMOVE_ORIGINALS){
            lock();pendingAuthMessage=result==RESULT_OK?"Android confirmó el retiro de los originales. Desbloquea la bóveda.":"Movimiento cancelado. Las copias privadas se conservan.";
            if(resumed){notice(pendingAuthMessage);pendingAuthMessage=null;}
        }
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
                showActionDialog(new AlertDialog.Builder(this).setTitle(moveRecovery?"Mover a álbum":"Copiar a álbum").setItems(labels.toArray(new String[0]),(d,n)->{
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
        showActionDialog(new AlertDialog.Builder(this).setTitle(moveRecovery?"Mover fuera de la bóveda":"Recuperar copia").setMessage("El archivo será visible en otras galerías en "+path+". "+(moveRecovery?"Se retirará de la bóveda únicamente después de verificar el destino.":"La copia privada se conserva."))
            .setNegativeButton("Cancelar",null).setPositiveButton("Recuperar",(d,n)->{if(token==epoch)recover(entry,path);}).create());
    }
    private void recover(VaultStore.Entry entry,String path){
        if(key==null||busy||!resumed)return;
        busy=true;final int token=epoch;byte[] session=key.clone();final boolean move=moveRecovery;
        page("Recuperando archivo");root.addView(text("Copiando y verificando SHA-256. El archivo privado se conserva.",15));root.addView(button("Cancelar y bloquear",this::lock));
        worker.submit(()->{
            String message;
            try{store.recover(entry,session,path,move,()->token==epoch&&resumed);message=move?"Archivo movido y verificado.":"Copia recuperada y verificada.";}
            catch(Exception|OutOfMemoryError e){message="No se pudo completar la recuperación. El archivo privado se conserva.";}
            finally{VaultStore.wipe(session);}
            final String result=message;
            ui.post(()->{if(token!=epoch||key==null||!resumed)return;busy=false;showContents();notice(result);});
        });
    }
    private void openEntry(VaultStore.Entry entry){
        if(key==null||busy||!resumed)return;
        closePreview();
        if(entry.mime.startsWith("video/")){openPrivateVideo(entry);return;}
        ArrayList<VaultStore.Entry> photos=new ArrayList<>();
        for(VaultStore.Entry e:visibleEntries)if(e.mime.startsWith("image/"))photos.add(e);
        if(!photos.contains(entry))photos.add(entry);
        final int[] index={photos.indexOf(entry)},serial={0};
        final int token=epoch;
        Dialog dialog=new Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen);preview=dialog;
        if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        FrameLayout body=new FrameLayout(this);body.setBackgroundColor(Color.BLACK);
        ZoomPhotoView zoom=new ZoomPhotoView(this);privateZoom=zoom;body.addView(zoom,new FrameLayout.LayoutParams(-1,-1));
        ImageView outgoing=new ImageView(this);outgoing.setScaleType(ImageView.ScaleType.MATRIX);outgoing.setVisibility(View.GONE);body.addView(outgoing,new FrameLayout.LayoutParams(-1,-1));zoom.setOutgoingView(outgoing);
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setBackgroundColor(0xcc000000);
        bar.addView(glyph(R.drawable.ic_lumen_back,"Volver a la bóveda",this::closePreview,true),new LinearLayout.LayoutParams(dp(48),dp(48)));
        TextView title=text(entry.name,15);title.setTextColor(Color.WHITE);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        ImageButton anim=glyph(R.drawable.ic_lumen_pause,"Pausar animación",()->{},true);anim.setVisibility(View.GONE);
        anim.setOnClickListener(w->{if(!zoom.isPageAnimating()){zoom.toggleAnimation();anim.setImageResource(zoom.isAnimationRunning()?R.drawable.ic_lumen_pause:R.drawable.ic_lumen_play);}});bar.addView(anim,new LinearLayout.LayoutParams(dp(48),dp(48)));
        bar.addView(glyph(R.drawable.ic_lumen_more,"Operaciones del archivo",()->{if(!busy&&!zoom.isPageAnimating())entryActions(photos.get(index[0]));},true),new LinearLayout.LayoutParams(dp(48),dp(48)));
        body.addView(bar,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
        LinearLayout navigation=new LinearLayout(this);navigation.setGravity(Gravity.CENTER_VERTICAL);navigation.setBackgroundColor(0xcc000000);
        TextView count=text("",13);count.setTextColor(Color.WHITE);count.setGravity(Gravity.CENTER);
        ProgressBar progress=new ProgressBar(this);body.addView(progress,new FrameLayout.LayoutParams(dp(36),dp(36),Gravity.CENTER));
        class Pager{
            void load(int target){
                if(key==null||!resumed||preview!=dialog||busy||zoom.isPageAnimating()||target<0||target>=photos.size())return;
                int direction=Integer.compare(target,index[0]);VaultStore.Entry item=photos.get(target);int req=++serial[0];byte[] session=key.clone();busy=true;zoom.setPageLoading(true);progress.setVisibility(View.VISIBLE);
                worker.submit(()->{
                    android.graphics.drawable.Drawable decoded=null;byte[] legacy=null;
                    try{
                        ImageDecoder.Source source;
                        if(item.privateFile)source=ImageDecoder.createSource(store.privateMedia(item,session));
                        else{legacy=store.read(item,session);source=ImageDecoder.createSource(java.nio.ByteBuffer.wrap(legacy));}
                        ImageDecoder.OnHeaderDecodedListener bounds=(decoder,info,src)->{
                            int w=info.getSize().getWidth(),h=info.getSize().getHeight();double max=info.isAnimated()?1280d:3072d,pixels=info.isAnimated()?1000000d:6000000d;
                            double r=Math.min(1d,Math.min(max/Math.max(w,h),Math.sqrt(pixels/((double)w*h))));decoder.setTargetSize(Math.max(1,(int)(w*r)),Math.max(1,(int)(h*r)));
                        };
                        if(item.privateFile){decoded=ImageDecoder.decodeDrawable(source,bounds);if(decoded instanceof android.graphics.drawable.AnimatedImageDrawable)((android.graphics.drawable.AnimatedImageDrawable)decoded).setRepeatCount(android.graphics.drawable.AnimatedImageDrawable.REPEAT_INFINITE);}
                        else decoded=new android.graphics.drawable.BitmapDrawable(getResources(),ImageDecoder.decodeBitmap(source,bounds));
                    }catch(Exception|OutOfMemoryError ignored){}finally{VaultStore.wipe(session);VaultStore.wipe(legacy);}
                    android.graphics.drawable.Drawable result=decoded;
                    ui.post(()->{
                        if(token!=epoch||key==null||!resumed)return;
                        busy=false;if(preview!=dialog||req!=serial[0])return;
                        zoom.setPageLoading(false);progress.setVisibility(View.GONE);
                        if(result==null){notice("No se pudo abrir la imagen.");return;}
                        index[0]=target;title.setText(item.name);count.setText((target+1)+" / "+photos.size());zoom.showMedia(result,direction);
                        anim.setVisibility(zoom.hasAnimation()?View.VISIBLE:View.GONE);anim.setImageResource(R.drawable.ic_lumen_pause);
                    });
                });
            }
        }
        Pager pager=new Pager();ImageButton previous=glyph(R.drawable.ic_lumen_back,"Anterior",()->pager.load(index[0]-1),true),next=glyph(R.drawable.ic_lumen_back,"Siguiente",()->pager.load(index[0]+1),true);next.setRotation(180);
        navigation.addView(previous,new LinearLayout.LayoutParams(dp(48),dp(48)));navigation.addView(count,new LinearLayout.LayoutParams(0,-2,1));navigation.addView(next,new LinearLayout.LayoutParams(dp(48),dp(48)));body.addView(navigation,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        zoom.setPageListener(direction->pager.load(index[0]+direction));zoom.setOnClickListener(w->{int visibility=bar.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE;bar.setVisibility(visibility);navigation.setVisibility(visibility);});
        body.setOnApplyWindowInsetsListener((w,insets)->{bar.setPadding(0,insets.getSystemWindowInsetTop(),0,0);navigation.setPadding(0,0,0,insets.getSystemWindowInsetBottom());return insets;});
        dialog.setContentView(body);dialog.setOnDismissListener(w->{if(preview==dialog)closePreview();});dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().setLayout(-1,-1);pager.load(index[0]);
    }
    private void openPrivateVideo(VaultStore.Entry entry){
        if(key==null||busy||!resumed)return;
        busy=true;final int token=epoch;byte[] session=key.clone();
        worker.submit(()->{
            File file=null;byte[] bytes=null;
            try{if(entry.privateFile)file=store.privateMedia(entry,session);else bytes=store.read(entry,session);}
            catch(Exception|OutOfMemoryError e){VaultStore.wipe(bytes);bytes=null;file=null;}finally{VaultStore.wipe(session);}
            final File source=file;final byte[] data=bytes;
            ui.post(()->{
                if(token!=epoch||key==null||!resumed){VaultStore.wipe(data);return;}busy=false;
                if(source==null&&data==null){notice("No se pudo abrir el video.");return;}
                videoBytes=data;
                DataSource.Factory factory=source!=null?FileDataSource::new:()->new ByteArrayDataSource(data);
                Uri uri=source!=null?Uri.fromFile(source):Uri.parse("memory://lumen/private");
                LumenVideoDialog dialog=new LumenVideoDialog(this,uri,entry.name,0L,false,()->token==epoch&&key!=null&&resumed,w->entryActions(entry),factory,true);
                preview=dialog;dialog.setOnDismissListener(w->{if(preview==dialog)closePreview();});dialog.show();
            });
        });
    }
}
