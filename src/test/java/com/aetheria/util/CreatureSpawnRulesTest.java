package com.aetheria.util;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
final class CreatureSpawnRulesTest {
    @Test void aquaticHostileRespectsPeacefulAndLight() {
        assertFalse(CreatureSpawnRules.allowed(true,true,true,true,false,0,0,true,false,0));
        assertFalse(CreatureSpawnRules.allowed(true,false,true,true,false,15,0,true,false,15));
        assertTrue(CreatureSpawnRules.allowed(true,false,true,true,false,0,0,false,false,0));
    }
    @Test void landAndWaterRequirementsRemainDifferent() {
        assertFalse(CreatureSpawnRules.allowed(false,false,true,false,true,0,15,false,false,15));
        assertFalse(CreatureSpawnRules.allowed(false,false,false,true,false,0,15,false,false,15));
    }
    @Test void peacefulDeepWaterFaunaDoesNotNeedSunlight() {
        assertTrue(CreatureSpawnRules.allowed(false,false,true,true,false,0,0,false,false,0));
    }
    @Test void surfaceMonstersNeedDarknessOrNight() {
        assertFalse(CreatureSpawnRules.allowed(true,false,false,false,true,0,15,false,false,15));
        assertTrue(CreatureSpawnRules.allowed(true,false,false,false,true,0,15,true,false,15));
    }
}
