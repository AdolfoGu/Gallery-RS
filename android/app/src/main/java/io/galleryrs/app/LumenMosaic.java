package io.galleryrs.app;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import java.util.function.Function;

/** Shared layout rules for public and authenticated private timelines. No storage or media access. */
final class LumenMosaic {
    static final class Row {
        final String label; final int start,count,columns; final boolean mosaic,hero;
        Row(String label,int start,int count,int columns,boolean mosaic,boolean hero){
            this.label=label;this.start=start;this.count=count;this.columns=columns;this.mosaic=mosaic;this.hero=hero;
        }
    }
    static List<Row> build(int total,int density,boolean landscape,boolean grouped,boolean hero,
                           IntFunction<String> month,Function<String,String> label,IntPredicate image){
        ArrayList<Row> rows=new ArrayList<>();
        int columns=Math.min(8,density+(landscape?2:0));
        for(int start=0;start<total;){
            String key=month.apply(start);int end=start+1;
            if(grouped){while(end<total&&key.equals(month.apply(end)))end++;}
            else end=total;
            int cursor=start;
            if(start==0&&hero&&end-start>=columns+1&&image.test(start)){
                rows.add(new Row(null,cursor++,1,columns,false,true));
            }
            if(grouped)rows.add(new Row(label.apply(key),cursor,0,columns,false,false));
            int block=1+2*(columns-2);
            if(columns>=3&&density<=5&&end-cursor>=block+columns){
                rows.add(new Row(null,cursor,block,columns,true,false));cursor+=block;
            }
            while(cursor<end){
                int remaining=end-cursor;
                boolean varied=columns>=3&&density<=5&&remaining>=block+columns&&((cursor-start)/columns)%4==2;
                int count=varied?block:Math.min(columns,remaining);
                rows.add(new Row(null,cursor,count,columns,varied,false));cursor+=count;
            }
            start=end;
        }
        return rows;
    }
    static int[] bounds(Row row,int i,int width,int gap,int maxHero){
        if(row.hero)return new int[]{0,0,width,Math.min(maxHero,Math.round(width*0.52f))};
        int unit=Math.round((width+gap)/(float)row.columns),x,y,span;
        if(row.mosaic&&i==0){x=0;y=0;span=2;}
        else if(row.mosaic){int n=i-1;x=2+n%(row.columns-2);y=n/(row.columns-2);span=1;}
        else{x=i;y=0;span=1;}
        return new int[]{Math.round(x*(width+gap)/(float)row.columns),y*unit,
            Math.round((x+span)*(width+gap)/(float)row.columns)-gap,(y+span)*unit-gap};
    }
}
