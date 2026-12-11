package com.aetheria.util;

import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.ChunkPos;
import java.util.Comparator;

/**
 * Carrega chunks distantes sem travar o servidor. {@code world.getChunk(x, z)} num chunk que ninguém gerou ainda
 * o constrói na thread do servidor: uma cidade, capital ou santuário amostrando locais a 1-2 km de distância congelava o jogo inteiro por
 * 3-16 segundos. Um ticket, em vez disso, entrega o trabalho às threads de geração do mundo; quem chama pergunta de novo num tick posterior e
 * só lê os blocos quando todos os chunks estiverem carregados. O ticket expira sozinho e nunca é salvo.
 * <p>"In" means the whole chunk is there ({@link #whole}). {@code isChunkLoaded} only says a ticket wants the chunk: it
 * answered yes as soon as the ticket was added, and the next getChunk generated the site on the server thread anyway
 * (9.1 s with the second seal sanctuary, run warm1, 11/12; 8-10 s at the first sanctuary in the F8 walks).
 */
public final class ChunkPrefetch {
    private ChunkPrefetch(){}
    private static final ChunkTicketType<ChunkPos> FETCH=ChunkTicketType.create("aetheria_prefetch",Comparator.comparingLong(ChunkPos::toLong),400);

    /** Verdadeiro quando os chunks que contêm cada coluna de blocos {x, z} estão carregados; caso contrário, solicita os que faltam. */
    public static boolean ready(ServerWorld w,int[][] columns){
        boolean all=true;
        for(int[] c:columns){
            int cx=c[0]>>4,cz=c[1]>>4;
            if(whole(w,cx,cz))continue;
            all=false;var at=new ChunkPos(cx,cz);w.getChunkManager().addTicket(FETCH,at,0,at);
        }
        return all;
    }
    /** Verdadeiro quando todo chunk do quadrado de raio {@code r} em blocos ao redor de (x, z) está carregado; também o mantém carregado. */
    public static boolean area(ServerWorld w,int x,int z,int r){
        boolean all=true;
        for(int cx=(x-r)>>4;cx<=(x+r)>>4;cx++)for(int cz=(z-r)>>4;cz<=(z+r)>>4;cz++){
            var at=new ChunkPos(cx,cz);
            // Renova o ticket a cada poucos segundos para que os chunks fiquem carregados enquanto um trabalho roda, mesmo sem jogador por perto.
            if(!whole(w,cx,cz)){all=false;w.getChunkManager().addTicket(FETCH,at,0,at);}
            else if(w.getTime()%100==0)w.getChunkManager().addTicket(FETCH,at,0,at);
        }
        return all;
    }
    /** The chunk is generated and loaded whole (reading it costs nothing on the server thread). */
    public static boolean whole(ServerWorld w,int cx,int cz){return w.getChunkManager().getWorldChunk(cx,cz)!=null;}
}
