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
    static boolean largeText(Context c){return AccessibleLayout.largeText(c.getResources().getConfiguration().fontScale);}
    static boolean touchExploration(Context c){android.view.accessibility.AccessibilityManager m=c.getSystemService(android.view.accessibility.AccessibilityManager.class);return m!=null&&m.isEnabled()&&m.isTouchExplorationEnabled();}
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
    /** Visible keyboard/D-pad focus, separate from selection and pressed feedback. */
    static RippleDrawable controlRipple(Context c,int color,int radius,int stroke,int focus,int tint){
        android.graphics.drawable.StateListDrawable content=new android.graphics.drawable.StateListDrawable();
        GradientDrawable focused=shape(c,color,radius,0);
        focused.setStroke(dp(c,2),focus);
        content.addState(new int[]{android.R.attr.state_focused},focused);
        content.addState(new int[0],shape(c,color,radius,stroke));
        return new RippleDrawable(ColorStateList.valueOf(tint),content,shape(c,Color.WHITE,radius,0));
    }
    static ImageButton icon(Context c,int resource,String description,Runnable action,int foreground,int ripple){
        ImageButton b=new ImageButton(c);b.setImageResource(resource);b.setColorFilter(foreground);
        b.setBackground(controlRipple(c,Color.TRANSPARENT,LumenPalette.ICON_RADIUS,0,foreground,ripple));
        b.setPadding(dp(c,12),dp(c,12),dp(c,12),dp(c,12));
        b.setMinimumWidth(dp(c,LumenPalette.TOUCH));b.setMinimumHeight(dp(c,LumenPalette.TOUCH));
        b.setContentDescription(description);b.setTooltipText(description);b.setFocusable(true);b.setOnClickListener(v->action.run());return b;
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
        button.setAccessibilityDelegate(new android.view.View.AccessibilityDelegate(){@Override public void onInitializeAccessibilityNodeInfo(android.view.View host,android.view.accessibility.AccessibilityNodeInfo info){super.onInitializeAccessibilityNodeInfo(host,info);info.setClassName(android.widget.Button.class.getName());info.setSelected(host.isSelected());}});
        button.setOnClickListener(v->action.run());
        button.setSelected(active);
        button.setTextColor(active?p.accent:p.foreground);
        button.setTypeface(Typeface.create(active?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        button.setBackground(new android.graphics.drawable.InsetDrawable(
                controlRipple(c,active?p.selected:p.surface,22,active?p.accent:p.controlOutline,p.accent,p.ripple),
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
        t.setMaxLines(AccessibleLayout.headingLines(c.getResources().getConfiguration().fontScale));t.setEllipsize(TextUtils.TruncateAt.END);t.setPaddingRelative(dp(c,4),0,0,0);t.setAccessibilityHeading(true);
        t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;
    }
    static void search(EditText field,int foreground,int secondary,int surface){
        Context c=field.getContext();field.setSingleLine(true);field.setTextSize(16);field.setTextColor(foreground);
        field.setHintTextColor(secondary);
        LumenPalette p=palette(c);field.setBackground(controlRipple(c,surface,LumenPalette.FIELD_RADIUS,p.controlOutline,p.accent,p.ripple));
        field.setPadding(dp(c,14),0,dp(c,14),0);field.setMinHeight(dp(c,LumenPalette.TOUCH));
    }
    static TextView navTab(Context c,String label,int icon,Runnable action,LumenPalette p){
        TextView t=new TextView(c);t.setText(label);t.setTextSize(13);t.setGravity(Gravity.CENTER);
        t.setPaddingRelative(dp(c,4),dp(c,6),dp(c,4),dp(c,6));t.setMinHeight(dp(c,LumenPalette.BAR));t.setMaxLines(AccessibleLayout.tabLines(c.getResources().getConfiguration().fontScale));
        Drawable d=c.getDrawable(icon).mutate();d.setBounds(0,0,dp(c,LumenPalette.NAV_ICON),dp(c,LumenPalette.NAV_ICON));
        t.setCompoundDrawables(null,d,null,null);t.setCompoundDrawablePadding(dp(c,4));
        t.setClickable(true);t.setFocusable(true);t.setAccessibilityDelegate(new android.view.View.AccessibilityDelegate(){@Override public void onInitializeAccessibilityNodeInfo(android.view.View host,android.view.accessibility.AccessibilityNodeInfo info){super.onInitializeAccessibilityNodeInfo(host,info);info.setClassName(android.widget.Button.class.getName());info.setSelected(host.isSelected());}});t.setOnClickListener(v->action.run());selectTab(t,false,p);return t;
    }
    static void selectTab(TextView t,boolean active,LumenPalette p){
        int color=active?p.accent:p.secondary;t.setTextColor(color);t.setSelected(active);
        t.setTypeface(Typeface.create(active?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        t.setBackground(controlRipple(t.getContext(),active?p.selected:Color.TRANSPARENT,LumenPalette.FIELD_RADIUS,active?p.accent:0,p.accent,p.ripple));
        for(Drawable d:t.getCompoundDrawables())if(d!=null)d.setTint(color);
    }
}
