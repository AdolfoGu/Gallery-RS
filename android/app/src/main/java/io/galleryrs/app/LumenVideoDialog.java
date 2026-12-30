package io.galleryrs.app;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.*;
import androidx.annotation.OptIn;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.ContentDataSource;
import androidx.media3.datasource.DataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/** In-process, foreground-only video player. No HTTP sources, sessions or services. */
@OptIn(markerClass=UnstableApi.class)
final class LumenVideoDialog extends Dialog {
    private final Uri uri;
    private final DataSource.Factory localFactory;
    private final boolean privatePlayback;
    private final String name;
    private final long initialPosition;
    private final boolean autoplay;
    private final BooleanSupplier authorized;
    private final java.util.function.Consumer<View> fileActions;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private ExoPlayer player;
    private PlayerView picture;
    private LinearLayout header,controls;
    private ImageButton play,mute,rewind,forward,favoriteButton;
    private BooleanSupplier favoriteAvailable,favoriteSelected;
    private Runnable favoriteToggle,infoAction;
    void setInfoAction(Runnable action){if(!privatePlayback)infoAction=action;}
    void setFavoriteActions(BooleanSupplier available,BooleanSupplier selected,Runnable toggle){
        if(privatePlayback)return;
        favoriteAvailable=available;favoriteSelected=selected;favoriteToggle=toggle;
    }
    void refreshFavoriteButton(){
        if(favoriteButton==null||favoriteAvailable==null||favoriteSelected==null)return;
        boolean allowed=!released&&authorized.getAsBoolean()&&favoriteAvailable.getAsBoolean();
        LumenUi.favoriteButton(favoriteButton,allowed&&favoriteSelected.getAsBoolean(),allowed);
    }
    private TextView elapsed,total,error,gestureHint;
    private VideoGestureSurface gestureSurface;
    private PlaybackParameters originalSpeed;
    private final Runnable hideGestureHint=()->{if(gestureHint!=null&&originalSpeed==null)gestureHint.setVisibility(View.GONE);};
    private SeekBar seek;
    private ProgressBar loading;
    private boolean released,dragging,muted;
    private long lastPosition;
    private final Runnable ticker=new Runnable(){
        @Override public void run(){
            if(released||player==null)return;
            if(!authorized.getAsBoolean()){dismiss();return;}
            refresh();
            handler.postDelayed(this,250L);
        }
    };
    LumenVideoDialog(Context context,Uri uri,String name,long position,boolean autoplay,BooleanSupplier authorized,java.util.function.Consumer<View> fileActions){
        this(context,uri,name,position,autoplay,authorized,fileActions,()->new ContentDataSource(context),false);
    }
    LumenVideoDialog(Context context,Uri uri,String name,long position,boolean autoplay,BooleanSupplier authorized,java.util.function.Consumer<View> fileActions,DataSource.Factory localFactory,boolean privatePlayback){
        super(context,android.R.style.Theme_Material_NoActionBar_Fullscreen);
        this.localFactory=localFactory;this.privatePlayback=privatePlayback;
        if(privatePlayback&&getWindow()!=null)getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        this.uri=uri;this.name=name;this.initialPosition=Math.max(0L,position);this.autoplay=autoplay;this.authorized=authorized;this.fileActions=fileActions;
        lastPosition=this.initialPosition;
    }
    private String tr(int id){return getContext().getString(id);}
    private int dp(float n){return Math.round(n*getContext().getResources().getDisplayMetrics().density);}
    private TextView text(String label,int size){
        TextView v=new TextView(getContext());v.setText(label);v.setTextSize(size);v.setTextColor(Color.WHITE);v.setGravity(Gravity.CENTER_VERTICAL);return v;
    }
    private ImageButton button(int icon,String description,Runnable action){
        return LumenUi.icon(getContext(),icon,description,action,Color.WHITE,LumenPalette.MEDIA_RIPPLE);
    }
    private void addButton(LinearLayout row,ImageButton button){row.addView(button,new LinearLayout.LayoutParams(dp(48),dp(48)));}
    private String clock(long ms){
        long seconds=Math.max(0L,ms)/1000L;
        return seconds>=3600?String.format(Locale.ROOT,"%d:%02d:%02d",seconds/3600,(seconds/60)%60,seconds%60):String.format(Locale.ROOT,"%02d:%02d",seconds/60,seconds%60);
    }
    long position(){return player!=null?Math.max(0L,player.getCurrentPosition()):lastPosition;}
    boolean isMuted(){return muted;}
    boolean wantsPlayback(){return player!=null&&player.getPlayWhenReady()&&player.getPlaybackState()!=Player.STATE_ENDED&&player.getPlayerError()==null;}
    void setInitialMuted(boolean value){muted=value;}
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        Context c=getContext();FrameLayout root=new FrameLayout(c);root.setBackgroundColor(Color.BLACK);
        picture=new PlayerView(c);picture.setUseController(false);picture.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);picture.setShutterBackgroundColor(Color.BLACK);
        root.addView(picture,new FrameLayout.LayoutParams(-1,-1));
        gestureSurface=new VideoGestureSurface(c);
        root.addView(gestureSurface,new FrameLayout.LayoutParams(-1,-1));
        gestureHint=text("",19);gestureHint.setGravity(Gravity.CENTER);gestureHint.setPadding(dp(22),dp(14),dp(22),dp(14));
        GradientDrawable hintBackground=new GradientDrawable();hintBackground.setColor(0xdd20252d);hintBackground.setCornerRadius(dp(28));gestureHint.setBackground(hintBackground);
        gestureHint.setVisibility(View.GONE);gestureHint.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams hintParams=new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER_VERTICAL|Gravity.START);hintParams.setMarginStart(dp(20));
        root.addView(gestureHint,hintParams);
        loading=new ProgressBar(c);loading.setIndeterminateTintList(ColorStateList.valueOf(0xffa9c7ff));loading.setContentDescription(tr(R.string.lumen_text_160));root.addView(loading,new FrameLayout.LayoutParams(dp(36),dp(36),Gravity.CENTER));
        error=text("",16);error.setGravity(Gravity.CENTER);error.setPadding(dp(24),dp(12),dp(24),dp(12));error.setVisibility(View.GONE);root.addView(error,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));
        header=new LinearLayout(c);header.setGravity(Gravity.CENTER_VERTICAL);header.setBackgroundColor(0xcc000000);header.setClickable(true);
        addButton(header,button(R.drawable.ic_lumen_back,privatePlayback?tr(R.string.lumen_text_016):tr(R.string.lumen_text_014),this::dismiss));
        TextView title=text(name,16);title.setMaxLines(LumenUi.largeText(c)?3:1);title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if(privatePlayback){LinearLayout block=new LinearLayout(c);block.setOrientation(LinearLayout.VERTICAL);block.setGravity(Gravity.CENTER_VERTICAL);block.addView(title,new LinearLayout.LayoutParams(-1,-2));TextView sub=text(tr(R.string.lumen_text_080),11);sub.setTextColor(0xffbfc8d7);block.addView(sub,new LinearLayout.LayoutParams(-1,-2));header.addView(block,new LinearLayout.LayoutParams(0,-2,1));}
        else header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        if(!privatePlayback&&favoriteToggle!=null){
            favoriteButton=button(R.drawable.ic_lumen_favorite,tr(R.string.lumen_text_052),()->{
                if(!released&&authorized.getAsBoolean()&&favoriteAvailable.getAsBoolean())favoriteToggle.run();
                refreshFavoriteButton();
            });
            addButton(header,favoriteButton);refreshFavoriteButton();
        }
        if(!privatePlayback&&infoAction!=null)addButton(header,button(R.drawable.ic_lumen_info,tr(R.string.lumen_recovery_title),()->{
            if(!released&&authorized.getAsBoolean()){cancelVideoGesture();infoAction.run();}
        }));
        ImageButton fileMenu=button(R.drawable.ic_lumen_more,tr(R.string.lumen_text_028),()->{});
        fileMenu.setOnClickListener(w->{if(authorized.getAsBoolean()){cancelVideoGesture();if(player!=null)player.pause();fileActions.accept(w);}});addButton(header,fileMenu);
        root.addView(header,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
        controls=new LinearLayout(c);controls.setOrientation(LinearLayout.VERTICAL);controls.setBackgroundColor(0xcc000000);controls.setClickable(true);
        LinearLayout time=new LinearLayout(c);time.setGravity(Gravity.CENTER_VERTICAL);time.setPadding(dp(12),0,dp(12),0);
        elapsed=text("00:00",14);total=text("--:--",14);
        elapsed.setFontFeatureSettings("tnum");total.setFontFeatureSettings("tnum");
        time.addView(elapsed,new LinearLayout.LayoutParams(-2,-2));
        seek=new SeekBar(c);seek.setMax(1000);seek.setEnabled(false);seek.setContentDescription(tr(R.string.lumen_text_161));
        seek.setProgressTintList(ColorStateList.valueOf(0xffa9c7ff));seek.setThumbTintList(ColorStateList.valueOf(0xffa9c7ff));
        if(c.getResources().getConfiguration().fontScale>1.25f
                &&c.getResources().getConfiguration().orientation!=android.content.res.Configuration.ORIENTATION_LANDSCAPE){
            time.addView(new View(c),new LinearLayout.LayoutParams(0,1,1));
            controls.addView(seek,new LinearLayout.LayoutParams(-1,dp(48)));
        }else{
            time.addView(seek,new LinearLayout.LayoutParams(0,dp(48),1));
        }
        time.addView(total,new LinearLayout.LayoutParams(-2,-2));controls.addView(time);
        LinearLayout actions=new LinearLayout(c);actions.setGravity(Gravity.CENTER);
        rewind=button(R.drawable.ic_lumen_rewind,tr(R.string.lumen_text_164),()->jump(-10000L));
        play=button(R.drawable.ic_lumen_play,tr(R.string.lumen_text_162),this::togglePlayback);
        forward=button(R.drawable.ic_lumen_forward,tr(R.string.lumen_text_165),()->jump(10000L));
        mute=button(R.drawable.ic_lumen_volume,tr(R.string.lumen_text_166),()->{if(player!=null&&authorized.getAsBoolean()){muted=!muted;player.setVolume(muted?0f:1f);refresh();}});
        addButton(actions,rewind);play.setBackground(LumenUi.controlRipple(c,LumenPalette.MEDIA_ACCENT,30,0,LumenPalette.MEDIA_ON_ACCENT,0x33000000));play.setColorFilter(LumenPalette.MEDIA_ON_ACCENT);LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(dp(56),dp(56));pp.setMargins(dp(12),0,dp(12),0);actions.addView(play,pp);addButton(actions,forward);addButton(actions,mute);controls.addView(actions,new LinearLayout.LayoutParams(-1,-2));
        root.addView(controls,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            @Override public void onStartTrackingTouch(SeekBar bar){dragging=true;}
            @Override public void onProgressChanged(SeekBar bar,int value,boolean user){
                if(user&&player!=null&&player.getDuration()>0)elapsed.setText(clock(Math.round(player.getDuration()*(value/1000.0))));
            }
            @Override public void onStopTrackingTouch(SeekBar bar){
                if(player!=null&&authorized.getAsBoolean()&&player.isCurrentMediaItemSeekable()&&player.getDuration()>0)player.seekTo(Math.round(player.getDuration()*(bar.getProgress()/1000.0)));
                dragging=false;refresh();
            }
        });
        root.setOnApplyWindowInsetsListener((v,insets)->{
            int left,right,top,bottom;
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets b=insets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                left=b.left;right=b.right;top=b.top;bottom=b.bottom;
            }else{
                left=insets.getStableInsetLeft();right=insets.getStableInsetRight();top=insets.getStableInsetTop();bottom=insets.getStableInsetBottom();
                if(insets.getDisplayCutout()!=null){
                    left=Math.max(left,insets.getDisplayCutout().getSafeInsetLeft());right=Math.max(right,insets.getDisplayCutout().getSafeInsetRight());
                    top=Math.max(top,insets.getDisplayCutout().getSafeInsetTop());bottom=Math.max(bottom,insets.getDisplayCutout().getSafeInsetBottom());
                }
            }
            root.setPadding(left,0,right,0);header.setPadding(dp(4),top,dp(4),0);controls.setPadding(0,0,0,bottom);return insets.consumeSystemWindowInsets();
        });
        setContentView(root);root.requestApplyInsets();
    }
    @Override protected void onStart(){
        super.onStart();
        Window w=getWindow();if(w!=null){w.setLayout(-1,-1);w.setBackgroundDrawableResource(android.R.color.black);immersive();}
        if(released||player!=null)return;
        if(!authorized.getAsBoolean()||(!privatePlayback&&!"content".equals(uri.getScheme()))){dismiss();return;}
        try{
            // Use only ContentDataSource even if a container contains an external reference.
            ProgressiveMediaSource.Factory source=new ProgressiveMediaSource.Factory(localFactory);
            player=new ExoPlayer.Builder(getContext()).build();
            player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),true);
            player.setHandleAudioBecomingNoisy(true);player.setVolume(muted?0f:1f);
            picture.setPlayer(player);
            player.addListener(new Player.Listener(){
                @Override public void onEvents(Player p,Player.Events events){if(!released)refresh();}
                @Override public void onPlayerError(PlaybackException e){showError();}
            });
            player.setMediaSource(source.createMediaSource(MediaItem.fromUri(uri)));
            player.seekTo(initialPosition);player.prepare();player.setPlayWhenReady(autoplay);
            handler.post(ticker);
        }catch(RuntimeException e){showError();releasePlayer();}
    }
    private boolean gestureAuthorized(){
        return !released&&player!=null&&authorized.getAsBoolean()&&player.getPlayerError()==null;
    }
    private void showGestureHint(String label,boolean held){
        if(gestureHint==null)return;
        handler.removeCallbacks(hideGestureHint);gestureHint.setText(label);gestureHint.setVisibility(View.VISIBLE);
        if(!held)handler.postDelayed(hideGestureHint,650L);
    }
    private boolean startTemporarySpeed(){
        if(!gestureAuthorized()||originalSpeed!=null||!player.getPlayWhenReady()
            ||player.getPlaybackState()!=Player.STATE_READY||!player.isPlaying())return false;
        originalSpeed=player.getPlaybackParameters();
        player.setPlaybackParameters(new PlaybackParameters(2f,originalSpeed.pitch));
        if(originalSpeed!=null)showGestureHint("»  2×",true);
        return originalSpeed!=null;
    }
    private void stopTemporarySpeed(){
        if(originalSpeed==null)return;
        PlaybackParameters previous=originalSpeed;originalSpeed=null;
        handler.removeCallbacks(hideGestureHint);if(gestureHint!=null)gestureHint.setVisibility(View.GONE);
        if(player!=null&&!released)player.setPlaybackParameters(previous);
    }
    private void cancelVideoGesture(){
        if(gestureSurface!=null)gestureSurface.cancelGesture();
        stopTemporarySpeed();handler.removeCallbacks(hideGestureHint);
        if(gestureHint!=null)gestureHint.setVisibility(View.GONE);
    }
    @Override public void onWindowFocusChanged(boolean hasFocus){
        super.onWindowFocusChanged(hasFocus);
        if(!hasFocus)cancelVideoGesture();
    }
    private final class VideoGestureSurface extends View {
        private final GestureDetector detector;
        private final int slop;
        private boolean holding,blocked,firstTapLeft,ignoreHold,down,infoDrag;
        private float startX,startY;
        VideoGestureSurface(Context context){
            super(context);
            setContentDescription(tr(R.string.lumen_text_168));
            setFocusable(true);setClickable(true);setOnClickListener(v->{if(!released&&authorized.getAsBoolean())toggleControls();});
            slop=ViewConfiguration.get(context).getScaledTouchSlop();
            detector=new GestureDetector(context,new GestureDetector.SimpleOnGestureListener(){
                @Override public boolean onDown(MotionEvent e){return true;}
                @Override public boolean onSingleTapConfirmed(MotionEvent e){
                    if(!blocked&&!released&&authorized.getAsBoolean())performClick();return true;
                }
                @Override public boolean onDoubleTap(MotionEvent e){firstTapLeft=isLeft(e.getX());ignoreHold=true;return true;}
                @Override public boolean onDoubleTapEvent(MotionEvent e){
                    if(e.getActionMasked()==MotionEvent.ACTION_DOWN&&!blocked){
                        if(firstTapLeft&&isLeft(e.getX())){
                            if(jump(10000L))showGestureHint("»  +10 s",false);
                        }else performClick();
                    }
                    return true;
                }
                @Override public void onLongPress(MotionEvent e){
                    if(!blocked&&!ignoreHold&&down&&isLeft(startX))holding=startTemporarySpeed();
                }
            });
            detector.setIsLongpressEnabled(true);
        }
        private boolean isLeft(float x){return x>=0f&&x<getWidth()/2f;}
        @Override public boolean performClick(){return super.performClick();}
        void cancelGesture(){
            down=false;holding=false;blocked=true;ignoreHold=true;infoDrag=false;
            long now=android.os.SystemClock.uptimeMillis();
            MotionEvent cancel=MotionEvent.obtain(now,now,MotionEvent.ACTION_CANCEL,0f,0f,0);
            detector.onTouchEvent(cancel);cancel.recycle();stopTemporarySpeed();
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            int action=e.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                if(released||!authorized.getAsBoolean())return false;
                blocked=false;holding=false;ignoreHold=false;infoDrag=false;down=true;startX=e.getX();startY=e.getY();
            }
            if(action==MotionEvent.ACTION_CANCEL||e.getPointerCount()>1){
                cancelGesture();return true;
            }
            if(blocked){if(action==MotionEvent.ACTION_UP)down=false;return true;}
            if(infoDrag){
                if(action==MotionEvent.ACTION_UP){
                    float dx=e.getX()-startX,dy=e.getY()-startY;
                    boolean inspect=dy<-Math.max(slop*4f,getHeight()*0.10f)&&-dy>Math.abs(dx)*1.5f;
                    cancelGesture();if(inspect&&!released&&authorized.getAsBoolean()&&infoAction!=null)infoAction.run();
                }
                return true;
            }
            if(action==MotionEvent.ACTION_MOVE){
                float dx=e.getX()-startX,dy=e.getY()-startY;
                if(Math.hypot(dx,dy)>slop){
                    if(!privatePlayback&&infoAction!=null&&dy<0&&-dy>Math.abs(dx)){
                        long now=android.os.SystemClock.uptimeMillis();
                        MotionEvent cancel=MotionEvent.obtain(now,now,MotionEvent.ACTION_CANCEL,0f,0f,0);
                        detector.onTouchEvent(cancel);cancel.recycle();holding=false;ignoreHold=true;infoDrag=true;stopTemporarySpeed();return true;
                    }
                    cancelGesture();return true;
                }
            }
            detector.onTouchEvent(e);
            if(action==MotionEvent.ACTION_UP){down=false;if(holding){holding=false;stopTemporarySpeed();}}
            return true;
        }
    }
    private void toggleControls(){
        boolean visible=LumenUi.touchExploration(getContext())||header.getVisibility()!=View.VISIBLE;
        header.setVisibility(visible?View.VISIBLE:View.GONE);controls.setVisibility(visible?View.VISIBLE:View.GONE);if(visible&&android.animation.ValueAnimator.areAnimatorsEnabled()){header.animate().cancel();controls.animate().cancel();header.setAlpha(0f);controls.setAlpha(0f);header.animate().alpha(1f).setDuration(160).start();controls.animate().alpha(1f).setDuration(160).start();}immersive();
    }
    @SuppressWarnings("deprecation")
    private void immersive(){
        Window w=getWindow();if(w==null)return;
        w.setStatusBarColor(Color.BLACK);w.setNavigationBarColor(Color.BLACK);
        if(Build.VERSION.SDK_INT>=30){
            w.setDecorFitsSystemWindows(false);
            WindowInsetsController insets=w.getInsetsController();if(insets!=null){
                insets.setSystemBarsAppearance(0,WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                insets.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);insets.hide(WindowInsets.Type.systemBars());
            }
        }else w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }
    private void togglePlayback(){
        if(player==null||!authorized.getAsBoolean()||player.getPlayerError()!=null)return;
        cancelVideoGesture();
        if(player.getPlayWhenReady()&&player.getPlaybackState()!=Player.STATE_ENDED)player.pause();
        else{if(player.getPlaybackState()==Player.STATE_ENDED)player.seekTo(0);player.play();}
        refresh();
    }
    private boolean jump(long amount){
        if(!gestureAuthorized()||!player.isCurrentMediaItemSeekable())return false;
        long duration=player.getDuration();if(duration<=0)return false;
        long current=player.getCurrentPosition(),target=Math.max(0L,Math.min(duration,current+amount));
        if(target==current)return false;
        player.seekTo(target);refresh();return true;
    }
    private void refresh(){
        if(player==null||released)return;
        int state=player.getPlaybackState();boolean failed=player.getPlayerError()!=null;
        if(originalSpeed!=null&&(failed||!player.getPlayWhenReady()||state==Player.STATE_ENDED||!authorized.getAsBoolean()))stopTemporarySpeed();
        boolean playing=player.getPlayWhenReady()&&state!=Player.STATE_ENDED&&!failed;
        play.setImageResource(playing?R.drawable.ic_lumen_pause:R.drawable.ic_lumen_play);play.setContentDescription(playing?tr(R.string.lumen_text_163):tr(R.string.lumen_text_162));
        play.setTooltipText(play.getContentDescription());
        play.setEnabled(!failed);mute.setImageResource(muted?R.drawable.ic_lumen_muted:R.drawable.ic_lumen_volume);mute.setContentDescription(muted?tr(R.string.lumen_text_167):tr(R.string.lumen_text_166));
        mute.setTooltipText(mute.getContentDescription());mute.setEnabled(!failed);
        loading.setVisibility(!failed&&state==Player.STATE_BUFFERING?View.VISIBLE:View.GONE);
        long duration=player.getDuration(),pos=Math.max(0L,player.getCurrentPosition());lastPosition=pos;
        boolean seekable=!failed&&duration>0&&player.isCurrentMediaItemSeekable();
        seek.setEnabled(seekable);rewind.setEnabled(seekable);forward.setEnabled(seekable);
        if(!dragging){elapsed.setText(clock(pos));seek.setProgress(duration>0?(int)Math.min(1000L,Math.round(1000.0*pos/duration)):0);}
        total.setText(duration>0?clock(duration):"--:--");
        Window w=getWindow();if(w!=null){if(playing)w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
    }
    private void showError(){
        cancelVideoGesture();
        loading.setVisibility(View.GONE);error.setText(tr(R.string.lumen_text_169));error.setVisibility(View.VISIBLE);
        header.setVisibility(View.VISIBLE);controls.setVisibility(View.VISIBLE);play.setEnabled(false);seek.setEnabled(false);rewind.setEnabled(false);forward.setEnabled(false);mute.setEnabled(false);
    }
    private void releasePlayer(){
        if(released)return;cancelVideoGesture();released=true;handler.removeCallbacks(ticker);
        if(player!=null){lastPosition=Math.max(0L,player.getCurrentPosition());picture.setPlayer(null);player.release();player=null;}
        Window w=getWindow();if(w!=null)w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    @Override public void dismiss(){releasePlayer();super.dismiss();}
    @Override protected void onStop(){releasePlayer();super.onStop();}
}
