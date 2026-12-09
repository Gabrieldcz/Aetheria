package com.aetheria.util;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MirageRulesTest {
    @Test void onlyInTheHotHoursOfAClearDay(){
        assertTrue(MirageRules.hot(6000,false));
        assertTrue(MirageRules.hot(24000*3+2500,false));
        assertFalse(MirageRules.hot(6000,true));
        assertFalse(MirageRules.hot(500,false));
        assertFalse(MirageRules.hot(13000,false));
    }

    @Test void itCanNeverBeReached(){
        assertEquals(0,MirageRules.fade(10));
        assertEquals(0,MirageRules.fade(MirageRules.NEAR));
        assertTrue(MirageRules.fade(40)>0&&MirageRules.fade(40)<1);
        assertEquals(1,MirageRules.fade(MirageRules.PLACE));
        assertTrue(MirageRules.fade(130)<1);
        assertEquals(0,MirageRules.fade(MirageRules.FAR));
        // it only grows fainter as one walks up to it
        float last=1;for(double d=MirageRules.FULL;d>=MirageRules.NEAR;d-=1){float f=MirageRules.fade(d);assertTrue(f<=last);last=f;}
    }

    @Test void theHeatTremblesALittle(){
        float lo=0,hi=0;boolean moved=false;float first=MirageRules.shimmer(0,0,3);
        for(int t=0;t<400;t++){float s=MirageRules.shimmer(t,.5F,3);lo=Math.min(lo,s);hi=Math.max(hi,s);if(Math.abs(s-first)>.05)moved=true;}
        assertTrue(moved);
        assertTrue(hi<=.3&&lo>=-.3,"tremor "+lo+".."+hi);
        assertNotEquals(MirageRules.shimmer(10,0,0),MirageRules.shimmer(10,0,5),1e-4);
    }
}
