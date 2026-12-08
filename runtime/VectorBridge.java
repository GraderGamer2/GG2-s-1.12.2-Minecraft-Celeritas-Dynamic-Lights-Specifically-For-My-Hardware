package toni.sodiumdynamiclights;
import java.io.InputStream;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

final class VectorBridge {
    private static final boolean ENABLED=Boolean.getBoolean("gg2.dynamiclights.vectorQueries");
    private static final int MIN_CANDIDATES=Math.clamp(Integer.getInteger("gg2.dynamiclights.vectorMinCandidates",128),32,4096);
    private static final boolean ADAPTIVE=Boolean.parseBoolean(System.getProperty("gg2.dynamiclights.adaptiveVector","true"));
    private static final String NAME="toni.sodiumdynamiclights.VectorLightKernel";
    private VectorBridge(){}
    private static final class Holder { static volatile MethodHandle handle=load(); }
    private static final class Loader extends ClassLoader {
        Loader(ClassLoader parent){super(parent);}
        Class<?> define(byte[] bytes){return defineClass(NAME,bytes,0,bytes.length);}
    }
    private static MethodHandle load(){
        try(InputStream in=VectorBridge.class.getResourceAsStream("gg2-vector-kernel.bin")){
            if(in==null)return null;
            byte[] bytes=in.readNBytes(65537);
            if(bytes.length>65536)return null;
            Loader loader=new Loader(VectorBridge.class.getClassLoader());
            Class<?> kernel=loader.define(bytes);
            Class.forName(NAME,true,loader);
            return MethodHandles.publicLookup().findStatic(kernel,"query",
                MethodType.methodType(double.class,int.class,int.class,int.class,double[].class,double[].class,double[].class,int[].class,int[].class));
        }catch(java.io.IOException|ReflectiveOperationException|LinkageError|SecurityException unavailable){return null;}
    }
    static boolean available(){return ENABLED && Holder.handle!=null;}
    static double tryQuery(int bx,int by,int bz,double[] x,double[] y,double[] z,int[] light,int[] ids){
        int count=ids==null?light.length:ids.length;
        if(!ENABLED || count<MIN_CANDIDATES)return Double.NaN;
        // Conservative opt-in workload heuristic, no timers or profiling.
        if(ADAPTIVE && ids!=null && count<Math.min(4096,MIN_CANDIDATES*2)){
            int contiguous=0;
            for(int i=1;i<Math.min(count,16);i++)if(ids[i]==ids[i-1]+1)contiguous++;
            if(contiguous<12)return Double.NaN;
        }
        MethodHandle h=Holder.handle;
        if(h==null)return Double.NaN;
        try{return (double)h.invokeExact(bx,by,bz,x,y,z,light,ids);}
        catch(LinkageError unavailable){Holder.handle=null;return Double.NaN;}
        catch(RuntimeException|Error failure){throw failure;}
        catch(Throwable impossible){throw new AssertionError(impossible);}
    }
}
