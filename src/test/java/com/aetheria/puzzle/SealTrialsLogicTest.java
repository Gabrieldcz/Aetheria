package com.aetheria.puzzle;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class SealTrialsLogicTest {
    @Test void echoesNeverRepeatAStoneAndAnswerInOrder(){
        var seen=new HashSet<String>();
        for(long seed=0;seed<200;seed++){int[] s=MemoryEchoes.sequence(seed,0);seen.add(java.util.Arrays.toString(s));
            for(int i=1;i<s.length;i++)assertNotEquals(s[i-1],s[i]);
            int p=0;for(int v:s)p=MemoryEchoes.step(s,p,v);assertTrue(MemoryEchoes.done(s,p));
            assertEquals(-1,MemoryEchoes.step(s,0,(s[0]+1)%6));}
        assertTrue(seen.size()>=180);
    }
    @Test void everyRootPatchHasAWalkAndBadStepsGrowBack(){
        for(long seed=0;seed<200;seed++){var p=RootPath.patch(seed,0);
            assertTrue(RootPath.mossCount(p)>=16);
            var walk=RootPath.solve(p);assertNotNull(walk);
            List<Integer> trail=new ArrayList<>();for(int c:walk){trail=RootPath.step(p,trail,c);assertNotNull(trail);}
            assertTrue(RootPath.done(p,trail));
            assertNull(RootPath.step(p,List.of(walk.get(0)),walk.get(0)),"the same tile twice grows back");
            for(int c=0;c<RootPath.CELLS;c++)if(!p.moss()[c]){assertNull(RootPath.step(p,List.of(),c));break;}
        }
    }
    @Test void convergenceOrderIsAPermutationAndCluesAgree(){
        var orders=new HashSet<String>();
        for(long seed=0;seed<200;seed++){int[] o=ConvergenceVoices.order(seed);orders.add(java.util.Arrays.toString(o));
            assertEquals(5,java.util.Arrays.stream(o).distinct().count());
            int p=0;for(int s=1;s<=5;s++)assertEquals(s,o[ConvergenceVoices.place(seed,s)-1]);
            for(int v:o)p=ConvergenceVoices.strike(seed,p,v);assertEquals(5,p);}
        assertTrue(orders.size()>=60);
    }
}
