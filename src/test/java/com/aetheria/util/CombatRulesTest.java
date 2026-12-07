package com.aetheria.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CombatRulesTest {
    @Test void phasesUseActualMaxHealthIncludingCoopScaling() {
        assertEquals(1,CombatRules.phase(360,360));
        assertEquals(2,CombatRules.phase(220,360));
        assertEquals(3,CombatRules.phase(100,360));
        assertEquals(2,CombatRules.phase(550,900));
    }
    @Test void thresholdsAreDeterministic() {
        assertEquals(2,CombatRules.phase(66,100));assertEquals(3,CombatRules.phase(33,100));
    }
    @Test void incomingBossDamageCannotSkipAllPhases() {
        assertEquals(54,CombatRules.cappedDamage(10000,360),.0001);
        assertEquals(5,CombatRules.cappedDamage(5,360),.0001);
    }
    @Test void outgoingHitsScaleWithPlayerHealth() {
        assertEquals(3,CombatRules.cappedDamage(8,20),.0001);
        assertEquals(6,CombatRules.cappedDamage(8,40),.0001);
    }
    @Test void malformedDamageDoesNotBecomeHealingOrNaN() {
        assertEquals(0,CombatRules.cappedDamage(-5,20));assertEquals(0,CombatRules.cappedDamage(Float.NaN,20));
        assertEquals(0,CombatRules.cappedDamage(6,0));
        assertThrows(IllegalArgumentException.class,()->CombatRules.phase(10,0));
        // One set of bar marks serves every boss: the realm and the underworld change phase at the same fractions.
        for(int hp=1;hp<=900;hp++)assertEquals(UnderworldRules.phase(hp,900),CombatRules.phase(hp,900),"at "+hp);
    }
}
