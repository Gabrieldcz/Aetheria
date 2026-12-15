package com.aetheria.util;

import static org.junit.jupiter.api.Assertions.*;

import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class LoadedAroundTest {
    private static String side(int x,int z){return LoadedAround.side(x,z).stream().map(c->c[0]+","+c[1]).collect(Collectors.joining(" "));}

    @Test void aColumnTouchesOnlyTheChunksItsNeighboursStandIn(){
        assertEquals("",side(5,9));
        assertEquals("-1,0",side(0,9));assertEquals("1,0",side(15,9));
        assertEquals("0,-1",side(5,0));assertEquals("0,1",side(5,15));
        assertEquals("1,0 0,1",side(15,15));
    }
    @Test void itHoldsWestAndNorthOfTheOrigin(){
        assertEquals("0,-1",side(-1,-5));   // block -1 is the east edge of chunk -1
        assertEquals("-2,-1",side(-16,-5));
    }
    /** Every neighbour of every column of a chunk is in the chunk itself or in the list. */
    @Test void noNeighbourIsForgotten(){
        for(int x=-32;x<-16;x++)for(int z=16;z<32;z++){
            var known=side(x,z);
            for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                int cx=(x+d[0])>>4,cz=(z+d[1])>>4;
                assertTrue(cx==x>>4&&cz==z>>4||known.contains(cx+","+cz),x+" "+z);
            }
        }
    }
}
