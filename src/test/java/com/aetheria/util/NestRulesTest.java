package com.aetheria.util;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class NestRulesTest {
    @Test void onlyInTheDarkHours(){
        assertFalse(NestRules.night(6000));assertFalse(NestRules.night(12999));
        assertTrue(NestRules.night(13000));assertTrue(NestRules.night(18000));
        assertFalse(NestRules.night(22000),"too near dawn to dig");
        assertTrue(NestRules.night(24000L*5+18000),"any day");
    }
    @Test void anArrivalNeedsABeachARoomAndTheRoll(){
        assertTrue(NestRules.arrive(18000,true,0,0));
        assertFalse(NestRules.arrive(6000,true,0,0));
        assertFalse(NestRules.arrive(18000,false,0,0));
        assertFalse(NestRules.arrive(18000,true,NestRules.MAX_NEAR,0));
        assertFalse(NestRules.arrive(18000,true,0,1));
    }
}
