package com.aetheria.puzzle;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MoonRingTest {
    @Test void touchingWaxesATileAndItsNeighbours(){
        assertArrayEquals(new int[]{1,1,0,0,1},MoonRing.touch(new int[5],0));
        assertArrayEquals(new int[]{0,0,0,0,0},MoonRing.touch(new int[]{3,3,0,0,3},0));
    }
    @Test void everyStateCanBeFilled(){
        var rnd=new java.util.Random(4);
        for(int t=0;t<300;t++){int[] ring=new int[5];for(int i=0;i<5;i++)ring[i]=rnd.nextInt(4);
            int[] n=MoonRing.solve(ring);assertNotNull(n);
            for(int i=0;i<5;i++)for(int k=0;k<n[i];k++)ring=MoonRing.touch(ring,i);
            assertTrue(MoonRing.solved(ring));}
    }
    @Test void scramblesAreNearAndNeverSolved(){
        var seen=new java.util.HashSet<String>();
        for(long s=0;s<100;s++)for(int turn=0;turn<3;turn++){int[] r=MoonRing.scramble(s,turn);assertFalse(MoonRing.solved(r));
            int[] n=MoonRing.solve(r);int sum=0;for(int v:n)sum+=v;assertTrue(sum<=9,"at most nine touches: "+sum);seen.add(java.util.Arrays.toString(r));}
        assertTrue(seen.size()>=15,"distinct starts: "+seen.size());
    }
    @Test void followingTheHintFillsTheRing(){
        int[] r=MoonRing.scramble(77,0);int steps=0;
        while(!MoonRing.solved(r)){r=MoonRing.touch(r,MoonRing.hint(r));assertTrue(++steps<=9);}
        assertEquals(-1,MoonRing.hint(r));
    }
}
