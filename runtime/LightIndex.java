package toni.sodiumdynamiclights;

import java.util.Arrays;

/** Immutable samples, immutable section buckets, bounded thread-local query cache. */
public final class LightIndex {
    static final double RADIUS = 7.75, RADIUS_SQUARED = RADIUS * RADIUS;
    private static final boolean CACHE = Boolean.parseBoolean(System.getProperty("gg2.dynamiclights.queryCache", "true"));
    private static final boolean REGIONAL_CACHE = CACHE && Boolean.parseBoolean(System.getProperty("gg2.dynamiclights.regionalCache", "true"));
    private static final ThreadLocal<SampleCache> CACHES = ThreadLocal.withInitial(SampleCache::new);
    private final double[] x,y,z;
    private final int[] light;
    private final long[] min,max;
    private final Table table;
    // Cache stores this token, never this index or a world reference.
    private final Object generation = new Object();
    private final Object[] bucketTokens;

    private LightIndex(double[] x,double[] y,double[] z,int[] light,long[] min,long[] max,Table table,LightIndex previous) {
        this.x=x;this.y=y;this.z=z;this.light=light;this.min=min;this.max=max;this.table=table;
        if(REGIONAL_CACHE&&table!=null){
            bucketTokens=new Object[table.data.length];
            // Compare each sample once, not once per overlapping bucket.
            boolean[] unchanged=null;
            if(previous!=null&&previous.bucketTokens!=null){
                int common=Math.min(light.length,previous.light.length);
                unchanged=new boolean[common];
                for(int i=0;i<common;i++)unchanged[i]=sameSample(previous,i);
            }
            for(int slot=0;slot<table.data.length;slot++){
                int[] ids=table.data[slot];
                if(ids==null||ids.length==0)continue;
                Object token=null;
                if(unchanged!=null){
                    int oldSlot=table==previous.table?slot:previous.table.slot(table.keys[slot]);
                    int[] oldIds=previous.table.data[oldSlot];
                    if(oldIds!=null&&Arrays.equals(ids,oldIds)){
                        boolean same=true;
                        for(int id:ids){
                            if(id>=unchanged.length||!unchanged[id]){same=false;break;}
                        }
                        if(same)token=previous.bucketTokens[oldSlot];
                    }
                }
                bucketTokens[slot]=token==null?new Object():token;
            }
        }else bucketTokens=null;
    }
    private boolean sameSample(LightIndex other,int i){
        return light[i]==other.light[i]
            && Double.doubleToLongBits(x[i])==Double.doubleToLongBits(other.x[i])
            && Double.doubleToLongBits(y[i])==Double.doubleToLongBits(other.y[i])
            && Double.doubleToLongBits(z[i])==Double.doubleToLongBits(other.z[i]);
    }
    Object cacheToken(int bx,int by,int bz){
        int a=bx>>4,b=by>>4,c=bz>>4;
        if(bucketTokens==null||!fits(a,b,c))return generation;
        return bucketTokens[table.slot(key(a,b,c))];
    }
    public static double max(int x,int y,int z,double sx,double sy,double sz,int light,double current) {
        if(light<=current)return current;
        double dx=(x+0.5)-sx;
        double squared=dx*dx;
        if(squared>RADIUS_SQUARED)return current;
        double dy=(y+0.5)-sy;
        squared+=dy*dy;
        if(squared>RADIUS_SQUARED)return current;
        double dz=(z+0.5)-sz;
        squared+=dz*dz;
        // Same arithmetic order; reject only sums already beyond the radius.
        if(squared<=RADIUS_SQUARED){
            double value=(1.0-Math.sqrt(squared)/RADIUS)*light;
            if(value>current)return value;
        }
        return current;
    }
    static boolean fits(int x,int y,int z){
        return x>=-33554432&&x<=33554431&&z>=-33554432&&z<=33554431&&y>=-2048&&y<=2047;
    }
    static long key(int x,int y,int z){
        return (((long)x&0x3FFFFFF)<<38)|(((long)y&0xFFF)<<26)|((long)z&0x3FFFFFF);
    }
    static int sx(long k){return (int)(k>>38);}
    static int sy(long k){return (int)(k<<26>>52);}
    static int sz(long k){return (int)(k<<38>>38);}
    private static long mix(long k){
        k^=k>>>33;k*=0xff51afd7ed558ccdL;k^=k>>>33;k*=0xc4ceb9fe1a85ec53L;return k^(k>>>33);
    }
    private static boolean inside(long k,long lo,long hi){
        int a=sx(k),b=sy(k),c=sz(k);
        return a>=sx(lo)&&a<=sx(hi)&&b>=sy(lo)&&b<=sy(hi)&&c>=sz(lo)&&c<=sz(hi);
    }
    // Coverage construction uses explicit loops, not per-source captured lambdas.
    public double query(int bx,int by,int bz){
        return CACHE&&light.length>=8?queryCached(bx,by,bz):queryUncached(bx,by,bz);
    }
    public double queryUncached(int bx,int by,int bz){return query0(bx,by,bz,true);}
    public double queryScalar(int bx,int by,int bz){return query0(bx,by,bz,false);}
    double queryCached(int bx,int by,int bz){
        int a=bx>>4,b=by>>4,c=bz>>4;
        int[] ids=null;
        Object token=generation;
        if(table!=null&&fits(a,b,c)){
            int slot=table.slot(key(a,b,c));
            ids=table.data[slot];
            if(ids==null||ids.length==0)return 0;
            if(bucketTokens!=null)token=bucketTokens[slot];
        }
        // Full signed 26/12/26 coordinates; extreme coordinates bypass the
        // cache rather than aliasing a representable block.
        if(!fits(bx,by,bz))return evaluate(bx,by,bz,ids,true);
        long packed=key(bx,by,bz);
        SampleCache cache=CACHES.get();
        int slot=(int)mix(packed)&255;
        if(cache.tokens[slot]==token&&cache.positions[slot]==packed)return cache.values[slot];
        double value=evaluate(bx,by,bz,ids,true);
        cache.positions[slot]=packed;cache.values[slot]=value;cache.tokens[slot]=token;
        return value;
    }
    private static final class SampleCache{
        final Object[] tokens=new Object[256];
        final long[] positions=new long[256];
        final double[] values=new double[256];
    }
    private double query0(int bx,int by,int bz,boolean vector){
        int a=bx>>4,b=by>>4,c=bz>>4;
        int[] ids=null;
        if(table!=null&&fits(a,b,c)){
            ids=table.get(key(a,b,c));
            if(ids==null||ids.length==0)return 0;
        }
        return evaluate(bx,by,bz,ids,vector);
    }
    private double evaluate(int bx,int by,int bz,int[] ids,boolean vector){
        if(vector){
            double value=VectorBridge.tryQuery(bx,by,bz,x,y,z,light,ids);
            if(!Double.isNaN(value))return value;
        }
        if(ids==null)return linear(bx,by,bz);
        double result=0;
        for(int i:ids){
            result=max(bx,by,bz,x[i],y[i],z[i],light[i],result);
            if(result>=15)return 15;
        }
        return result;
    }
    public double linear(int bx,int by,int bz){
        double result=0;
        for(int i=0;i<light.length;i++){
            result=max(bx,by,bz,x[i],y[i],z[i],light[i],result);
            if(result>=15)return 15;
        }
        return result;
    }
    boolean sharesTopology(LightIndex other){return table!=null&&table==other.table;}
    boolean sharesBucket(LightIndex other,int a,int b,int c){
        if(table==null||other.table==null)return false;
        int[] here=table.get(key(a,b,c));
        return here!=null&&here==other.table.get(key(a,b,c));
    }

    public static final class Builder{
        private double[] x,y,z;
        private int[] light;
        private int count;
        public Builder(int capacity){allocate(capacity);}
        private void allocate(int capacity){
            x=new double[capacity];y=new double[capacity];z=new double[capacity];light=new int[capacity];
        }
        public void reset(int capacity){
            if(capacity>light.length){
                // Avoid repeated near-identical allocations during gradual growth.
                int grown=(int)Math.min(Integer.MAX_VALUE-8L,light.length+Math.max(16L,light.length/2L));
                allocate(Math.max(capacity,grown));
            }else if(light.length>16384&&capacity<light.length/2)allocate(capacity);
            count=0;
        }
        public void add(double sx,double sy,double sz,int luminance){
            if(luminance<=0||!Double.isFinite(sx)||!Double.isFinite(sy)||!Double.isFinite(sz))return;
            x[count]=sx;y[count]=sy;z[count]=sz;light[count++]=luminance;
        }
        public LightIndex build(){return build(null);}
        private boolean samePosition(LightIndex previous,int i){
            return Double.doubleToLongBits(x[i])==Double.doubleToLongBits(previous.x[i])
                &&Double.doubleToLongBits(y[i])==Double.doubleToLongBits(previous.y[i])
                &&Double.doubleToLongBits(z[i])==Double.doubleToLongBits(previous.z[i]);
        }
        public LightIndex build(LightIndex previous){
            boolean sameCount=previous!=null&&count==previous.light.length;
            boolean samePositions=sameCount,sameLevels=sameCount;
            if(sameCount){
                for(int i=0;i<count;i++){
                    if(samePositions&&!samePosition(previous,i))samePositions=false;
                    if(sameLevels&&light[i]!=previous.light[i])sameLevels=false;
                    if(!samePositions&&!sameLevels)break;
                }
                if(samePositions&&sameLevels)return previous;
            }
            long[] lo=null,hi=null;Table table=null;
            if(samePositions){
                lo=previous.min;hi=previous.max;table=previous.table;
            }else if(count>=8&&count<=16384){
                lo=new long[count];hi=new long[count];
                boolean canReuseBounds=previous!=null&&previous.table!=null;
                int common=canReuseBounds?Math.min(count,previous.light.length):0;
                for(int i=0;i<count;i++){
                    if(i<common&&samePosition(previous,i)){
                        lo[i]=previous.min[i];hi[i]=previous.max[i];continue;
                    }
                    double ax=Math.floor((x[i]-RADIUS)/16),bx=Math.floor((x[i]+RADIUS)/16);
                    double ay=Math.floor((y[i]-RADIUS)/16),by=Math.floor((y[i]+RADIUS)/16);
                    double az=Math.floor((z[i]-RADIUS)/16),bz=Math.floor((z[i]+RADIUS)/16);
                    if(ax<-33554432||bx>33554431||az<-33554432||bz>33554431||ay<-2048||by>2047){lo=null;hi=null;break;}
                    lo[i]=key((int)ax,(int)ay,(int)az);hi[i]=key((int)bx,(int)by,(int)bz);
                }
                if(lo!=null){
                    int changed=count;
                    if(canReuseBounds){
                        changed=Math.abs(count-previous.light.length);
                        for(int i=0;i<common;i++)if(lo[i]!=previous.min[i]||hi[i]!=previous.max[i])changed++;
                        if(changed==0){table=previous.table;lo=previous.min;hi=previous.max;}
                        else if(changed<=Math.max(8,count/8)&&previous.table.used+(long)changed*8<=previous.table.data.length/2){
                            table=new Table(previous.table);
                            for(int i=0;i<common;i++){
                                if(lo[i]==previous.min[i]&&hi[i]==previous.max[i])continue;
                                changeCoverage(table,previous.min[i],previous.max[i],lo[i],hi[i],i,false);
                                changeCoverage(table,lo[i],hi[i],previous.min[i],previous.max[i],i,true);
                            }
                            for(int i=common;i<previous.light.length;i++)removeCoverage(table,previous.min[i],previous.max[i],i);
                            for(int i=common;i<count;i++)addCoverage(table,lo[i],hi[i],i);
                            table.seal();
                        }
                    }
                    if(table==null){
                        table=new Table();
                        for(int i=0;i<count;i++)addCoverage(table,lo[i],hi[i],i);
                        table.seal();
                    }
                }
            }
            return new LightIndex(samePositions?previous.x:Arrays.copyOf(x,count),
                samePositions?previous.y:Arrays.copyOf(y,count),samePositions?previous.z:Arrays.copyOf(z,count),
                sameLevels?previous.light:Arrays.copyOf(light,count),lo,hi,table,previous);
        }
        private static void addCoverage(Table table,long lo,long hi,int id){
            for(int a=sx(lo);a<=sx(hi);a++)for(int b=sy(lo);b<=sy(hi);b++)for(int c=sz(lo);c<=sz(hi);c++)
                table.append(key(a,b,c),id);
        }
        private static void removeCoverage(Table table,long lo,long hi,int id){
            for(int a=sx(lo);a<=sx(hi);a++)for(int b=sy(lo);b<=sy(hi);b++)for(int c=sz(lo);c<=sz(hi);c++)
                table.remove(key(a,b,c),id);
        }
        private static void changeCoverage(Table table,long lo,long hi,long otherLo,long otherHi,int id,boolean add){
            for(int a=sx(lo);a<=sx(hi);a++)for(int b=sy(lo);b<=sy(hi);b++)for(int c=sz(lo);c<=sz(hi);c++){
                long k=key(a,b,c);
                if(!inside(k,otherLo,otherHi)){if(add)table.append(k,id);else table.remove(k,id);}
            }
        }
    }

    // Mutable only while a generation is built. Incremental copy clones the
    // table arrays but shares untouched immutable buckets. Removed slots are
    // tombstones; the admission bound forces a compact full rebuild under churn.
    private static final class Table{
        long[] keys;
        int[][] data;
        int[] fill;
        int used;
        Table(){keys=new long[16];data=new int[16][];fill=new int[16];}
        Table(Table previous){
            keys=previous.keys.clone();data=previous.data.clone();used=previous.used;
            fill=new int[data.length];Arrays.fill(fill,-1);
        }
        int slot(long k){
            int mask=data.length-1,i=(int)mix(k)&mask;
            while(data[i]!=null&&keys[i]!=k)i=(i+1)&mask;
            return i;
        }
        int[] get(long k){return data[slot(k)];}
        private void grow(){
            long[] oldKeys=keys;int[][] oldData=data;int[] oldFill=fill;
            keys=new long[oldData.length*2];data=new int[keys.length][];fill=new int[keys.length];used=0;
            for(int i=0;i<oldData.length;i++)if(oldData[i]!=null){
                int j=slot(oldKeys[i]);keys[j]=oldKeys[i];data[j]=oldData[i];fill[j]=oldFill[i];used++;
            }
        }
        // Copy shared buckets only on their first mutation in this generation.
        private void own(int i,int extra){
            if(fill[i]>=0)return;
            int n=data[i].length;
            data[i]=Arrays.copyOf(data[i],Math.max(4,n+extra));
            fill[i]=n;
        }
        void append(long k,int id){
            int i=slot(k);
            if(data[i]==null){
                if(used>=data.length/2){grow();i=slot(k);}
                keys[i]=k;used++;data[i]=new int[4];fill[i]=0;
            }
            own(i,1);
            int n=fill[i]++;
            if(n==data[i].length)data[i]=Arrays.copyOf(data[i],Math.max(4,n*2));
            data[i][n]=id;
        }
        void remove(long k,int id){
            int i=slot(k);
            if(data[i]==null)throw new IllegalStateException("missing bucket");
            own(i,0);
            int[] bucket=data[i];int n=fill[i];
            int at=0;while(at<n&&bucket[at]!=id)at++;
            if(at==n)throw new IllegalStateException("missing source");
            System.arraycopy(bucket,at+1,bucket,at,n-at-1);
            fill[i]=n-1;
        }
        void seal(){
            for(int i=0;i<data.length;i++)if(data[i]!=null&&fill[i]>=0&&data[i].length!=fill[i])data[i]=Arrays.copyOf(data[i],fill[i]);
            fill=null;
        }
    }

    /** Per-emitting-source fixed storage. Dirty sequence = new eight + old-only. */
    public static final class SectionTracker{
        private final long[] current=new long[8],dirty=new long[16];
        private int size,dirtyCount;
        public int size(){return size;}
        public long at(int i){return current[i];}
        public int dirtyCount(){return dirtyCount;}
        public long dirtyAt(int i){return dirty[i];}
        public void update(double x,double y,double z,boolean lit){
            int n=0;
            if(lit){
                int a=(int)Math.floor(x/16),b=(int)Math.floor(y/16),c=(int)Math.floor(z/16);
                int dx=x-a*16.0>=8?1:-1,dy=y-b*16.0>=8?1:-1,dz=z-c*16.0>=8?1:-1;
                // Identical coverage still needs rebuilds when brightness/position
                // changes, but no old/new set comparison is necessary.
                if(size==8&&current[0]==key(a,b,c)&&current[6]==key(a+dx,b+dy,c+dz)){
                    System.arraycopy(current,0,dirty,0,8);dirtyCount=8;return;
                }
                for(int layer=0;layer<2;layer++){
                    int yy=b+layer*dy;
                    dirty[n++]=key(a,yy,c);dirty[n++]=key(a+dx,yy,c);
                    dirty[n++]=key(a+dx,yy,c+dz);dirty[n++]=key(a,yy,c+dz);
                }
            }
            dirtyCount=n;
            for(int i=0;i<size;i++){
                long old=current[i];int j=0;
                while(j<n&&dirty[j]!=old)j++;
                if(j==n)dirty[dirtyCount++]=old;
            }
            System.arraycopy(dirty,0,current,0,n);size=n;
        }
    }
}
