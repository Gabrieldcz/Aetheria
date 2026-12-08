package com.aetheria.util;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HorizonGridTest {
    @Test void everyCellHoldsExactlyOneLandmark(){
        for(long seed:new long[]{0,1,24102026L,-777L}){
            for(int cx=-3;cx<=3;cx++)for(int cz=-3;cz<=3;cz++){
                int found=0;
                for(int x=0;x<HorizonGrid.CELL;x++)for(int z=0;z<HorizonGrid.CELL;z++)
                    if(HorizonGrid.holds(seed,cx*HorizonGrid.CELL+x,cz*HorizonGrid.CELL+z))found++;
                assertEquals(1,found,"seed "+seed+" cell "+cx+","+cz);
            }
        }
    }

    @Test void aboutTenInAThousandBlockSquareAndNeverCrowded(){
        for(long seed:new long[]{1,24102026L,777L,20261207L,9001L}){
            // 1000 x 1000 blocks = 62.5 chunks; count over several squares to average the edges out.
            for(int sq=0;sq<4;sq++){
                int x0=sq*200,z0=-sq*150,n=0;List<int[]> at=new ArrayList<>();
                for(int x=x0;x<x0+63;x++)for(int z=z0;z<z0+63;z++)if(HorizonGrid.holds(seed,x,z)){n++;at.add(new int[]{x,z});}
                assertTrue(n>=6&&n<=16,"seed "+seed+" square "+sq+": "+n);
                for(int i=0;i<at.size();i++)for(int j=i+1;j<at.size();j++){
                    int dx=Math.abs(at.get(i)[0]-at.get(j)[0]),dz=Math.abs(at.get(i)[1]-at.get(j)[1]);
                    assertTrue(Math.max(dx,dz)>=HorizonGrid.MIN_GAP,"too close: "+dx+","+dz);
                }
            }
        }
    }

    @Test void somethingIsAlwaysWithinSight(){
        // From any chunk, the nearest landmark is at most about one and a half cells away (in chunks, Chebyshev).
        long seed=24102026L;
        for(int x=-40;x<40;x+=3)for(int z=-40;z<40;z+=3){
            int best=Integer.MAX_VALUE;
            for(int cx=Math.floorDiv(x,HorizonGrid.CELL)-1;cx<=Math.floorDiv(x,HorizonGrid.CELL)+1;cx++)
                for(int cz=Math.floorDiv(z,HorizonGrid.CELL)-1;cz<=Math.floorDiv(z,HorizonGrid.CELL)+1;cz++){
                    int[] c=HorizonGrid.chosen(seed,cx,cz);best=Math.min(best,Math.max(Math.abs(c[0]-x),Math.abs(c[1]-z)));
                }
            assertTrue(best<=HorizonGrid.CELL-HorizonGrid.LO+1,"chunk "+x+","+z+" nearest "+best);
        }
    }

    @Test void rollIsStableAndSpread(){
        assertEquals(HorizonGrid.roll(5,3,4,1),HorizonGrid.roll(5,3,4,1));
        int low=0;for(int i=0;i<1000;i++){double r=HorizonGrid.roll(9,i,-i,2);assertTrue(r>=0&&r<1);if(r<.5)low++;}
        assertTrue(low>400&&low<600,"roll "+low);
    }
}
