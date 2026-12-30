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
    // One automatic biometric attempt per fresh entry, never after cancellation or manual lock.
    private boolean autoUnlockPending=false;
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
    private boolean moveImport=false;
    private static final int PRIVATE_BATCH=StorageBatch.LIMIT;
    private final LinkedHashSet<String> privateSelected=new LinkedHashSet<>();
    private LinearLayout privateNormalBar,privateSelectionBar;
    private TextView privateSelectionTitle;
    private ImageButton privateSelectAll,privateSelectionDelete,privateSelectionActions;
    private boolean privateSelecting=false;
    private static final int REMOVE_ORIGINALS=92;
    private ArrayList<VaultStore.Entry> visibleEntries=new ArrayList<>();
    private ZoomPhotoView privateZoom;
    private Runnable privatePreviewCleanup;
    private java.util.function.Predicate<VaultStore.Entry> privatePhotoDelete;
    private final Runnable retryPrivateThumbs=this::pumpPrivateThumbs;
    private static final int THUMB_SIZE=384, THUMB_WORKERS=2;
    private final ThreadPoolExecutor thumbnailWorker=new ThreadPoolExecutor(THUMB_WORKERS,THUMB_WORKERS,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(THUMB_WORKERS),new ThreadPoolExecutor.AbortPolicy());
    private final android.util.LruCache<String,Bitmap> privateThumbs=new android.util.LruCache<String,Bitmap>((int)Math.max(8L*1024*1024,Math.min(48L*1024*1024,Runtime.getRuntime().maxMemory()/8))){@Override protected int sizeOf(String k,Bitmap b){return b.getAllocationByteCount();}};
    // UI-thread-owned queue: coalesce by record ID and keep only current targets / small idle prefetch.
    private final LinkedHashMap<String,PrivateThumbJob> thumbJobs=new LinkedHashMap<>();
    private final IdentityHashMap<ImageView,PrivateThumbJob> thumbTargets=new IdentityHashMap<>();
    private final HashSet<String> thumbFailures=new HashSet<>();
    private int runningThumbs=0;
    private boolean thumbScrollIdle=true;
    private final Runnable prefetchThumbs=this::prefetchPrivateThumbs;
    private PrivateTimeline privateGrid;
    private final ArrayList<LumenMosaic.Row> privateRows=new ArrayList<>();
    private EditText privateSearch;
    private LinearLayout privateSearchRow;
    private TextView privateFilter;
    private boolean searchVisible=false, landscape=false, wideMosaic=false;
    private String privateSort="newest";
    private int selectedColor=0xff28436a;
    private static final int MIN_DENSITY=2,MAX_DENSITY=6;
    private TextView gridStatus,emptyTitle,emptyMessage,authStatusLabel;
    private LinearLayout emptyState;
    private ProgressBar gridLoading;

    private int mutedColor=0xffaab4c4,outline=0xff303744,onAccent=0xff111318;
    private boolean lightTheme;
    private LumenPalette lumen;
    private int columns=4;
    private String filter="Todo", query="";
    private int background=0xff111318,foregroundColor=0xffeef1f8,surface=0xff1b1f27,accent=0xffa9c7ff;
    @Override protected void attachBaseContext(android.content.Context base){super.attachBaseContext(LumenLocale.wrap(base));}
    private String tr(int id){return getString(id);}
    @Override protected void onCreate(Bundle state){
        lumen=LumenUi.palette(this);LumenUi.applyTheme(this,lumen);
        super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        android.content.res.Configuration configuration=getResources().getConfiguration();
        landscape=configuration.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        wideMosaic=LumenCustomization.wideMosaic(configuration.screenWidthDp,landscape);
        store=new VaultStore(this);
        autoUnlockPending=state==null;
        moveImport=getIntent().getBooleanExtra("move_into_vault",false)&&Build.VERSION.SDK_INT>=30;
        boolean light=lumen.light;lightTheme=light;
        background=lumen.background;foregroundColor=lumen.foreground;surface=lumen.surface;accent=lumen.accent;
        mutedColor=lumen.secondary;outline=lumen.outline;onAccent=lumen.onAccent;selectedColor=lumen.selected;
        columns=Math.max(2,Math.min(6,getSharedPreferences("lumen_ui",MODE_PRIVATE).getInt("vault_density",getSharedPreferences("lumen_ui",MODE_PRIVATE).getInt("timeline_density",4))));
        // Window appearance is optional; never block the authentication screen for it.
        try{
            getWindow().setStatusBarColor(background);getWindow().setNavigationBarColor(background);
            if(Build.VERSION.SDK_INT>=30){WindowInsetsController controller=getWindow().getInsetsController();if(controller!=null){int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;controller.setSystemBarsAppearance(light?mask:0,mask);}}
            else getWindow().getDecorView().setSystemUiVisibility(light?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0);
            getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }catch(RuntimeException e){logUiFailure("window appearance",e);}
        ArrayList<String> requested=getIntent().getStringArrayListExtra("import_uris");
        if(state==null&&requested!=null&&requested.size()<=VaultStore.MAX_BATCH)imports=new ArrayList<>(requested);
        // Do not replay an import or removal request when the Activity is recreated.
        getIntent().removeExtra("import_uris");
        lockedScreen();
    }
    @Override protected void onResume(){super.onResume();resumed=true;
        if(pendingUnlock!=null){byte[] result=pendingUnlock;pendingUnlock=null;acceptKey(result);}
        if(pendingAuthMessage!=null){String message=pendingAuthMessage;pendingAuthMessage=null;if(key==null){lockedScreen();authFeedback(message,false);}else notice(message);}
        maybeAutoUnlock();
    }
    @Override public void onWindowFocusChanged(boolean hasFocus){
        super.onWindowFocusChanged(hasFocus);
        if(hasFocus)maybeAutoUnlock();
    }
    private void maybeAutoUnlock(){
        if(!autoUnlockPending||!resumed||!hasWindowFocus()||isFinishing()||isDestroyed()||store==null)return;
        // Consume before showing the system prompt: cancellation, errors and focus changes
        // must leave the PIN screen available instead of launching another dialog.
        autoUnlockPending=false;
        if(Build.VERSION.SDK_INT<Build.VERSION_CODES.R||key!=null||busy||authenticating)return;
        if(store.configured()&&store.bioConfigured()&&fingerprintAvailable())authenticate(false,true);
    }
    @Override protected void onPause(){autoUnlockPending=false;resumed=false;if(!authenticating)lock();else closePreview();super.onPause();}
    @Override protected void onStop(){cancelAuth();lock();super.onStop();}
    @Override protected void onDestroy(){cancelAuth();lock();worker.shutdownNow();thumbnailWorker.shutdownNow();super.onDestroy();}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView text(String value,int size){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(foregroundColor);t.setPadding(0,dp(8),0,dp(8));return t;
    }
    private android.graphics.drawable.GradientDrawable shape(int color,int radius,int stroke){
        return LumenUi.shape(this,color,radius,stroke);
    }
    private android.graphics.drawable.RippleDrawable ripple(int color,int radius,int stroke){
        return LumenUi.ripple(this,color,radius,stroke,lumen.ripple);
    }
    private TextView label(String value,int size,int color,boolean strong){
        TextView t=text(value,size);t.setTextColor(color);t.setPadding(0,0,0,0);
        if(strong)t.setTypeface(android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL));return t;
    }
    private Button action(String title,Runnable run,boolean primary){
        Button b=new Button(this);b.setAllCaps(false);b.setText(title);b.setTextSize(15);b.setTextColor(primary?onAccent:foregroundColor);
        b.setTypeface(android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL));b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setPadding(dp(14),dp(8),dp(14),dp(8));
        LumenPalette tokens=LumenUi.palette(this);b.setBackground(LumenUi.controlRipple(this,primary?accent:surface,14,primary?0:tokens.controlOutline,primary?onAccent:accent,tokens.ripple));b.setOnClickListener(w->run.run());return b;
    }
    private Button button(String title,Runnable run){return action(title,run,false);}
    private void addSpaced(LinearLayout parent,View view,int top){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(top);parent.addView(view,lp);
    }
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private void page(String title){page(title,false);}
    private void page(String title,boolean gallery){
        int horizontal=gallery?0:dp(16),vertical=gallery?0:dp(12);
        root=vertical();root.setBackgroundColor(background);root.setPadding(horizontal,vertical,horizontal,vertical);
        root.setFocusableInTouchMode(true);root.setSaveEnabled(false);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            if(Build.VERSION.SDK_INT>=30){android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());v.setPadding(horizontal+i.left,vertical+i.top,horizontal+i.right,vertical+i.bottom);}
            else v.setPadding(horizontal+insets.getSystemWindowInsetLeft(),vertical+insets.getSystemWindowInsetTop(),horizontal+insets.getSystemWindowInsetRight(),vertical+insets.getSystemWindowInsetBottom());
            return gallery?insets.consumeSystemWindowInsets():insets;
        });
        setContentView(root);root.requestApplyInsets();root.requestFocus();
        if(!title.isEmpty())root.addView(text(title,25));
    }
    private EditText pinField(String hint){
        EditText e=new EditText(this);e.setTextColor(foregroundColor);e.setHintTextColor(mutedColor);e.setHint(hint);
        e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(12)});
        e.setSingleLine(true);e.setSaveEnabled(false);e.setLongClickable(false);e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        e.setTextSize(19);e.setLetterSpacing(.06f);e.setGravity(Gravity.CENTER);e.setPadding(dp(12),dp(12),dp(12),dp(12));e.setMinHeight(dp(56));e.setBackground(LumenUi.controlRipple(this,background,14,LumenUi.palette(this).controlOutline,accent,LumenUi.palette(this).ripple));
        return e;
    }
    private void hideKeyboard(){
        View focus=getCurrentFocus();
        if(focus!=null){android.view.inputmethod.InputMethodManager keyboard=getSystemService(android.view.inputmethod.InputMethodManager.class);if(keyboard!=null)keyboard.hideSoftInputFromWindow(focus.getWindowToken(),0);focus.clearFocus();}
    }
    private void authFeedback(String message,boolean error){
        if(authStatusLabel!=null&&key==null){authStatusLabel.setText(message);authStatusLabel.setTextColor(error?(lightTheme?0xffa42d35:0xffffb4ab):mutedColor);authStatusLabel.setVisibility(View.VISIBLE);}
    }
    private void animateEntrance(View view){
        if(android.animation.ValueAnimator.areAnimatorsEnabled()){view.setAlpha(0f);view.setTranslationY(dp(8));view.animate().alpha(1f).translationY(0f).setDuration(180).start();}
    }
    private int authStatus(int authenticators){
        if(Build.VERSION.SDK_INT<30)return -1;
        BiometricManager bm=getSystemService(BiometricManager.class);
        return bm==null?-1:bm.canAuthenticate(authenticators);
    }
    private boolean phoneAvailable(){return Build.VERSION.SDK_INT>=30&&authStatus(BiometricManager.Authenticators.BIOMETRIC_STRONG|BiometricManager.Authenticators.DEVICE_CREDENTIAL)==BiometricManager.BIOMETRIC_SUCCESS;}
    private boolean fingerprintAvailable(){return Build.VERSION.SDK_INT>=30&&authStatus(BiometricManager.Authenticators.BIOMETRIC_STRONG)==BiometricManager.BIOMETRIC_SUCCESS;}
    private boolean credentialAvailable(){return Build.VERSION.SDK_INT>=30&&authStatus(BiometricManager.Authenticators.DEVICE_CREDENTIAL)==BiometricManager.BIOMETRIC_SUCCESS;}
    private void authNotice(String message){
        if(resumed){if(key==null){lockedScreen();authFeedback(message,false);}else notice(message);}
        else pendingAuthMessage=message;
    }
    private boolean useBasicLock=false;
    private void logUiFailure(String stage,RuntimeException error){
        // Do not log exception messages, PINs, file names or URI contents.
        StringBuilder trace=new StringBuilder(error.getClass().getName());
        StackTraceElement[] frames=error.getStackTrace();
        for(int i=0;i<Math.min(frames.length,12);i++)trace.append("\n").append(frames[i].toString());
        android.util.Log.e("GalleryRSVault",stage+": "+trace);
    }
    private void lockedScreen(){
        if(key!=null)throw new IllegalStateException("Lock screen requires locked session");
        if(!useBasicLock){
            try{polishedLockScreen();return;}
            catch(RuntimeException e){logUiFailure("lock UI",e);useBasicLock=true;}
        }
        basicLockScreen();
    }
    private void polishedLockScreen(){
        page("");
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(glyph(R.drawable.ic_lumen_back,tr(R.string.lumen_text_015),this::finish,false),new LinearLayout.LayoutParams(dp(48),dp(48)));
        top.addView(label(tr(R.string.experience_private),12,mutedColor,true),new LinearLayout.LayoutParams(0,-2,1));root.addView(top);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        FrameLayout center=new FrameLayout(this);scroll.addView(center,new FrameLayout.LayoutParams(-1,-2));
        LinearLayout column=vertical();column.setGravity(Gravity.CENTER_HORIZONTAL);
        // Let the ScrollView measure the available width, including system insets.
        FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER);cp.topMargin=dp(20);cp.bottomMargin=dp(20);center.addView(column,cp);
        int extra=Math.max(0,(getResources().getDisplayMetrics().widthPixels-dp(452))/2);
        column.setPadding(extra,0,extra,0);
        ImageView mark=new ImageView(this);mark.setImageResource(R.drawable.ic_lumen_vault);mark.setColorFilter(accent);mark.setPadding(dp(20),dp(20),dp(20),dp(20));mark.setBackground(shape(surface,28,outline));mark.setContentDescription(tr(R.string.lumen_text_080));column.addView(mark,new LinearLayout.LayoutParams(dp(80),dp(80)));
        TextView headline=label(tr(R.string.lumen_text_080),28,foregroundColor,true);headline.setAccessibilityHeading(true);headline.setGravity(Gravity.CENTER);addSpaced(column,headline,18);
        TextView subtitle=label(tr(R.string.lumen_text_170),14,mutedColor,false);subtitle.setGravity(Gravity.CENTER);addSpaced(column,subtitle,8);
        LinearLayout card=vertical();card.setPadding(dp(20),dp(20),dp(20),dp(20));card.setBackground(shape(surface,22,outline));addSpaced(column,card,24);
        boolean create=!store.configured();
        if(create&&store.hasRecords()){card.addView(label(tr(R.string.lumen_text_195),15,foregroundColor,false));addSpaced(card,button(tr(R.string.lumen_text_017),this::finish),16);return;}
        card.addView(label(create?tr(R.string.experience_setup):tr(R.string.experience_unlock),19,foregroundColor,true));
        addSpaced(card,label(create?tr(R.string.lumen_text_174):tr(R.string.lumen_text_175),13,mutedColor,false),6);
        EditText pin=pinField(create?tr(R.string.experience_new_pin):tr(R.string.lumen_text_171));addSpaced(card,pin,18);
        EditText repeat=create?pinField(tr(R.string.experience_repeat_pin)):null;if(repeat!=null)addSpaced(card,repeat,10);
        authStatusLabel=label("",13,mutedColor,false);authStatusLabel.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);authStatusLabel.setVisibility(View.GONE);addSpaced(card,authStatusLabel,10);
        Button submit=action(create?tr(R.string.lumen_text_172):tr(R.string.lumen_text_173),()->{},true);
        Runnable unlock=()->{
            if(busy||authenticating||!resumed)return;
            autoUnlockPending=false;
            if(!create&&store.waitMillis()>0){authFeedback(getString(R.string.experience_retry,(store.waitMillis()+999)/1000),true);return;}
            char[] value=pin.getText().toString().toCharArray();char[] confirmation=repeat==null?null:repeat.getText().toString().toCharArray();
            pin.setText("");if(repeat!=null)repeat.setText("");
            boolean valid=VaultStore.validPin(value)&&(confirmation==null||Arrays.equals(value,confirmation));
            if(confirmation!=null)Arrays.fill(confirmation,'\0');
            if(!valid){Arrays.fill(value,'\0');authFeedback(tr(R.string.lumen_text_196),true);return;}
            hideKeyboard();busy=true;submit.setEnabled(false);submit.setAlpha(.65f);authFeedback(tr(R.string.experience_verify),false);final int token=epoch;
            worker.submit(()->{
                byte[] unlocked=null;try{unlocked=create?store.setup(value):store.unlock(value);}catch(Exception ignored){}finally{Arrays.fill(value,'\0');}
                byte[] result=unlocked;
                ui.post(()->{if(token!=epoch||!resumed){VaultStore.wipe(result);return;}busy=false;submit.setEnabled(true);submit.setAlpha(1f);
                    if(result==null){long wait=store.waitMillis();authFeedback(wait>0?getString(R.string.experience_attempts,(wait+999)/1000):tr(R.string.experience_denied),true);}
                    else acceptKey(result);});
            });
        };
        submit.setOnClickListener(w->unlock.run());addSpaced(card,submit,16);
        pin.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);pin.setOnEditorActionListener((w,id,event)->{if(id==android.view.inputmethod.EditorInfo.IME_ACTION_DONE){if(repeat!=null)repeat.requestFocus();else unlock.run();return true;}return false;});
        if(repeat!=null){repeat.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);repeat.setOnEditorActionListener((w,id,event)->{if(id==android.view.inputmethod.EditorInfo.IME_ACTION_DONE){unlock.run();return true;}return false;});}
        if(!create&&store.bioConfigured()&&phoneAvailable()){
            TextView alternative=label(tr(R.string.experience_alternative),13,mutedColor,true);alternative.setGravity(Gravity.CENTER);addSpaced(card,alternative,20);
            if(fingerprintAvailable()){Button finger=action(tr(R.string.lumen_compat_fingerprint),()->{hideKeyboard();authenticate(false,true);},false);addSpaced(card,finger,10);}
            if(credentialAvailable())addSpaced(card,action(tr(R.string.lumen_text_176),()->{hideKeyboard();authenticate(false,false);},false),8);
        }
        TextView foot=label(create?tr(R.string.lumen_text_192):tr(R.string.lumen_text_193),14,mutedColor,false);foot.setGravity(Gravity.CENTER);addSpaced(column,foot,20);
        if(resumed)animateEntrance(card);
    }
    private Button basicButton(String title,Runnable run){
        Button b=new Button(this);b.setAllCaps(false);b.setText(title);b.setOnClickListener(w->run.run());return b;
    }
    private EditText basicPinField(String hint){
        EditText e=new EditText(this);e.setTextColor(foregroundColor);e.setHintTextColor(mutedColor);e.setHint(hint);
        e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(12)});
        e.setSingleLine(true);e.setSaveEnabled(false);e.setLongClickable(false);e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);return e;
    }
    private void basicLockScreen(){
        page(tr(R.string.lumen_text_080));root.addView(text(tr(R.string.lumen_text_194),14));
        authStatusLabel=text("",13);authStatusLabel.setVisibility(View.GONE);root.addView(authStatusLabel);
        boolean create=!store.configured();
        if(create&&store.hasRecords()){root.addView(text(tr(R.string.lumen_text_195),15));root.addView(basicButton(tr(R.string.lumen_text_017),this::finish));return;}
        if(create)root.addView(text(tr(R.string.experience_warning),14));
        EditText pin=basicPinField(create?tr(R.string.experience_new_pin):tr(R.string.lumen_text_171));root.addView(pin);
        EditText repeat=create?basicPinField(tr(R.string.experience_repeat_pin)):null;if(repeat!=null)root.addView(repeat);
        root.addView(basicButton(create?tr(R.string.lumen_text_172):tr(R.string.lumen_text_173),()->{
            if(busy||authenticating||!resumed)return;
            autoUnlockPending=false;
            if(!create&&store.waitMillis()>0){notice(getString(R.string.experience_retry,(store.waitMillis()+999)/1000));return;}
            char[] value=pin.getText().toString().toCharArray();char[] confirmation=repeat==null?null:repeat.getText().toString().toCharArray();
            pin.setText("");if(repeat!=null)repeat.setText("");
            boolean valid=VaultStore.validPin(value)&&(confirmation==null||Arrays.equals(value,confirmation));
            if(confirmation!=null)Arrays.fill(confirmation,'\0');
            if(!valid){Arrays.fill(value,'\0');notice(tr(R.string.lumen_text_197));return;}
            busy=true;final int token=epoch;
            worker.submit(()->{
                byte[] unlocked=null;try{unlocked=create?store.setup(value):store.unlock(value);}catch(Exception ignored){}finally{Arrays.fill(value,'\0');}
                byte[] result=unlocked;
                ui.post(()->{if(token!=epoch||!resumed){VaultStore.wipe(result);return;}busy=false;if(result==null)notice(tr(R.string.experience_denied));else acceptKey(result);});
            });
        }));
        if(!create&&store.bioConfigured()){
            if(fingerprintAvailable())root.addView(basicButton(tr(R.string.lumen_compat_fingerprint),()->authenticate(false,true)));
            if(credentialAvailable())root.addView(basicButton(tr(R.string.lumen_text_176),()->authenticate(false,false)));
        }
        root.addView(basicButton(tr(R.string.lumen_text_017),this::finish));
    }
    private void acceptKey(byte[] master){
        hideKeyboard();authStatusLabel=null;VaultStore.wipe(key);key=master;
        try{showContents();}
        catch(RuntimeException e){logUiFailure("gallery UI",e);lock();authFeedback(tr(R.string.lumen_rc7_vault_failed),true);}
    }
    private void notice(String message){if(resumed&&!isFinishing())Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
    private void closePreview(){
        privatePhotoDelete=null;
        if(privatePreviewCleanup!=null){Runnable cleanup=privatePreviewCleanup;privatePreviewCleanup=null;cleanup.run();}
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
        autoUnlockPending=false;
        if(actionDialog!=null){AlertDialog old=actionDialog;actionDialog=null;old.dismiss();}
        ++epoch;busy=false;clearPrivateSelection();privateNormalBar=null;privateSelectionBar=null;privateSelectionTitle=null;privateSelectAll=null;privateSelectionDelete=null;privateSelectionActions=null;cancelPrivateThumbs();privateThumbs.evictAll();thumbFailures.clear();visibleEntries.clear();if(privateGrid!=null){privateGrid.cancelMotion();clearPrivateTiles(privateGrid);privateGrid.setAdapter(null);privateGrid.setTag(null);privateGrid=null;}privateRows.clear();privateSearch=null;privateSearchRow=null;privateFilter=null;searchVisible=false;privateSort="newest";gridStatus=null;emptyState=null;emptyTitle=null;emptyMessage=null;gridLoading=null;authStatusLabel=null;query="";filter="Todo";closePreview();VaultStore.wipe(key);key=null;VaultStore.wipe(pendingUnlock);pendingUnlock=null;pendingAuthMessage=null;
        if(!isFinishing()&&store!=null)lockedScreen();
    }
    private void cancelAuth(){
        authenticating=false;
        if(authSignal!=null){authSignal.cancel();authSignal=null;}VaultStore.wipe(enrollmentKey);enrollmentKey=null;
    }
    private void authenticate(boolean enroll,boolean fingerprint){
        autoUnlockPending=false;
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
            BiometricPrompt.Builder builder=new BiometricPrompt.Builder(this).setTitle(tr(R.string.lumen_text_181))
                .setSubtitle(enroll?tr(R.string.lumen_text_182):tr(R.string.lumen_compat_unlock_private)).setAllowedAuthenticators(mode);
            if(fingerprint)builder.setNegativeButton(tr(R.string.lumen_text_177),getMainExecutor(),(dialog,which)->{if(authSignal==request){cancelAuth();authNotice(tr(R.string.lumen_text_198));}});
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
                            store.saveBiometric(c,enrollmentKey);cancelAuth();authNotice(tr(R.string.lumen_text_199));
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
        return LumenUi.shape(this,color,radius,0);
    }
    private ImageButton glyph(int res,String description,Runnable action,boolean white){
        return LumenUi.icon(this,res,description,action,white?Color.WHITE:foregroundColor,white?LumenPalette.MEDIA_RIPPLE:lumen.ripple);
    }
    private boolean privateAuthorized(){return key!=null&&resumed&&!isFinishing();}
    @Override public void onBackPressed(){
        if(privateAuthorized()&&privateSelecting){clearPrivateSelection();return;}
        if(privateAuthorized()&&searchVisible){togglePrivateSearch();return;}
        super.onBackPressed();
    }
    private void togglePrivateSearch(){
        if(!privateAuthorized()||privateSearchRow==null||privateSearch==null)return;
        searchVisible=!searchVisible;privateSearchRow.setVisibility(searchVisible?View.VISIBLE:View.GONE);
        if(searchVisible){EditText field=privateSearch;field.requestFocus();field.post(()->{if(privateAuthorized()&&searchVisible&&privateSearch==field){android.view.inputmethod.InputMethodManager keyboard=getSystemService(android.view.inputmethod.InputMethodManager.class);if(keyboard!=null)keyboard.showSoftInput(field,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);}});}
        else{hideKeyboard();privateSearch.setText("");query="";refreshPrivateGrid();}
    }
    private void showPrivateKind(){
        if(!privateAuthorized())return;
        showActionDialog(new AlertDialog.Builder(this).setTitle(tr(R.string.lumen_text_084))
            .setSingleChoiceItems(new String[]{tr(R.string.lumen_text_004),tr(R.string.lumen_text_085),tr(R.string.lumen_text_086)},"Fotos".equals(filter)?1:"Videos".equals(filter)?2:0,(d,n)->{filter=new String[]{"Todo","Fotos","Videos"}[n];d.dismiss();refreshPrivateGrid();}).setNegativeButton(tr(R.string.lumen_text_044),null).create());
    }
    private void showPrivateDensity(){
        if(!privateAuthorized())return;
        showActionDialog(new AlertDialog.Builder(this).setTitle(tr(R.string.lumen_text_069)).setSingleChoiceItems(new String[]{"2","3","4","5","6"},columns-2,(d,n)->{setDensity(n+2);d.dismiss();}).setNegativeButton(tr(R.string.lumen_text_046),null).create());
    }
    private void showPrivateFilters(){
        if(!privateAuthorized())return;
        showActionDialog(new AlertDialog.Builder(this).setTitle(tr(R.string.lumen_text_010)).setItems(new String[]{tr(R.string.lumen_text_087),tr(R.string.lumen_text_088),tr(R.string.lumen_text_069)},(d,n)->{
            if(!privateAuthorized())return;
            if(n==0)showPrivateKind();else if(n==2)showPrivateDensity();
            else showActionDialog(new AlertDialog.Builder(this).setTitle(tr(R.string.lumen_text_089)).setSingleChoiceItems(new String[]{tr(R.string.lumen_text_090),tr(R.string.lumen_text_091),tr(R.string.lumen_text_092)},"oldest".equals(privateSort)?1:"name".equals(privateSort)?2:0,(x,i)->{privateSort=new String[]{"newest","oldest","name"}[i];x.dismiss();refreshPrivateGrid();}).setNegativeButton(tr(R.string.lumen_text_044),null).create());
        }).setNegativeButton(tr(R.string.lumen_text_044),null).create());
    }
    private void showPrivateOptions(){
        if(!privateAuthorized()||busy)return;
        ArrayList<String> choices=new ArrayList<>();ArrayList<Runnable> run=new ArrayList<>();
        choices.add(tr(R.string.lumen_text_178));run.add(this::lock);
        if(fingerprintAvailable()){choices.add(tr(R.string.lumen_text_179));run.add(()->authenticate(true,true));}
        if(credentialAvailable()){choices.add(tr(R.string.lumen_text_180));run.add(()->authenticate(true,false));}
        choices.add(tr(R.string.lumen_text_069));run.add(this::showPrivateDensity);
        showActionDialog(new AlertDialog.Builder(this).setTitle(tr(R.string.lumen_text_080)).setItems(choices.toArray(new String[0]),(d,n)->{if(privateAuthorized())run.get(n).run();}).setNegativeButton(tr(R.string.lumen_text_044),null).create());
    }
    private void showContents(){
        if(!privateAuthorized())return;
        clearPrivateSelection();
        if(privateGrid!=null){privateGrid.cancelMotion();clearPrivateTiles(privateGrid);privateGrid.setAdapter(null);privateGrid.setTag(null);privateGrid=null;}
        privateRows.clear();visibleEntries.clear();cancelPrivateThumbs();thumbFailures.clear();
        page("",true);
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(8),0,dp(4),0);
        bar.addView(glyph(R.drawable.ic_lumen_back,tr(R.string.lumen_text_015),this::finish,false),new LinearLayout.LayoutParams(dp(48),dp(48)));
        TextView title=LumenUi.heading(this,tr(R.string.lumen_text_080),foregroundColor);bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        bar.addView(glyph(R.drawable.ic_lumen_search,tr(R.string.lumen_text_009),this::togglePrivateSearch,false),new LinearLayout.LayoutParams(dp(48),dp(48)));
        bar.addView(glyph(R.drawable.ic_lumen_filter,tr(R.string.lumen_text_010),this::showPrivateFilters,false),new LinearLayout.LayoutParams(dp(48),dp(48)));
        bar.addView(glyph(R.drawable.ic_lumen_vault,tr(R.string.lumen_text_178),this::lock,false),new LinearLayout.LayoutParams(dp(48),dp(48)));
        bar.addView(glyph(R.drawable.ic_lumen_more,tr(R.string.lumen_text_012),this::showPrivateOptions,false),new LinearLayout.LayoutParams(dp(48),dp(48)));
        bar.setMinimumHeight(dp(LumenPalette.BAR));root.addView(bar,new LinearLayout.LayoutParams(-1,-2));privateNormalBar=bar;
        privateSelectionBar=new LinearLayout(this);privateSelectionBar.setGravity(Gravity.CENTER_VERTICAL);privateSelectionBar.setBackgroundColor(surface);privateSelectionBar.setPadding(dp(4),0,dp(4),0);
        privateSelectionBar.addView(glyph(R.drawable.ic_lumen_close,tr(R.string.lumen_text_018),this::clearPrivateSelection,false),new LinearLayout.LayoutParams(dp(48),dp(48)));
        privateSelectionTitle=label("0"+tr(R.string.lumen_text_131),18,foregroundColor,true);privateSelectionTitle.setMaxLines(LumenUi.largeText(this)?3:1);privateSelectionTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);privateSelectionBar.addView(privateSelectionTitle,new LinearLayout.LayoutParams(0,-2,1));
        privateSelectAll=glyph(R.drawable.ic_lumen_select_all,tr(R.string.lumen_text_019),this::selectAllPrivate,false);privateSelectionBar.addView(privateSelectAll,new LinearLayout.LayoutParams(dp(48),dp(48)));
        privateSelectionDelete=glyph(R.drawable.ic_lumen_delete,tr(R.string.lumen_text_025),()->askPrivateDelete(selectedPrivate()),false);
        privateSelectionDelete.setEnabled(false);privateSelectionDelete.setAlpha(0.4f);
        privateSelectionBar.addView(privateSelectionDelete,new LinearLayout.LayoutParams(dp(48),dp(48)));
        privateSelectionActions=glyph(R.drawable.ic_lumen_more,tr(R.string.lumen_text_027),this::privateBatchActions,false);privateSelectionBar.addView(privateSelectionActions,new LinearLayout.LayoutParams(dp(48),dp(48)));privateSelectionBar.setVisibility(View.GONE);privateSelectionBar.setMinimumHeight(dp(LumenPalette.BAR));root.addView(privateSelectionBar,new LinearLayout.LayoutParams(-1,-2));
        if(!imports.isEmpty()){
            LinearLayout pending=vertical();pending.setPadding(dp(12),dp(12),dp(12),dp(12));pending.setBackground(shape(surface,16,outline));
            pending.addView(label(getString(R.string.lumen_rc7_pending,imports.size()),14,foregroundColor,true));
            LinearLayout buttons=new LinearLayout(this);buttons.addView(action(tr(R.string.lumen_text_044),()->{imports.clear();showContents();},false),new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.leftMargin=dp(8);buttons.addView(action(moveImport?tr(R.string.lumen_text_226):tr(R.string.lumen_rc7_save_copy),this::confirmImport,true),lp);addSpaced(pending,buttons,8);LinearLayout.LayoutParams pendingLp=new LinearLayout.LayoutParams(-1,-2);pendingLp.setMargins(dp(12),dp(4),dp(12),dp(4));root.addView(pending,pendingLp);
        }
        privateSearchRow=new LinearLayout(this);privateSearchRow.setGravity(Gravity.CENTER_VERTICAL);privateSearchRow.setPadding(dp(12),0,dp(12),0);
        EditText search=new EditText(this);privateSearch=search;LumenUi.search(search,foregroundColor,mutedColor,surface);search.setHint(tr(R.string.lumen_text_008));search.setSaveEnabled(false);search.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);search.setText(query);search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        privateSearchRow.addView(search,new LinearLayout.LayoutParams(-1,dp(48)));root.addView(privateSearchRow,new LinearLayout.LayoutParams(-1,-2));privateSearchRow.setVisibility(searchVisible?View.VISIBLE:View.GONE);
        search.setOnEditorActionListener((w,id,event)->{if(id==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH){hideKeyboard();return true;}return false;});
        LinearLayout summary=new LinearLayout(this);summary.setGravity(Gravity.CENTER_VERTICAL);summary.setPadding(dp(8),0,dp(8),0);
        gridStatus=new TextView(this);gridStatus.setTextColor(mutedColor);gridStatus.setTextSize(12);gridStatus.setPadding(dp(4),dp(3),dp(8),dp(5));gridStatus.setText(tr(R.string.lumen_text_183));summary.addView(gridStatus,new LinearLayout.LayoutParams(0,-2,1));
        privateFilter=new TextView(this);privateFilter.setTextSize(13);privateFilter.setGravity(Gravity.CENTER);privateFilter.setPadding(dp(12),0,dp(12),0);privateFilter.setMinWidth(dp(84));privateFilter.setClickable(true);privateFilter.setFocusable(true);privateFilter.setOnClickListener(w->showPrivateKind());summary.addView(privateFilter,new LinearLayout.LayoutParams(-2,dp(48)));root.addView(summary,new LinearLayout.LayoutParams(-1,-2));updateFilters();
        FrameLayout content=new FrameLayout(this);root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        PrivateTimeline grid=new PrivateTimeline();privateGrid=grid;grid.setItemsCanFocus(true);grid.setClipChildren(false);grid.setDivider(null);grid.setDividerHeight(0);grid.setPadding(dp(3),0,dp(3),dp(4));grid.setClipToPadding(false);grid.setAdapter(new PrivateAdapter());grid.setRecyclerListener(w->{clearPrivateTiles(w);});content.addView(grid,new FrameLayout.LayoutParams(-1,-1));
        thumbScrollIdle=true;
        grid.setOnScrollListener(new AbsListView.OnScrollListener(){
            public void onScrollStateChanged(AbsListView list,int state){if(privateGrid!=grid)return;thumbScrollIdle=state==SCROLL_STATE_IDLE;ui.removeCallbacks(prefetchThumbs);if(thumbScrollIdle)schedulePrivatePrefetch();else cancelPrivatePrefetch();}
            public void onScroll(AbsListView list,int first,int visible,int total){if(privateGrid==grid&&thumbScrollIdle)schedulePrivatePrefetch();}
        });
        emptyState=vertical();emptyState.setGravity(Gravity.CENTER);emptyState.setPadding(dp(20),dp(16),dp(20),dp(16));emptyState.setVisibility(View.GONE);
        ImageView emptyIcon=new ImageView(this);emptyIcon.setImageResource(R.drawable.ic_lumen_vault);emptyIcon.setColorFilter(accent);emptyIcon.setPadding(dp(16),dp(16),dp(16),dp(16));emptyIcon.setBackground(shape(surface,22,outline));emptyState.addView(emptyIcon,new LinearLayout.LayoutParams(dp(64),dp(64)));
        emptyTitle=label("",19,foregroundColor,true);emptyTitle.setGravity(Gravity.CENTER);addSpaced(emptyState,emptyTitle,14);
        emptyMessage=label("",14,mutedColor,false);emptyMessage.setGravity(Gravity.CENTER);addSpaced(emptyState,emptyMessage,8);content.addView(emptyState,new FrameLayout.LayoutParams(-1,-1));
        gridLoading=new ProgressBar(this);gridLoading.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(accent));gridLoading.setContentDescription(tr(R.string.lumen_text_184));content.addView(gridLoading,new FrameLayout.LayoutParams(dp(36),dp(36),Gravity.CENTER));
        final int token=epoch;byte[] session=key.clone();busy=true;
        worker.submit(()->{
            List<VaultStore.Entry> entries=null;try{entries=store.entries(session);}catch(Exception ignored){}finally{VaultStore.wipe(session);}
            List<VaultStore.Entry> result=entries;
            ui.post(()->{
                if(token!=epoch||!privateAuthorized()||privateGrid!=grid)return;
                busy=false;gridLoading.setVisibility(View.GONE);
                if(result==null){gridStatus.setText(tr(R.string.lumen_text_189));showEmpty(tr(R.string.lumen_text_190),tr(R.string.lumen_text_191));return;}
                HashSet<String> live=new HashSet<>();for(VaultStore.Entry entry:result)live.add(entry.id);
                for(String id:privateThumbs.snapshot().keySet())if(!live.contains(id))privateThumbs.remove(id);
                grid.setTag(result);query=search.getText().toString();refreshPrivateGrid();
            });
        });
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){if(privateSearch==search&&privateAuthorized()){query=s.toString();refreshPrivateGrid();}}
            public void afterTextChanged(android.text.Editable e){}
        });
    }
    private void updateFilters(){
        if(privateFilter==null)return;
        boolean all="Todo".equals(filter);String filterLabel="Fotos".equals(filter)?tr(R.string.lumen_text_001):"Videos".equals(filter)?tr(R.string.lumen_text_005):tr(R.string.lumen_text_004);privateFilter.setText(getString(R.string.lumen_rc81_dropdown,filterLabel));privateFilter.setContentDescription(tr(R.string.lumen_text_134)+filterLabel);privateFilter.setTextColor(all?foregroundColor:accent);
        privateFilter.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(lightTheme?0x22345da8:0x33a9c7ff),rounded(all?surface:selectedColor,16),rounded(Color.WHITE,16)));
    }
    private void showEmpty(String title,String detail){
        if(emptyState==null||privateGrid==null)return;
        emptyTitle.setText(title);emptyMessage.setText(detail);emptyState.setVisibility(View.VISIBLE);privateGrid.setVisibility(View.GONE);
    }
    private void setDensity(int count){
        if(privateGrid==null||!privateAuthorized()||count==columns||busy)return;
        privateGrid.transitionDensity(Math.max(MIN_DENSITY,Math.min(MAX_DENSITY,count)),privateGrid.getWidth()/2f,privateGrid.getHeight()/2f);
    }
    private String privateMonth(int index){
        long date=visibleEntries.get(index).addedAt;
        if(date<=0)return "";
        return java.time.YearMonth.from(java.time.Instant.ofEpochMilli(date).atZone(java.time.ZoneId.systemDefault())).toString();
    }
    private String privateMonthLabel(String key){
        if(key.isEmpty())return tr(R.string.lumen_text_126);
        try{String value=java.time.YearMonth.parse(key).format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy",LumenLocale.current(this)));return value.substring(0,1).toUpperCase(LumenLocale.current(this))+value.substring(1);}
        catch(Exception e){return tr(R.string.lumen_text_126);}
    }
    private int firstPrivateMedia(){
        if(privateGrid==null)return 0;
        for(int i=privateGrid.getFirstVisiblePosition();i<privateRows.size();i++)if(privateRows.get(i).count>0)return privateRows.get(i).start;
        return 0;
    }
    private int[] privateBounds(LumenMosaic.Row row,int i,int width){return LumenMosaic.bounds(row,i,width,dp(3),dp(220));}
    private void rebuildPrivateRows(int anchor,float anchorY){
        if(privateGrid==null||!privateAuthorized())return;
        cancelPrivateThumbs();clearPrivateTiles(privateGrid);privateRows.clear();
        boolean grouped=!"name".equals(privateSort),hero=grouped&&"newest".equals(privateSort)&&query.trim().isEmpty()&&"Todo".equals(filter)&&columns<=4&&!wideMosaic;
        privateRows.addAll(LumenMosaic.build(visibleEntries.size(),columns,wideMosaic,grouped,hero,this::privateMonth,this::privateMonthLabel,i->visibleEntries.get(i).mime.startsWith("image/")));
        ((BaseAdapter)privateGrid.getAdapter()).notifyDataSetChanged();
        if(anchor>=0)for(int i=0;i<privateRows.size();i++){
            LumenMosaic.Row row=privateRows.get(i);
            if(row.count>0&&anchor>=row.start&&anchor<row.start+row.count){
                int offset=0;if(!Float.isNaN(anchorY)){int width=Math.max(1,privateGrid.getWidth()-privateGrid.getPaddingLeft()-privateGrid.getPaddingRight());int[] b=privateBounds(row,anchor-row.start,width);offset=Math.round(anchorY-(b[1]+b[3])/2f)-privateGrid.getPaddingTop();}
                privateGrid.setSelectionFromTop(i,offset);return;
            }
        }
        privateGrid.setSelectionFromTop(0,0);
    }
    private void refreshPrivateGrid(){refreshPrivateGrid(-1,null);}
    @SuppressWarnings("unchecked")
    private void refreshPrivateGrid(int anchor,String anchorId){
        if(!privateAuthorized()||privateGrid==null||!(privateGrid.getTag() instanceof List))return;
        clearPrivateSelection();privateGrid.cancelMotion();cancelPrivateThumbs();
        ArrayList<VaultStore.Entry> entries=new ArrayList<>();
        for(VaultStore.Entry e:(List<VaultStore.Entry>)privateGrid.getTag()){
            if("Fotos".equals(filter)&&!e.mime.startsWith("image/")||"Videos".equals(filter)&&!e.mime.startsWith("video/"))continue;
            if(e.name.toLowerCase(Locale.ROOT).contains(query.trim().toLowerCase(Locale.ROOT)))entries.add(e);
        }
        Comparator<VaultStore.Entry> names=Comparator.comparing(e->e.name,String.CASE_INSENSITIVE_ORDER);
        if("name".equals(privateSort))entries.sort(names);
        else{Comparator<VaultStore.Entry> date=Comparator.comparingLong(e->e.addedAt);if("newest".equals(privateSort))date=date.reversed();entries.sort(date.thenComparing(names));}
        visibleEntries=entries;updateFilters();gridStatus.setText(getString(R.string.lumen_rc81_private_summary,getResources().getQuantityString(R.plurals.lumen_rc81_files,entries.size(),entries.size())));
        ArrayList<String> orderedIds=new ArrayList<>();for(VaultStore.Entry e:entries)orderedIds.add(e.id);
        rebuildPrivateRows(anchor<0?-1:VaultPaging.anchor(orderedIds,anchorId,anchor),Float.NaN);
        if(entries.isEmpty()){showEmpty(query.trim().isEmpty()&&"Todo".equals(filter)?tr(R.string.lumen_text_186):tr(R.string.lumen_text_119),query.trim().isEmpty()&&"Todo".equals(filter)?tr(R.string.lumen_text_187):tr(R.string.lumen_text_188));return;}
        emptyState.setVisibility(View.GONE);privateGrid.setVisibility(View.VISIBLE);
    }
    private void clearPrivateTiles(View view){
        if(view instanceof ImageView){cancelPrivateTarget((ImageView)view);((ImageView)view).setImageDrawable(null);view.setTag(null);}
        else if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)clearPrivateTiles(group.getChildAt(i));}
    }
    private final class PrivateAdapter extends BaseAdapter{
        public int getCount(){return privateRows.size();}
        public Object getItem(int position){return privateRows.get(position);}
        public long getItemId(int position){return position;}
        public boolean areAllItemsEnabled(){return false;}
        public boolean isEnabled(int position){return privateRows.get(position).count>0;}
        public int getViewTypeCount(){return 2;}
        public int getItemViewType(int position){return privateRows.get(position).count==0?0:1;}
        public View getView(int position,View recycled,ViewGroup parent){
            LumenMosaic.Row row=privateRows.get(position);
            if(row.count==0){TextView header=recycled instanceof TextView?(TextView)recycled:new TextView(VaultActivity.this);header.setText(row.label);header.setTextSize(19);header.setTextColor(foregroundColor);header.setBackgroundColor(background);header.setPadding(dp(12),dp(14),dp(8),dp(12));header.setAccessibilityHeading(true);header.setLayoutParams(new AbsListView.LayoutParams(-1,-2));return header;}
            PrivateBlock block=recycled instanceof PrivateBlock?(PrivateBlock)recycled:new PrivateBlock();block.bind(row);return block;
        }
    }
    private boolean thumbSessionActive(int token){return token==epoch&&resumed&&key!=null&&!Thread.currentThread().isInterrupted();}
    private boolean thumbSupported(VaultStore.Entry entry){return entry.privateFile||entry.mime.startsWith("image/");}
    private void requestPrivateThumb(VaultStore.Entry entry,ImageView image,ImageView placeholder){
        cancelPrivateTarget(image);
        image.setTag(entry.id);
        Bitmap hit=privateThumbs.get(entry.id);
        if(hit!=null){image.setImageBitmap(hit);placeholder.setVisibility(View.GONE);return;}
        if(!privateAuthorized()||!thumbSupported(entry)||thumbFailures.contains(entry.id))return;
        PrivateThumbJob job=thumbJobs.get(entry.id);
        if(job==null){job=new PrivateThumbJob(entry);thumbJobs.put(entry.id,job);}
        job.targets.put(image,placeholder);thumbTargets.put(image,job);job.prefetch=false;
        pumpPrivateThumbs();
    }
    private void cancelPrivateTarget(ImageView image){
        PrivateThumbJob job=thumbTargets.remove(image);
        if(job==null)return;
        job.targets.remove(image);
        if(job.targets.isEmpty()&&!job.prefetch)cancelThumbJob(job);
    }
    private void cancelThumbJob(PrivateThumbJob job){
        if(thumbJobs.get(job.entry.id)==job)thumbJobs.remove(job.entry.id);
        job.cancelled=true;job.signal.cancel();
        for(ImageView image:job.targets.keySet())if(thumbTargets.get(image)==job)thumbTargets.remove(image);
        job.targets.clear();
    }
    private void cancelPrivateThumbs(){
        ui.removeCallbacks(prefetchThumbs);ui.removeCallbacks(retryPrivateThumbs);
        for(PrivateThumbJob job:new ArrayList<>(thumbJobs.values()))cancelThumbJob(job);
        thumbJobs.clear();thumbTargets.clear();
        // Running requests finish naturally; do not reset the worker count or queue.
    }
    private void cancelPrivatePrefetch(){
        for(PrivateThumbJob job:new ArrayList<>(thumbJobs.values()))if(job.prefetch&&job.targets.isEmpty())cancelThumbJob(job);
    }
    private void schedulePrivatePrefetch(){
        ui.removeCallbacks(prefetchThumbs);
        if(privateAuthorized()&&thumbScrollIdle&&!busy)ui.postDelayed(prefetchThumbs,160);
    }
    private void prefetchPrivateThumbs(){
        if(!privateAuthorized()||!thumbScrollIdle||busy||privateGrid==null)return;
        ArrayList<VaultStore.Entry> nearby=new ArrayList<>();
        int first=Math.max(0,privateGrid.getLastVisiblePosition()+1);
        for(int row=first;row<privateRows.size()&&nearby.size()<8;row++){
            LumenMosaic.Row item=privateRows.get(row);
            for(int i=0;i<item.count&&nearby.size()<8;i++)nearby.add(visibleEntries.get(item.start+i));
        }
        HashSet<String> wanted=new HashSet<>();for(VaultStore.Entry entry:nearby)wanted.add(entry.id);
        for(PrivateThumbJob job:new ArrayList<>(thumbJobs.values()))if(job.prefetch&&job.targets.isEmpty()&&!wanted.contains(job.entry.id))cancelThumbJob(job);
        for(VaultStore.Entry entry:nearby){
            if(!thumbSupported(entry)||privateThumbs.get(entry.id)!=null||thumbFailures.contains(entry.id)||thumbJobs.containsKey(entry.id))continue;
            PrivateThumbJob job=new PrivateThumbJob(entry);job.prefetch=true;thumbJobs.put(entry.id,job);
        }
        pumpPrivateThumbs();
    }
    private void pumpPrivateThumbs(){
        if(!privateAuthorized()||thumbnailWorker.isShutdown())return;
        while(runningThumbs<THUMB_WORKERS){
            PrivateThumbJob chosen=null;
            for(PrivateThumbJob job:thumbJobs.values())if(!job.started&&!job.cancelled&&!job.targets.isEmpty()){chosen=job;break;}
            if(chosen==null)for(PrivateThumbJob job:thumbJobs.values())if(!job.started&&!job.cancelled&&job.prefetch){chosen=job;break;}
            if(chosen==null)return;
            chosen.started=true;runningThumbs++;
            try{thumbnailWorker.execute(chosen);}
            catch(RejectedExecutionException e){runningThumbs--;chosen.started=false;ui.removeCallbacks(retryPrivateThumbs);if(privateAuthorized()&&!thumbnailWorker.isShutdown())ui.postDelayed(retryPrivateThumbs,80);return;}
        }
    }
    private final class PrivateThumbJob implements Runnable{
        final VaultStore.Entry entry;
        final int token=epoch;
        final IdentityHashMap<ImageView,ImageView> targets=new IdentityHashMap<>();
        final CancellationSignal signal=new CancellationSignal();
        volatile boolean cancelled;
        boolean started,prefetch;
        PrivateThumbJob(VaultStore.Entry entry){this.entry=entry;}
        boolean active(){return !cancelled&&thumbSessionActive(token);}
        @Override public void run(){
            Bitmap bitmap=null;byte[] session=null,legacy=null,compressed=null;
            try{
                byte[] current=key;if(!active()||current==null)return;session=current.clone();if(!active())return;
                try{
                    compressed=store.readThumbnail(entry,session,this::active);
                    if(compressed!=null&&active())bitmap=BitmapFactory.decodeByteArray(compressed,0,compressed.length);
                }catch(Exception ignored){}finally{VaultStore.wipe(compressed);compressed=null;}
                if(bitmap==null&&active()){
                    if(entry.mime.startsWith("video/"))bitmap=android.media.ThumbnailUtils.createVideoThumbnail(store.privateMedia(entry,session),new android.util.Size(THUMB_SIZE,THUMB_SIZE),signal);
                    else{
                        ImageDecoder.Source source;
                        if(entry.privateFile)source=ImageDecoder.createSource(store.privateMedia(entry,session));
                        else{legacy=store.read(entry,session);source=ImageDecoder.createSource(java.nio.ByteBuffer.wrap(legacy));}
                        bitmap=ImageDecoder.decodeBitmap(source,(decoder,info,src)->{
                            signal.throwIfCanceled();decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                            int w=info.getSize().getWidth(),h=info.getSize().getHeight();double ratio=Math.min(1d,(double)THUMB_SIZE/Math.max(w,h));
                            decoder.setTargetSize(Math.max(1,(int)(w*ratio)),Math.max(1,(int)(h*ratio)));
                        });
                    }
                    if(bitmap!=null&&active()){
                        // Display remains independent of disk-cache write success.
                        try{
                            class ThumbnailBuffer extends java.io.ByteArrayOutputStream{void erase(){VaultStore.wipe(buf);reset();}}
                            ThumbnailBuffer buffer=new ThumbnailBuffer();
                            try{
                                if(bitmap.compress(bitmap.hasAlpha()?Bitmap.CompressFormat.PNG:Bitmap.CompressFormat.JPEG,82,buffer)){
                                    compressed=buffer.toByteArray();store.saveThumbnail(entry,session,compressed,this::active);
                                }
                            }finally{buffer.erase();}
                        }catch(Exception|OutOfMemoryError ignored){}finally{VaultStore.wipe(compressed);compressed=null;}
                    }
                }
            }catch(Exception|OutOfMemoryError ignored){}
            finally{
                VaultStore.wipe(session);VaultStore.wipe(legacy);VaultStore.wipe(compressed);
                Bitmap result=bitmap;ui.post(()->finishPrivateThumb(this,result));
            }
        }
    }
    private void finishPrivateThumb(PrivateThumbJob job,Bitmap result){
        runningThumbs=Math.max(0,runningThumbs-1);
        boolean current=thumbJobs.get(job.entry.id)==job;
        if(current)thumbJobs.remove(job.entry.id);
        if(current&&!job.cancelled&&job.token==epoch&&privateAuthorized()){
            if(result!=null)privateThumbs.put(job.entry.id,result);else thumbFailures.add(job.entry.id);
            for(Map.Entry<ImageView,ImageView> target:job.targets.entrySet()){
                ImageView image=target.getKey();
                if(thumbTargets.get(image)!=job)continue;
                thumbTargets.remove(image);
                if(result!=null&&job.entry.id.equals(image.getTag())){image.setImageBitmap(result);target.getValue().setVisibility(View.GONE);}
            }
        }else if(result!=null&&!result.isRecycled())result.recycle();
        job.targets.clear();pumpPrivateThumbs();
    }
    @Override public void onTrimMemory(int level){
        super.onTrimMemory(level);
        if(level>=android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)privateThumbs.trimToSize(privateThumbs.maxSize()/2);
    }
    private final class PrivateBlock extends ViewGroup{
        private LumenMosaic.Row row;
        PrivateBlock(){super(VaultActivity.this);setClipChildren(false);setClipToPadding(false);setLayoutParams(new AbsListView.LayoutParams(-1,-2));}
        void bind(LumenMosaic.Row value){
            clearPrivateTiles(this);removeAllViews();row=value;final int token=epoch;
            for(int i=0;i<row.count;i++){
                VaultStore.Entry entry=visibleEntries.get(row.start+i);
                FrameLayout cell=new FrameLayout(VaultActivity.this);cell.setBackgroundColor(surface);
                ImageView image=new ImageView(VaultActivity.this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setTag(entry.id);cell.addView(image,new FrameLayout.LayoutParams(-1,-1));
                ImageView placeholder=new ImageView(VaultActivity.this);placeholder.setImageResource(entry.mime.startsWith("video/")?R.drawable.ic_lumen_play:R.drawable.ic_lumen_photos);placeholder.setColorFilter(mutedColor);cell.addView(placeholder,new FrameLayout.LayoutParams(dp(28),dp(28),Gravity.CENTER));
                boolean video=entry.mime.startsWith("video/");
                if(video){TextView badge=new TextView(VaultActivity.this);badge.setText("▶");badge.setTextColor(Color.WHITE);badge.setGravity(Gravity.CENTER);badge.setBackground(rounded(0xaa000000,8));FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(dp(28),dp(22),Gravity.BOTTOM|Gravity.END);bp.setMargins(0,0,dp(4),dp(4));cell.addView(badge,bp);}
                cell.setContentDescription(entry.name);cell.setFocusable(true);cell.setClickable(true);cell.setOnClickListener(w->{if(privateAuthorized()&&token==epoch&&!busy){if(privateSelecting)togglePrivateSelection(entry);else openEntry(entry);}});cell.setOnLongClickListener(w->{if(privateAuthorized()&&token==epoch&&!busy)togglePrivateSelection(entry);return true;});decoratePrivateSelection(cell,entry.id);
                addView(cell);
                requestPrivateThumb(entry,image,placeholder);
            }
            requestLayout();
        }
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            int width=View.MeasureSpec.getSize(widthSpec),height=0;
            for(int i=0;i<getChildCount();i++){int[] b=privateBounds(row,i,width);height=Math.max(height,b[3]);getChildAt(i).measure(View.MeasureSpec.makeMeasureSpec(Math.max(0,b[2]-b[0]),View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(Math.max(0,b[3]-b[1]),View.MeasureSpec.EXACTLY));}
            setMeasuredDimension(width,height+dp(3));
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
            for(int i=0;i<getChildCount();i++){int[] bounds=privateBounds(row,i,r-l);getChildAt(i).layout(bounds[0],bounds[1],bounds[2],bounds[3]);}
        }
    }
    private final class PrivateTimeline extends ListView{
        private final LumenSelectionDrag drag=new LumenSelectionDrag(this,()->privateAuthorized()&&!busy,()->privateSelecting,VaultActivity.this::privateSelectionTiles,VaultActivity.this::addPrivateDragSelection,this::cancelMotion);
        private final ScaleGestureDetector detector;
        private final android.view.animation.PathInterpolator easing=new android.view.animation.PathInterpolator(0.2f,0f,0f,1f);
        private boolean multi=false,cancelGesture=false;
        private float factor=1f,preview=1f,pivotX,pivotY;
        private android.animation.ValueAnimator settle;
        private ViewTreeObserver.OnPreDrawListener pendingLayout;
        private int motionToken=0;
        PrivateTimeline(){
            super(VaultActivity.this);
            detector=new ScaleGestureDetector(VaultActivity.this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
                @Override public boolean onScaleBegin(ScaleGestureDetector d){
                    if(visibleEntries.isEmpty()||!privateAuthorized()||busy)return false;
                    cancelMotion();factor=1f;pivotX=d.getFocusX();pivotY=d.getFocusY();return true;
                }
                @Override public boolean onScale(ScaleGestureDetector d){
                    float change=d.getScaleFactor();
                    if(Float.isNaN(change)||Float.isInfinite(change)||change<=0f)return false;
                    factor=Math.max(0.35f,Math.min(2.8f,factor*change));
                    pivotX=d.getFocusX();pivotY=d.getFocusY();
                    if(android.animation.ValueAnimator.areAnimatorsEnabled()){
                        float lower=columns==MAX_DENSITY?0.96f:0.78f,upper=columns==MIN_DENSITY?1.04f:1.32f;
                        preview=Math.max(lower,Math.min(upper,factor));invalidate();
                    }
                    return true;
                }
                @Override public void onScaleEnd(ScaleGestureDetector d){
                    if(cancelGesture||!privateAuthorized()||privateGrid!=PrivateTimeline.this||busy){cancelMotion();return;}
                    int next=columns;
                    if(factor>1.15f||factor<0.87f){
                        int steps=Math.max(1,Math.min(3,(int)Math.round(Math.abs(Math.log(factor)/Math.log(1.35)))));
                        next=Math.max(MIN_DENSITY,Math.min(MAX_DENSITY,columns+(factor>1?-steps:steps)));
                    }
                    if(next==columns)settlePreview();else transitionDensity(next,pivotX,pivotY);
                }
            });detector.setQuickScaleEnabled(false);detector.setStylusScaleEnabled(false);
        }
        @Override protected void dispatchDraw(Canvas canvas){
            int saved=canvas.save();
            canvas.clipRect(0,0,getWidth(),getHeight());
            if(preview!=1f)canvas.scale(preview,preview,pivotX,pivotY);
            super.dispatchDraw(canvas);canvas.restoreToCount(saved);
        }
        private RectF tileRect(View row,View tile,boolean transformed){
            RectF bounds=new RectF(row.getLeft()+tile.getLeft(),row.getTop()+tile.getTop(),row.getLeft()+tile.getRight(),row.getTop()+tile.getBottom());
            if(transformed)bounds.set(pivotX+(bounds.left-pivotX)*preview,pivotY+(bounds.top-pivotY)*preview,
                    pivotX+(bounds.right-pivotX)*preview,pivotY+(bounds.bottom-pivotY)*preview);
            return bounds;
        }
        private String tileUri(PrivateBlock block,int index){
            int pos=block.row.start+index;return pos>=0&&pos<visibleEntries.size()?visibleEntries.get(pos).id:"";
        }
        private void resetTile(View tile){
            tile.animate().cancel();tile.setTranslationX(0);tile.setTranslationY(0);tile.setScaleX(1);tile.setScaleY(1);tile.setAlpha(1);
        }
        void cancelMotion(){
            ++motionToken;
            if(settle!=null){settle.cancel();settle=null;}
            if(pendingLayout!=null){
                if(getViewTreeObserver().isAlive())getViewTreeObserver().removeOnPreDrawListener(pendingLayout);
                pendingLayout=null;
            }
            for(int i=0;i<getChildCount();i++)if(getChildAt(i) instanceof PrivateBlock){
                PrivateBlock block=(PrivateBlock)getChildAt(i);
                for(int k=0;k<block.getChildCount();k++)resetTile(block.getChildAt(k));
            }
            preview=1f;invalidate();
        }
        private void settlePreview(){
            if(settle!=null)settle.cancel();
            if(!android.animation.ValueAnimator.areAnimatorsEnabled()||Math.abs(preview-1f)<0.002f){preview=1f;invalidate();return;}
            settle=android.animation.ValueAnimator.ofFloat(preview,1f);settle.setDuration(180);settle.setInterpolator(easing);
            settle.addUpdateListener(a->{preview=(float)a.getAnimatedValue();invalidate();});settle.start();
        }
        void transitionDensity(int next,float x,float y){
            if(next==columns||privateGrid!=this||!privateAuthorized()||busy)return;
            if(pendingLayout!=null)cancelMotion();
            if(settle!=null){settle.cancel();settle=null;}
            final boolean animate=android.animation.ValueAnimator.areAnimatorsEnabled()&&getWidth()>0&&getHeight()>0&&privateAuthorized();
            final Map<String,RectF> previous=new HashMap<>();
            int anchor=firstPrivateMedia();float closest=Float.MAX_VALUE,anchorY=y;
            for(int i=0;i<getChildCount();i++){
                if(!(getChildAt(i) instanceof PrivateBlock))continue;
                PrivateBlock block=(PrivateBlock)getChildAt(i);
                for(int k=0;k<block.getChildCount();k++){
                    View tile=block.getChildAt(k);resetTile(tile);
                    if(tile.getWidth()==0||tile.getHeight()==0)continue;
                    RectF bounds=tileRect(block,tile,true);
                    if(animate)previous.put(tileUri(block,k),bounds);
                    float dx=bounds.centerX()-x,dy=bounds.centerY()-y,dist=dx*dx+dy*dy;
                    if(bounds.contains(x,y))dist=-1f;
                    if(dist<closest){closest=dist;anchor=block.row.start+k;anchorY=Math.max(0f,Math.min(getHeight(),bounds.centerY()));}
                }
            }
            columns=next;
            getSharedPreferences("lumen_ui",MODE_PRIVATE).edit().putInt("vault_density",columns).apply();
            preview=1f;
            final int token=++motionToken;
            rebuildPrivateRows(anchor,anchorY);
            if(!animate||previous.isEmpty())return;
            pendingLayout=new ViewTreeObserver.OnPreDrawListener(){
                @Override public boolean onPreDraw(){
                    if(getViewTreeObserver().isAlive())getViewTreeObserver().removeOnPreDrawListener(this);
                    if(pendingLayout==this)pendingLayout=null;
                    if(token!=motionToken||!privateAuthorized()||privateGrid!=PrivateTimeline.this)return true;
                    for(int i=0;i<getChildCount();i++){
                        if(!(getChildAt(i) instanceof PrivateBlock))continue;
                        PrivateBlock block=(PrivateBlock)getChildAt(i);
                        for(int k=0;k<block.getChildCount();k++){
                            View tile=block.getChildAt(k);RectF now=tileRect(block,tile,false),old=previous.get(tileUri(block,k));
                            if(now.width()<=0||now.height()<=0)continue;
                            tile.setPivotX(0f);tile.setPivotY(0f);
                            if(old!=null){
                                tile.setTranslationX(old.left-now.left);tile.setTranslationY(old.top-now.top);
                                tile.setScaleX(Math.max(0.3f,Math.min(3f,old.width()/now.width())));
                                tile.setScaleY(Math.max(0.3f,Math.min(3f,old.height()/now.height())));
                            }else{
                                tile.setAlpha(0.35f);tile.setScaleX(0.96f);tile.setScaleY(0.96f);
                            }
                            tile.animate().translationX(0f).translationY(0f).scaleX(1f).scaleY(1f).alpha(1f)
                                .setDuration(220).setInterpolator(easing).start();
                        }
                    }
                    return true;
                }
            };
            getViewTreeObserver().addOnPreDrawListener(pendingLayout);invalidate();
        }
        @Override public boolean dispatchTouchEvent(MotionEvent event){
            if(drag.handle(event,e->super.dispatchTouchEvent(e)))return true;
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){multi=false;cancelGesture=false;}
            if(action==MotionEvent.ACTION_CANCEL)cancelGesture=true;
            if(event.getPointerCount()>1&&!multi){multi=true;MotionEvent cancel=MotionEvent.obtain(event);cancel.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();getParent().requestDisallowInterceptTouchEvent(true);}
            detector.onTouchEvent(event);
            if(multi){if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){multi=false;getParent().requestDisallowInterceptTouchEvent(false);}return true;}
            return super.dispatchTouchEvent(event);
        }
    }
    private java.util.List<View> privateSelectionTiles(View row){
        ArrayList<View> result=new ArrayList<>();
        if(row instanceof PrivateBlock){ViewGroup block=(ViewGroup)row;for(int i=0;i<block.getChildCount();i++)result.add(block.getChildAt(i));}return result;
    }
    private void decoratePrivateSelection(FrameLayout tile,String id){
        tile.setTag(id);boolean checked=privateSelecting&&privateSelected.contains(id);tile.setSelected(checked);
        android.graphics.drawable.GradientDrawable border=rounded(lightTheme?0x22345da8:0x33a9c7ff,0);border.setStroke(dp(3),accent);tile.setForeground(checked?border:null);
        TextView mark=tile.findViewWithTag("vault_selection_mark");
        if(mark==null){mark=new TextView(this);mark.setTag("vault_selection_mark");mark.setGravity(Gravity.CENTER);mark.setTextSize(16);mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(26),dp(26),Gravity.TOP|Gravity.END);lp.setMargins(0,dp(5),dp(5),0);tile.addView(mark,lp);}
        mark.setVisibility(privateSelecting?View.VISIBLE:View.GONE);mark.setText(checked?"✓":"");mark.setTextColor(onAccent);android.graphics.drawable.GradientDrawable dot=rounded(checked?accent:0x66000000,20);if(!checked)dot.setStroke(dp(2),Color.WHITE);mark.setBackground(dot);
    }
    private void updatePrivateSelection(){
        if(privateNormalBar!=null)privateNormalBar.setVisibility(privateSelecting?View.GONE:View.VISIBLE);
        if(privateSelectionBar!=null)privateSelectionBar.setVisibility(privateSelecting?View.VISIBLE:View.GONE);
        if(privateSelectionTitle!=null)privateSelectionTitle.setText(getString(R.string.lumen_rc5_selection,privateSelected.size(),PRIVATE_BATCH));
        if(privateSelectionDelete!=null){boolean enabled=privateAuthorized()&&privateSelecting&&!privateSelected.isEmpty()&&!busy;privateSelectionDelete.setEnabled(enabled);privateSelectionDelete.setAlpha(enabled?1f:0.4f);}
        if(privateSearchRow!=null)privateSearchRow.setVisibility(!privateSelecting&&searchVisible?View.VISIBLE:View.GONE);
        if(privateFilter!=null)privateFilter.setVisibility(privateSelecting?View.GONE:View.VISIBLE);
        if(privateSelectAll!=null){boolean all=!visibleEntries.isEmpty()&&privateSelected.size()==Math.min(visibleEntries.size(),PRIVATE_BATCH);privateSelectAll.setColorFilter(all?accent:foregroundColor);privateSelectAll.setContentDescription(all?tr(R.string.lumen_text_020):tr(R.string.lumen_text_019));}
        if(privateGrid!=null)for(int i=0;i<privateGrid.getChildCount();i++)for(View tile:privateSelectionTiles(privateGrid.getChildAt(i)))if(tile instanceof FrameLayout&&tile.getTag() instanceof String)decoratePrivateSelection((FrameLayout)tile,(String)tile.getTag());
    }
    private void clearPrivateSelection(){
        privateSelecting=false;privateSelected.clear();if(privateGrid!=null)privateGrid.drag.stop();updatePrivateSelection();
    }
    private void togglePrivateSelection(VaultStore.Entry entry){
        if(!privateAuthorized()||busy)return;
        if(!privateSelecting){privateSelecting=true;hideKeyboard();}
        if(!privateSelected.remove(entry.id)&&!StorageBatch.add(privateSelected,entry.id))notice(tr(R.string.lumen_rc5_batch_limit));
        if(privateSelected.isEmpty())privateSelecting=false;updatePrivateSelection();
    }
    private void addPrivateDragSelection(java.util.Collection<String> ids){
        if(privateSelecting&&privateAuthorized()&&!busy&&StorageBatch.addAll(privateSelected,ids))updatePrivateSelection();
    }
    private void selectAllPrivate(){
        if(!privateAuthorized()||!privateSelecting||busy)return;
        if(privateSelected.size()==Math.min(visibleEntries.size(),PRIVATE_BATCH)){clearPrivateSelection();return;}
        for(VaultStore.Entry e:visibleEntries)StorageBatch.add(privateSelected,e.id);
        if(visibleEntries.size()>PRIVATE_BATCH)notice(tr(R.string.lumen_rc5_batch_limit));updatePrivateSelection();
    }
    private ArrayList<VaultStore.Entry> selectedPrivate(){
        ArrayList<VaultStore.Entry> list=new ArrayList<>();
        if(!privateAuthorized()||!privateSelecting||busy)return list;
        for(VaultStore.Entry e:visibleEntries)if(privateSelected.contains(e.id))list.add(e);
        if(list.size()!=privateSelected.size())list.clear();return list;
    }
    private boolean privateBatchAvailable(List<VaultStore.Entry> list){
        if(!privateAuthorized()||busy||list.isEmpty())return false;
        if(list.size()>PRIVATE_BATCH){notice(tr(R.string.lumen_text_236));return false;}return true;
    }
    private void privateBatchActions(){
        ArrayList<VaultStore.Entry> list=selectedPrivate();if(!privateBatchAvailable(list))return;
        if(list.size()==1){entryActions(list.get(0));return;}
        final int token=epoch;
        showActionDialog(new AlertDialog.Builder(this).setTitle(list.size()+tr(R.string.lumen_text_132)).setItems(new String[]{tr(R.string.lumen_text_031),tr(R.string.lumen_text_035),tr(R.string.lumen_text_040)},(d,n)->{
            if(token!=epoch||!privateAuthorized()||busy)return;
            if(n==2)askPrivateDelete(list);else chooseRecovery(list,n==1);
        }).setNegativeButton(tr(R.string.lumen_text_044),null).create());
    }
    private void entryActions(VaultStore.Entry entry){
        if(key==null||busy||!resumed)return;
        ArrayList<VaultStore.Entry> one=new ArrayList<>();one.add(entry);final int token=epoch;
        showActionDialog(new AlertDialog.Builder(this).setTitle(entry.name).setItems(new String[]{tr(R.string.lumen_text_029),tr(R.string.lumen_text_031),tr(R.string.lumen_text_035),tr(R.string.lumen_text_040),tr(R.string.lumen_text_141)},(d,n)->{
            if(token!=epoch||!privateAuthorized()||busy)return;
            if(n==0)askPrivateRename(entry);
            else if(n==4)showActionDialog(new AlertDialog.Builder(this).setTitle(tr(R.string.lumen_text_141)).setMessage(entry.name+"\n"+entry.mime+"\n"+android.text.format.Formatter.formatFileSize(this,entry.size)).setPositiveButton(tr(R.string.lumen_text_046),null).create());
            else if(n==3)askPrivateDelete(one);
            else chooseRecovery(one,n==2);
        }).setNegativeButton(tr(R.string.lumen_text_044),null).create());
    }
    private void askPrivateRename(VaultStore.Entry entry){
        if(!privateAuthorized()||busy)return;
        int dot=entry.name.lastIndexOf('.');String extension=dot>0?entry.name.substring(dot):"";
        EditText field=new EditText(this);field.setSingleLine(true);field.setText(dot>0?entry.name.substring(0,dot):entry.name);field.setSelectAllOnFocus(true);field.setSaveEnabled(false);
        LinearLayout box=vertical();box.setPadding(dp(20),dp(8),dp(20),0);box.addView(field);if(!extension.isEmpty())box.addView(text(tr(R.string.lumen_text_244)+extension,13));
        int token=epoch;AlertDialog dialog=new AlertDialog.Builder(this).setTitle(tr(R.string.lumen_text_030)).setView(box).setNegativeButton(tr(R.string.lumen_text_044),null).setPositiveButton(tr(R.string.lumen_text_029),null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{
            if(token!=epoch||!privateAuthorized()||busy){dialog.dismiss();return;}
            String stem=field.getText().toString().trim(),name=stem+extension;
            if(!MediaFileOps.validName(stem)||!MediaFileOps.validName(name)){field.setError(tr(R.string.lumen_text_233));return;}
            dialog.dismiss();if(!name.equals(entry.name))runPrivateRename(entry,name);
        }));showActionDialog(dialog);
    }
    private void runPrivateRename(VaultStore.Entry entry,String name){
        if(!privateAuthorized()||busy)return;closePreview();clearPrivateSelection();busy=true;final int token=epoch;byte[] session=key.clone();
        worker.submit(()->{
            String message;
            try{store.rename(entry,session,name,()->token==epoch&&resumed);message=tr(R.string.lumen_text_234);}
            catch(Exception|OutOfMemoryError e){message=e instanceof java.io.IOException?e.getMessage():tr(R.string.lumen_text_235);}
            finally{VaultStore.wipe(session);}
            final String result=message;ui.post(()->{if(token==epoch&&privateAuthorized()){busy=false;showContents();notice(result);}});
        });
    }
    private void askPrivateDelete(ArrayList<VaultStore.Entry> list){
        if(!privateBatchAvailable(list))return;final int token=epoch;
        long total=0;for(VaultStore.Entry e:list)total=CleanerRules.plus(total,e.size);
        showActionDialog(new AlertDialog.Builder(this).setTitle(tr(R.string.lumen_rc5_private_delete))
            .setMessage(getString(R.string.lumen_rc5_delete_detail,list.size(),android.text.format.Formatter.formatFileSize(this,total))+"\n\n"+tr(R.string.lumen_text_249))
            .setNegativeButton(tr(R.string.lumen_text_044),null).setPositiveButton(tr(R.string.lumen_text_040),(d,n)->{if(token==epoch)runPrivateBatch(list,null,false);}).create());
    }
    private void transferScreen(String title,String detail){
        cancelPrivateThumbs();if(privateGrid!=null)clearPrivateTiles(privateGrid);
        page("");LinearLayout center=vertical();center.setGravity(Gravity.CENTER);center.setPadding(dp(24),dp(24),dp(24),dp(24));root.addView(center,new LinearLayout.LayoutParams(-1,0,1));
        ProgressBar progress=new ProgressBar(this);progress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(accent));center.addView(progress,new LinearLayout.LayoutParams(dp(48),dp(48)));
        TextView heading=label(title,22,foregroundColor,true);heading.setGravity(Gravity.CENTER);addSpaced(center,heading,20);
        TextView message=label(detail,14,mutedColor,false);message.setGravity(Gravity.CENTER);addSpaced(center,message,10);
        addSpaced(center,button(tr(R.string.lumen_rc5_cancel_lock),this::lock),24);
    }
    private void confirmImport(){
        if(key==null||busy||imports.isEmpty())return;
        showActionDialog(new AlertDialog.Builder(this).setTitle(moveImport?tr(R.string.lumen_text_034):tr(R.string.lumen_text_036))
            .setMessage(moveImport?"Se verificará una copia de los bytes originales antes de solicitar a Android eliminar los originales públicos. La bóveda no cifra los archivos nuevos. Si cancelas, se conservarán ambas copias. No tiene respaldo. Usa archivos de prueba.":tr(R.string.lumen_text_253))
            .setNegativeButton(tr(R.string.lumen_text_044),null).setPositiveButton(tr(R.string.lumen_text_047),(d,w)->importFiles()).create());
    }
    private void importFiles(){
        if(key==null||busy||!resumed)return;
        busy=true;final int token=epoch;byte[] session=key.clone();ArrayList<String> requested=new ArrayList<>(imports);imports.clear();boolean move=moveImport;
        transferScreen(move?"Preparando movimiento":"Guardando copias privadas","Verificando integridad. Los originales permanecen intactos.");
        worker.submit(()->{
            int count=0;String failure="";ArrayList<Uri> originals=new ArrayList<>();ArrayList<MediaIdentity> identities=new ArrayList<>();ArrayList<VaultStore.Entry> records=new ArrayList<>();
            try{
                for(String value:requested){
                    if(token!=epoch||!resumed)break;Uri uri=Uri.parse(value);
                    if(move)identities.add(MediaFileOps.snapshot(getContentResolver(),uri));
                    records.add(store.importRecord(uri,session,move,()->token==epoch&&resumed));originals.add(uri);count++;
                }
                if(move&&count==requested.size())for(int i=0;i<originals.size();i++){
                    store.verifyOriginal(originals.get(i),records.get(i),session,()->token==epoch&&resumed);
                    MediaFileOps.verifySnapshot(getContentResolver(),identities.get(i));
                }
            }catch(Exception|OutOfMemoryError e){failure=e instanceof java.io.IOException?e.getMessage():"No se pudo verificar el original. Para mover, Android debe permitir leer los bytes originales (incluidos metadatos).";}
            finally{VaultStore.wipe(session);}
            final int done=count;final String error=failure;
            ui.post(()->{
                if(token!=epoch||key==null||!resumed)return;busy=false;showContents();
                if(move&&error.isEmpty()&&done==requested.size()&&!originals.isEmpty())requestRemoveOriginals(originals,identities);
                else notice(done+" de "+requested.size()+" copias guardadas. Los originales se conservan."+(error.isEmpty()?"":" "+error));
            });
        });
    }
    private void requestRemoveOriginals(ArrayList<Uri> originals,ArrayList<MediaIdentity> identities){
        if(Build.VERSION.SDK_INT<30||key==null||!resumed)return;
        try{
            if(originals.size()!=identities.size()||new HashSet<>(originals).size()!=originals.size())throw new java.io.IOException("Selección inválida");
            for(MediaIdentity identity:identities)MediaFileOps.verifySnapshot(getContentResolver(),identity);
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
    private boolean compatibleRecovery(List<VaultStore.Entry> entries,String path){
        for(VaultStore.Entry e:entries)if(!MediaFileOps.compatiblePath(path,e.mime))return false;return true;
    }
    private void chooseRecovery(ArrayList<VaultStore.Entry> list,boolean move){
        if(!privateBatchAvailable(list))return;
        closePreview();busy=true;final int token=epoch;
        worker.submit(()->{
            List<String> choices=null;try{choices=store.recoveryDestinations(list.get(0),()->token==epoch&&resumed);choices.removeIf(path->!compatibleRecovery(list,path));}catch(Exception ignored){choices=null;}
            List<String> result=choices;
            ui.post(()->{
                if(token!=epoch||!privateAuthorized())return;busy=false;
                if(result==null){notice("No se pudieron consultar los álbumes.");return;}
                ArrayList<String> labels=new ArrayList<>();labels.add(tr(R.string.lumen_text_222));labels.addAll(result);
                showActionDialog(new AlertDialog.Builder(this).setTitle(move?tr(R.string.lumen_text_032):tr(R.string.lumen_text_031)).setItems(labels.toArray(new String[0]),(d,n)->{
                    if(token!=epoch||!privateAuthorized())return;
                    if(n==0)askRecoveryAlbum(list,move);else confirmRecovery(list,result.get(n-1),move);
                }).setNegativeButton(tr(R.string.lumen_text_044),null).create());
            });
        });
    }
    private void askRecoveryAlbum(ArrayList<VaultStore.Entry> list,boolean move){
        if(!privateBatchAvailable(list))return;
        EditText field=new EditText(this);field.setSingleLine(true);field.setText(R.string.lumen_rc81_recovered_album);field.setSelectAllOnFocus(true);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(tr(R.string.lumen_text_224)).setView(field).setNegativeButton(tr(R.string.lumen_text_044),null).setPositiveButton(tr(R.string.lumen_text_047),null).create();
        final int token=epoch;
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(token!=epoch||!privateAuthorized()||busy){dialog.dismiss();return;}
            String name=field.getText().toString().trim();if(!MediaFileOps.validName(name)){field.setError(tr(R.string.lumen_text_233));return;}
            boolean images=false;for(VaultStore.Entry e:list)images|=e.mime.startsWith("image/");
            dialog.dismiss();confirmRecovery(list,(images?"Pictures/":"Movies/")+name+"/",move);
        }));showActionDialog(dialog);
    }
    private void confirmRecovery(ArrayList<VaultStore.Entry> list,String path,boolean move){
        if(!privateBatchAvailable(list)||!compatibleRecovery(list,path))return;final int token=epoch;
        showActionDialog(new AlertDialog.Builder(this).setTitle(move?tr(R.string.lumen_text_035):tr(R.string.lumen_text_037))
            .setMessage(list.size()+" archivo(s) serán visibles en otras galerías en "+path+". "+(move?"Cada original privado se retirará únicamente después de verificar su destino.":tr(R.string.lumen_text_252)))
            .setNegativeButton(tr(R.string.lumen_text_044),null).setPositiveButton(move?tr(R.string.lumen_text_226):tr(R.string.lumen_text_225),(d,n)->{if(token==epoch)runPrivateBatch(list,path,move);}).create());
    }
    private void runPrivateBatch(ArrayList<VaultStore.Entry> list,String path,boolean move){
        if(!privateBatchAvailable(list)||(path!=null&&!compatibleRecovery(list,path)))return;
        if(path==null&&list.size()==1&&privatePhotoDelete!=null&&privatePhotoDelete.test(list.get(0)))return;
        closePreview();clearPrivateSelection();busy=true;final int token=epoch;byte[] session=key.clone();final boolean deleting=path==null;
        String verb=deleting?"Eliminando":move?"Moviendo":"Copiando";
        transferScreen(verb+tr(R.string.lumen_text_128),deleting?"Eliminación definitiva de la selección confirmada.":"Cada archivo se verifica antes de retirar su copia privada.");
        TextView progress=text("0 / "+list.size(),14);progress.setGravity(Gravity.CENTER);root.addView(progress);
        worker.submit(()->{
            int count=0;String error="";
            try{
                for(VaultStore.Entry entry:list){
                    if(token!=epoch||!resumed)break;
                    if(deleting)store.delete(entry,session,()->token==epoch&&resumed);else store.recover(entry,session,path,move,()->token==epoch&&resumed);
                    final int done=++count;ui.post(()->{if(token==epoch&&privateAuthorized())progress.setText(getString(R.string.lumen_rc81_counter,done,list.size()));});
                }
            }catch(Exception|OutOfMemoryError e){error=deleting?"No se pudo retirar otro archivo. Revisa la selección.":"La transferencia se interrumpió. Revisa el álbum y la bóveda.";}
            finally{VaultStore.wipe(session);}
            final int completed=count;final String failure=error;
            ui.post(()->{if(token!=epoch||!privateAuthorized())return;busy=false;showContents();notice(completed+" de "+list.size()+" archivos "+(deleting?"eliminados.":move?"movidos.":"copiados.")+" "+failure);});
        });
    }
    private Rect privateTileBounds(View v,String id){
        if(v==null||v.getVisibility()!=View.VISIBLE)return null;
        if(v instanceof ImageView&&id.equals(v.getTag())&&((ImageView)v).getDrawable()!=null){
            Rect r=new Rect();if(v.getGlobalVisibleRect(r)){
                int[] loc=new int[2];v.getRootView().getLocationOnScreen(loc);r.offset(loc[0],loc[1]);return r;
            }
        }
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){Rect r=privateTileBounds(g.getChildAt(i),id);if(r!=null)return r;}}
        return null;
    }
    private static void discardPrivateDrawable(android.graphics.drawable.Drawable d){
        if(d instanceof android.graphics.drawable.AnimatedImageDrawable)((android.graphics.drawable.AnimatedImageDrawable)d).stop();
        else if(d instanceof android.graphics.drawable.BitmapDrawable){
            Bitmap b=((android.graphics.drawable.BitmapDrawable)d).getBitmap();if(b!=null&&!b.isRecycled())b.recycle();
        }
    }
    private android.graphics.drawable.Drawable decodePrivatePhoto(VaultStore.Entry item,boolean small,java.util.function.BooleanSupplier allowed)throws Exception{
        byte[] session=null,legacy=null;
        try{
            byte[] current=key;if(current==null||!allowed.getAsBoolean())return null;
            session=current.clone();if(!allowed.getAsBoolean())return null;
            ImageDecoder.Source source;
            if(item.privateFile)source=ImageDecoder.createSource(store.privateMedia(item,session));
            else{
                if(small)return null; // Legacy encrypted blobs are not speculatively decrypted.
                legacy=store.read(item,session);if(!allowed.getAsBoolean())return null;source=ImageDecoder.createSource(java.nio.ByteBuffer.wrap(legacy));
            }
            ImageDecoder.OnHeaderDecodedListener bounds=(decoder,info,src)->{
                if(!allowed.getAsBoolean())throw new IllegalStateException("Closed private session");
                int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                if(w<=0||h<=0)throw new IllegalArgumentException("Invalid image");
                double max=small||info.isAnimated()?1280d:3072d,pixels=small?800000d:info.isAnimated()?1000000d:6000000d;
                double r=Math.min(1d,Math.min(max/Math.max(w,h),Math.sqrt(pixels/((double)w*h))));
                decoder.setTargetSize(Math.max(1,(int)(w*r)),Math.max(1,(int)(h*r)));
                if(small)decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            };
            if(item.privateFile&&!small){
                android.graphics.drawable.Drawable d=ImageDecoder.decodeDrawable(source,bounds);
                if(d instanceof android.graphics.drawable.AnimatedImageDrawable)((android.graphics.drawable.AnimatedImageDrawable)d).setRepeatCount(android.graphics.drawable.AnimatedImageDrawable.REPEAT_INFINITE);
                return d;
            }
            return new android.graphics.drawable.BitmapDrawable(getResources(),ImageDecoder.decodeBitmap(source,bounds));
        }finally{VaultStore.wipe(session);VaultStore.wipe(legacy);}
    }
    private void openEntry(VaultStore.Entry entry){
        if(!privateAuthorized()||busy)return;
        closePreview();
        if(entry.mime.startsWith("video/")){openPrivateVideo(entry);return;}
        ArrayList<VaultStore.Entry> photos=new ArrayList<>();
        for(VaultStore.Entry e:visibleEntries)if(e.mime.startsWith("image/"))photos.add(e);
        int selected=-1;for(int i=0;i<photos.size();i++)if(photos.get(i).id.equals(entry.id)){selected=i;break;}
        if(selected<0)return;
        final int[] index={selected},serial={0};
        final int token=epoch;
        final Runnable[] closeAnimated={null};
        Dialog dialog=new Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen){
            @Override public void onBackPressed(){if(closeAnimated[0]!=null)closeAnimated[0].run();else super.onBackPressed();}
        };
        preview=dialog;
        if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        final ViewerMotion transition=new ViewerMotion();
        final Rect enterBounds=privateTileBounds(privateGrid,entry.id);
        FrameLayout body=new FrameLayout(this);body.setBackgroundColor(Color.BLACK);
        ZoomPhotoView zoom=new ZoomPhotoView(this);privateZoom=zoom;body.addView(zoom,new FrameLayout.LayoutParams(-1,-1));
        ImageView outgoing=new ImageView(this);outgoing.setScaleType(ImageView.ScaleType.MATRIX);outgoing.setBackgroundColor(Color.BLACK);outgoing.setVisibility(View.GONE);outgoing.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);body.addView(outgoing,new FrameLayout.LayoutParams(-1,-1));zoom.setOutgoingView(outgoing);
        final java.util.concurrent.atomic.AtomicBoolean alive=new java.util.concurrent.atomic.AtomicBoolean(true);
        final java.util.function.BooleanSupplier allowed=()->alive.get()&&token==epoch&&resumed&&key!=null&&!Thread.currentThread().isInterrupted();
        final ExecutorService decodeWorker=Executors.newSingleThreadExecutor();
        final ThreadPoolExecutor preloadWorker=new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,new LinkedBlockingQueue<>());
        final android.util.LruCache<String,Bitmap> neighbors=new android.util.LruCache<String,Bitmap>((int)Math.max(4L*1024*1024,Math.min(12L*1024*1024,Runtime.getRuntime().maxMemory()/20))){@Override protected int sizeOf(String id,Bitmap b){return b.getAllocationByteCount();}};
        final ArrayList<Future<?>> tasks=new ArrayList<>();
        final int[] preloadSerial={0};
        Runnable stopPreload=()->{
            ++preloadSerial[0];for(Future<?> task:tasks)task.cancel(true);tasks.clear();preloadWorker.getQueue().clear();
        };
        java.util.function.Function<VaultStore.Entry,Bitmap> thumbnail=item->{
            Bitmap b=neighbors.get(item.id);if(b==null)b=privateThumbs.get(item.id);return b!=null&&!b.isRecycled()?b:null;
        };
        zoom.setNeighbors(new ZoomPhotoView.Neighbors(){
            public boolean exists(int direction){int i=index[0]+direction;return alive.get()&&i>=0&&i<photos.size();}
            public Bitmap preview(int direction){return exists(direction)?thumbnail.apply(photos.get(index[0]+direction)):null;}
        });
        Runnable preload=()->{
            if(!allowed.getAsBoolean()||preview!=dialog)return;
            stopPreload.run();int req=preloadSerial[0],center=index[0];HashSet<String> wanted=new HashSet<>();
            for(int delta:new int[]{1,-1,2,-2}){int at=center+delta;if(at>=0&&at<photos.size())wanted.add(photos.get(at).id);}
            for(String id:neighbors.snapshot().keySet())if(!wanted.contains(id))neighbors.remove(id);
            for(int delta:new int[]{1,-1,2,-2}){
                int at=center+delta;if(at<0||at>=photos.size())continue;
                VaultStore.Entry item=photos.get(at);if(!item.privateFile||neighbors.get(item.id)!=null)continue;
                tasks.add(preloadWorker.submit(()->{
                    android.graphics.drawable.Drawable decoded=null;
                    try{if(allowed.getAsBoolean())decoded=decodePrivatePhoto(item,true,allowed);}catch(Exception|OutOfMemoryError ignored){}
                    final android.graphics.drawable.Drawable result=decoded;
                    if(!allowed.getAsBoolean()){discardPrivateDrawable(result);return;}
                    ui.post(()->{
                        if(result==null)return;
                        if(!allowed.getAsBoolean()||preview!=dialog||req!=preloadSerial[0]){discardPrivateDrawable(result);return;}
                        if(result instanceof android.graphics.drawable.BitmapDrawable)neighbors.put(item.id,((android.graphics.drawable.BitmapDrawable)result).getBitmap());
                        else discardPrivateDrawable(result);
                    });
                }));
            }
        };
        privatePreviewCleanup=()->{alive.set(false);++serial[0];transition.cancel();stopPreload.run();decodeWorker.shutdownNow();preloadWorker.shutdownNow();neighbors.evictAll();zoom.setNeighbors(null);zoom.setPageListener(null);outgoing.setImageDrawable(null);};
        final boolean[] loading={false},closing={false};
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setBackgroundColor(0xcc000000);
        bar.addView(glyph(R.drawable.ic_lumen_back,tr(R.string.lumen_text_016),()->{if(closeAnimated[0]!=null)closeAnimated[0].run();},true),new LinearLayout.LayoutParams(dp(48),dp(48)));
        LinearLayout titleBlock=vertical();TextView title=label(entry.name,15,Color.WHITE,true);title.setMaxLines(LumenUi.largeText(this)?3:1);title.setEllipsize(android.text.TextUtils.TruncateAt.END);titleBlock.addView(title);TextView subtitle=label(tr(R.string.lumen_text_080),11,0xffbfc8d7,false);titleBlock.addView(subtitle);bar.addView(titleBlock,new LinearLayout.LayoutParams(0,-2,1));
        ImageButton anim=glyph(R.drawable.ic_lumen_pause,tr(R.string.lumen_text_152),()->{},true);anim.setVisibility(View.GONE);
        anim.setOnClickListener(w->{if(!loading[0]&&!closing[0]&&!busy&&!zoom.isPageAnimating()&&!transition.running()){zoom.toggleAnimation();anim.setImageResource(zoom.isAnimationRunning()?R.drawable.ic_lumen_pause:R.drawable.ic_lumen_play);}});bar.addView(anim,new LinearLayout.LayoutParams(dp(48),dp(48)));
        bar.addView(glyph(R.drawable.ic_lumen_more,tr(R.string.lumen_text_028),()->{if(allowed.getAsBoolean()&&!busy&&!loading[0]&&!closing[0]&&!zoom.isPageAnimating()&&!transition.running()&&!photos.isEmpty())entryActions(photos.get(index[0]));},true),new LinearLayout.LayoutParams(dp(48),dp(48)));
        body.addView(bar,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
        LinearLayout navigation=new LinearLayout(this);navigation.setGravity(Gravity.CENTER_VERTICAL);navigation.setBackgroundColor(0xcc000000);
        TextView count=text("",13);count.setTextColor(Color.WHITE);count.setGravity(Gravity.CENTER);
        ProgressBar progress=new ProgressBar(this);progress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(0xffa9c7ff));progress.setContentDescription(tr(R.string.lumen_text_145));body.addView(progress,new FrameLayout.LayoutParams(dp(36),dp(36),Gravity.CENTER));
        TextView failure=label(tr(R.string.lumen_text_158),15,Color.WHITE,false);failure.setGravity(Gravity.CENTER);failure.setVisibility(View.GONE);body.addView(failure,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));
        class Pager{
            void selection(int target,VaultStore.Entry item){
                index[0]=target;title.setText(item.name);subtitle.setText(getString(R.string.lumen_compat_vault_size,android.text.format.Formatter.formatFileSize(VaultActivity.this,item.size)));count.setText(getString(R.string.lumen_rc81_counter,target+1,photos.size()));
                zoom.setContentDescription(item.name);
            }
            void load(int target){load(target,Integer.compare(target,index[0]),false);}
            void load(int target,int direction,boolean afterDelete){
                if(!allowed.getAsBoolean()||preview!=dialog||busy||loading[0]||closing[0]||zoom.isPageAnimating()||transition.running())return;
                if(target<0||target>=photos.size()){zoom.rejectPage();return;}
                VaultStore.Entry item=photos.get(target);int req=++serial[0];
                loading[0]=true;zoom.setPageLoading(true);failure.setVisibility(View.GONE);anim.setVisibility(View.GONE);
                Bitmap small=thumbnail.apply(item);
                boolean hasPreview=small!=null;
                if(hasPreview){
                    selection(target,item);zoom.showMedia(new android.graphics.drawable.BitmapDrawable(getResources(),small),direction);
                    if(direction==0&&!afterDelete&&enterBounds!=null&&req==1)body.post(()->{
                        if(allowed.getAsBoolean()&&preview==dialog&&req==serial[0]&&!closing[0]){
                            zoom.setPageLoading(true);
                            if(!transition.run(body,zoom,bar,navigation,enterBounds,true,()->zoom.setPageLoading(loading[0])))zoom.setPageLoading(loading[0]);
                        }
                    });
                }else if(afterDelete){zoom.clearPhoto();selection(target,item);zoom.setPageLoading(true);}
                progress.setVisibility(!hasPreview&&zoom.getDrawable()==null?View.VISIBLE:View.GONE);
                if(!hasPreview&&zoom.getDrawable()!=null)ui.postDelayed(()->{if(allowed.getAsBoolean()&&preview==dialog&&req==serial[0]&&loading[0])progress.setVisibility(View.VISIBLE);},250);
                decodeWorker.submit(()->{
                    android.graphics.drawable.Drawable decoded=null;
                    try{if(allowed.getAsBoolean())decoded=decodePrivatePhoto(item,false,allowed);}catch(Exception|OutOfMemoryError ignored){}
                    android.graphics.drawable.Drawable result=decoded;
                    if(!allowed.getAsBoolean()){discardPrivateDrawable(result);return;}
                    ui.post(()->{
                        if(!allowed.getAsBoolean()||preview!=dialog||req!=serial[0]){discardPrivateDrawable(result);return;}
                        loading[0]=false;zoom.setPageLoading(transition.running());progress.setVisibility(View.GONE);
                        if(result==null){
                            if(zoom.getDrawable()==null)failure.setVisibility(View.VISIBLE);else{if(!hasPreview)zoom.rejectPage();notice(tr(R.string.lumen_text_157));}
                            preload.run();return;
                        }
                        selection(target,item);
                        if(hasPreview)zoom.refineMedia(result);else zoom.showMedia(result,direction);
                        anim.setVisibility(zoom.hasAnimation()?View.VISIBLE:View.GONE);anim.setImageResource(R.drawable.ic_lumen_pause);
                        preload.run();
                    });
                });
            }
            boolean delete(VaultStore.Entry item){
                if(!allowed.getAsBoolean()||preview!=dialog||busy||loading[0]||closing[0]||zoom.isPageAnimating()||transition.running()||photos.isEmpty()||!photos.get(index[0]).id.equals(item.id))return false;
                int oldIndex=index[0];int anchor=firstPrivateMedia();String anchorId=anchor>=0&&anchor<visibleEntries.size()?visibleEntries.get(anchor).id:null;
                ArrayList<String> order=new ArrayList<>();for(VaultStore.Entry e:photos)order.add(e.id);
                busy=true;zoom.setPageLoading(true);stopPreload.run();cancelPrivateThumbs();progress.setVisibility(View.VISIBLE);
                worker.submit(()->{
                    byte[] session=null;List<VaultStore.Entry> entries=null;boolean success=false;
                    try{
                        byte[] current=key;if(current!=null&&allowed.getAsBoolean()){
                            session=current.clone();
                            try{store.delete(item,session,allowed);success=true;}catch(Exception|OutOfMemoryError ignored){}
                            if(allowed.getAsBoolean())entries=store.entries(session);
                        }
                    }catch(Exception|OutOfMemoryError ignored){}finally{VaultStore.wipe(session);}
                    final List<VaultStore.Entry> fresh=entries;final boolean deleted=success;
                    ui.post(()->{
                        if(token!=epoch||!privateAuthorized()||preview!=dialog||!alive.get())return;
                        busy=false;progress.setVisibility(View.GONE);
                        if(fresh==null){closePreview();showContents();notice(deleted?tr(R.string.lumen_text_220):tr(R.string.lumen_text_157));return;}
                        HashSet<String> live=new HashSet<>();for(VaultStore.Entry e:fresh)live.add(e.id);
                        for(String id:privateThumbs.snapshot().keySet())if(!live.contains(id))privateThumbs.remove(id);
                        for(String id:neighbors.snapshot().keySet())if(!live.contains(id))neighbors.remove(id);
                        thumbFailures.retainAll(live);
                        if(privateGrid!=null){privateGrid.setTag(fresh);refreshPrivateGrid(anchor,anchorId);}
                        if(live.contains(item.id)){zoom.setPageLoading(false);preload.run();notice(tr(R.string.lumen_text_157));return;}
                        String nextId=VaultPaging.nextAfterDelete(order,item.id,live);
                        photos.removeIf(e->!live.contains(e.id));
                        if(nextId==null||photos.isEmpty()){closePreview();return;}
                        int target=-1;for(int i=0;i<photos.size();i++)if(nextId.equals(photos.get(i).id)){target=i;break;}
                        if(target<0){closePreview();return;}
                        int direction=order.indexOf(nextId)<oldIndex?-1:1;index[0]=target;
                        load(target,direction,true);
                    });
                });
                return true;
            }
        }
        Pager pager=new Pager();ImageButton previous=glyph(R.drawable.ic_lumen_back,tr(R.string.lumen_text_150),()->pager.load(index[0]-1),true),next=glyph(R.drawable.ic_lumen_back,tr(R.string.lumen_text_151),()->pager.load(index[0]+1),true);next.setRotation(180);
        navigation.addView(previous,new LinearLayout.LayoutParams(dp(48),dp(48)));navigation.addView(count,new LinearLayout.LayoutParams(0,-2,1));navigation.addView(next,new LinearLayout.LayoutParams(dp(48),dp(48)));body.addView(navigation,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        privatePhotoDelete=pager::delete;
        closeAnimated[0]=()->{
            if(busy)return;
            if(closing[0]||transition.running()||loading[0]||zoom.isPageAnimating()||!allowed.getAsBoolean()){closePreview();return;}
            closing[0]=true;
            boolean animated=zoom.isAtFit()&&transition.run(body,zoom,bar,navigation,privateTileBounds(privateGrid,photos.get(index[0]).id),false,this::closePreview);
            if(!animated)animated=transition.fadeExit(body,zoom,bar,navigation,this::closePreview);
            if(!animated){closePreview();return;}zoom.setPageLoading(true);
        };
        zoom.setPageListener(direction->pager.load(index[0]+direction));zoom.setOnClickListener(w->{if(!closing[0]&&!busy&&!transition.running()){boolean show=LumenUi.touchExploration(this)||bar.getVisibility()!=View.VISIBLE;fadeChrome(bar,show);fadeChrome(navigation,show);}});
        body.setOnApplyWindowInsetsListener((w,insets)->{int left=insets.getStableInsetLeft(),right=insets.getStableInsetRight(),top=insets.getStableInsetTop(),bottom=insets.getStableInsetBottom();if(Build.VERSION.SDK_INT>=30){android.graphics.Insets i=insets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());left=i.left;right=i.right;top=i.top;bottom=i.bottom;}bar.setPadding(left,top,right,0);navigation.setPadding(left,0,right,bottom);return insets;});
        dialog.setContentView(body);dialog.setOnDismissListener(w->{if(preview==dialog)closePreview();});dialog.show();
        if(dialog.getWindow()!=null){Window window=dialog.getWindow();window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);window.setLayout(-1,-1);window.setBackgroundDrawableResource(android.R.color.transparent);window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);window.setWindowAnimations(0);immersivePhoto(window);}
        body.requestApplyInsets();pager.load(index[0]);
    }
    private void fadeChrome(View view,boolean show){
        view.animate().cancel();
        if(show){view.setVisibility(View.VISIBLE);view.setAlpha(1f);if(android.animation.ValueAnimator.areAnimatorsEnabled()){view.setAlpha(0f);view.animate().alpha(1f).setDuration(160).start();}}
        else{view.setVisibility(View.GONE);view.setAlpha(1f);}
    }
    @SuppressWarnings("deprecation")
    private void immersivePhoto(Window window){
        window.setStatusBarColor(Color.BLACK);window.setNavigationBarColor(Color.BLACK);
        if(Build.VERSION.SDK_INT>=30){window.setDecorFitsSystemWindows(false);WindowInsetsController c=window.getInsetsController();if(c!=null){c.setSystemBarsAppearance(0,WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);c.hide(WindowInsets.Type.systemBars());}}
        else window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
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
                if(source==null&&data==null){notice(tr(R.string.lumen_text_159));return;}
                videoBytes=data;
                DataSource.Factory factory=source!=null?FileDataSource::new:()->new ByteArrayDataSource(data);
                Uri uri=source!=null?Uri.fromFile(source):Uri.parse("memory://lumen/private");
                LumenVideoDialog dialog=new LumenVideoDialog(this,uri,entry.name,0L,false,()->token==epoch&&key!=null&&resumed,w->entryActions(entry),factory,true);
                preview=dialog;dialog.setOnDismissListener(w->{if(preview==dialog)closePreview();});dialog.show();
            });
        });
    }
}
