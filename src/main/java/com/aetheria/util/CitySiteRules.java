package com.aetheria.util;

import java.util.*;

/**
 * Where a city fits the land (F11). Pure rules: the world side (city/CitySiting) reads heights and biomes from the
 * world generator and hands them here as samples; nothing here touches Minecraft.
 *
 * <p>Each city keeps its old direction from spawn and a distance band around its old distance, but the exact spot is
 * drawn from the world seed and chosen by fitness: low relief over the town, no water under it, a biome that suits
 * the city, close to the middle of its band, clear of the other cities and of the far sites (seal sanctuaries,
 * Olympus). The port must touch the sea.</p>
 */
public final class CitySiteRules {
    /** What a sampled column is, as far as a town cares. */
    public enum Land { PLAIN, FOREST, HILL, DRY, COLD, WET, MOUNTAIN, BEACH, WATER, OTHER }
    /** A column of the world, relative to the candidate centre: its ground height and its land. */
    public record Sample(int dx,int dz,int height,Land land){}
    /**
     * One city: id, bearing in degrees from spawn (0 = +x east, 90 = +z south), distance band, how far it may swing
     * from the bearing, the half-size of the levelled town, and what it likes. {@code coast} means a port.
     */
    public record Spec(String id,double bearing,int minDist,int maxDist,double spread,int radius,int clear,boolean coast,boolean high,Set<Land> likes,Set<Land> dislikes){}
    /** A chosen site, relative to spawn, with its score (higher is better). */
    public record Site(String id,int dx,int dz,double score){}

    public static final List<Spec> SPECS=List.of(
        new Spec("limiar",0,200,420,55,64,104,false,false,EnumSet.of(Land.PLAIN,Land.FOREST),EnumSet.of(Land.MOUNTAIN,Land.WET,Land.COLD)),
        new Spec("vidral",-90,600,900,40,64,104,false,true,EnumSet.of(Land.FOREST,Land.HILL,Land.PLAIN),EnumSet.of(Land.WET,Land.DRY)),
        new Spec("forjaluto",180,820,1040,35,64,104,false,false,EnumSet.of(Land.HILL,Land.DRY,Land.MOUNTAIN),EnumSet.of(Land.WET)),
        new Spec("mare_vela",90,780,1120,45,64,104,true,false,EnumSet.of(Land.PLAIN,Land.BEACH,Land.FOREST),EnumSet.of(Land.MOUNTAIN,Land.COLD)),
        new Spec("valcoroa",180,400,600,45,112,112,false,false,EnumSet.of(Land.PLAIN,Land.DRY),EnumSet.of(Land.MOUNTAIN,Land.WET)));
    /** Far sites the towns keep away from (relative to spawn, with their own reach): seal sanctuaries 1-4 and 6, Olympus. */
    public static final int[][] AVOID={{1024,-1024,200},{-1536,-768,200},{1024,1536,200},{-1024,1536,200},{4096,4096,300},{1800,200,260}};
    /** Highest relief (blocks) a town may sit on, and how far above the sea it may stand. */
    public static final int MAX_RELIEF=42,MAX_ABOVE_SEA=72;

    public static Spec spec(String id){for(var s:SPECS)if(s.id().equals(id))return s;return null;}

    /** Candidate centres for a city, relative to spawn: rings across its band, angles across its swing, turned by the seed. */
    public static List<int[]> candidates(Spec s,long seed){return candidates(s,seed,false);}
    /**
     * {@code wide}: the last search, when nothing fitted in the city's own band (a spawn ringed by sea, say): every
     * bearing, from 60% of the nearest to 160% of the farthest distance. The score still prefers the usual band.
     */
    public static List<int[]> candidates(Spec s,long seed,boolean wide){
        var r=new Random(seed^s.id().hashCode()*0x9E3779B97F4A7C15L);
        double phase=r.nextDouble(),spin=(r.nextDouble()-.5)*6;
        var out=new ArrayList<int[]>();
        int rings=wide?6:4;double step=wide?9:s.coast()?5:7,spread=wide?180-step/2:s.spread();
        double lo=wide?s.minDist()*.6:s.minDist(),hi=wide?s.maxDist()*1.6:s.maxDist();
        for(int ring=0;ring<rings;ring++){
            double dist=lo+(hi-lo)*((ring+(ring==rings-1?0:phase*.6))/(rings-1));
            for(double a=-spread;a<=spread+1e-9;a+=step){
                double deg=Math.toRadians(s.bearing()+a+spin+(ring%2==0?0:step/2));
                out.add(new int[]{(int)Math.round(Math.cos(deg)*dist),(int)Math.round(Math.sin(deg)*dist)});
            }
        }
        return out;
    }
    /** The columns to sample for a candidate: the centre, two rings over the town and, for a port, a ring past its edge. */
    public static List<int[]> footprint(Spec s){
        var out=new ArrayList<int[]>();out.add(new int[]{0,0});
        for(double f:new double[]{.45,.9})for(int k=0;k<8;k++){double a=k*Math.PI/4;out.add(new int[]{(int)Math.round(Math.cos(a)*s.radius()*f),(int)Math.round(Math.sin(a)*s.radius()*f)});}
        if(s.coast())for(int k=0;k<12;k++){double a=k*Math.PI/6;for(int d:new int[]{s.radius()+30,s.radius()+75})out.add(new int[]{(int)Math.round(Math.cos(a)*d),(int)Math.round(Math.sin(a)*d)});}
        return out;
    }
    /** True for a column that belongs to the town itself (inside its levelled square), not the port's sea ring. */
    static boolean inTown(Spec s,Sample p){return Math.hypot(p.dx(),p.dz())<=s.radius()+1;}

    /**
     * Fitness of a candidate, or {@link Double#NaN} when the town cannot stand there: water under the town, a cliff,
     * a mountain top, or (a port) no sea within reach. {@code relaxed} is the second pass when nothing fitted: steeper
     * land is allowed and a port may stand inland (water under the town is never allowed).
     */
    public static double score(Spec s,List<Sample> samples,int sea,int dist,boolean relaxed){
        int min=Integer.MAX_VALUE,max=Integer.MIN_VALUE,likes=0,dislikes=0,town=0,sea0=0,seaSouth=0;
        Sample centre=null;
        for(var p:samples){
            if(p.dx()==0&&p.dz()==0)centre=p;
            if(inTown(s,p)){
                town++;
                if(p.land()==Land.WATER||p.height()<sea+1)return Double.NaN;
                min=Math.min(min,p.height());max=Math.max(max,p.height());
                if(s.likes().contains(p.land()))likes++;
                if(s.dislikes().contains(p.land()))dislikes++;
            }else if(p.land()==Land.WATER||p.height()<sea){sea0++;if(p.dz()>0)seaSouth++;}
        }
        if(centre==null||town==0)return Double.NaN;
        int relief=max-min;
        if(relief>(relaxed?MAX_RELIEF*2:MAX_RELIEF)||centre.height()>sea+(relaxed?MAX_ABOVE_SEA*2:MAX_ABOVE_SEA))return Double.NaN;
        if(s.coast()&&sea0<3&&!relaxed)return Double.NaN;
        double mid=(s.minDist()+s.maxDist())/2.0,half=(s.maxDist()-s.minDist())/2.0;
        double score=100-relief*1.6-Math.abs(dist-mid)/half*12+likes*24.0/town-dislikes*30.0/town;
        if(s.high())score+=Math.min(12,Math.max(0,centre.height()-sea-6))*.8;
        else score-=Math.max(0,centre.height()-sea-30)*.5;
        if(s.coast())score+=Math.min(10,seaSouth)*1.5+Math.min(8,sea0)*.5-Math.max(0,centre.height()-sea-14)*1.2;
        return score;
    }
    /** True when a centre (relative to spawn) keeps clear of the chosen towns and the far sites. */
    public static boolean clear(Spec s,int dx,int dz,Map<String,Site> placed){
        for(var p:placed.values()){var o=spec(p.id());int gap=s.clear()+(o==null?104:o.clear())+120;
            if(Math.abs(dx-p.dx())<gap&&Math.abs(dz-p.dz())<gap)return false;}
        for(int[] a:AVOID)if(Math.hypot(dx-a[0],dz-a[1])<a[2]+s.clear())return false;
        return true;
    }
    /** The legacy offset of a city (worlds sited before F11 and the fallback when no candidate fits). */
    public static int[] legacy(String id){
        return switch(id){case "limiar"->new int[]{224,0};case "vidral"->new int[]{0,-736};case "forjaluto"->new int[]{-832,0};
            case "mare_vela"->new int[]{0,960};default->new int[]{-480,0};};
    }
    /** Blocks of a city template laid in one tick; a bigger one is cut into that many horizontal layers (F12). */
    public static final int LAYER_BLOCKS=16384;
    /** How many layers a template of this size is laid in: at least one, at most one per block of height. */
    public static int layers(int sx,int sy,int sz){long v=(long)sx*sy*sz;return (int)Math.max(1,Math.min(sy,(v+LAYER_BLOCKS-1)/LAYER_BLOCKS));}
    private CitySiteRules(){}
}
