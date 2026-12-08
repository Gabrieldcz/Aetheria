package com.aetheria.puzzle;

import org.junit.jupiter.api.Test;
import java.util.HashSet;
import static org.junit.jupiter.api.Assertions.*;

class JudgementRingsTest {
    @Test void aSealMovesItsRingOnceAndTheNextTwice(){
        assertArrayEquals(new int[]{1,2,0},JudgementRings.touch(new int[]{0,0,0},0));
        assertArrayEquals(new int[]{0,1,2},JudgementRings.touch(new int[]{0,0,0},1));
        assertArrayEquals(new int[]{2,0,1},JudgementRings.touch(new int[]{0,0,0},2));
        assertArrayEquals(new int[]{0,1,0},JudgementRings.touch(new int[]{7,7,0},0));
    }
    @Test void everyStartHasAnAnswer(){
        for(int a=0;a<8;a++)for(int b=0;b<8;b++)for(int c=0;c<8;c++){
            int[] start={a,b,c},target={3,5,1};int[] p=JudgementRings.solve(start,target);int[] l=start.clone();
            for(int s=0;s<3;s++)for(int k=0;k<p[s];k++)l=JudgementRings.touch(l,s);
            assertArrayEquals(target,l);
        }
    }
    @Test void dealsAreFairAndTheHintsLeadHome(){
        for(long seed=0;seed<300;seed++){
            var d=JudgementRings.deal(seed,0);int[] p=JudgementRings.solve(d.start(),d.target());int n=p[0]+p[1]+p[2];
            assertTrue(n>=5&&n<=14,"answer length "+n);assertFalse(JudgementRings.solved(d.start(),d.target()));
            int[] l=d.start();int guard=0;
            while(!JudgementRings.solved(l,d.target())&&guard++<30)l=JudgementRings.touch(l,JudgementRings.hint(l,d.target()));
            assertTrue(JudgementRings.solved(l,d.target()));
        }
    }
    @Test void dealsVaryBetweenWorldsAndTurns(){
        var seen=new HashSet<String>();
        for(long seed=0;seed<40;seed++){var d=JudgementRings.deal(seed,0);seen.add(java.util.Arrays.toString(d.start())+java.util.Arrays.toString(d.target()));}
        assertTrue(seen.size()>=36);
        var a=JudgementRings.deal(5,0);var b=JudgementRings.deal(5,1);
        assertFalse(java.util.Arrays.equals(a.start(),b.start())&&java.util.Arrays.equals(a.target(),b.target()));
    }
    @Test void dealsVaryBetweenPlaces(){
        // Places differ in the high bits of the seed (BlockPos.asLong packs x at bit 38): the lights must still vary.
        var seen=new HashSet<String>();
        for(int x=0;x<40;x++){long seed=10102026L^net.minecraft.util.math.BlockPos.asLong(x*200,100,0)*0x2545F4914F6CDD1DL;
            seen.add(java.util.Arrays.toString(JudgementRings.deal(seed,0).start()));}
        assertTrue(seen.size()>=30,"distinct starts "+seen.size());
    }
}
