package io.galleryrs.app;

import android.content.Context;
import android.content.res.Configuration;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Map;

/** Abstract UI samples only: no public or private media are read. */
final class SettingsPreview extends LinearLayout {
    SettingsPreview(Context context){
        super(context);setOrientation(VERTICAL);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }
    private int dp(int n){return LumenUi.dp(getContext(),n);}
    private String tr(int id){return getContext().getString(id);}
    private TextView label(String text,int sp,int color){
        TextView v=new TextView(getContext());v.setText(text);v.setTextSize(sp);v.setTextColor(color);v.setGravity(Gravity.CENTER);return v;
    }
    private LinearLayout column(){LinearLayout l=new LinearLayout(getContext());l.setOrientation(VERTICAL);return l;}
    private void tileRow(LinearLayout target,int columns,LumenPalette p,boolean featured){
        LinearLayout row=new LinearLayout(getContext());row.setGravity(Gravity.CENTER_VERTICAL);
        if(featured){
            View hero=new View(getContext());hero.setBackground(LumenUi.shape(getContext(),p.selected,8,p.accent));
            LinearLayout.LayoutParams h=new LinearLayout.LayoutParams(0,dp(38),2);h.setMargins(dp(2),dp(2),dp(2),dp(2));row.addView(hero,h);
        }
        for(int i=0;i<columns-(featured?1:0);i++){
            View tile=new View(getContext());tile.setBackground(LumenUi.shape(getContext(),i%2==0?p.selected:p.outline,6,0));
            LinearLayout.LayoutParams layout=new LinearLayout.LayoutParams(0,dp(38),1);layout.setMargins(dp(2),dp(2),dp(2),dp(2));row.addView(tile,layout);
        }
        target.addView(row,new LinearLayout.LayoutParams(-1,-2));
    }
    private void navigation(LinearLayout target,LumenPalette p,boolean side,String start){
        LinearLayout bar=new LinearLayout(getContext());bar.setOrientation(side?VERTICAL:HORIZONTAL);
        String[] labels={tr(R.string.lumen_text_001),tr(R.string.lumen_text_002),tr(R.string.lumen_text_003)};
        for(int i=0;i<labels.length;i++){
            boolean active=LumenCustomization.START[i].equals(start);
            TextView tab=label(labels[i],11,active?p.accent:p.secondary);tab.setPadding(dp(2),dp(5),dp(2),dp(5));
            tab.setBackground(LumenUi.shape(getContext(),active?p.selected:p.surface,7,0));
            LinearLayout.LayoutParams lp=side?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(0,-2,1);
            lp.setMargins(dp(2),dp(2),dp(2),dp(2));bar.addView(tab,lp);
        }
        target.addView(bar,side?new LinearLayout.LayoutParams(dp(82),-2):new LinearLayout.LayoutParams(-1,-2));
    }
    void render(Map<String,Object> draft,int widthDp,boolean landscape,boolean night){
        removeAllViews();
        LumenPalette p=LumenPalette.resolve((String)draft.get("theme"),night);
        setPadding(dp(10),dp(10),dp(10),dp(10));setBackground(LumenUi.shape(getContext(),p.background,16,p.outline));
        addView(label(tr(R.string.lumen_rc6_gallery_sample),13,p.foreground));
        boolean side=LumenCustomization.sideNavigation((String)draft.get("navigation_mode"),widthDp,landscape);
        int density=(Integer)draft.get("timeline_density");
        boolean hero=LumenCustomization.featured((Boolean)draft.get("featured_photo"),widthDp,landscape)&&density<=4;
        String start=(String)draft.get("start_section");
        LinearLayout body=new LinearLayout(getContext());body.setOrientation(side?HORIZONTAL:VERTICAL);
        LinearLayout gallery=column();
        if(side)navigation(body,p,true,start);
        body.addView(gallery,side?new LinearLayout.LayoutParams(0,-2,1):new LinearLayout.LayoutParams(-1,-2));
        tileRow(gallery,density,p,hero);tileRow(gallery,density,p,false);
        if(!side)navigation(body,p,false,start);
        addView(body);
        TextView privateTitle=label(tr(R.string.lumen_rc6_vault_sample),13,p.foreground);privateTitle.setPadding(0,dp(12),0,dp(4));addView(privateTitle);
        tileRow(this,(Integer)draft.get("vault_density"),p,false);
    }
}
