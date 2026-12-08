package com.aetheria.puzzle;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

class DialRulesTest {
    @Test void everyStoneIsFoundFromItsOwnBlock(){
        var seen=new HashSet<String>();
        for(int h=0;h<12;h++){int[] s=DialRules.stoneXZ(h);assertEquals(h,DialRules.stone(s[0],s[1]));seen.add(s[0]+","+s[1]);}
        assertEquals(12,seen.size());
        assertEquals(-1,DialRules.stone(0,0));
    }
    @Test void handsPointAtTwoDifferentHoursAndVary(){
        var pairs=new HashSet<String>();
        for(long s=0;s<300;s++){int[] h=DialRules.hands(s);assertNotEquals(h[0],h[1]);assertNotEquals(DialRules.HOURGLASS,h[0]);assertNotEquals(DialRules.HOURGLASS,h[1]);pairs.add(h[0]+"-"+h[1]);}
        assertTrue(pairs.size()>60);
    }
    @Test void aHandRunsTowardItsStone(){
        for(int h=0;h<12;h++){var cells=DialRules.hand(h,DialRules.LONG_HAND);int[] end=cells.get(cells.size()-1),s=DialRules.stoneXZ(h);
            double along=(end[0]*s[0]+end[1]*s[1])/Math.hypot(s[0],s[1]);assertTrue(along>13,"hand "+h+" ends "+along);
            for(var c:cells)assertTrue(Math.hypot(c[0],c[1])<16,"hand stays off the stones");}
    }
    @Test void fireOrdersAreTheFourFireStonesAndChangePerTurn(){
        var orders=new HashSet<String>();
        for(int turn=0;turn<40;turn++){int[] o=DialRules.fireOrder(5,turn);int[] sorted=o.clone();java.util.Arrays.sort(sorted);
            assertArrayEquals(DialRules.FIRES,sorted);orders.add(java.util.Arrays.toString(o));}
        assertTrue(orders.size()>10);
    }
}
