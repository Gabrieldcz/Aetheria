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
    @Test void everyEmberRingLightsAndTheHintsLeadHome(){
        for(int l=0;l<=RingEmbers.ALL;l++){int s=RingEmbers.solve(l);int x=l;for(int i=0;i<8;i++)if((s>>i&1)==1)x=RingEmbers.touch(x,i);assertEquals(RingEmbers.ALL,x);}
        for(long seed=0;seed<100;seed++){int l=RingEmbers.deal(seed,0);int g=0;while(l!=RingEmbers.ALL&&g++<10)l=RingEmbers.touch(l,RingEmbers.hint(l));assertEquals(RingEmbers.ALL,l);}
        assertEquals(0b10000011,RingEmbers.touch(0,0));
    }
    @Test void tankDealsAreReachableAndPoursKeepTheWater(){
        assertArrayEquals(new int[]{3,5,0},TideTanks.pour(new int[]{8,5,3},new int[]{8,0,0},0,1));
        assertArrayEquals(new int[]{3,2,3},TideTanks.pour(new int[]{8,5,3},new int[]{3,5,0},1,2));
        for(long seed=0;seed<100;seed++){var d=TideTanks.deal(seed,0);int[] w=d.start();var plan=TideTanks.solve(d.cap(),w,d.goal());
            assertTrue(plan.size()>=4&&plan.size()<=9);for(int[] p:plan){w=TideTanks.pour(d.cap(),w,p[0],p[1]);assertEquals(d.cap()[0],w[0]+w[1]+w[2]);}
            assertTrue(TideTanks.done(w,d.goal()));}
    }
    @Test void mirrorsBendTheBeamAndEveryDealReachesItsEye(){
        boolean[] m=new boolean[25];int[] lean=new int[25];
        assertEquals(5+2,VoidMirrors.trace(m,lean,2,null),"no mirror: straight across");
        m[12]=true;lean[12]=0;assertEquals(2,VoidMirrors.trace(m,lean,2,null),"/ turns an eastward beam north");
        lean[12]=1;assertEquals(12,VoidMirrors.trace(m,lean,2,null),"\\ turns it south");
        for(long seed=0;seed<60;seed++){var d=VoidMirrors.deal(seed,0);assertNotEquals(d.eye(),VoidMirrors.trace(d.mirror(),d.start(),d.row(),null));
            int[] l=d.start().clone();int g=0;while(VoidMirrors.trace(d.mirror(),l,d.row(),null)!=d.eye()&&g++<10){int h=VoidMirrors.hint(d.mirror(),l,d.row(),d.eye());assertTrue(d.mirror()[h]);l[h]^=1;}
            assertEquals(d.eye(),VoidMirrors.trace(d.mirror(),l,d.row(),null));}
    }
    @Test void vaultDealsStartOffAndVary(){
        var seen=new HashSet<String>();
        for(long seed=0;seed<200;seed++){var d=VaultCombination.deal(seed,0);assertTrue(VaultCombination.wrong(d.start(),d.answer())>=2);seen.add(java.util.Arrays.toString(d.answer()));
            int[] dials=d.start().clone();for(int i=0;i<4;i++)dials[i]=(dials[i]+VaultCombination.turns(dials[i],d.answer()[i]))%6;
            assertEquals(0,VaultCombination.wrong(dials,d.answer()));assertEquals(-1,VaultCombination.hint(dials,d.answer()));}
        assertTrue(seen.size()>=150);
        assertEquals(5,VaultCombination.turns(1,0));
    }
}
