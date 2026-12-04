package com.aetheria.worldcontent;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CavernSiteRulesTest {
    @Test void excavationAcceptsDryRockButNeverFluidOrUnsupportedVolume() {
        assertTrue(CavernSiteRules.supportedDryExcavation(-30,18,-52,48,y -> y<=-30,y -> y>-30,y -> true));
        assertFalse(CavernSiteRules.supportedDryExcavation(-30,18,-52,48,y -> y<=-30,y -> y>-30,y -> y!=-20));
        assertFalse(CavernSiteRules.supportedDryExcavation(-30,18,-52,48,y -> y<=-35,y -> y>-35,y -> true));
    }
    @Test void acceptsDeepCavernButRejectsVoidIsland() {
        assertTrue(CavernSiteRules.supportedDrySpace(-40,18,-52,48,y -> y<=-41,y -> y>-41));
        assertFalse(CavernSiteRules.supportedDrySpace(60,18,34,116,y -> false,y -> true));
        assertFalse(CavernSiteRules.supportedDrySpace(-55,18,-52,48,y -> y<=-55,y -> y>-55));
    }
    @Test void acceptsDryCavernWithThreeBlockFoundation() {
        assertTrue(CavernSiteRules.supportedDrySpace(50,18,y -> y <= 47,y -> y > 47));
    }
    @Test void rejectsRoofAndLowLavaLevel() {
        assertFalse(CavernSiteRules.supportedDrySpace(127,8,y -> y <= 127,y -> y > 127));
        assertFalse(CavernSiteRules.supportedDrySpace(30,8,y -> y <= 30,y -> y > 30));
    }
    @Test void rejectsLowCeilingWithoutClippingTower() {
        assertFalse(CavernSiteRules.supportedDrySpace(80,18,y -> y <= 80 || y >= 95,y -> y > 80 && y < 95));
    }
    @Test void rejectsWaterOrLavaAndUnsupportedFloor() {
        assertFalse(CavernSiteRules.supportedDrySpace(50,8,y -> y <= 49,y -> y > 50 && y != 53));
        assertFalse(CavernSiteRules.supportedDrySpace(50,8,y -> y <= 45,y -> y > 45));
        assertFalse(CavernSiteRules.supportedDrySpace(50,8,y -> y <= 48,y -> y > 50));
    }
}
