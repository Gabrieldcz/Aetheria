package com.aetheria.comfort;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ComfortRulesTest {
    @Test @DisplayName("a seta aponta para frente, direita, esquerda e trás")
    void arrow(){
        // Facing south (+Z, yaw 0): a point to the south is ahead, to the west (-X) is to the right.
        assertEquals(0,ComfortRules.arrow(0,10,0),1e-3);
        assertEquals(90,ComfortRules.arrow(-10,0,0),1e-3);
        assertEquals(-90,ComfortRules.arrow(10,0,0),1e-3);
        assertEquals(180,Math.abs(ComfortRules.arrow(0,-10,0)),1e-3);
        // Facing west (yaw 90): a point to the west is ahead; wrap-around of the yaw is handled.
        assertEquals(0,ComfortRules.arrow(-10,0,90),1e-3);
        assertEquals(0,ComfortRules.arrow(-10,0,90+720),1e-3);
        assertEquals(0,ComfortRules.arrow(0,10,-360),1e-3);
    }

    @Test @DisplayName("a dica some a 4 blocos e depois de 5 minutos")
    void nearAndExpired(){
        assertTrue(ComfortRules.near(2,2,2));
        assertTrue(ComfortRules.near(4,0,0));
        assertFalse(ComfortRules.near(3,3,0));
        assertEquals(6000,ComfortRules.DEATH_HINT_TICKS);
        assertFalse(ComfortRules.expired(100,200));
        assertTrue(ComfortRules.expired(200,200));
        assertEquals(0,ComfortRules.ticksLeft(300,200));
        assertEquals(100,ComfortRules.ticksLeft(100,200));
        assertEquals(5,ComfortRules.metres(3,4));
    }
}
