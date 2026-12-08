package com.aetheria.puzzle;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RisingOrderTest {
    @Test void followingTheMarksLightsEverySeal(){
        for(long s=0;s<40;s++){
            int[] o=RisingOrder.order(3,s);int mask=0;
            for(int marks=1;marks<=3;marks++){
                int seal=-1;for(int i=0;i<3;i++)if(RisingOrder.marks(o,i)==marks)seal=i;
                assertTrue(RisingOrder.accepts(o,mask,seal));mask|=1<<seal;
            }
            assertEquals(7,mask);assertEquals(-1,RisingOrder.next(o,mask));
        }
    }
    @Test void aWrongSealIsRefused(){
        int[] o={2,0,1};
        assertFalse(RisingOrder.accepts(o,0,0));assertTrue(RisingOrder.accepts(o,0,2));
        assertFalse(RisingOrder.accepts(o,1<<2,2),"a lit seal cannot be lit twice");
    }
    @Test void oldMasksOutOfOrderArePutOut(){
        int[] o={2,0,1};
        assertTrue(RisingOrder.valid(o,0));assertTrue(RisingOrder.valid(o,1<<2));assertTrue(RisingOrder.valid(o,(1<<2)|1));assertTrue(RisingOrder.valid(o,7));
        assertFalse(RisingOrder.valid(o,1),"seal 0 alone is not the start of 2,0,1");
        assertFalse(RisingOrder.valid(o,(1<<2)|(1<<1)));
    }
    @Test void everyOrderAppearsAcrossSeeds(){
        var seen=new java.util.HashSet<String>();
        for(long s=0;s<300;s++)seen.add(java.util.Arrays.toString(RisingOrder.order(3,s)));
        assertEquals(6,seen.size());
    }
}
