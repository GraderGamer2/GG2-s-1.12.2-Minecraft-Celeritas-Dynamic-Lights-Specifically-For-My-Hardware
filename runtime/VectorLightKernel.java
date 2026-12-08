package toni.sodiumdynamiclights;
import jdk.incubator.vector.DoubleVector;
import jdk.incubator.vector.VectorSpecies;

/** Separately packaged Java25 kernel. Scalar sqrt and ordered max preserve the original result. */
public final class VectorLightKernel {
    private static final VectorSpecies<Double> S=DoubleVector.SPECIES_256;
    private static final double R=7.75,R2=R*R;
    private static final boolean PRUNE=Boolean.parseBoolean(System.getProperty("gg2.dynamiclights.vectorPrune","true"));
    private VectorLightKernel(){}
    private static DoubleVector load(double[] v,int[] ids,int offset,int contiguous){
        return contiguous>=0?DoubleVector.fromArray(S,v,contiguous):DoubleVector.fromArray(S,v,0,ids,offset);
    }
    private static int contiguousStart(int[] ids,int offset){
        if(ids==null)return offset;
        int first=ids[offset];
        for(int lane=1;lane<S.length();lane++)if(ids[offset+lane]!=first+lane)return -1;
        return first;
    }
    public static double query(int bx,int by,int bz,double[] x,double[] y,double[] z,int[] light,int[] ids){
        int n=ids==null?light.length:ids.length;
        double best=0;
        DoubleVector px=DoubleVector.broadcast(S,bx+0.5),py=DoubleVector.broadcast(S,by+0.5),pz=DoubleVector.broadcast(S,bz+0.5);
        int i=0;
        for(;i<S.loopBound(n);i+=S.length()){
            if(PRUNE){
                boolean any=false;
                for(int lane=0;lane<S.length();lane++)if(light[ids==null?i+lane:ids[i+lane]]>best){any=true;break;}
                if(!any)continue;
            }
            int contiguous=contiguousStart(ids,i);
            DoubleVector dx=px.sub(load(x,ids,i,contiguous)),dy=py.sub(load(y,ids,i,contiguous)),dz=pz.sub(load(z,ids,i,contiguous));
            DoubleVector d=dx.mul(dx).add(dy.mul(dy)).add(dz.mul(dz));
            for(int lane=0;lane<S.length();lane++){
                int j=ids==null?i+lane:ids[i+lane];
                int l=light[j];
                if(l<=best)continue;
                double distance=d.lane(lane);
                if(distance<=R2){
                    double v=(1.0-Math.sqrt(distance)/R)*l;
                    if(v>best)best=v;
                    if(best>=15)return 15;
                }
            }
        }
        for(;i<n;i++){
            int j=ids==null?i:ids[i],l=light[j];
            if(l<=best)continue;
            double dx=bx+0.5-x[j],dy=by+0.5-y[j],dz=bz+0.5-z[j];
            double distance=dx*dx+dy*dy+dz*dz;
            if(distance<=R2){double v=(1.0-Math.sqrt(distance)/R)*l;if(v>best)best=v;if(best>=15)return 15;}
        }
        return best;
    }
}
