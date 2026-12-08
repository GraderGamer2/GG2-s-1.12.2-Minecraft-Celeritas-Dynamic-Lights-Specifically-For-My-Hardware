package toni.sodiumdynamiclights;

import java.util.Arrays;
import java.util.function.LongConsumer;

/** Immutable samples, immutable section buckets, bounded thread-local query cache. */
public final class LightIndex {
    static final double RADIUS = 7.75, RADIUS_SQUARED = RADIUS * RADIUS;
    private static final boolean CACHE = Boolean.getBoolean("gg2.dynamiclights.queryCache");
    private static final ThreadLocal<SampleCache> CACHES = ThreadLocal.withInitial(SampleCache::new);
    private final double[] x,y,z;
    private final int[] light;
    private final long[] min,max;
    private final Table table;
    // Cache stores this token, never this index or a world reference.
    private final Object generation = new Object();

    private LightIndex(double[] x,double[] y,double[] z,int[] light,long[] min,long[] max,Table table) {
        this.x=x;this.y=y;this.z=z;this.light=light;this.min=min;this.max=max;this.table=table;
    }
    public static double max(int x,int y,int z,double sx,double sy,double sz,int light,double current) {
        if(light<=current)return current;
        double dx=(x+0.5)-sx,dy=(y+0.5)-sy,dz=(z+0.5)-sz;
        double squared=dx*dx+dy*dy+dz*dz;
        if(squared<=RADIUS_SQUARED){
            double value=(1.0-Math.sqrt(squared)/RADIUS)*light;
            if(value>current)return value;
        }
        return current;
    }
    private static boolean fits(int x,int y,int z){
        return x>=-33554432&&x<=33554431&&z>=-33554432&&z<=33554431&&y>=-2048&&y<=2047;
    }
    private static long key(int x,int y,int z){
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
    private static void visit(long lo,long hi,LongConsumer action){
        for(int a=sx(lo);a<=sx(hi);a++)for(int b=sy(lo);b<=sy(hi);b++)for(int c=sz(lo);c<=sz(hi);c++)
            action.accept(key(a,b,c));
    }
    public double query(int bx,int by,int bz){
        return CACHE&&light.length>=8?queryCached(bx,by,bz):queryUncached(bx,by,bz);
    }
    public double queryUncached(int bx,int by,int bz){return query0(bx,by,bz,true);}
    public double queryScalar(int bx,int by,int bz){return query0(bx,by,bz,false);}
    double queryCached(int bx,int by,int bz){
        SampleCache cache=CACHES.get();
        if(cache.generation!=generation){Arrays.fill(cache.valid,false);cache.generation=generation;}
        int slot=(int)mix(((long)bx*0x9e3779b97f4a7c15L)^((long)by*0xc2b2ae3d27d4eb4fL)^bz)&255;
        if(cache.valid[slot]&&cache.x[slot]==bx&&cache.y[slot]==by&&cache.z[slot]==bz)return cache.values[slot];
        double value=queryUncached(bx,by,bz);
        cache.x[slot]=bx;cache.y[slot]=by;cache.z[slot]=bz;cache.values[slot]=value;cache.valid[slot]=true;
        return value;
    }
    private static final class SampleCache{
        Object generation;
        final int[] x=new int[256],y=new int[256],z=new int[256];
        final double[] values=new double[256];
        final boolean[] valid=new boolean[256];
    }
    private double query0(int bx,int by,int bz,boolean vector){
        int a=bx>>4,b=by>>4,c=bz>>4;
        int[] ids=null;
        if(table!=null&&fits(a,b,c)){
            ids=table.get(key(a,b,c));
            if(ids==null||ids.length==0)return 0;
        }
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
            if(capacity>light.length||light.length>16384&&capacity<light.length/2)allocate(capacity);
            count=0;
        }
        public void add(double sx,double sy,double sz,int luminance){
            if(luminance<=0||!Double.isFinite(sx)||!Double.isFinite(sy)||!Double.isFinite(sz))return;
            x[count]=sx;y[count]=sy;z[count]=sz;light[count++]=luminance;
        }
        public LightIndex build(){return build(null);}
        public LightIndex build(LightIndex previous){
            if(previous!=null&&count==previous.light.length){
                int i=0;
                for(;i<count;i++){
                    if(light[i]!=previous.light[i]||Double.doubleToLongBits(x[i])!=Double.doubleToLongBits(previous.x[i])
                            ||Double.doubleToLongBits(y[i])!=Double.doubleToLongBits(previous.y[i])
                            ||Double.doubleToLongBits(z[i])!=Double.doubleToLongBits(previous.z[i]))break;
                }
                if(i==count)return previous;
            }
            long[] lo=null,hi=null;Table table=null;
            if(count>=8&&count<=16384){
                lo=new long[count];hi=new long[count];
                for(int i=0;i<count;i++){
                    double ax=Math.floor((x[i]-RADIUS)/16),bx=Math.floor((x[i]+RADIUS)/16);
                    double ay=Math.floor((y[i]-RADIUS)/16),by=Math.floor((y[i]+RADIUS)/16);
                    double az=Math.floor((z[i]-RADIUS)/16),bz=Math.floor((z[i]+RADIUS)/16);
                    if(ax<-33554432||bx>33554431||az<-33554432||bz>33554431||ay<-2048||by>2047){lo=null;hi=null;break;}
                    lo[i]=key((int)ax,(int)ay,(int)az);hi[i]=key((int)bx,(int)by,(int)bz);
                }
                if(lo!=null){
                    int changed=count;
                    if(previous!=null&&previous.table!=null&&previous.light.length==count){
                        changed=0;
                        for(int i=0;i<count;i++)if(lo[i]!=previous.min[i]||hi[i]!=previous.max[i])changed++;
                        if(changed==0)table=previous.table;
                        else if(changed<=Math.max(8,count/8)&&previous.table.used+(long)changed*8<=previous.table.data.length/2){
                            table=new Table(previous.table);
                            final Table target=table;
                            final long[] lower=lo,upper=hi;
                            for(int i=0;i<count;i++){
                                if(lo[i]==previous.min[i]&&hi[i]==previous.max[i])continue;
                                final int id=i;
                                visit(previous.min[i],previous.max[i],k->{if(!inside(k,lower[id],upper[id]))target.remove(k,id);});
                                visit(lo[i],hi[i],k->{if(!inside(k,previous.min[id],previous.max[id]))target.append(k,id);});
                            }
                        }
                    }
                    if(table==null){
                        table=new Table();
                        final Table target=table;
                        for(int i=0;i<count;i++){final int id=i;visit(lo[i],hi[i],k->target.append(k,id));}
                        table.seal();
                    }
                }
            }
            return new LightIndex(Arrays.copyOf(x,count),Arrays.copyOf(y,count),Arrays.copyOf(z,count),
                Arrays.copyOf(light,count),lo,hi,table);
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
        Table(Table previous){keys=previous.keys.clone();data=previous.data.clone();used=previous.used;}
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
        void append(long k,int id){
            int i=slot(k);
            if(data[i]==null){
                if(used>=data.length/2){
                    if(fill==null)throw new IllegalStateException("incremental capacity");
                    grow();i=slot(k);
                }
                keys[i]=k;used++;data[i]=new int[fill==null?0:4];
            }
            if(fill==null){
                int n=data[i].length;data[i]=Arrays.copyOf(data[i],n+1);data[i][n]=id;
            }else{
                int n=fill[i]++;
                if(n==data[i].length)data[i]=Arrays.copyOf(data[i],n*2);
                data[i][n]=id;
            }
        }
        void remove(long k,int id){
            int i=slot(k);int[] old=data[i];
            if(old==null)throw new IllegalStateException("missing bucket");
            int at=0;while(at<old.length&&old[at]!=id)at++;
            if(at==old.length)throw new IllegalStateException("missing source");
            int[] next=new int[old.length-1];
            System.arraycopy(old,0,next,0,at);
            System.arraycopy(old,at+1,next,at,old.length-at-1);
            data[i]=next;
        }
        void seal(){
            for(int i=0;i<data.length;i++)if(data[i]!=null&&data[i].length!=fill[i])data[i]=Arrays.copyOf(data[i],fill[i]);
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
