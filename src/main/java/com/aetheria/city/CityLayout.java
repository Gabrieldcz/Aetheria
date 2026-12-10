package com.aetheria.city;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * F11 item 2: the streets of a town built after it bow gently between their crossings instead of running ruler-straight.
 *
 * <p>Each stretch of street between two crossings bends by up to {@link #MAX_BEND} blocks at its middle (a half sine,
 * so the crossings themselves, the gates and the plaza stay where the quests, walks and guards expect them). A street
 * only bows away from the buildings that front it: the blueprint's houses sit right on the far verge, so the bend goes to
 * the side with room, and only as far as that room allows (checked against every fixed footprint: pieces, plaza,
 * gardens, residents' posts and the street furniture).</p>
 *
 * <p>The bends are drawn once, when the town is founded, and kept in the world's city state ({@link CityWorldState#bends}):
 * towns built before (and every town of a legacy world) have none and keep their straight grid.</p>
 */
public final class CityLayout {
    public static final int VERSION=1;
    /** Half-width of the paved square (CityStreets paves |x|, |z| <= 61). */
    static final int H=61;
    static final int MAX_BEND=3;
    /** Half the plaza and its ring: no street bends across it. */
    static final int PLAZA=21;
    record Box(int x0,int z0,int x1,int z1){boolean has(int x,int z){return x>=x0&&x<=x1&&z>=z0&&z<=z1;}}

    final List<Integer> xs,zs;
    /** ns[i][z+H]: offset in x of north-south street i at z; ew[k][x+H]: offset in z of east-west street k at x. */
    final int[][] ns,ew;
    /** dx and dz over the paved square, worked out once: the lot search asks them a few million times. */
    private final byte[][] dxs,dzs;

    CityLayout(List<Integer> xs,List<Integer> zs,int[] amps){
        this.xs=xs;this.zs=zs;ns=new int[xs.size()][2*H+1];ew=new int[zs.size()][2*H+1];
        int n=0;
        for(int i=0;i<xs.size();i++)for(int k=0;k+1<zs.size();k++,n++)if(amps!=null&&n<amps.length)bow(ns[i],zs.get(k),zs.get(k+1),amps[n]);
        for(int i=0;i<zs.size();i++)for(int k=0;k+1<xs.size();k++,n++)if(amps!=null&&n<amps.length)bow(ew[i],xs.get(k),xs.get(k+1),amps[n]);
        dxs=new byte[2*H+1][2*H+1];dzs=new byte[2*H+1][2*H+1];
        for(int x=-H;x<=H;x++)for(int z=-H;z<=H;z++){dxs[x+H][z+H]=(byte)Math.min(127,dxSlow(x,z));dzs[x+H][z+H]=(byte)Math.min(127,dzSlow(x,z));}
    }
    /** A half sine of height `a` between crossings at `from` and `to`, towards the lower coordinate. */
    private static void bow(int[] line,int from,int to,int a){
        if(a<=0)return;
        for(int t=Math.max(from,-H);t<=Math.min(to,H);t++)line[t+H]=-offset(a,from,to,t);
    }
    static int offset(int a,int from,int to,int t){return (int)Math.round(a*Math.sin(Math.PI*(t-from)/(double)(to-from)));}

    /** Distance across to the nearest north-south street's centre. */
    int dx(int x,int z){return Math.abs(x)<=H&&Math.abs(z)<=H?dxs[x+H][z+H]:dxSlow(x,z);}
    int dz(int x,int z){return Math.abs(x)<=H&&Math.abs(z)<=H?dzs[x+H][z+H]:dzSlow(x,z);}
    private int dxSlow(int x,int z){int d=Integer.MAX_VALUE;for(int i=0;i<xs.size();i++)d=Math.min(d,Math.abs(x-nsAt(i,z)));return d;}
    /** Distance across to the nearest east-west street's centre. */
    private int dzSlow(int x,int z){int d=Integer.MAX_VALUE;for(int i=0;i<zs.size();i++)d=Math.min(d,Math.abs(z-ewAt(i,x)));return d;}
    /** Centre x of north-south street i where it passes z. */
    int nsAt(int i,int z){return xs.get(i)+(Math.abs(z)<=H?ns[i][z+H]:0);}
    /** Centre z of east-west street i where it passes x. */
    int ewAt(int i,int x){return zs.get(i)+(Math.abs(x)<=H?ew[i][x+H]:0);}
    /** Centre x of the north-south street nearest to (x, z). */
    int nsCentre(int x,int z){int best=nsAt(0,z);for(int i=1;i<xs.size();i++){int c=nsAt(i,z);if(Math.abs(x-c)<Math.abs(x-best))best=c;}return best;}
    /** Centre z of the east-west street nearest to (x, z). */
    int ewCentre(int x,int z){int best=ewAt(0,x);for(int i=1;i<zs.size();i++){int c=ewAt(i,x);if(Math.abs(z-c)<Math.abs(z-best))best=c;}return best;}
    boolean straight(){for(var l:ns)for(int v:l)if(v!=0)return false;for(var l:ew)for(int v:l)if(v!=0)return false;return true;}

    // ---------------------------------------------------------------- drawing the bends

    /**
     * One amplitude per stretch (north-south streets first, each from north to south, then east-west from west to east).
     * The first street of each direction runs along the wall's avenue gardens and stays straight, as does every stretch
     * across the plaza.
     */
    static int[] draw(List<Integer> xs,List<Integer> zs,List<Box> kept,long seed){
        var out=new ArrayList<Integer>();
        for(int i=0;i<xs.size();i++)for(int k=0;k+1<zs.size();k++)out.add(pick(xs.get(i),zs.get(k),zs.get(k+1),i==0,kept,seed,i*16+k,true));
        for(int i=0;i<zs.size();i++)for(int k=0;k+1<xs.size();k++)out.add(pick(zs.get(i),xs.get(k),xs.get(k+1),i==0,kept,seed,256+i*16+k,false));
        return out.stream().mapToInt(Integer::intValue).toArray();
    }
    private static int pick(int line,int from,int to,boolean edge,List<Box> kept,long seed,int salt,boolean northSouth){
        if(edge||Math.abs(line)<=PLAZA&&from<PLAZA&&to>-PLAZA)return 0;
        if(from<-H||to>H)return 0;
        // A third of the stretches stay straight; the rest want one to three blocks, as far as the room allows. Up to five
        // was tried (seed 777): the bows ate the lawns the town houses stand on, 14/14/12/10 houses fell to 8/11/9/4.
        int want=(int)Math.floorMod(mix(seed,salt),6L);want=want<2?0:Math.min(MAX_BEND,want-2);
        // The lawn behind the bow is where the town houses go (CityQuarters, at least six deep and an alley): a bow may
        // take a strip too narrow for a house, or what is left past one, never the house's own ground.
        int room=room(line,from,to,kept,northSouth);ROOMS.add(northSouth?"x"+line+"/z"+from+".."+to+"="+room:"z"+line+"/x"+from+".."+to+"="+room);
        // A strip of six or so is not waste: narrow houses stand in it fronting the cross street. Counting it as waste
        // let bows eat it (seed 777, Maré-Vela: x-30 had room 6 and a bow of 3; 10 houses straight fell to 6).
        want=Math.min(want,room>=HOUSE?room-HOUSE:room>=NARROW?0:room-1);
        for(int a=want;a>=1;a--)if(clear(line,from,to,a,kept,northSouth))return a;
        return 0;
    }
    /** Depth of a town house's lot and the alley behind it. */
    static final int HOUSE=7;
    /** The narrowest town house (CityQuarters' six-wide lots). */
    static final int NARROW=6;
    /** Free columns behind a straight street's verge and margin, all along the stretch, up to the first footprint (or 20). */
    static int room(int line,int from,int to,List<Box> kept,boolean northSouth){
        for(int k=0;k<20;k++){int c=line-4-k;if(c<-H)return k;
            for(int t=from+1;t<to;t++){int x=northSouth?c:t,z=northSouth?t:c;for(var b:kept)if(b.has(x,z))return k;}}
        return 20;
    }
    /** Every column the bowed street, its kerb, its verge and one block more newly cover is free of the kept footprints. */
    static boolean clear(int line,int from,int to,int a,List<Box> kept,boolean northSouth){
        for(int t=from+1;t<to;t++){
            int o=offset(a,from,to,t);if(o==0)continue;
            for(int c=line-o-4;c<=line-4;c++){
                if(c<-H)return false;
                int x=northSouth?c:t,z=northSouth?t:c;
                for(var b:kept)if(b.has(x,z))return false;
            }
        }
        return true;
    }
    /** QA: the room each stretch of the last drawing found (logged by found in an isolated QA run). */
    static final List<String> ROOMS=new ArrayList<>();
    static long mix(long seed,int salt){long h=seed^salt*0x9E3779B97F4A7C15L;h^=h>>>33;h*=0xff51afd7ed558ccdL;h^=h>>>33;h*=0xc4ceb9fe1a85ec53L;h^=h>>>33;return h;}

    /** The footprints the streets must keep clear of: what the town lays down at fixed places, besides its streets. */
    static List<Box> kept(ServerWorld w,CityBlueprint b){
        var out=new ArrayList<Box>();
        var templates=w.getStructureTemplateManager();
        for(var p:b.pieces()){
            var size=templates.getTemplate(Identifier.of(p.template())).map(t->t.getSize()).orElse(null);
            out.add(size==null?new Box(p.x()-2,p.z()-2,p.x()+24,p.z()+24):new Box(p.x(),p.z(),p.x()+size.getX()-1,p.z()+size.getZ()-1));
        }
        var plaza=templates.getTemplate(Identifier.of(b.plaza())).map(t->t.getSize()).orElse(null);
        out.add(plaza==null?new Box(-PLAZA,-PLAZA,PLAZA,PLAZA):new Box(-17,-17,-17+plaza.getX()-1,-17+plaza.getZ()-1));
        for(var g:b.gardens())out.add(new Box(g.x()-3,g.z()-3,g.x()+3,g.z()+3));
        for(var r:b.residents())out.add(new Box(r.x()-2,r.z()-2,r.x()+2,r.z()+2));
        out.addAll(FURNITURE);
        return out;
    }
    /** CityGenerator's streetDetails, avenueGardens and districtDetails, which stand at fixed places. */
    static final List<Box> FURNITURE=List.of(
        new Box(-32,-48,-32,-47),new Box(-32,-16,-32,-15),new Box(-32,16,-32,17),new Box(-32,48,-32,49),
        new Box(-12,21,12,21),new Box(38,33,42,35),
        new Box(34,-32,50,-24),new Box(-20,18,20,34),
        new Box(-62,-42,-60,50),new Box(60,-42,62,50));

    // ---------------------------------------------------------------- per world

    private static final Map<String,CityLayout> CACHE=new ConcurrentHashMap<>();
    /** The streets of a town as built: bowed if it was founded with bends, the blueprint's straight grid otherwise. */
    public static CityLayout of(ServerWorld w,String id,CityBlueprint b){
        var amps=CityWorldState.get(w).bends.get(id);
        String key=id+"/"+b.streets().x()+b.streets().z()+"/"+(amps==null?"-":Arrays.toString(amps));
        return CACHE.computeIfAbsent(key,k->new CityLayout(b.streets().x(),b.streets().z(),amps));
    }
    /** Draws a new town's bends (once, as it is founded, in a world sited after F11). */
    static void found(ServerWorld w,String id,CityBlueprint b){
        var st=CityWorldState.get(w);
        if(CitySiting.legacy()||st.bends.containsKey(id))return;
        ROOMS.clear();var kept=kept(w,b);
        var amps=draw(b.streets().x(),b.streets().z(),kept,CitySiting.salt()^id.hashCode()*0x632BE59BD9B4E019L);
        if(Boolean.getBoolean("aetheria.isolatedQa"))com.aetheria.Aetheria.LOGGER.info("[City] layout id={} rooms={} kept={}",id,ROOMS,kept);
        // QA only (a run labelled "-straight..."): the same city with straight streets, to compare.
        if(Boolean.getBoolean("aetheria.qaStraightStreets"))Arrays.fill(amps,0);
        st.bends.put(id,amps);st.markDirty();
        com.aetheria.Aetheria.LOGGER.info("[City] layout id={} bends={}",id,Arrays.toString(amps));
    }
}
