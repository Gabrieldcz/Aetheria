package com.aetheria.ocean;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SeafloorSiteRulesTest {
    @Test void keepsRoofHiddenAndRejectsSteepOrShallowSites() {
        assertEquals(28,SeafloorSiteRules.base(new int[]{28,30,29},15,63,8,-64,false).orElseThrow());
        assertTrue(SeafloorSiteRules.base(new int[]{48,49},15,63,8,-64,false).isEmpty());
        assertTrue(SeafloorSiteRules.base(new int[]{28,34},8,63,8,-64,false).isEmpty());
    }
    @Test void buriesVaultWithoutCrossingTheWorldFloor() {
        assertEquals(32,SeafloorSiteRules.base(new int[]{40,42},12,63,8,-64,true).orElseThrow());
        assertTrue(SeafloorSiteRules.base(new int[]{-58,-57},12,63,8,-64,true).isEmpty());
    }
}
