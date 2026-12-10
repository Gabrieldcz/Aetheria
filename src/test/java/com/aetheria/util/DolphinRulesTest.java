package com.aetheria.util;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DolphinRulesTest {
    @Test void companyIsABoatOrASwimmerNearTheSurfaceAtSea(){
        assertTrue(DolphinRules.company(true,false,0,true));
        assertTrue(DolphinRules.company(false,true,2,true));
        assertFalse(DolphinRules.company(false,true,12,true),"a diver deep down is left alone");
        assertFalse(DolphinRules.company(true,false,0,false),"not on a river or a lake");
        assertFalse(DolphinRules.company(false,false,0,true),"standing on a raft of blocks is not company");
    }
    @Test void dolphinsSwimOnBothSidesAheadAndFurtherOutForAFastBoat(){
        double[] a=DolphinRules.spot(0,.1),b=DolphinRules.spot(1,.1),fast=DolphinRules.spot(0,.4);
        assertTrue(a[0]>0&&b[0]>0,"ahead");
        assertTrue(a[1]*b[1]<0,"one on each side");
        assertTrue(fast[0]>a[0],"bow-riding a fast boat");
    }
    @Test void theyLeapMoreOftenBesideAFastBoat(){
        assertTrue(DolphinRules.leapOdds(.4)<DolphinRules.leapOdds(0));
        assertTrue(DolphinRules.leapOdds(0)>0);
    }
}
