package com.aetheria.puzzle;

import org.junit.jupiter.api.Test;
import java.util.HashSet;
import static org.junit.jupiter.api.Assertions.*;

class GridLightsTest {
    @Test void aStepTurnsTheStoneAndItsNeighbours(){
        assertEquals((1<<0)|(1<<1)|(1<<3),GridLights.pattern(0));
        assertEquals((1<<4)|(1<<1)|(1<<3)|(1<<5)|(1<<7),GridLights.pattern(4));
        assertEquals((1<<8)|(1<<7)|(1<<5),GridLights.pattern(8));
        for(int i=0;i<9;i++)assertEquals(0x1FF,GridLights.step(GridLights.step(0x1FF,i),i));
    }
    @Test void everyFloorHasASolution(){
        for(int lit=0;lit<=GridLights.ALL;lit++){
            int s=GridLights.solve(lit);assertTrue(s>=0,"stuck at "+lit);
            int l=lit;for(int i=0;i<9;i++)if((s>>i&1)!=0)l=GridLights.step(l,i);
            assertTrue(GridLights.solved(l));
        }
    }
    @Test void scramblesStartUnsolvedAndVary(){
        var seen=new HashSet<Integer>();
        for(long seed=0;seed<200;seed++){int lit=GridLights.scramble(seed,0);assertFalse(GridLights.solved(lit));
            int n=Integer.bitCount(GridLights.solve(lit));assertTrue(n>=1&&n<=4,"steps "+n);seen.add(lit);}
        assertTrue(seen.size()>=60,"floors seen: "+seen.size());
        var turns=new HashSet<Integer>();for(int t=0;t<10;t++)turns.add(GridLights.scramble(3,t));assertTrue(turns.size()>=6);
    }
    @Test void theHintLeadsHome(){
        for(long seed=0;seed<100;seed++){int lit=GridLights.scramble(seed,0),guard=0;
            while(!GridLights.solved(lit)&&guard++<9)lit=GridLights.step(lit,GridLights.hint(lit));
            assertTrue(GridLights.solved(lit));assertEquals(-1,GridLights.hint(lit));}
    }
}
