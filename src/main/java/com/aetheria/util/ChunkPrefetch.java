package com.aetheria.util;

import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.ChunkPos;
import java.util.Comparator;

/**
 * Brings far chunks in without stalling the server. {@code world.getChunk(x, z)} on a chunk nobody has generated yet
 * builds it on the server thread: a city, capital or sanctuary sampling sites 1-2 km away froze the whole game for
 * 3-16 seconds. A ticket instead hands the work to the world-generation threads; callers ask again on a later tick and
 * read the blocks only once every chunk is in. The ticket expires by itself and is never saved.
 */
public final class ChunkPrefetch {
    private ChunkPrefetch(){}
    private static final ChunkTicketType<ChunkPos> FETCH=ChunkTicketType.create("aetheria_prefetch",Comparator.comparingLong(ChunkPos::toLong),400);

    /** True once the chunks holding every block column {x, z} are loaded; otherwise requests the missing ones. */
    public static boolean ready(ServerWorld w,int[][] columns){
        boolean all=true;
        for(int[] c:columns){
            int cx=c[0]>>4,cz=c[1]>>4;
            if(w.getChunkManager().isChunkLoaded(cx,cz))continue;
            all=false;var at=new ChunkPos(cx,cz);w.getChunkManager().addTicket(FETCH,at,0,at);
        }
        return all;
    }
    /** True once every chunk of the square of block radius {@code r} around (x, z) is loaded; also keeps it loaded. */
    public static boolean area(ServerWorld w,int x,int z,int r){
        boolean all=true;
        for(int cx=(x-r)>>4;cx<=(x+r)>>4;cx++)for(int cz=(z-r)>>4;cz<=(z+r)>>4;cz++){
            var at=new ChunkPos(cx,cz);
            // Refresh the ticket every few seconds so the chunks stay while a job runs, even with no player near.
            if(!w.getChunkManager().isChunkLoaded(cx,cz)){all=false;w.getChunkManager().addTicket(FETCH,at,0,at);}
            else if(w.getTime()%100==0)w.getChunkManager().addTicket(FETCH,at,0,at);
        }
        return all;
    }
}
