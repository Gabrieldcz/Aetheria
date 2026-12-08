package com.aetheria.puzzle;

import org.junit.jupiter.api.Test;
import java.util.Arrays;
import java.util.HashSet;
import static org.junit.jupiter.api.Assertions.*;

class CryptBellsTest {
    @Test void everyCountHasExactlyOneTomb(){
        for(long seed=0;seed<300;seed++)for(int turn=0;turn<3;turn++){
            int k=CryptBells.tolls(seed,turn);assertTrue(k>=1&&k<=4);
            int[] c=CryptBells.candles(seed,turn);int[] s=c.clone();Arrays.sort(s);assertArrayEquals(new int[]{1,2,3,4},s);
            assertEquals(k,c[CryptBells.rightTomb(seed,turn)]);
        }
    }
    @Test void countsAndTombsVaryBetweenCryptsAndTurns(){
        var tolls=new HashSet<Integer>();var tombs=new HashSet<Integer>();var layouts=new HashSet<String>();
        for(long seed=0;seed<60;seed++){tolls.add(CryptBells.tolls(seed,0));tombs.add(CryptBells.rightTomb(seed,0));layouts.add(Arrays.toString(CryptBells.candles(seed,0)));}
        assertEquals(4,tolls.size());assertEquals(4,tombs.size());assertTrue(layouts.size()>=12);
        var turns=new HashSet<String>();for(int turn=0;turn<10;turn++)turns.add(Arrays.toString(CryptBells.candles(5,turn))+CryptBells.tolls(5,turn));
        assertTrue(turns.size()>=4,"a new turn should deal a new count");
    }
    @Test void notesAreDistinctFarApartAndInRange(){
        for(long seed=0;seed<300;seed++){
            int[] n=CryptBells.notes(seed,0);int[] s=n.clone();Arrays.sort(s);
            assertTrue(s[0]>=0&&s[3]<=24,Arrays.toString(n));
            for(int i=1;i<s.length;i++)assertTrue(s[i]-s[i-1]>=CryptBells.MIN_GAP,Arrays.toString(n));
            assertTrue(CryptBells.pitch(s[0])>=.5F&&CryptBells.pitch(s[3])<=2F);
        }
    }
    @Test void ringingFromDeepToHighSolvesAndAnySlipStartsOver(){
        var orders=new HashSet<String>();
        for(long seed=0;seed<100;seed++){
            int[] n=CryptBells.notes(seed,0);int[] o=CryptBells.order(n);orders.add(Arrays.toString(o));
            for(int i=1;i<o.length;i++)assertTrue(n[o[i]]>n[o[i-1]]);
            int done=0;for(int b:o)done=CryptBells.ring(n,done,b);
            assertEquals(CryptBells.BELLS,done);
            assertEquals(CryptBells.WRONG,CryptBells.ring(n,0,o[1]));
            assertEquals(CryptBells.WRONG,CryptBells.ring(n,2,o[0]));
            assertEquals(CryptBells.WRONG,CryptBells.ring(n,CryptBells.BELLS,o[0]));
        }
        assertTrue(orders.size()>=12,"the order should change between crypts");
    }
}
