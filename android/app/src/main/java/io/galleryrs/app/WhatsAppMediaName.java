package io.galleryrs.app;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Evidence from the current filename/path only; never a capture or message timestamp. */
final class WhatsAppMediaName {
    private static final Pattern ANDROID=Pattern.compile("^(IMG|VID)-(\\d{8})-WA(\\d{4,})(?:[ _-]\\d+| ?\\(\\d+\\))?\\.[a-z0-9]{2,8}$",Pattern.CASE_INSENSITIVE);
    private static final Pattern EXPORT=Pattern.compile("^WhatsApp (Image|Video) (\\d{4}-\\d{2}-\\d{2})(?: at .{1,35})?(?: ?\\(\\d+\\))?\\.[a-z0-9]{2,8}$",Pattern.CASE_INSENSITIVE);
    static final class Evidence {
        final LocalDate day;final String sequence;final boolean folder,name;
        Evidence(LocalDate day,String sequence,boolean folder,boolean name){this.day=day;this.sequence=sequence;this.folder=folder;this.name=name;}
    }
    static Evidence inspect(String filename,String relativePath){
        String path=relativePath==null?"":relativePath.toLowerCase(Locale.ROOT).replace('\\','/');
        boolean folder=false;
        for(String part:path.split("/"))if(part.equals("whatsapp")||part.equals("whatsapp business")||part.equals("com.whatsapp")||part.equals("com.whatsapp.w4b")||part.equals("whatsapp images")||part.equals("whatsapp video")||part.equals("whatsapp business images")||part.equals("whatsapp business video"))folder=true;
        String name=filename==null?"":filename;
        if(name.length()>512)return new Evidence(null,"",folder,false);
        Matcher a=ANDROID.matcher(name),b=EXPORT.matcher(name);
        try{
            if(a.matches())return new Evidence(LocalDate.parse(a.group(2),DateTimeFormatter.BASIC_ISO_DATE),a.group(3),folder,true);
            if(b.matches())return new Evidence(LocalDate.parse(b.group(2),DateTimeFormatter.ISO_LOCAL_DATE),"",folder,true);
        }catch(DateTimeParseException ignored){}
        return new Evidence(null,"",folder,false);
    }
    private WhatsAppMediaName(){}
}
