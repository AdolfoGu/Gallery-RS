package io.galleryrs.app;

/** Composed global color matrix in sRGB component space. No pixel buffers or Android dependency. */
final class PhotoColor {
    static final int EXPOSURE=0,BRIGHTNESS=1,CONTRAST=2,SATURATION=3,WARMTH=4,TINT=5,FADE=6;
    static final int COUNT=7,PRESETS=9;
    private static final int[][] STYLES={
        {0,0,0,0,0,0,0}, // Original
        {5,2,14,28,5,0,0}, // Vivid
        {-5,0,30,-24,-10,4,4}, // Cinema
        {3,3,5,8,30,0,0}, // Warm
        {0,0,12,-8,-30,3,0}, // Cool
        {0,0,22,-100,0,0,0}, // Mono
        {0,2,-10,-32,23,8,28}, // Vintage
        {4,1,-8,-6,8,0,16}, // Soft
        {0,0,12,-5,10,4,6} // Portrait
    };
    private int preset=0,strength=100;
    private final int[] manual=new int[COUNT];
    int preset(){return preset;}
    int strength(){return strength;}
    int value(int index){return manual[index];}
    void preset(int value){if(value<0||value>=PRESETS)throw new IllegalArgumentException("Preset");preset=value;}
    void strength(int value){strength=Math.max(0,Math.min(100,value));}
    void set(int index,int value){manual[index]=Math.max(index==FADE?0:-100,Math.min(100,value));}
    void resetManual(){java.util.Arrays.fill(manual,0);}
    void reset(){preset=0;strength=100;resetManual();}
    boolean identity(){if(preset!=0&&strength!=0)return false;for(int v:manual)if(v!=0)return false;return true;}
    private float valueCombined(int index){return Math.max(index==FADE?0:-100,Math.min(100,manual[index]+STYLES[preset][index]*strength/100f))/100f;}
    float[] matrix(){
        double gain=Math.pow(2,valueCombined(EXPOSURE)*1.5);
        double contrast=Math.pow(2,valueCombined(CONTRAST));
        double saturation=1+valueCombined(SATURATION);
        double fade=valueCombined(FADE)*0.28;
        double brightness=valueCombined(BRIGHTNESS)*64;
        double warmth=valueCombined(WARMTH)*28,tint=valueCombined(TINT)*22;
        double scale=gain*contrast*(1-fade);
        double bias=(128*(1-contrast)+brightness)*(1-fade)+fade*128;
        double[] luma={0.2126,0.7152,0.0722};
        double[] offsets={warmth+tint*0.5,-tint,-warmth+tint*0.5};
        float[] result=new float[20];
        for(int row=0;row<3;row++){
            for(int col=0;col<3;col++)result[row*5+col]=(float)(scale*((1-saturation)*luma[col]+(row==col?saturation:0)));
            result[row*5+4]=(float)(bias+offsets[row]*(1-fade));
        }
        result[18]=1f;return result;
    }
}
