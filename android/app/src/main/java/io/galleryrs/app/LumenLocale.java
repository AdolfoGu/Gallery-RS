package io.galleryrs.app;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.LocaleList;
import java.util.Locale;

/** Local UI language only. Never mutates process locale, filenames or index identities. */
final class LumenLocale {
    static Context wrap(Context base){
        String preference=base.getSharedPreferences("lumen_ui",Context.MODE_PRIVATE).getString("language","es");
        LocaleList locales=Resources.getSystem().getConfiguration().getLocales();
        String system=locales.isEmpty()?"es":locales.get(0).getLanguage();
        String language=LumenLanguage.resolve(preference,system);
        Locale locale="en".equals(language)?Locale.US:new Locale("es","MX");
        Configuration config=new Configuration(base.getResources().getConfiguration());
        config.setLocales(new LocaleList(locale));
        config.setLayoutDirection(locale);
        return base.createConfigurationContext(config);
    }
    static Locale current(Context context){return context.getResources().getConfiguration().getLocales().get(0);}
}
