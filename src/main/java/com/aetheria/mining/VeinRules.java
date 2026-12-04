package com.aetheria.mining;

import java.util.*;

/**
 * Vein-mining geometry with no Minecraft types, so it runs on a fake grid in tests.
 *
 * <p>An ore is anything in the {@code c:ores} tag or whose id ends in {@code _ore} (ancient debris too), which covers the
 * mod's own aetherite, embersteel and gem ores. Its kind is its id without the {@code deepslate_} prefix, so iron ore
 * and deepslate iron ore are one vein. The vein is every block of the broken block's kind reached through the
 * 26-neighbourhood, nearest first, at most {@link #MAX_BLOCKS} blocks counting the broken one and at most
 * {@link #REACH} blocks from it on any axis.</p>
 */
public final class VeinRules {
    public static final int MAX_BLOCKS=64,REACH=16;
    /** The vein kind of the block at a cell, or null when it is no ore (or not loaded). */
    public interface Grid{String kindAt(int x,int y,int z);}
    public record Pos(int x,int y,int z){}
    private static final int[][] AROUND=new int[26][];
    static{int i=0;for(int dx=-1;dx<=1;dx++)for(int dy=-1;dy<=1;dy++)for(int dz=-1;dz<=1;dz++)if(dx!=0||dy!=0||dz!=0)AROUND[i++]=new int[]{dx,dy,dz};}

    /** True for an ore block: tagged {@code c:ores}, or named like one. */
    public static boolean ore(String path,boolean tagged){return tagged||path.endsWith("_ore")||path.equals("ancient_debris");}
    /** "minecraft:deepslate_iron_ore" and "minecraft:iron_ore" are both "minecraft:iron_ore". */
    public static String kind(String id){
        int c=id.indexOf(':');String ns=c<0?"minecraft":id.substring(0,c),path=c<0?id:id.substring(c+1);
        if(path.startsWith("deepslate_"))path=path.substring("deepslate_".length());
        return ns+":"+path;
    }

    /** The other blocks of the vein whose block at o (of {@code kind}) was just broken, nearest first; at most cap-1. */
    public static List<Pos> plan(Grid g,int ox,int oy,int oz,String kind,int cap){
        var out=new ArrayList<Pos>();if(kind==null||cap<=1)return out;
        var seen=new HashSet<Long>();var queue=new ArrayDeque<Pos>();
        seen.add(key(ox,oy,oz));queue.add(new Pos(ox,oy,oz));
        while(!queue.isEmpty()){var p=queue.poll();
            for(var d:AROUND){int x=p.x()+d[0],y=p.y()+d[1],z=p.z()+d[2];
                if(Math.abs(x-ox)>REACH||Math.abs(y-oy)>REACH||Math.abs(z-oz)>REACH||!seen.add(key(x,y,z))||!kind.equals(g.kindAt(x,y,z)))continue;
                var n=new Pos(x,y,z);out.add(n);if(out.size()>=cap-1)return out;queue.add(n);}}
        return out;
    }

    /**
     * How many of {@code planned} extra blocks the tool can still take at 1 durability each, keeping one use for the
     * broken block's own wear (applied after the vein) and stopping one short of breaking.
     */
    public static int affordable(int planned,boolean damageable,int damage,int maxDamage){
        if(!damageable)return planned;
        return Math.max(0,Math.min(planned,maxDamage-damage-2));
    }

    static long key(int x,int y,int z){return ((long)(x&0x3FFFFFF)<<38)|((long)(z&0x3FFFFFF)<<12)|(y&0xFFF);}
    private VeinRules(){}
}
