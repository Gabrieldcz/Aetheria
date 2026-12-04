package com.aetheria.dragon;

import com.aetheria.util.DragonFlight;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DragonSynergyTest {
    @Test
    void bankingScalesWithSpeedAndClampsSafely() {
        assertEquals(0F, DragonFlight.targetBank(20F, false, 0.5), 1e-6);
        assertEquals(0F, DragonFlight.targetBank(20F, true, 0.02), 1e-6);
        float rightTurn = DragonFlight.targetBank(6F, true, 0.5);
        float leftTurn = DragonFlight.targetBank(-6F, true, 0.5);
        assertTrue(rightTurn < 0F && leftTurn > 0F, "opposite yaw turns must bank in opposite directions");
        assertTrue(Math.abs(DragonFlight.targetBank(90F, true, 1.0)) <= 0.481F, "bank must clamp below ~27.5 deg");
        float smoothed = DragonFlight.smoothBank(0F, rightTurn);
        assertTrue(Math.abs(smoothed) > 0F && Math.abs(smoothed) < Math.abs(rightTurn));
    }

    @Test
    void elementalSynergyPairsClassesWithMatchingDragons() {
        assertTrue(DragonFlight.elementalSynergy("pyromancer", "fire"));
        assertTrue(DragonFlight.elementalSynergy("hydromancer", "tide"));
        assertTrue(DragonFlight.elementalSynergy("aeromancer", "storm"));
        assertTrue(DragonFlight.elementalSynergy("stormcaller", "storm"));
        assertTrue(DragonFlight.elementalSynergy("cryomancer", "frost"));
        assertTrue(DragonFlight.elementalSynergy("geomancer", "sand"));
        assertTrue(DragonFlight.elementalSynergy("geomancer", "crystal"));
        assertTrue(DragonFlight.elementalSynergy("voidblade", "shadow"));
        assertTrue(DragonFlight.elementalSynergy("druid", "verdant"));
        assertFalse(DragonFlight.elementalSynergy("pyromancer", "tide"));
        assertFalse(DragonFlight.elementalSynergy(null, "fire"));
        assertTrue(DragonFlight.breathCooldown(true) < DragonFlight.breathCooldown(false));
    }
}
