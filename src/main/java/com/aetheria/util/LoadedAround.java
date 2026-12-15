package com.aetheria.util;

import net.minecraft.block.Block;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/**
 * A block set with its neighbours told also reads them, and on the edge of a chunk the one beyond may not be loaded: the
 * server thread then loads (or generates) it inside the tick. QA f11-semcap1 caught it waiting there (jstack): a cleared dungeon
 * entrance, World.setBlockState > updateNeighbors > getChunk.
 */
public final class LoadedAround {
    private LoadedAround(){}
    /** True when the column's chunk and those of its four neighbours are loaded; never loads one. */
    public static boolean all(ServerWorld w,int x,int z){
        int cx=x>>4,cz=z>>4;var m=w.getChunkManager();
        return m.getWorldChunk(cx,cz)!=null&&side(x,z).stream().allMatch(c->m.getWorldChunk(c[0],c[1])!=null);
    }
    /** The neighbouring chunks a column touches: none inside a chunk, one on its side, two in its corner. */
    static java.util.List<int[]> side(int x,int z){
        int lx=x&15,lz=z&15,cx=x>>4,cz=z>>4;
        if(lx!=0&&lx!=15&&lz!=0&&lz!=15)return java.util.List.of();
        var l=new java.util.ArrayList<int[]>(2);
        if(lx==0)l.add(new int[]{cx-1,cz});else if(lx==15)l.add(new int[]{cx+1,cz});
        if(lz==0)l.add(new int[]{cx,cz-1});else if(lz==15)l.add(new int[]{cx,cz+1});
        return l;
    }
    /** The usual flags, or the ones that leave the neighbours alone while one of them is not loaded. */
    public static int flags(ServerWorld w,BlockPos p){return all(w,p.getX(),p.getZ())?Block.NOTIFY_ALL:Block.NOTIFY_LISTENERS|Block.FORCE_STATE;}
}
