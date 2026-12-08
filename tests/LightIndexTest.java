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
        incrementalAndCache(r);
        regionalCache(r);
        membershipChanges(r);
        sharedBucketChurn(r);
        sectionTracking(r);
        System.out.println("LightIndex exact reference, incremental buckets, cache invalidation, section union, vector/fallback and concurrent publication passed");
    }

    static void incrementalAndCache(Random r){
        // Leave capacity for one small incremental update in the sparse fixture.
        int n=127;
        LightIndex.Builder builder=new LightIndex.Builder(n);
        double[][] lights=new double[n][4];
        for(int i=0;i<n;i++)lights[i]=new double[]{i*48+1.25,1.25,1.25,10};
        LightIndex previous=null;
        for(int frame=0;frame<220;frame++){
            builder.reset(n);
            if(frame==1)lights[0][3]=11;
            else if(frame==2)lights[0][0]+=48;
            else if(frame>=4&&frame%3!=0){
                int i=r.nextInt(n);lights[i][0]+=r.nextBoolean()?17:-17;lights[i][1]+=r.nextBoolean()?16:-16;
            }
            for(double[] s:lights)builder.add(s[0],s[1],s[2],(int)s[3]);
            LightIndex next=builder.build(previous);
            if(frame==1&&!next.sharesTopology(previous))throw new AssertionError("luminance rebuilt topology");
            if(frame==2&&!next.sharesBucket(previous,12,0,0))throw new AssertionError("unaffected bucket not shared");
            if(frame==3&&next!=previous)throw new AssertionError("stationary generation changed");
            for(int q=0;q<400;q++){
                double[] s=lights[r.nextInt(n)];int x=(int)s[0]+r.nextInt(21)-10,y=(int)s[1]+r.nextInt(21)-10,z=(int)s[2]+r.nextInt(21)-10;
                double expected=reference(lights,x,y,z);
                equal(expected,next.queryScalar(x,y,z));equal(expected,next.query(x,y,z));
                equal(expected,next.queryCached(x,y,z));equal(expected,next.queryCached(x,y,z));
                if(previous!=null)equal(previous.linear(x,y,z),previous.queryCached(x,y,z));
            }
            previous=next;
        }
        builder.reset(n);for(double[] s:lights)builder.add(s[0],s[1],s[2],0);
        LightIndex empty=builder.build(previous);equal(0,empty.queryCached(1,1,1));
        builder.reset(n);for(double[] s:lights)builder.add(s[0],s[1],s[2],(int)s[3]);
        LightIndex restored=builder.build(empty);equal(restored.linear(1,1,1),restored.queryCached(1,1,1));
    }
    static void sectionTracking(Random r){
        var tracker=new LightIndex.SectionTracker();
        java.util.Set<Long> old=new java.util.HashSet<>();
        for(int step=0;step<20000;step++){
            double x=r.nextInt(160)-80+r.nextDouble(),y=r.nextInt(160)-80+r.nextDouble(),z=r.nextInt(160)-80+r.nextDouble();
            if(step%10==0){x=-16;y=0;z=8;}
            boolean lit=step%7!=0;
            java.util.Set<Long> expected=new java.util.HashSet<>();
            if(lit){
                int a=(int)Math.floor(x/16),b=(int)Math.floor(y/16),c=(int)Math.floor(z/16);
                int dx=x-a*16>=8?1:-1,dy=y-b*16>=8?1:-1,dz=z-c*16>=8?1:-1;
                for(int xx:new int[]{a,a+dx})for(int yy:new int[]{b,b+dy})for(int zz:new int[]{c,c+dz}){
                    long k=(((long)xx&0x3FFFFFF)<<38)|(((long)yy&0xFFF)<<26)|((long)zz&0x3FFFFFF);
                    if(LightIndex.sx(k)!=xx||LightIndex.sy(k)!=yy||LightIndex.sz(k)!=zz)throw new AssertionError("signed coordinate");
                    expected.add(k);
                }
            }
            java.util.Set<Long> union=new java.util.HashSet<>(old);union.addAll(expected);
            tracker.update(x,y,z,lit);
            java.util.Set<Long> current=new java.util.HashSet<>(),dirty=new java.util.HashSet<>();
            for(int i=0;i<tracker.size();i++)current.add(tracker.at(i));
            for(int i=0;i<tracker.dirtyCount();i++)dirty.add(tracker.dirtyAt(i));
            if(!current.equals(expected)||!dirty.equals(union)||dirty.size()!=tracker.dirtyCount())throw new AssertionError("dirty section union");
            old=expected;
        }
    }

    static void regionalCache(Random r){
        int n=127;
        LightIndex.Builder b=new LightIndex.Builder(n);
        double[][] lights=new double[n][4];
        for(int i=0;i<n;i++)lights[i]=new double[]{48*i+1.25,1.25,1.25,12};
        LightIndex prior=null;
        boolean regional=Boolean.parseBoolean(System.getProperty("gg2.dynamiclights.queryCache","true"))
            && Boolean.parseBoolean(System.getProperty("gg2.dynamiclights.regionalCache","true"));
        for(int frame=0;frame<80;frame++){
            b.reset(n);
            if(frame>0){
                int id=frame%8;
                lights[id][3]=1+r.nextInt(14);
                if(frame%3==0)lights[id][0]+=17;
                if(frame%7==0)lights[id][1]-=16;
            }
            for(double[] s:lights)b.add(s[0],s[1],s[2],(int)s[3]);
            LightIndex next=b.build(prior);
            if(prior!=null&&regional&&next.cacheToken(4801,1,1)!=prior.cacheToken(4801,1,1))
                throw new AssertionError("unchanged distant region lost token");
            for(int i=0;i<n;i++){
                int x=(int)lights[i][0],y=(int)lights[i][1],z=(int)lights[i][2];
                if(prior!=null)equal(prior.linear(x,y,z),prior.queryCached(x,y,z));
                equal(reference(lights,x,y,z),next.queryCached(x,y,z));
                equal(next.linear(x,y,z),next.queryCached(x,y,z));
            }
            prior=next;
        }
        // Same coordinates, different independent world/index: no token sharing.
        b.reset(n);for(double[] s:lights)b.add(s[0],s[1],s[2],2);
        LightIndex independent=b.build();
        if(regional&&independent.cacheToken(4801,1,1)==prior.cacheToken(4801,1,1))
            throw new AssertionError("independent generation token");
        equal(independent.linear(4801,1,1),independent.queryCached(4801,1,1));
    }

    static void membershipChanges(Random r){
        LightIndex.Builder builder=new LightIndex.Builder(127);
        double[][] samples=new double[160][4];
        for(int i=0;i<samples.length;i++)samples[i]=new double[]{48*i+1.25,1.25,1.25,1+i%14};
        LightIndex prior=null;
        for(int frame=0;frame<100;frame++){
            int n=frame%2==0?126:127;
            builder.reset(n);
            double[][] data=new double[n][4];
            for(int i=0;i<n;i++){
                int id=frame%5==4?(i+1)%n:i;
                data[i]=samples[id];builder.add(data[i][0],data[i][1],data[i][2],(int)data[i][3]);
            }
            LightIndex next=builder.build(prior);
            if(frame==1&&!next.sharesBucket(prior,12,0,0))throw new AssertionError("append lost unaffected bucket");
            for(int i=0;i<160;i++){
                int x=48*i+1,y=1,z=1;
                equal(reference(data,x,y,z),next.queryCached(x,y,z));
                equal(reference(data,x,y,z),next.queryScalar(x,y,z));
                if(prior!=null)equal(prior.linear(x,y,z),prior.queryCached(x,y,z));
            }
            for(int x:new int[]{Integer.MIN_VALUE,Integer.MAX_VALUE,-33554433,33554432}){
                equal(next.linear(x,1,1),next.queryCached(x,1,1));
            }
            for(int y:new int[]{-2049,2048,Integer.MIN_VALUE,Integer.MAX_VALUE})
                equal(next.linear(1,y,1),next.queryCached(1,y,1));
            prior=next;
        }
    }

    static void sharedBucketChurn(Random r){
        int n=256;
        double[][] lights=new double[n][4];
        for(int i=0;i<n;i++)lights[i]=new double[]{i<64?1.25:48.0*i+1.25,1.25,1.25,1+i%14};
        LightIndex.Builder b=new LightIndex.Builder(n);
        LightIndex prior=null;
        for(int frame=0;frame<80;frame++){
            b.reset(n);
            for(int i=0;i<12;i++)lights[i][0]=(frame%2==0?1.25:17.25);
            for(double[] v:lights)b.add(v[0],v[1],v[2],(int)v[3]);
            LightIndex next=b.build(prior);
            if(prior!=null&&!next.sharesBucket(prior,300,0,0))throw new AssertionError("unchanged bucket copied");
            for(int q=0;q<240;q++){
                int x=r.nextInt(48)-16,y=r.nextInt(16)-8,z=r.nextInt(16)-8;
                equal(reference(lights,x,y,z),next.queryScalar(x,y,z));
                equal(reference(lights,x,y,z),next.queryCached(x,y,z));
                if(prior!=null)equal(prior.linear(x,y,z),prior.queryCached(x,y,z));
            }
            prior=next;
        }
        var tracker=new LightIndex.SectionTracker();
        tracker.update(1,1,1,true);tracker.update(1.25,1.25,1.25,true);
        if(tracker.dirtyCount()!=8)throw new AssertionError("same section coverage");
        for(int i=0;i<8;i++)if(tracker.at(i)!=tracker.dirtyAt(i))throw new AssertionError("same coverage dirty sequence");
    }
}
