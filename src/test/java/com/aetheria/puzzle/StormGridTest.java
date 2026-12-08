package com.aetheria.puzzle;

import org.junit.jupiter.api.Test;
import java.util.HashSet;
import static org.junit.jupiter.api.Assertions.*;

class StormGridTest {
    @Test void piecesOpenWhereTheyShould(){
        assertEquals(StormGrid.N|StormGrid.S,StormGrid.sides(StormGrid.STRAIGHT,0));
        assertEquals(StormGrid.E|StormGrid.W,StormGrid.sides(StormGrid.STRAIGHT,1));
        assertEquals(StormGrid.N|StormGrid.E,StormGrid.sides(StormGrid.BENT,0));
        assertEquals(StormGrid.E|StormGrid.S,StormGrid.sides(StormGrid.BENT,1));
        assertEquals(StormGrid.S|StormGrid.W,StormGrid.sides(StormGrid.BENT,2));
        assertEquals(StormGrid.W|StormGrid.N,StormGrid.sides(StormGrid.BENT,3));
    }
    @Test void everyLayoutStartsBrokenAndItsAnswerJoins(){
        for(long seed=0;seed<200;seed++){
            var l=StormGrid.layout(seed,0);
            assertFalse(StormGrid.connected(l.shape(),l.start(),l.entry(),l.exit()));
            assertTrue(StormGrid.connected(l.shape(),l.answer(),l.entry(),l.exit()));
        }
    }
    @Test void theSolverFindsAWayFromAnyStart(){
        for(long seed=0;seed<200;seed++){
            var l=StormGrid.layout(seed,0);
            int[] s=StormGrid.solve(l.shape(),l.start(),l.entry(),l.exit());
            assertNotNull(s);assertTrue(StormGrid.connected(l.shape(),s,l.entry(),l.exit()));
            int[] rot=l.start().clone();int guard=0;
            while(!StormGrid.connected(l.shape(),rot,l.entry(),l.exit())&&guard++<200){int h=StormGrid.hint(l.shape(),rot,l.entry(),l.exit());assertTrue(h>=0);rot[h]=(rot[h]+1)&3;}
            assertTrue(StormGrid.connected(l.shape(),rot,l.entry(),l.exit()),"the hints should lead home");
        }
    }
    @Test void layoutsVaryBetweenWorldsAndTurns(){
        var seen=new HashSet<String>();
        for(long seed=0;seed<40;seed++){var l=StormGrid.layout(seed,0);seen.add(java.util.Arrays.toString(l.shape())+l.entry()+l.exit());}
        assertTrue(seen.size()>=38);
        assertNotEquals(java.util.Arrays.toString(StormGrid.layout(9,0).shape()),java.util.Arrays.toString(StormGrid.layout(9,1).shape()));
    }
}
