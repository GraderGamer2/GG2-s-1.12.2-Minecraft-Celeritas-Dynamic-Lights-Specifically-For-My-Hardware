package toni.sodiumdynamiclights;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;
public final class LightIndexTest {
    static void equal(double a,double b) {
        if(Double.doubleToLongBits(a)!=Double.doubleToLongBits(b)) throw new AssertionError(a+" != "+b);
    }
    static double reference(double[][] lights,int x,int y,int z) {
        double result=0;
        for(double[] s:lights) if(s[3]>0) {
            double dx=x+0.5-s[0],dy=y+0.5-s[1],dz=z+0.5-s[2];
            double d=dx*dx+dy*dy+dz*dz;
            if(d<=7.75*7.75){double v=(1-Math.sqrt(d)/7.75)*s[3];if(v>result)result=v;}
        }
        return Math.min(15,result);
    }
    public static void main(String[] args)throws Exception{
        if(args.length>0 && args[0].equals("--vector") && !VectorBridge.available()) throw new AssertionError("vector resource unavailable");
        if(args.length>0 && args[0].equals("--fallback") && VectorBridge.available()) throw new AssertionError("unexpected vector resource");
        Random r=new Random(7735);
        for(int n:new int[]{0,1,2,8,32,128,512})for(int trial=0;trial<20;trial++){
            LightIndex.Builder b=new LightIndex.Builder(n);double[][] data=new double[n][4];
            for(int i=0;i<n;i++){
                double scale=trial%2==0?32:2048;
                double x=r.nextDouble()*scale-scale/2,y=r.nextDouble()*scale-scale/2,z=r.nextDouble()*scale-scale/2;
                int l=r.nextInt(22)-2;
                if(i==0&&trial==1)x=Double.NaN;
                if(i==1&&trial==2)y=1e20;
                data[i]=new double[]{x,y,z,l};b.add(x,y,z,l);
            }
            LightIndex idx=b.build();
            for(int q=0;q<200;q++){
                int x=r.nextInt(128)-64,y=r.nextInt(128)-64,z=r.nextInt(128)-64;
                if(n>0&&q%2==0){double[] s=data[r.nextInt(n)];x=(int)s[0];y=(int)s[1];z=(int)s[2];}
                double expected=reference(data,x,y,z);equal(expected,idx.linear(x,y,z));equal(expected,idx.query(x,y,z));
            }
        }
        LightIndex.Builder boundary=new LightIndex.Builder(8);
        for(int i=0;i<8;i++)boundary.add(-16.5,0.5,0.5,14);
        LightIndex idx=boundary.build();for(int x=-32;x<0;x++)equal(idx.linear(x,0,0),idx.query(x,0,0));
        AtomicReference<LightIndex> ref=new AtomicReference<>(idx);
        AtomicReference<Throwable> failure=new AtomicReference<>();
        Thread[] readers=new Thread[4];
        for(int i=0;i<readers.length;i++) {
            readers[i]=Thread.ofPlatform().start(()->{try{for(int j=0;j<20000;j++){LightIndex s=ref.get();equal(s.linear(-17,0,0),s.query(-17,0,0));}}catch(Throwable t){failure.set(t);}});
        }
        for(int j=0;j<1000;j++){LightIndex.Builder b=new LightIndex.Builder(8);for(int i=0;i<8;i++)b.add(-16.5,0.5,0.5,j%15);ref.set(b.build());}
        for(Thread t:readers)t.join();if(failure.get()!=null)throw new AssertionError(failure.get());
        for(int n:new int[]{128,129,131,512,513}) {
            LightIndex.Builder dense=new LightIndex.Builder(n);
            LightIndex.Builder flat=new LightIndex.Builder(n+1);
            double[][] data=new double[n+1][4];
            for(int i=0;i<n;i++){
                double x=r.nextDouble()*4-2,y=r.nextDouble()*4-2,z=r.nextDouble()*4-2;
                int l=1+r.nextInt(14);
                dense.add(x,y,z,l);flat.add(x,y,z,l);data[i]=new double[]{x,y,z,l};
            }
            flat.add(1e30,1e30,1e30,14);data[n]=new double[]{1e30,1e30,1e30,14};
            LightIndex grid=dense.build(),fallback=flat.build();
            for(int x=-9;x<=9;x++)for(int y=-9;y<=9;y++) {
                double expected=reference(data,x,y,0);
                equal(expected,grid.queryScalar(x,y,0));equal(expected,grid.query(x,y,0));
                equal(expected,fallback.query(x,y,0));
            }
        }
        System.out.println("LightIndex exact reference, optional vector/fallback and concurrent immutable publication passed");
    }
}
