package com.aetheria.puzzle;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PressureBalanceTest {
    @Test void everyTargetIsReachableFromEveryState(){
        for(int w=0;w<5;w++)for(int e=0;e<5;e++)for(int tw=1;tw<5;tw++)for(int te=1;te<5;te++)
            assertNotNull(PressureBalance.solve(new int[]{w,e},new int[]{tw,te}),w+","+e+" -> "+tw+","+te);
    }
    @Test void followingTheHintOpensTheGate(){
        for(long seed=0;seed<200;seed++){
            int[] t=PressureBalance.target(seed),l={0,0};int turns=0;
            assertTrue(t[0]>=1&&t[0]<=4&&t[1]>=1&&t[1]<=4);
            while(!PressureBalance.open(l,t)){l=PressureBalance.turn(l,PressureBalance.hint(l,t));assertTrue(++turns<=8);}
            assertEquals(-1,PressureBalance.hint(l,t));
        }
    }
    @Test void valvesMoveBothTanksAndWrap(){
        assertArrayEquals(new int[]{1,2},PressureBalance.turn(new int[]{0,0},0));
        assertArrayEquals(new int[]{2,1},PressureBalance.turn(new int[]{0,0},1));
        assertArrayEquals(new int[]{0,1},PressureBalance.turn(new int[]{4,4},0));
        assertArrayEquals(new int[]{0,0},PressureBalance.turn(new int[]{3,2},2));
    }
    @Test void targetsVaryBySeed(){
        var seen=new java.util.HashSet<String>();
        for(long s=0;s<500;s++)seen.add(java.util.Arrays.toString(PressureBalance.target(s)));
        assertEquals(16,seen.size());
    }
}
