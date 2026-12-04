package com.aetheria.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TrainingDummyDpsTest {
    @Test
    void singleAndMultiHitBurstCalculatesDpsOverSlidingWindow() {
        var meter = new TrainingDummyEntity.DpsMeter();
        var first = meter.record(100, 12.0);
        assertEquals(12.0, first.lastHit(), 1e-6);
        assertEquals(12.0, first.windowTotal(), 1e-6);
        assertEquals(12.0, first.dps(), 1e-6); // o denominador mínimo de 1 segundo evita infinito
        assertEquals(1, first.hits());

        // 2 segundos (40 ticks) depois: 12 + 18 = 30 de dano em ~2,05 s
        var second = meter.record(140, 18.0);
        assertEquals(18.0, second.lastHit(), 1e-6);
        assertEquals(30.0, second.windowTotal(), 1e-6);
        assertEquals(2, second.hits());
        assertTrue(second.dps() > 14.0 && second.dps() < 16.0, "dps=" + second.dps());

        // Depois que a janela expira (>100 ticks após o primeiro golpe), o primeiro golpe sai da conta
        var third = meter.record(210, 10.0);
        assertEquals(28.0, third.windowTotal(), 1e-6);
        assertEquals(2, third.hits());
        assertFalse(meter.stale(250));
        assertTrue(meter.stale(420));
    }

    @Test
    void invalidDamageIgnoredAndResetClearsHistory() {
        var meter = new TrainingDummyEntity.DpsMeter();
        meter.record(10, 15.0);
        var ignored = meter.record(20, -5.0);
        assertEquals(15.0, ignored.windowTotal(), 1e-6);
        var nan = meter.record(25, Double.NaN);
        assertEquals(15.0, nan.windowTotal(), 1e-6);
        meter.reset();
        var afterReset = meter.record(30, 8.0);
        assertEquals(8.0, afterReset.windowTotal(), 1e-6);
        assertEquals(1, afterReset.hits());
    }
}
