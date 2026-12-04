package com.aetheria.underworld;

import com.aetheria.atlantis.AtlantisDefense;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Phase4RealmsTest {
    @Test
    void rematchPreviewScalesFromTierOneToFive() {
        var t1 = UnderworldSteles.preview(0);
        assertEquals(1, t1.tier());
        assertEquals(15, t1.hpBonusPct());
        assertEquals(10, t1.dmgBonusPct());
        assertEquals(1, t1.bonusRolls());
        assertFalse(t1.hasTierCache());

        var t3 = UnderworldSteles.preview(3);
        assertEquals(3, t3.tier());
        assertEquals(45, t3.hpBonusPct());
        assertEquals(30, t3.dmgBonusPct());
        assertEquals(2, t3.bonusRolls());
        assertTrue(t3.hasTierCache());

        var t9 = UnderworldSteles.preview(9);
        assertEquals(5, t9.tier());
        assertEquals(75, t9.hpBonusPct());
        assertEquals(50, t9.dmgBonusPct());
        assertEquals(2, t9.bonusRolls());
        assertTrue(t9.hasTierCache());
    }

    @Test
    void atlantisDefenseWaveSizesScaleCleanly() {
        assertEquals(4, AtlantisDefense.waveSize(0));
        assertEquals(6, AtlantisDefense.waveSize(1));
        assertEquals(8, AtlantisDefense.waveSize(2));
        assertEquals(8, AtlantisDefense.waveSize(99));
    }
}
