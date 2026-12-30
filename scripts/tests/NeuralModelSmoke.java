import ai.onnxruntime.*;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;

/** Runs the pinned trained model on the local Docker CPU; not an Android performance/quality benchmark. */
public final class NeuralModelSmoke {
    public static void main(String[] args)throws Exception{
        int w=19,h=17,area=w*h,ow=w*4,oh=h*4,plane=ow*oh;
        float[] input=new float[area*3];
        for(int c=0;c<3;c++)for(int y=0;y<h;y++)for(int x=0;x<w;x++)
            input[c*area+y*w+x]=((x/3+y/3+c)%2==0?.2f:.8f);
        OrtEnvironment env=OrtEnvironment.getEnvironment();
        try(OrtSession.SessionOptions options=new OrtSession.SessionOptions()){
            options.setIntraOpNumThreads(2);options.setInterOpNumThreads(1);
            try(OrtSession session=env.createSession(Files.readAllBytes(Path.of(args[0])),options);
                OnnxTensor t=OnnxTensor.createTensor(env,FloatBuffer.wrap(input),new long[]{1,3,h,w});
                OrtSession.Result result=session.run(Collections.singletonMap("input",t))){
                OnnxTensor out=(OnnxTensor)result.get(0);
                if(!Arrays.equals(out.getInfo().getShape(),new long[]{1,3,oh,ow}))throw new AssertionError("Unexpected neural shape");
                FloatBuffer b=out.getFloatBuffer();
                if(b==null||b.remaining()!=plane*3)throw new AssertionError("Unexpected neural tensor size");
                double difference=0;
                for(int c=0;c<3;c++)for(int y=0;y<oh;y++)for(int x=0;x<ow;x++){
                    float v=b.get(c*plane+y*ow+x);
                    if(!Float.isFinite(v))throw new AssertionError("Nonfinite model output");
                    difference+=Math.abs(v-input[c*area+(y/4)*w+x/4]);
                }
                if(difference/(plane*3)<1e-5)throw new AssertionError("Model is indistinguishable from nearest-neighbor on fixture");
                System.out.println("Neural model smoke passed: "+w+"x"+h+" -> "+ow+"x"+oh+"; mean difference vs nearest="+difference/(plane*3));
            }
        }
    }
}
