package com.aetheria.puzzle;

import org.junit.jupiter.api.Test;
import java.util.Arrays;
import java.util.HashSet;
import static org.junit.jupiter.api.Assertions.*;

class FoundersRiddleTest {
    @Test void theOrderFollowsTheCraftsOnTheTombs(){
        for(long seed=0;seed<200;seed++){
            int[] c=FoundersRiddle.crafts(seed,0),a=FoundersRiddle.arrival(seed,0),t=FoundersRiddle.tombs(seed,0);
            for(int k=0;k<4;k++)assertEquals(a[k],c[t[k]]);
            int[] s=t.clone();Arrays.sort(s);assertArrayEquals(new int[]{0,1,2,3},s);
        }
    }
    @Test void lightingInOrderSolvesAndAnySlipStartsOver(){
        for(long seed=0;seed<100;seed++){
            int[] t=FoundersRiddle.tombs(seed,0);int done=0;
            for(int tomb:t)done=FoundersRiddle.light(seed,0,done,tomb);
            assertEquals(FoundersRiddle.FOUNDERS,done);
            assertEquals(FoundersRiddle.WRONG,FoundersRiddle.light(seed,0,0,t[1]));
            assertEquals(FoundersRiddle.WRONG,FoundersRiddle.light(seed,0,3,t[0]));
        }
    }
    @Test void theAnswerChangesBetweenCitiesAndTurns(){
        var cities=new HashSet<String>();for(long seed=0;seed<80;seed++)cities.add(Arrays.toString(FoundersRiddle.tombs(seed,0)));
        assertTrue(cities.size()>=16,"answers seen: "+cities.size());
        var turns=new HashSet<String>();for(int turn=0;turn<10;turn++)turns.add(Arrays.toString(FoundersRiddle.tombs(7,turn)));
        assertTrue(turns.size()>=5);
    }
}
