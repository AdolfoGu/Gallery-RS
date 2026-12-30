package io.galleryrs.app;

/** Pure Java global tone and detail parameters, with immutable render snapshots. */
final class PhotoAdvanced {
    static final int HIGHLIGHTS=0,SHADOWS=1,WHITES=2,BLACKS=3,SHARP=4,TEXTURE=5,CLARITY=6,VIGNETTE=7,NOISE=8,COUNT=9;
    private final int[] values=new int[COUNT];
    private final int[][] curves=new int[4][5];
    PhotoAdvanced(){reset();}
    void reset(){java.util.Arrays.fill(values,0);for(int c=0;c<4;c++)resetCurve(c);}
    void resetCurve(int c){for(int i=0;i<5;i++)curves[c][i]=i*255/4;}
    int value(int i){return values[i];}
    void set(int i,int n){values[i]=Math.max(i==SHARP||i==NOISE?0:-100,Math.min(100,n));}
    int point(int c,int i){return curves[c][i];}
    void point(int c,int i,int n){curves[c][i]=clamp(n);}
    Snapshot snapshot(){return new Snapshot(values,curves);}
    static final class Snapshot {
        final int[] v;final int[][] lut=new int[4][256];
        final boolean tonal,spatial,active;
        Snapshot(int[] values,int[][] curves){
            v=values.clone();boolean t=false;
            for(int i=0;i<4;i++)t|=v[i]!=0;
            for(int c=0;c<4;c++){
                for(int i=0;i<5;i++)t|=curves[c][i]!=i*255/4;
                for(int x=0;x<256;x++){
                    int j=0;while(j<3&&x>(j+1)*255/4)j++;
                    int l=j*255/4,r=(j+1)*255/4;
                    lut[c][x]=clamp(Math.round(curves[c][j]+(curves[c][j+1]-curves[c][j])*(x-l)/(float)(r-l)));
                }
            }
            tonal=t;spatial=v[SHARP]!=0||v[TEXTURE]!=0||v[CLARITY]!=0||v[NOISE]!=0;active=tonal||spatial||v[VIGNETTE]!=0;
        }
    }
    static int clamp(int n){return Math.max(0,Math.min(255,n));}
    static int lum(int p){return (54*((p>>>16)&255)+183*((p>>>8)&255)+19*(p&255)+128)>>8;}
    static double smooth(double a,double b,double x){double t=Math.max(0,Math.min(1,(x-a)/(b-a)));return t*t*(3-2*t);}
    static int tone(int p,Snapshot s){
        if(!s.tonal)return p;
        int a=p>>>24;if(a==0)return 0;
        double y=lum(p)/255.0;
        double shift=.26*s.v[SHADOWS]/100*(1-smooth(.12,.65,y))*Math.min(1,y*8)
            +.26*s.v[HIGHLIGHTS]/100*smooth(.35,.88,y)*Math.min(1,(1-y)*8)
            +.23*s.v[BLACKS]/100*(1-smooth(0,.34,y))
            +.23*s.v[WHITES]/100*smooth(.66,1,y);
        int delta=(int)Math.round(shift*255);
        int r=s.lut[1][s.lut[0][clamp(((p>>>16)&255)+delta)]];
        int g=s.lut[2][s.lut[0][clamp(((p>>>8)&255)+delta)]];
        int b=s.lut[3][s.lut[0][clamp((p&255)+delta)]];
        return a<<24|r<<16|g<<8|b;
    }
    static int finish(int p,double near,double medium,double broad,double x,double y,Snapshot s){
        int a=p>>>24;if(a==0)return 0;
        double l=lum(p),res=l-near;
        double delta=-res*s.v[NOISE]/100*.85*Math.max(0,1-Math.abs(res)/48)
            +res*s.v[SHARP]/100*1.35+(l-medium)*s.v[TEXTURE]/100*.75
            +(l-broad)*s.v[CLARITY]/100*.9*(1-Math.abs(2*l/255-1)*.65);
        double shade=smooth(.09,1,(x*x+y*y)/2)*s.v[VIGNETTE]/100;
        double factor=1-Math.max(0,shade)*.75,lift=Math.max(0,-shade)*55;
        int r=clamp((int)Math.round((((p>>>16)&255)+delta)*factor+lift));
        int g=clamp((int)Math.round((((p>>>8)&255)+delta)*factor+lift));
        int b=clamp((int)Math.round(((p&255)+delta)*factor+lift));
        return a<<24|r<<16|g<<8|b;
    }
}
