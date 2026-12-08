package toni.sodiumdynamiclights;

import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;

/** Immutable, bounded section index. No world or entity references in samples. */
public final class LightIndex {
    static final double RADIUS = 7.75, RADIUS_SQUARED = RADIUS * RADIUS;
    private final double[] x, y, z;
    private final int[] light;
    private final long[] keys;
    private final int[][] candidates;

    private LightIndex(double[] x, double[] y, double[] z, int[] light, long[] keys, int[][] candidates) {
        this.x=x; this.y=y; this.z=z; this.light=light; this.keys=keys; this.candidates=candidates;
    }
    public static double max(int x, int y, int z, double sx, double sy, double sz, int light, double current) {
        if (light <= current) return current;
        double dx=(x+0.5)-sx, dy=(y+0.5)-sy, dz=(z+0.5)-sz;
        double squared=dx*dx+dy*dy+dz*dz;
        if (squared <= RADIUS_SQUARED) {
            double value=(1.0-Math.sqrt(squared)/RADIUS)*light;
            if (value>current) return value;
        }
        return current;
    }
    private static boolean fits(int x,int y,int z) {
        return x>=-33554432 && x<=33554431 && z>=-33554432 && z<=33554431 && y>=-2048 && y<=2047;
    }
    private static long key(int x,int y,int z) {
        return (((long)x&0x3FFFFFF)<<38)|(((long)y&0xFFF)<<26)|((long)z&0x3FFFFFF);
    }
    public double query(int bx,int by,int bz) {
        return query0(bx,by,bz,true);
    }
    public double queryScalar(int bx,int by,int bz) {
        return query0(bx,by,bz,false);
    }
    private double query0(int bx,int by,int bz,boolean vector) {
        int sx=bx>>4,sy=by>>4,sz=bz>>4;
        int[] ids=null;
        if(keys!=null && fits(sx,sy,sz)){
            int slot=Arrays.binarySearch(keys,key(sx,sy,sz));
            if(slot<0)return 0;
            ids=candidates[slot];
        }
        if(vector){
            double value=VectorBridge.tryQuery(bx,by,bz,x,y,z,light,ids);
            if(!Double.isNaN(value))return value;
        }
        if(ids==null)return linear(bx,by,bz);
        double result=0;
        for(int i:ids) {
            result=max(bx,by,bz,x[i],y[i],z[i],light[i],result);
            if(result>=15)return 15;
        }
        return result;
    }
    public double linear(int bx,int by,int bz) {
        double result=0;
        for(int i=0;i<light.length;i++){
            result=max(bx,by,bz,x[i],y[i],z[i],light[i],result);
            if(result>=15)return 15;
        }
        return result;
    }
    public static final class Builder {
        private final double[] x,y,z;
        private final int[] light;
        private int count;
        public Builder(int capacity) {
            x=new double[capacity]; y=new double[capacity]; z=new double[capacity]; light=new int[capacity];
        }
        public void add(double sx,double sy,double sz,int luminance){
            // Non-finite coordinates never produce a positive legacy sample.
            if(luminance<=0 || !Double.isFinite(sx)||!Double.isFinite(sy)||!Double.isFinite(sz))return;
            x[count]=sx;y[count]=sy;z[count]=sz;light[count++]=luminance;
        }
        public LightIndex build(){
            long[] keys=null;int[][] values=null;
            // Small or very large scenes use the bounded flat representation.
            if(count>=8 && count<=16384){
                TreeMap<Long,Ints> map=new TreeMap<>();
                boolean valid=true;
                for(int i=0;i<count;i++){
                    double ax=Math.floor((x[i]-RADIUS)/16), bx=Math.floor((x[i]+RADIUS)/16);
                    double ay=Math.floor((y[i]-RADIUS)/16), by=Math.floor((y[i]+RADIUS)/16);
                    double az=Math.floor((z[i]-RADIUS)/16), bz=Math.floor((z[i]+RADIUS)/16);
                    if(ax<-33554432||bx>33554431||az<-33554432||bz>33554431||ay<-2048||by>2047){valid=false;break;}
                    for(int a=(int)ax;a<=(int)bx;a++)for(int b=(int)ay;b<=(int)by;b++)for(int c=(int)az;c<=(int)bz;c++)
                        map.computeIfAbsent(key(a,b,c),k->new Ints()).add(i);
                }
                if(valid){
                    keys=new long[map.size()];values=new int[map.size()][];int j=0;
                    for(Map.Entry<Long,Ints> e:map.entrySet()){keys[j]=e.getKey();values[j++]=e.getValue().finish();}
                }
            }
            return new LightIndex(Arrays.copyOf(x,count),Arrays.copyOf(y,count),Arrays.copyOf(z,count),
                Arrays.copyOf(light,count),keys,values);
        }
    }
    private static final class Ints {
        int[] data=new int[4];int size;
        void add(int i){if(size==data.length)data=Arrays.copyOf(data,size*2);data[size++]=i;}
        int[] finish(){return Arrays.copyOf(data,size);}
    }
}
