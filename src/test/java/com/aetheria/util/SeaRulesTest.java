package com.aetheria.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SeaRulesTest {
    @Test void reefsAreDensestAndNothingPassesTheCap(){
        int reef=SeaRules.schoolsWanted(true,true,true,false,8),cold=SeaRules.schoolsWanted(true,true,false,true,8),open=SeaRules.schoolsWanted(true,true,false,false,8);
        assertTrue(reef>open&&open>cold,reef+" "+open+" "+cold);
        for(boolean a:new boolean[]{true,false})for(boolean b:new boolean[]{true,false})for(boolean w:new boolean[]{true,false})for(int d:new int[]{0,10,40})
            assertTrue(SeaRules.schoolsWanted(a,b,w,!w,d)<=SeaRules.MAX_SCHOOLS);
        assertEquals(0,SeaRules.schoolsWanted(false,false,false,false,0));
    }
    @Test void theDeepAndTheNightGlow(){
        assertEquals(5,SeaRules.species(35,true,false,false,0));
        assertEquals(5,SeaRules.species(15,false,false,true,0));
        assertNotEquals(5,SeaRules.species(15,false,false,false,0));
        assertTrue(SeaRules.species(5,true,false,false,7)>=1&&SeaRules.species(5,true,false,false,7)<=4);
        assertEquals(1,SeaRules.glowOdds(12,true));
        assertEquals(0,SeaRules.glowOdds(5,false));
    }
    @Test void shoalsAreBiggerThanBefore(){
        for(int r=0;r<50;r++){assertTrue(SeaRules.shoalSize(0,r)>=18);assertTrue(SeaRules.shoalSize(2,r)>=7);assertTrue(SeaRules.shoalSize(0,r)<=35);}
    }
    @Test void predatorsAreKnown(){
        assertTrue(SeaRules.predator("great_white_shark"));assertTrue(SeaRules.predator("orca"));assertTrue(SeaRules.predator("drowned"));
        assertFalse(SeaRules.predator("cod"));assertFalse(SeaRules.predator(null));
    }
    @Test void leapsAndSprayOnlyAtTheSurface(){
        assertEquals(0,SeaRules.leapEvery(true,true,true));assertTrue(SeaRules.leapEvery(false,true,true)<SeaRules.leapEvery(false,true,false));
        assertEquals(0,SeaRules.spray(false,false,true,true));assertTrue(SeaRules.spray(true,true,true,true)>SeaRules.spray(true,false,true,true));
        assertEquals(0,SeaRules.spray(true,true,true,false));
        assertEquals(0,SeaRules.crestOdds(false,false,true,true));assertEquals(0,SeaRules.crestOdds(true,true,false,true));
        assertTrue(SeaRules.crestOdds(true,true,true,true)<SeaRules.crestOdds(true,false,true,true),"thunder breaks crests more often");
    }
}
