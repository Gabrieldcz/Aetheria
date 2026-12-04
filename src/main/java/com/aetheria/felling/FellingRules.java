package com.aetheria.felling;

import java.util.*;

/**
 * Tree-felling geometry with no Minecraft types, so it runs on a fake grid in tests.
 *
 * <p>The tree is every log of the broken log's own block reached through the 26-neighbourhood, never below the
 * broken log, at most {@link #RADIUS} blocks sideways and {@link #MAX_HEIGHT} up. It only falls when it looks grown,
 * not built: the broken log stands upright on something that is not a log, no built block (planks, glass, doors...)
 * touches a face of the wood, and either natural leaves (non-persistent, so never player-placed) touch the wood, or,
 * for the Wildwood trees whose worldgen crowns are persistent, the stump stands on soil with an upright base and
 * enough leaves of its own species around the wood. A tree larger than {@link #MAX_LOGS} is left alone.</p>
 */
public final class FellingRules {
    public static final int MAX_LOGS=512,RADIUS=12,MAX_HEIGHT=48,MIN_NATURAL_LEAVES=4,MIN_GROWN_LEAVES=8,LEAF_REACH=10,LEAF_HOLD=6;
    /** What a cell holds, as far as felling cares. LOG/LOG_LYING are the broken log's own block (upright / sideways). */
    public enum Cell{LOG,LOG_LYING,OTHER_LOG,NATURAL_LEAF,GROWN_LEAF,LEAF,SOIL,OPEN,BUILT;
        public boolean wood(){return this==LOG||this==LOG_LYING;}
        public boolean anyLog(){return wood()||this==OTHER_LOG;}
        public boolean leaf(){return this==NATURAL_LEAF||this==GROWN_LEAF||this==LEAF;}}
    public interface Grid{Cell at(int x,int y,int z);}
    /** NATURAL and GROWN fell; the others say why not. */
    public enum Verdict{NATURAL,GROWN,NOT_UPRIGHT,NOT_BASE,NO_TRUNK,TOO_BIG,BUILT,NO_CROWN}
    public record Pos(int x,int y,int z){}
    public record Plan(Verdict verdict,List<Pos> logs){
        public boolean fells(){return verdict==Verdict.NATURAL||verdict==Verdict.GROWN;}
        static Plan no(Verdict v){return new Plan(v,List.of());}}
    private static final int[][] FACES={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
    private static final int[][] AROUND=new int[26][];
    static{int i=0;for(int dx=-1;dx<=1;dx++)for(int dy=-1;dy<=1;dy++)for(int dz=-1;dz<=1;dz++)if(dx!=0||dy!=0||dz!=0)AROUND[i++]=new int[]{dx,dy,dz};}

    public static Plan plan(Grid g,int ox,int oy,int oz,boolean upright){return plan(g,ox,oy,oz,upright,MAX_LOGS);}
    /** The logs to fell (bottom up, nearest first, the broken one excluded) after the log at o was broken. */
    public static Plan plan(Grid g,int ox,int oy,int oz,boolean upright,int cap){
        if(!upright)return Plan.no(Verdict.NOT_UPRIGHT);
        Cell below=g.at(ox,oy-1,oz);
        if(below.anyLog())return Plan.no(Verdict.NOT_BASE);
        var seen=new HashSet<Long>();var queue=new ArrayDeque<Pos>();var logs=new ArrayList<Pos>();
        var origin=new Pos(ox,oy,oz);seen.add(key(ox,oy,oz));queue.add(origin);
        while(!queue.isEmpty()){var p=queue.poll();
            for(var d:AROUND){int x=p.x()+d[0],y=p.y()+d[1],z=p.z()+d[2];
                if(y<oy||y-oy>MAX_HEIGHT||Math.abs(x-ox)>RADIUS||Math.abs(z-oz)>RADIUS||!seen.add(key(x,y,z))||!g.at(x,y,z).wood())continue;
                if(logs.size()>=cap)return Plan.no(Verdict.TOO_BIG);
                var n=new Pos(x,y,z);logs.add(n);queue.add(n);}}
        if(logs.isEmpty())return Plan.no(Verdict.NO_TRUNK);
        var natural=new HashSet<Long>();var grown=new HashSet<Long>();boolean baseUpright=true;
        var wood=new ArrayList<Pos>(logs);wood.add(origin);
        for(var p:wood){
            if(p.y()==oy&&g.at(p.x(),p.y(),p.z())==Cell.LOG_LYING)baseUpright=false;
            for(var d:FACES)if(g.at(p.x()+d[0],p.y()+d[1],p.z()+d[2])==Cell.BUILT)return Plan.no(Verdict.BUILT);
            for(var d:AROUND){int x=p.x()+d[0],y=p.y()+d[1],z=p.z()+d[2];var c=g.at(x,y,z);
                if(c==Cell.NATURAL_LEAF)natural.add(key(x,y,z));else if(c==Cell.GROWN_LEAF)grown.add(key(x,y,z));}}
        logs.sort(Comparator.comparingInt(Pos::y).thenComparingInt(p->Math.abs(p.x()-ox)+Math.abs(p.z()-oz)));
        if(natural.size()>=MIN_NATURAL_LEAVES)return new Plan(Verdict.NATURAL,logs);
        if(grown.size()>=MIN_GROWN_LEAVES&&below==Cell.SOIL&&baseUpright)return new Plan(Verdict.GROWN,logs);
        return Plan.no(Verdict.NO_CROWN);
    }

    /**
     * The crown leaves left hanging once {@code felled} (now empty) is gone: leaves reached from the felled wood through
     * removable leaves within {@link #LEAF_REACH} steps (26-neighbourhood, so ragged crown tips come too), that no standing log holds within {@link #LEAF_HOLD} steps
     * and that are nearer the felled tree than any standing log. Natural leaves always qualify; persistent leaves of
     * the tree's own species only for a GROWN tree. Distances follow the vanilla leaf rule (face steps through leaves).
     */
    public static List<Pos> orphanLeaves(Grid g,Collection<Pos> felled,boolean grown){
        var fromTree=new LinkedHashMap<Long,Integer>();var cells=new HashMap<Long,Pos>();var queue=new ArrayDeque<Pos>();
        for(var f:felled){fromTree.put(key(f.x(),f.y(),f.z()),0);queue.add(f);}
        while(!queue.isEmpty()){var p=queue.poll();int d=fromTree.get(key(p.x(),p.y(),p.z()));if(d>=LEAF_REACH)continue;
            for(var f:AROUND){int x=p.x()+f[0],y=p.y()+f[1],z=p.z()+f[2];long k=key(x,y,z);if(fromTree.containsKey(k))continue;
                var c=g.at(x,y,z);if(!(c==Cell.NATURAL_LEAF||grown&&c==Cell.GROWN_LEAF))continue;
                fromTree.put(k,d+1);var n=new Pos(x,y,z);cells.put(k,n);queue.add(n);}}
        if(cells.isEmpty())return List.of();
        // Standing logs near the candidates, found through any leaves, then their own leaf distance.
        var explored=new HashMap<Long,Integer>();var sources=new LinkedHashSet<Pos>();
        for(var e:cells.entrySet()){explored.put(e.getKey(),0);queue.add(e.getValue());}
        while(!queue.isEmpty()){var p=queue.poll();int d=explored.get(key(p.x(),p.y(),p.z()));if(d>=LEAF_REACH)continue;
            for(var f:FACES){int x=p.x()+f[0],y=p.y()+f[1],z=p.z()+f[2];long k=key(x,y,z);if(explored.containsKey(k))continue;
                var c=g.at(x,y,z);if(c.anyLog()){sources.add(new Pos(x,y,z));explored.put(k,-1);continue;}
                if(!c.leaf())continue;explored.put(k,d+1);queue.add(new Pos(x,y,z));}}
        var fromLogs=new HashMap<Long,Integer>();
        for(var s:sources){fromLogs.put(key(s.x(),s.y(),s.z()),0);queue.add(s);}
        while(!queue.isEmpty()){var p=queue.poll();int d=fromLogs.get(key(p.x(),p.y(),p.z()));if(d>=LEAF_REACH)continue;
            for(var f:FACES){int x=p.x()+f[0],y=p.y()+f[1],z=p.z()+f[2];long k=key(x,y,z);if(fromLogs.containsKey(k)||!g.at(x,y,z).leaf())continue;
                fromLogs.put(k,d+1);queue.add(new Pos(x,y,z));}}
        var out=new ArrayList<Pos>();
        for(var e:cells.entrySet()){int df=fromTree.get(e.getKey());int dr=fromLogs.getOrDefault(e.getKey(),Integer.MAX_VALUE);
            if(dr>LEAF_HOLD&&dr>df)out.add(e.getValue());}
        return out;
    }

    static long key(int x,int y,int z){return ((long)(x&0x3FFFFFF)<<38)|((long)(z&0x3FFFFFF)<<12)|(y&0xFFF);}
    private FellingRules(){}
}
