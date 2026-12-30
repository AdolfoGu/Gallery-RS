package io.galleryrs.app;
public final class WhatsAppMediaNameTest {
    static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}
    public static void main(String[] args){
        WhatsAppMediaName.Evidence a=WhatsAppMediaName.inspect("IMG-20240229-WA0042.jpg","Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/");
        check(a.name&&a.folder&&a.day.toString().equals("2024-02-29")&&a.sequence.equals("0042"),"leap day");
        a=WhatsAppMediaName.inspect("VID-20221225-WA0003.mp4","DCIM/");check(a.name&&!a.folder&&a.day.toString().equals("2022-12-25"),"video");
        a=WhatsAppMediaName.inspect("WhatsApp Image 2025-01-22 at 3.15.00 PM.jpeg","");check(a.name&&a.day.toString().equals("2025-01-22")&&a.sequence.isEmpty(),"export name");
        a=WhatsAppMediaName.inspect("IMG-20230229-WA0001.jpg","WhatsApp Images/");check(a.folder&&!a.name&&a.day==null,"invalid date");
        a=WhatsAppMediaName.inspect("photo.jpg","Android/media/com.whatsapp.w4b/WhatsApp Business/Media/");check(a.folder&&!a.name&&a.day==null,"business path only");
        a=WhatsAppMediaName.inspect("IMG-20221225-WA0001.jpg (copy)","Pictures/NotWhatsApp/");check(!a.name&&!a.folder,"not matching");
        a=WhatsAppMediaName.inspect("VID-20221225-WA0003 (1).mp4","");check(a.name,"duplicate suffix");
        System.out.println("WhatsAppMediaNameTest OK");
    }
}
