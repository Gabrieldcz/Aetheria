package com.aetheria.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LevelCurveTest {

    @Test
    @DisplayName("nivel 1 comeca com zero de XP acumulado")
    void levelOneIsZero() {
        assertEquals(0, LevelCurve.totalXpForLevel(1));
        assertEquals(0, LevelCurve.totalXpForLevel(0));
        assertEquals(0, LevelCurve.totalXpForLevel(-5));
    }

    @Test
    @DisplayName("nivel 2 custa 303 de XP acumulado")
    void levelTwoCost() {
        assertEquals(303, LevelCurve.totalXpForLevel(2));
    }

    @Test
    @DisplayName("curva e estritamente crescente")
    void curveIsMonotonic() {
        for (int level = 2; level <= LevelCurve.MAX_LEVEL; level++) {
            assertTrue(LevelCurve.totalXpForLevel(level) > LevelCurve.totalXpForLevel(level - 1),
                    "nivel " + level + " deveria custar mais que " + (level - 1));
        }
    }

    @Test
    @DisplayName("ida e volta entre XP total e nivel")
    void roundTripBetweenXpAndLevel() {
        for (int level = 1; level <= LevelCurve.MAX_LEVEL; level++) {
            assertEquals(level, LevelCurve.levelFromTotalXp(LevelCurve.totalXpForLevel(level)));
        }
    }

    @Test
    @DisplayName("nivel maximo nao tem proximo nivel")
    void maxLevelHasNoNext() {
        assertEquals(0, LevelCurve.xpToNextLevel(LevelCurve.MAX_LEVEL));
        assertTrue(LevelCurve.xpToNextLevel(1) > 0);
    }

    @Test
    @DisplayName("XP e limitado ao teto do nivel maximo")
    void levelFromXpBeyondCap() {
        int beyond = LevelCurve.totalXpForLevel(LevelCurve.MAX_LEVEL) + 999_999;
        assertEquals(LevelCurve.MAX_LEVEL, LevelCurve.levelFromTotalXp(beyond));
    }
}
