package com.aetheria.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * F12: the roads between the cities, as geometry only. The five cities are joined by the shortest network that reaches
 * all of them (a minimum spanning tree); each road leaves by the gate that faces the other city, runs straight out for
 * a stretch and then wanders a little (fixed by the pair, so a road is the same every time it is drawn) to the other
 * city's gate. Pure, so the unit tests pin the shape without a game.
 */
public final class RoadRules {
    public record P(int x,int z){}
    /** How far out of the gate the road runs straight before it starts to wander, and how far apart the bends are. */
    public static final int STRAIGHT=24,BEND=48,WANDER=12;
    /** A column of the road: the middle (packed dirt, gravel or planks) or the verge beside it. */
    public static final int SIDE=1,MIDDLE=2,POST=3,CAMP=4,MARK=5;

    /** The pairs (indices into the list) the network joins: n-1 of them, every city reached, the least road in all. */
    public static List<int[]> links(List<P> cities){
        int n=cities.size();var out=new ArrayList<int[]>();if(n<2)return out;
        boolean[] in=new boolean[n];double[] best=new double[n];int[] from=new int[n];
        java.util.Arrays.fill(best,Double.MAX_VALUE);best[0]=0;from[0]=-1;
        for(int k=0;k<n;k++){
            int u=-1;for(int i=0;i<n;i++)if(!in[i]&&(u<0||best[i]<best[u]))u=i;
            in[u]=true;if(from[u]>=0)out.add(new int[]{from[u],u});
            for(int v=0;v<n;v++)if(!in[v]){double d=dist(cities.get(u),cities.get(v));if(d<best[v]){best[v]=d;from[v]=u;}}
        }
        return out;
    }
    static double dist(P a,P b){return Math.hypot(a.x-b.x,a.z-b.z);}

    /** The gate of city a that faces b (on the axis b lies furthest along), {@code out} blocks from a's centre. */
    public static P gate(P a,P b,int out){
        int dx=b.x-a.x,dz=b.z-a.z;
        if(Math.abs(dx)>=Math.abs(dz))return new P(a.x+Integer.signum(dx)*out,a.z);
        return new P(a.x,a.z+Integer.signum(dz)*out);
    }
    /** The unit step out of that gate. */
    static P outward(P a,P gate){return new P(Integer.signum(gate.x-a.x),Integer.signum(gate.z-a.z));}

    /** The road's bends from a's gate to b's: straight out of each gate, wandering between. */
    public static List<P> route(P a,int aGate,P b,int bGate,long seed){
        P ga=gate(a,b,aGate),gb=gate(b,a,bGate),da=outward(a,ga),db=outward(b,gb);
        P sa=new P(ga.x+da.x*STRAIGHT,ga.z+da.z*STRAIGHT),sb=new P(gb.x+db.x*STRAIGHT,gb.z+db.z*STRAIGHT);
        var pts=new ArrayList<P>();pts.add(ga);pts.add(sa);
        double len=dist(sa,sb);int bends=(int)(len/BEND);
        double ux=(sb.x-sa.x)/Math.max(1,len),uz=(sb.z-sa.z)/Math.max(1,len);
        for(int i=1;i<bends;i++){
            double t=i/(double)bends;int off=(int)Math.floorMod(mix(seed,i),2*WANDER+1)-WANDER;
            pts.add(new P((int)Math.round(sa.x+(sb.x-sa.x)*t-uz*off),(int)Math.round(sa.z+(sb.z-sa.z)*t+ux*off)));
        }
        pts.add(sb);pts.add(gb);return pts;
    }
    static long mix(long seed,int i){long h=seed*0x9E3779B97F4A7C15L+i*0xC2B2AE3D27D4EB4FL;h^=h>>>31;h*=0xBF58476D1CE4E5B9L;return h^(h>>>29);}
    /** The same number for the same pair of cities, whichever way round. */
    public static long pairSeed(String a,String b){return a.compareTo(b)<0?(a+"|"+b).hashCode():(b+"|"+a).hashCode();}

    /** Every column of the road, middle and verges (three wide), keyed by {@link #pack}. */
    public static Map<Long,Integer> columns(List<P> bends){
        var out=new LinkedHashMap<Long,Integer>();
        for(int s=0;s+1<bends.size();s++){
            P p=bends.get(s),q=bends.get(s+1);int steps=Math.max(1,(int)Math.ceil(dist(p,q)*2));
            for(int i=0;i<=steps;i++){double t=i/(double)steps;out.put(pack((int)Math.round(p.x+(q.x-p.x)*t),(int)Math.round(p.z+(q.z-p.z)*t)),MIDDLE);}
        }
        var middle=new ArrayList<>(out.keySet());
        for(long m:middle){int x=x(m),z=z(m);for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)out.putIfAbsent(pack(x+dx,z+dz),SIDE);}
        return out;
    }
    /** A lamp post every other bend (about every 96 blocks), just past the verge, on alternate sides. */
    public static List<P> posts(List<P> bends){
        var out=new ArrayList<P>();
        for(int i=2;i+2<bends.size();i+=2){
            P b=bends.get(i),prev=bends.get(i-1);double dx=b.x-prev.x,dz=b.z-prev.z,len=Math.max(1,Math.hypot(dx,dz));
            int side=(i/2)%2==0?1:-1;
            out.add(new P((int)Math.round(b.x-dz/len*3*side),(int)Math.round(b.z+dx/len*3*side)));
        }
        return out;
    }
    /** A wayside camp every fourth bend (about every 190 blocks), seven blocks off the road, between the lamp posts. */
    public static List<P> camps(List<P> bends){
        var out=new ArrayList<P>();
        for(int i=3;i+3<bends.size();i+=4){
            P b=bends.get(i),prev=bends.get(i-1);double dx=b.x-prev.x,dz=b.z-prev.z,len=Math.max(1,Math.hypot(dx,dz));
            int side=(i/4)%2==0?-1:1;
            out.add(new P((int)Math.round(b.x-dz/len*CAMP_OFF*side),(int)Math.round(b.z+dx/len*CAMP_OFF*side)));
        }
        return out;
    }
    public static final int CAMP_OFF=7;
    /**
     * A milestone: the post at {@code at} carries a sign that faces the road ({@code rotation}, the 16 steps of a
     * standing sign, 0 facing south) and names the city {@code toEnd ? last : first} with the metres left along the road.
     */
    public record Mark(P at,int rotation,boolean toEnd,int metres){}
    /**
     * The first and the last lamp post of a road become milestones: just outside each gate, the way to the city at the
     * other end and how far it is (F9 leftover: road signs). Metres along the road, rounded to tens.
     */
    public static List<Mark> marks(List<P> bends){
        var posts=posts(bends);var out=new ArrayList<Mark>();if(posts.isEmpty())return out;
        double[] lengths=lengths(bends);double total=lengths[lengths.length-1];
        for(int k=0;k<(posts.size()>1?2:1);k++){
            P p=k==0?posts.getFirst():posts.getLast();double along=nearest(bends,lengths,p.x(),p.z())[0];
            double[] road=at(bends,lengths,along);
            out.add(new Mark(p,rotationToward(road[0]-p.x(),road[1]-p.z()),k==0,(int)Math.round((k==0?total-along:along)/10)*10));
        }
        return out;
    }
    /**
     * The rumors a milestone's back may carry, the road talk of the diary (journey/DiaryRules.RUMORS): the beasts and the
     * places met along a road, never the cities its front already names (F9 leftover: rumor on the road signs).
     */
    public static final List<String> SIGN_RUMORS=List.of("headless_knight","wrecks","dragons","wendigo","swamp_hag","scorpion_king","champions","minotaur","naja","crypt");
    /** The rumor the milestone standing at (x, z) carries: fixed by its place, so the two ends of a road differ as often as not. */
    public static String signRumor(int x,int z){
        long h=(x*0x9E3779B97F4A7C15L)^(z*0xC2B2AE3D27D4EB4FL);h^=h>>>31;h*=0xBF58476D1CE4E5B9L;h^=h>>>29;
        return SIGN_RUMORS.get((int)Math.floorMod(h,(long)SIGN_RUMORS.size()));
    }
    /** The standing-sign rotation (0..15, 0 facing south, 4 west, 8 north, 12 east) whose face points along (dx, dz). */
    public static int rotationToward(double dx,double dz){
        double yaw=Math.toDegrees(Math.atan2(-dx,dz));
        return (int)Math.floor(yaw*16/360+.5)&15;
    }
    /** Distance along the road at each bend (the first is 0, the last the road's length). */
    public static double[] lengths(List<P> bends){
        double[] out=new double[bends.size()];
        for(int i=1;i<out.length;i++)out[i]=out[i-1]+dist(bends.get(i-1),bends.get(i));
        return out;
    }
    /** How far along the road the point nearest (x,z) lies, and how far off the road (x,z) is: {along, off}. */
    public static double[] nearest(List<P> bends,double[] lengths,double x,double z){
        double best=Double.MAX_VALUE,along=0;
        for(int i=0;i+1<bends.size();i++){
            P a=bends.get(i),b=bends.get(i+1);double dx=b.x-a.x,dz=b.z-a.z,l2=dx*dx+dz*dz;
            double t=l2==0?0:Math.max(0,Math.min(1,((x-a.x)*dx+(z-a.z)*dz)/l2));
            double px=a.x+dx*t,pz=a.z+dz*t,d=Math.hypot(x-px,z-pz);
            if(d<best){best=d;along=lengths[i]+t*(lengths[i+1]-lengths[i]);}
        }
        return new double[]{along,best};
    }
    /** The point the given distance along the road (clamped to its ends): {x, z}. */
    public static double[] at(List<P> bends,double[] lengths,double along){
        along=Math.max(0,Math.min(lengths[lengths.length-1],along));
        int i=0;while(i+2<bends.size()&&lengths[i+1]<along)i++;
        P a=bends.get(i),b=bends.get(i+1);double span=lengths[i+1]-lengths[i],t=span==0?0:(along-lengths[i])/span;
        return new double[]{a.x+(b.x-a.x)*t,a.z+(b.z-a.z)*t};
    }
    public static long pack(int x,int z){return ((long)x<<32)|(z&0xFFFFFFFFL);}
    public static int x(long p){return (int)(p>>32);}
    public static int z(long p){return (int)p;}
    /** The chunk a packed column lies in, packed the same way. */
    public static long chunk(long p){return pack(x(p)>>4,z(p)>>4);}
    private RoadRules(){}
}
