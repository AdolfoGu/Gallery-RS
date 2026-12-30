package io.galleryrs.app;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.net.Uri;
import android.os.*;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Only explicitly confirmed public-photo exports. No Activity, viewer or bitmap retained. */
public final class LumenExportService extends Service {
    private static final String CHANNEL="lumen_export",ACTION_START="io.galleryrs.app.EXPORT_START",ACTION_CANCEL="io.galleryrs.app.EXPORT_CANCEL";
    private static final int ACTIVE_ID=4111,DONE_ID=4112;
    private static final long LIMIT_MS=3L*60*60*1000;
    private static volatile Job current;
    static final class Job {
        final String id=UUID.randomUUID().toString();
        final MediaIdentity identity;
        final int[] axes;final double[] crop;final float[] color;
        final int pw,ph;final boolean png,neural;
        final PhotoMetadataPolicy.Mode mode;final PhotoAdvanced.Snapshot advanced;
        final AtomicBoolean cancelled=new AtomicBoolean();
        volatile int progress=-1,result=0;
        Job(MediaIdentity identity,int[] axes,double[] crop,float[] color,PhotoAdvanced.Snapshot advanced,
            int pw,int ph,boolean png,boolean neural,PhotoMetadataPolicy.Mode mode){
            this.identity=identity;this.axes=axes.clone();this.crop=crop.clone();this.color=color.clone();
            this.advanced=advanced;this.pw=pw;this.ph=ph;this.png=png;this.neural=neural;this.mode=mode;
        }
        boolean active(){return result==0;}
        void cancel(){if(active())cancelled.set(true);}
    }
    static Job current(){return current;}
    static synchronized boolean submit(Context context,Job job){
        if(current!=null&&current.active())return false;
        Uri uri=Uri.parse(job.identity.uri);
        if(!"content".equals(uri.getScheme())||!"media".equals(uri.getAuthority())||!job.identity.mime.startsWith("image/"))throw new SecurityException("Public still photo only");
        Context app=context.getApplicationContext();
        current=job;
        try{
            app.startForegroundService(new Intent(app,LumenExportService.class).setAction(ACTION_START).putExtra("job",job.id));
            return true;
        }catch(RuntimeException e){job.result=R.string.lumen_rc43_start_failed;return false;}
    }
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private Job running;
    private PowerManager.WakeLock wake;
    private NotificationManager notifications;
    private boolean destroyed;
    private long lastNotice;
    private final Runnable deadline=()->abort();
    @Override public IBinder onBind(Intent intent){return null;}
    @Override public void onCreate(){
        super.onCreate();notifications=getSystemService(NotificationManager.class);
        NotificationChannel channel=new NotificationChannel(CHANNEL,getString(R.string.lumen_rc43_channel),NotificationManager.IMPORTANCE_LOW);
        channel.setDescription(getString(R.string.lumen_rc43_background));channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        notifications.createNotificationChannel(channel);
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        String id=intent==null?null:intent.getStringExtra("job");
        if(intent!=null&&ACTION_CANCEL.equals(intent.getAction())){
            if(running!=null&&running.id.equals(id)){running.cancel();updateNotice(running,true);}
            else if(running==null)stopSelf(startId);
            return START_NOT_STICKY;
        }
        Job job=current;
        if(running!=null)return START_NOT_STICKY;
        if(job==null||!job.active()||!job.id.equals(id)||intent==null||!ACTION_START.equals(intent.getAction())){stopSelf(startId);return START_NOT_STICKY;}
        running=job;
        try{
            notifications.cancel(DONE_ID);
            int type=Build.VERSION.SDK_INT>=35?ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING:ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC;
            startForeground(ACTIVE_ID,notification(job,false),type);
            PowerManager power=getSystemService(PowerManager.class);
            wake=power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"GalleryRS:PhotoExport");
            wake.setReferenceCounted(false);wake.acquire(LIMIT_MS);
            ui.postDelayed(deadline,LIMIT_MS);
            worker.execute(()->runJob(job));
        }catch(RuntimeException e){finish(job,R.string.lumen_rc43_start_failed);}
        return START_NOT_STICKY;
    }
    private void runJob(Job job){
        int result;
        try{
            // Snapshot verification occurs again inside the exporter before publication.
            MediaFileOps.verifySnapshot(getContentResolver(),job.identity);
            final long[] lastCheck={SystemClock.elapsedRealtime()};
            LumenPhotoExport.save(this,getContentResolver(),job.identity,job.axes,job.crop,job.pw,job.ph,job.png,job.mode,
                job.color,job.advanced,job.cancelled,job.neural,p->{
                    long now=SystemClock.elapsedRealtime();
                    if(now-lastCheck[0]>=5000){
                        lastCheck[0]=now;
                        try{MediaFileOps.verifySnapshot(getContentResolver(),job.identity);}
                        catch(Exception denied){job.cancel();}
                    }
                    if(!job.cancelled.get()&&job.progress!=p){
                        job.progress=p;
                        ui.post(()->updateNotice(job,false));
                    }
                });
            result=R.string.lumen_export_success;
        }catch(LumenPhotoExport.TooLarge|OutOfMemoryError e){result=job.neural?R.string.lumen_sr_large:R.string.lumen_export_large;}
        catch(LumenPhotoExport.NeuralPngRequired e){result=R.string.lumen_sr_png_required;}
        catch(LumenPhotoExport.PublicationUncertain e){result=R.string.lumen_export_uncertain;}
        catch(LumenSuperResolution.Unsupported e){result=R.string.lumen_sr_unsupported;}
        catch(LumenSuperResolution.ModelFailure e){result=R.string.lumen_sr_error;}
        catch(Exception|LinkageError e){result=job.cancelled.get()?R.string.lumen_export_cancelled:R.string.lumen_export_failed;}
        final int message=result;ui.post(()->finish(job,message));
    }
    static String status(Context context,Job job){
        if(job==null)return context.getString(R.string.lumen_rc43_no_job);
        if(!job.active())return context.getString(job.result);
        if(job.cancelled.get())return context.getString(R.string.lumen_rc43_cancelling);
        if(job.neural&&job.progress>=0)return context.getString(R.string.lumen_sr_progress,job.progress);
        return context.getString(job.neural?R.string.lumen_sr_preparing:R.string.lumen_export_progress);
    }
    private Notification notification(Job job,boolean done){
        Intent open=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent content=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(getString(R.string.lumen_rc43_channel)).setContentText(status(this,job))
            .setContentIntent(content).setVisibility(Notification.VISIBILITY_PRIVATE).setOnlyAlertOnce(true)
            .setOngoing(!done).setAutoCancel(done).setCategory(Notification.CATEGORY_PROGRESS);
        if(!done){
            Intent cancel=new Intent(this,LumenExportService.class).setAction(ACTION_CANCEL).putExtra("job",job.id)
                .setData(Uri.parse("lumen-export://cancel/"+job.id));
            PendingIntent action=PendingIntent.getService(this,0,cancel,PendingIntent.FLAG_IMMUTABLE);
            b.setProgress(100,Math.max(0,job.progress),job.progress<0||job.cancelled.get());
            if(!job.cancelled.get())b.addAction(new Notification.Action.Builder(null,getString(R.string.lumen_text_044),action).build());
            if(Build.VERSION.SDK_INT>=31)b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }
        return b.build();
    }
    @android.annotation.SuppressLint("MissingPermission")
    private void updateNotice(Job job,boolean force){
        if(destroyed||running!=job||!job.active())return;
        long now=SystemClock.elapsedRealtime();if(!force&&now-lastNotice<1000)return;
        lastNotice=now;try{notifications.notify(ACTIVE_ID,notification(job,false));}catch(RuntimeException ignored){}
    }
    private void releaseWake(){if(wake!=null){if(wake.isHeld())wake.release();wake=null;}}
    @android.annotation.SuppressLint("MissingPermission")
    private void finish(Job job,int result){
        if(running!=job)return;
        job.result=result;running=null;ui.removeCallbacks(deadline);releaseWake();
        if(!destroyed){
            stopForeground(STOP_FOREGROUND_REMOVE);
            try{notifications.notify(DONE_ID,notification(job,true));}catch(RuntimeException ignored){}
            stopSelf();
        }
    }
    private void abort(){
        Job job=running;if(job!=null){job.cancel();releaseWake();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
    }
    @Override public void onTimeout(int startId,int fgsType){abort();}
    @Override public void onDestroy(){
        destroyed=true;ui.removeCallbacks(deadline);
        if(running!=null)running.cancel();
        // Keep the slot reserved until the worker has closed/deleted its pending row.
        releaseWake();worker.shutdown();super.onDestroy();
    }
}
