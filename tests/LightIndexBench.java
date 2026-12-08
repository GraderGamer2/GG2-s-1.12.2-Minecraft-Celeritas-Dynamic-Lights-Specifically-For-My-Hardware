package toni.sodiumdynamiclights;
import java.util.Random;
import java.util.Arrays;
/** Offline synthetic comparison, never executed by the mod. */
public final class LightIndexBench{
    private static volatile double sink;
    static double time(LightIndex index,int[][] positions,int mode,int repeat){
        double sum=0;long begin=System.nanoTime();
        for(int i=0;i<repeat;i++)for(int[] p:positions)sum+=switch(mode){
            case 0 -> index.queryScalar(p[0],p[1],p[2]);
            case 1 -> index.queryUncached(p[0],p[1],p[2]);
            default -> index.queryCached(p[0],p[1],p[2]);};
        sink=sum;return (System.nanoTime()-begin)/(double)(repeat*positions.length);
    }
    static double median(double[] a){Arrays.sort(a);return a[a.length/2];}
    public static void main(String[] args){
        if(!VectorBridge.available())throw new IllegalStateException("Java25 vector resource/module required");
        Random r=new Random(7735);
        boolean vector=true,cache=true;
        for(int n:new int[]{8,32,128,512})for(boolean repeated:new boolean[]{false,true}){
            LightIndex.Builder b=new LightIndex.Builder(n);
            for(int i=0;i<n;i++)b.add(r.nextDouble()*10-5,r.nextDouble()*10-5,r.nextDouble()*10-5,1+r.nextInt(14));
            LightIndex index=b.build();
            int[][] positions=new int[1024][3];
            for(int i=0;i<positions.length;i++){
                if(repeated&&i>=64)positions[i]=positions[i%64];
                else for(int axis=0;axis<3;axis++)positions[i][axis]=r.nextInt(24)-12;
            }
            for(int i=0;i<3;i++)for(int m=0;m<3;m++)time(index,positions,m,16);
            double[][] results=new double[3][7];
            for(int k=0;k<7;k++)for(int j=0;j<3;j++){int m=(j+k)%3;results[m][k]=time(index,positions,m,24);}
            double a=median(results[0]),v=median(results[1]),c=median(results[2]);
            System.out.printf(java.util.Locale.ROOT,"n=%d repeated=%s scalar=%.2f vector=%.2f cached=%.2f ns/query%n",n,repeated,a,v,c);
            if(n>=128&&a/v<1.10)vector=false;
            if(repeated&&v/c<1.10||!repeated&&c/v>1.05)cache=false;
        }
        System.out.println("Synthetic candidate only: vector="+vector+", cache="+cache+". Compare real game frame times before enabling.");
    }
}
