package io.galleryrs.app;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

/** Shared native controls. No media, permissions, preferences writes or vault state. */
final class LumenUi {
    static int dp(Context c,float n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
    static LumenPalette palette(Context c){
        String mode=c.getSharedPreferences("lumen_ui",Context.MODE_PRIVATE).getString("theme","dark");
        boolean night=(c.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        return LumenPalette.resolve(mode,night);
    }
    static void applyTheme(Activity a,LumenPalette p){
        a.setTheme(p.light?R.style.LumenLight:p.amoled?R.style.LumenAmoled:R.style.AppTheme);
    }
    static GradientDrawable shape(Context c,int color,int radius,int stroke){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(c,radius));
        if(stroke!=0)d.setStroke(dp(c,1),stroke);return d;
    }
    static RippleDrawable ripple(Context c,int color,int radius,int stroke,int tint){
        return new RippleDrawable(ColorStateList.valueOf(tint),shape(c,color,radius,stroke),shape(c,Color.WHITE,radius,0));
    }
    static ImageButton icon(Context c,int resource,String description,Runnable action,int foreground,int ripple){
        ImageButton b=new ImageButton(c);b.setImageResource(resource);b.setColorFilter(foreground);
        b.setBackground(ripple(c,Color.TRANSPARENT,LumenPalette.ICON_RADIUS,0,ripple));
        b.setPadding(dp(c,12),dp(c,12),dp(c,12),dp(c,12));
        b.setMinimumWidth(dp(c,LumenPalette.TOUCH));b.setMinimumHeight(dp(c,LumenPalette.TOUCH));
        b.setContentDescription(description);b.setFocusable(true);b.setOnClickListener(v->action.run());return b;
    }
    static TextView pill(Context c,String label,Runnable action,LumenPalette p,boolean active){
        TextView button=new TextView(c);
        button.setGravity(Gravity.CENTER);
        button.setMinWidth(dp(c,48));
        button.setMinHeight(dp(c,48));
        button.setPadding(dp(c,13),dp(c,6),dp(c,13),dp(c,6));
        button.setTextSize(14);
        button.setText(label);
        button.setFocusable(true);
        button.setOnClickListener(v->action.run());
        button.setSelected(active);
        button.setTextColor(active?p.accent:p.foreground);
        button.setTypeface(Typeface.create(active?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        button.setBackground(new android.graphics.drawable.InsetDrawable(
                ripple(c,active?p.selected:p.surface,22,active?0:p.outline,p.ripple),
                dp(c,2),dp(c,5),dp(c,2),dp(c,5)));
        return button;
    }
    static void favoriteButton(ImageButton button,boolean selected,boolean enabled){
        button.setImageResource(selected?R.drawable.ic_lumen_favorite_filled:R.drawable.ic_lumen_favorite);
        button.setColorFilter(selected?LumenPalette.MEDIA_ACCENT:Color.WHITE);
        button.setSelected(selected);button.setEnabled(enabled);button.setAlpha(enabled?1f:0.4f);
        String label=button.getContext().getString(selected?R.string.lumen_text_053:R.string.lumen_text_052);
        button.setContentDescription(label);button.setTooltipText(label);
    }
    static TextView heading(Context c,String value,int color){
        TextView t=new TextView(c);t.setText(value);t.setTextSize(22);t.setLetterSpacing(-0.02f);t.setTextColor(color);
        t.setMaxLines(2);t.setEllipsize(TextUtils.TruncateAt.END);t.setPaddingRelative(dp(c,4),0,0,0);t.setAccessibilityHeading(true);
        t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;
    }
    static void search(EditText field,int foreground,int secondary,int surface){
        Context c=field.getContext();field.setSingleLine(true);field.setTextSize(16);field.setTextColor(foreground);
        field.setHintTextColor(secondary);field.setBackground(shape(c,surface,LumenPalette.FIELD_RADIUS,0));
        field.setPadding(dp(c,14),0,dp(c,14),0);field.setMinHeight(dp(c,LumenPalette.TOUCH));
    }
    static TextView navTab(Context c,String label,int icon,Runnable action,LumenPalette p){
        TextView t=new TextView(c);t.setText(label);t.setTextSize(13);t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c,4),dp(c,6),dp(c,4),dp(c,6));t.setMinHeight(dp(c,LumenPalette.BAR));t.setMaxLines(2);
        Drawable d=c.getDrawable(icon).mutate();d.setBounds(0,0,dp(c,LumenPalette.NAV_ICON),dp(c,LumenPalette.NAV_ICON));
        t.setCompoundDrawables(null,d,null,null);t.setCompoundDrawablePadding(dp(c,4));
        t.setClickable(true);t.setFocusable(true);t.setOnClickListener(v->action.run());selectTab(t,false,p);return t;
    }
    static void selectTab(TextView t,boolean active,LumenPalette p){
        int color=active?p.accent:p.secondary;t.setTextColor(color);t.setSelected(active);
        t.setTypeface(Typeface.create(active?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        t.setBackground(ripple(t.getContext(),active?p.selected:Color.TRANSPARENT,LumenPalette.FIELD_RADIUS,0,p.ripple));
        for(Drawable d:t.getCompoundDrawables())if(d!=null)d.setTint(color);
    }
}
