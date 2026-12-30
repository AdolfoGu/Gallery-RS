package io.galleryrs.app;

import android.app.AlertDialog;
import android.content.Context;
import android.database.Cursor;
import android.graphics.BitmapFactory;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.CancellationSignal;
import android.text.format.Formatter;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.InputStream;
import java.io.IOException;
import java.text.DateFormat;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.function.BooleanSupplier;
import org.json.JSONObject;

/** On-demand public media inspection. No writes, raw location access, frame decoding or chat access. */
final class LumenMediaInspector {
    private final Context context;
    private final JSONObject expected;
    private final Uri uri;
    private final BooleanSupplier authorized;
    private final CancellationSignal cancel=new CancellationSignal();
    private final ExecutorService worker;
    private AlertDialog dialog;
    private Future<?> task;
    private volatile boolean closed;
    LumenMediaInspector(Context context,JSONObject expected,BooleanSupplier authorized,ExecutorService worker){
        this.context=context;this.expected=expected;this.uri=Uri.parse(expected.optString("uri"));this.authorized=authorized;this.worker=worker;
    }
    private String tr(int id){return context.getString(id);}
    void show(Runnable dismissed){
        if(!authorized.getAsBoolean())return;
        TextView text=new TextView(context);text.setTextSize(15);text.setPadding(LumenUi.dp(context,20),LumenUi.dp(context,12),LumenUi.dp(context,20),LumenUi.dp(context,12));
        text.setText(R.string.lumen_exif_loading);text.setTextIsSelectable(false);
        ScrollView scroll=new ScrollView(context);scroll.addView(text);
        dialog=new AlertDialog.Builder(context).setTitle(R.string.lumen_recovery_title).setView(scroll).setPositiveButton(R.string.lumen_text_045,null).create();
        dialog.setOnDismissListener(d->{stop();dismissed.run();});
        if(dialog.getWindow()!=null)dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        task=worker.submit(()->{
            String report;
            try{report=inspect();}catch(Exception|OutOfMemoryError ignored){report=tr(R.string.lumen_recovery_unavailable);}
            final String result=report;
            text.post(()->{
                if(closed||dialog==null||!dialog.isShowing())return;
                if(!authorized.getAsBoolean()){close();return;}
                text.setLineSpacing(LumenUi.dp(context,3),1f);
                text.setText(sectionHeadings(result));
            });
        });
    }
    private CharSequence sectionHeadings(String report){
        android.text.SpannableString content=new android.text.SpannableString(report);
        int accent=LumenUi.palette(context).accent;
        for(int id:new int[]{R.string.lumen_recovery_android,R.string.lumen_recovery_whatsapp,
                R.string.lumen_recovery_image,R.string.lumen_exif_title,
                R.string.lumen_recovery_video,R.string.lumen_recovery_codecs}){
            String label=tr(id);
            int found=report.indexOf("\n"+label+"\n");
            if(found<0)continue;
            int start=found+1,end=start+label.length();
            int flags=android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE;
            content.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),start,end,flags);
            content.setSpan(new android.text.style.RelativeSizeSpan(1.18f),start,end,flags);
            content.setSpan(new android.text.style.ForegroundColorSpan(accent),start,end,flags);
        }
        return content;
    }
    private void stop(){closed=true;cancel.cancel();if(task!=null){task.cancel(true);task=null;}}
    void close(){stop();if(dialog!=null&&dialog.isShowing())dialog.dismiss();}
    private void check()throws IOException{if(closed||Thread.currentThread().isInterrupted())throw new IOException("Cancelled");cancel.throwIfCanceled();}
    private static String string(Cursor c,int i){return c.isNull(i)?"":clean(c.getString(i));}
    private static long number(Cursor c,int i){return c.isNull(i)?-1L:c.getLong(i);}
    private static String clean(String s){if(s==null)return "";String v=s.replaceAll("[\\p{Cntrl}]"," ").trim();return v.length()>512?v.substring(0,512):v;}
    private void line(StringBuilder b,int label,String value){if(value!=null&&!value.isEmpty())b.append(tr(label)).append(": ").append(value).append('\n');}
    private void section(StringBuilder b,int title){b.append('\n').append(tr(title)).append('\n');}
    private String date(long time,boolean seconds){
        if(time<=0||(seconds&&time>Long.MAX_VALUE/1000))return "";
        DateFormat f=DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT,LumenLocale.current(context));
        return f.format(new Date(seconds?time*1000:time));
    }
    private String inspect()throws IOException{
        if(!"content".equals(uri.getScheme())||!"media".equals(uri.getAuthority()))throw new IOException("Not public media");
        check();
        String[] columns=Build.VERSION.SDK_INT>=30?new String[]{"_display_name","mime_type","relative_path","_size","datetaken","date_added","date_modified","generation_modified","width","height"}:new String[]{"_display_name","mime_type","relative_path","_size","datetaken","date_added","date_modified","width","height"};
        String name,mime,path;long bytes,taken,added,modified,generation,width,height;
        try(Cursor c=context.getContentResolver().query(uri,columns,null,null,null,cancel)){
            if(c==null||!c.moveToFirst())throw new IOException("File unavailable");
            name=string(c,0);mime=string(c,1);path=string(c,2);bytes=number(c,3);taken=number(c,4);added=number(c,5);modified=number(c,6);
            int offset=Build.VERSION.SDK_INT>=30?8:7;generation=offset==8?number(c,7):-1;width=number(c,offset);height=number(c,offset+1);
        }
        if(!name.equals(clean(expected.optString("name")))||!mime.equals(clean(expected.optString("mime"))))throw new IOException("File changed");
        long expectedAdded=expected.optLong("added",-1),expectedGeneration=expected.optLong("generation",-1);
        if((expectedAdded>0&&added!=expectedAdded)||(expectedGeneration>=0&&generation!=expectedGeneration))throw new IOException("Identity changed");
        StringBuilder out=new StringBuilder();
        section(out,R.string.lumen_recovery_android);
        line(out,R.string.lumen_recovery_name,name);line(out,R.string.lumen_recovery_format,mime);line(out,R.string.lumen_recovery_folder,path);
        if(bytes>=0)line(out,R.string.lumen_recovery_size,Formatter.formatFileSize(context,bytes)+" ("+bytes+" B)");
        if(width>0&&height>0)line(out,R.string.lumen_recovery_resolution,width+" × "+height+" px");
        line(out,R.string.lumen_recovery_indexed,date(taken,false));line(out,R.string.lumen_recovery_added,date(added,true));line(out,R.string.lumen_recovery_modified,date(modified,true));
        WhatsAppMediaName.Evidence evidence=WhatsAppMediaName.inspect(name,path);
        if(evidence.name||evidence.folder){
            section(out,R.string.lumen_recovery_whatsapp);
            line(out,R.string.lumen_recovery_evidence,tr(evidence.name&&evidence.folder?R.string.lumen_recovery_both:evidence.name?R.string.lumen_recovery_filename:R.string.lumen_recovery_path));
            if(evidence.day!=null)line(out,R.string.lumen_recovery_day,evidence.day.toString());
            line(out,R.string.lumen_recovery_sequence,evidence.sequence);
            out.append(tr(R.string.lumen_recovery_warning)).append('\n');
        }
        check();
        if(mime.startsWith("image/"))image(out);
        else if(mime.startsWith("video/"))video(out);
        check();
        out.append('\n').append(tr(R.string.lumen_recovery_privacy));
        return out.toString();
    }
    private void image(StringBuilder out)throws IOException{
        section(out,R.string.lumen_recovery_image);
        boolean found=false;
        try(InputStream in=context.getContentResolver().openInputStream(uri)){
            if(in!=null){
                BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
                BitmapFactory.decodeStream(in,null,opts);
                if(opts.outWidth>0&&opts.outHeight>0){line(out,R.string.lumen_recovery_resolution,opts.outWidth+" × "+opts.outHeight+" px");found=true;}
                line(out,R.string.lumen_recovery_format,clean(opts.outMimeType));
            }
        }catch(IOException|RuntimeException ignored){}
        check();section(out,R.string.lumen_exif_title);
        try{
            LumenExif.Result data=LumenExif.read(context.getContentResolver(),uri);
            int[] labels={R.string.lumen_exif_make,R.string.lumen_exif_model,R.string.lumen_exif_date,R.string.lumen_exif_aperture,R.string.lumen_exif_iso,R.string.lumen_exif_exposure,R.string.lumen_exif_focal,R.string.lumen_exif_lens};
            for(int i=0;i<labels.length;i++)line(out,labels[i],data.camera.get(PhotoMetadataPolicy.TAGS[i]));
            line(out,R.string.lumen_exif_orientation,data.orientation);
            if(!data.width.isEmpty()&&!data.height.isEmpty())line(out,R.string.lumen_exif_dimensions,data.width+" × "+data.height+" px");
            for(int i=0;i<LumenExif.EXTRA_TAGS.length;i++)line(out,EXTRA_LABELS[i],data.extra.get(LumenExif.EXTRA_TAGS[i]));
            line(out,R.string.lumen_exif_gps,tr(data.gpsVisible?R.string.lumen_exif_gps_visible:R.string.lumen_exif_gps_unknown));
            if(data.camera.isEmpty()&&data.extra.isEmpty()&&data.orientation.isEmpty()&&data.width.isEmpty())out.append(tr(R.string.lumen_recovery_no_embedded)).append('\n');
        }catch(IOException|RuntimeException ignored){out.append(tr(R.string.lumen_exif_unavailable)).append('\n');}
        if(!found)out.append('\n').append(tr(R.string.lumen_recovery_bounds_unavailable)).append('\n');
    }
    private static final int[] EXTRA_LABELS={R.string.lumen_recovery_software,R.string.lumen_recovery_digitized,R.string.lumen_recovery_exif_modified,R.string.lumen_recovery_timezone,R.string.lumen_recovery_flash,R.string.lumen_recovery_white_balance,R.string.lumen_recovery_exposure_bias,R.string.lumen_recovery_color_space};
    private void video(StringBuilder out)throws IOException{
        section(out,R.string.lumen_recovery_video);
        MediaMetadataRetriever mm=new MediaMetadataRetriever();
        try{
            mm.setDataSource(context,uri);
            String w=clean(mm.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)),h=clean(mm.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
            if(!w.isEmpty()&&!h.isEmpty())line(out,R.string.lumen_recovery_resolution,w+" × "+h+" px");
            embedded(out,mm,MediaMetadataRetriever.METADATA_KEY_MIMETYPE,R.string.lumen_recovery_format,"");
            embedded(out,mm,MediaMetadataRetriever.METADATA_KEY_DATE,R.string.lumen_recovery_container_date,"");
            embedded(out,mm,MediaMetadataRetriever.METADATA_KEY_DURATION,R.string.lumen_recovery_duration," ms");
            embedded(out,mm,MediaMetadataRetriever.METADATA_KEY_BITRATE,R.string.lumen_recovery_bitrate," bit/s");
            embedded(out,mm,MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION,R.string.lumen_recovery_rotation,"°");
            embedded(out,mm,MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE,R.string.lumen_recovery_capture_fps," fps");
            embedded(out,mm,MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT,R.string.lumen_recovery_frames,"");
            embedded(out,mm,MediaMetadataRetriever.METADATA_KEY_NUM_TRACKS,R.string.lumen_recovery_tracks,"");
            line(out,R.string.lumen_exif_gps,tr(clean(mm.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION)).isEmpty()?R.string.lumen_exif_gps_unknown:R.string.lumen_exif_gps_visible));
        }catch(RuntimeException ignored){out.append(tr(R.string.lumen_recovery_no_embedded)).append('\n');}
        finally{try{mm.release();}catch(Exception ignored){}}
        check();section(out,R.string.lumen_recovery_codecs);
        MediaExtractor extractor=new MediaExtractor();
        try{
            extractor.setDataSource(context,uri,null);
            int count=Math.min(extractor.getTrackCount(),32);
            LinkedHashSet<String> codecs=new LinkedHashSet<>();
            for(int i=0;i<count;i++){
                check();MediaFormat f=extractor.getTrackFormat(i);
                String codec=clean(f.getString(MediaFormat.KEY_MIME));if(codec.isEmpty())continue;
                if(codec.startsWith("video/")||codec.startsWith("audio/"))codecs.add(codec);
                if(codec.startsWith("video/"))formatInt(out,f,MediaFormat.KEY_FRAME_RATE,R.string.lumen_recovery_track_fps," fps");
                if(codec.startsWith("audio/")){formatInt(out,f,MediaFormat.KEY_SAMPLE_RATE,R.string.lumen_recovery_sample_rate," Hz");formatInt(out,f,MediaFormat.KEY_CHANNEL_COUNT,R.string.lumen_recovery_channels,"");}
            }
            line(out,R.string.lumen_recovery_codec,String.join(", ",codecs));
            if(codecs.isEmpty())out.append(tr(R.string.lumen_recovery_no_embedded)).append('\n');
        }catch(IOException|RuntimeException ignored){out.append(tr(R.string.lumen_recovery_no_embedded)).append('\n');}
        finally{extractor.release();}
    }
    private void embedded(StringBuilder out,MediaMetadataRetriever mm,int key,int label,String unit){
        String value=clean(mm.extractMetadata(key));if(!value.isEmpty())line(out,label,value+unit);
    }
    private void formatInt(StringBuilder out,MediaFormat f,String key,int label,String unit){
        try{if(f.containsKey(key)){int value=f.getInteger(key);if(value>0)line(out,label,value+unit);}}catch(RuntimeException ignored){}
    }
}
