package com.aetheria.util;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DesertNightRulesTest {
    @Test void theColdComesOnlyOutOnTheDunesAtNight(){
        assertTrue(DesertNightRules.chilled(18000,true,true,false,true));
        assertFalse(DesertNightRules.chilled(6000,true,true,false,true),"day");
        assertFalse(DesertNightRules.chilled(12500,true,true,false,true),"dusk");
        assertFalse(DesertNightRules.chilled(18000,false,true,false,true),"elsewhere");
        assertFalse(DesertNightRules.chilled(18000,true,false,false,true),"under a roof");
        assertFalse(DesertNightRules.chilled(18000,true,true,true,true),"by a fire");
        assertFalse(DesertNightRules.chilled(18000,true,true,false,false),"in leather");
        assertTrue(DesertNightRules.chilled(24000*5+14000,true,true,false,true));
    }

    @Test void itChillsButNeverHurts(){
        // the game takes 2 a tick; follow a whole night of it
        int f=0;for(int t=0;t<2000;t++){f=DesertNightRules.next(f,true);f=Math.max(0,f-2);}
        assertEquals(DesertNightRules.CHILL_CAP,f);
        assertTrue(f<140,"the game hurts from 140");
        int warm=DesertNightRules.next(f,false);assertEquals(f,warm,"warmed, only the game's thaw runs");
        int climb=0,ticks=0;while(climb<DesertNightRules.CHILL_CAP){climb=Math.max(0,DesertNightRules.next(climb,true)-2);ticks++;}
        assertTrue(ticks>=100&&ticks<=160,"about six seconds to the cap, was "+ticks);
    }

    @Test void theBonesRiseNowAndThenAndNotTooMany(){
        assertTrue(DesertNightRules.rise(18000,true,false,0,0));
        assertFalse(DesertNightRules.rise(18000,true,false,0,1));
        assertFalse(DesertNightRules.rise(6000,true,false,0,0));
        assertFalse(DesertNightRules.rise(18000,false,false,0,0));
        assertFalse(DesertNightRules.rise(18000,true,true,0,0),"peaceful");
        assertFalse(DesertNightRules.rise(18000,true,false,DesertNightRules.RISEN_NEAR,0));
        int hits=0;for(int r=0;r<1000;r++)if(DesertNightRules.rise(18000,true,false,0,r))hits++;
        assertEquals(1000/DesertNightRules.RISE_ODDS,hits);
    }
}
