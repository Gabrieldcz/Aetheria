package com.aetheria.stats;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatMathTest {

    @Test
    @DisplayName("atributo na base nao gera bonus")
    void baseGivesNoBonus() {
        assertEquals(0.0, StatMath.bonusHealth(StatMath.BASE));
        assertEquals(0.0, StatMath.bonusAttackDamage(StatMath.BASE));
        assertEquals(0.0, StatMath.bonusMovementSpeed(StatMath.BASE));
        assertEquals(0.0, StatMath.bonusLuck(StatMath.BASE));
    }

    @Test
    @DisplayName("atributo abaixo da base tambem nao gera penalidade")
    void belowBaseIsClampedToZero() {
        assertEquals(0.0, StatMath.bonusHealth(0));
        assertEquals(0.0, StatMath.bonusAttackDamage(1));
        assertEquals(0.0, StatMath.bonusMovementSpeed(4));
    }

    @Test
    @DisplayName("vitalidade 15 concede 20 de vida maxima")
    void healthScalesTwoPerPoint() {
        assertEquals(20.0, StatMath.bonusHealth(15));
        assertEquals(70.0, StatMath.bonusHealth(StatMath.MAX));
    }

    @Test
    @DisplayName("forca concede 1 de dano a cada 2 pontos")
    void attackDamageScalesOnePerTwoPoints() {
        assertEquals(0.5, StatMath.bonusAttackDamage(6));
        assertEquals(5.0, StatMath.bonusAttackDamage(15));
        assertEquals(17.5, StatMath.bonusAttackDamage(StatMath.MAX));
    }

    @Test
    @DisplayName("destreza concede velocidade absoluta proporcional")
    void movementSpeedScales() {
        assertEquals(0.004, StatMath.bonusMovementSpeed(15), 1e-9);
    }

    @Test
    @DisplayName("sorte concede 0,3 por ponto")
    void luckScales() {
        assertEquals(3.0, StatMath.bonusLuck(15), 1e-9);
    }

    @Test
    @DisplayName("mana maxima parte de 50 e sobe 2 por ponto de Arcano")
    void maxManaScales() {
        assertEquals(50.0, StatMath.maxMana(StatMath.BASE), 1e-9);
        assertEquals(70.0, StatMath.maxMana(15), 1e-9);
        assertEquals(50.0, StatMath.maxMana(0), 1e-9);
        assertEquals(120.0, StatMath.maxMana(StatMath.MAX), 1e-9);
    }

    @Test
    @DisplayName("clamp respeita os limites 0 e 40")
    void clampRespectsBounds() {
        assertEquals(0, StatMath.clamp(-10));
        assertEquals(StatMath.MAX, StatMath.clamp(999));
        assertEquals(20, StatMath.clamp(20));
    }

    @Test
    @DisplayName("isBetweenBaseAndCap valida a faixa util")
    void rangeCheck() {
        assertTrue(StatMath.isBetweenBaseAndCap(StatMath.BASE));
        assertTrue(StatMath.isBetweenBaseAndCap(StatMath.MAX));
        assertFalse(StatMath.isBetweenBaseAndCap(StatMath.BASE - 1));
        assertFalse(StatMath.isBetweenBaseAndCap(StatMath.MAX + 1));
    }
}
