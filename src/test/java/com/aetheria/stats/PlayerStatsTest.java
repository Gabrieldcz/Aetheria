package com.aetheria.stats;

import com.aetheria.util.LevelCurve;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class PlayerStatsTest {

    @Test
    @DisplayName("estado inicial tem base 5, nivel 1 e pontos livres")
    void startingState() {
        PlayerStats stats = PlayerStats.STARTING;
        assertEquals(StatMath.BASE, stats.strength());
        assertEquals(StatMath.BASE, stats.vitality());
        assertEquals(1, stats.level());
        assertEquals(0, stats.xp());
        assertEquals(5, stats.statPoints());
        assertEquals(3, stats.skillPoints());
    }

    @Test
    @DisplayName("gastar ponto aumenta o atributo e reduz os pontos")
    void spendPointWorks() {
        PlayerStats stats = PlayerStats.STARTING.spendPoint(StatType.STRENGTH);
        assertEquals(StatMath.BASE + 1, stats.strength());
        assertEquals(4, stats.statPoints());
    }

    @Test
    @DisplayName("sem pontos livres, gastar nao altera nada")
    void spendPointWithoutPoints() {
        PlayerStats broke = PlayerStats.STARTING.withPoints(0, 3);
        assertSame(broke, broke.spendPoint(StatType.LUCK));
    }

    @Test
    @DisplayName("atributo no teto nao aceita mais pontos")
    void spendPointAtCap() {
        PlayerStats maxed = PlayerStats.STARTING.withStat(StatType.ARCANE, StatMath.MAX);
        assertSame(maxed, maxed.spendPoint(StatType.ARCANE));
        assertEquals(5, maxed.statPoints());
    }

    @Test
    @DisplayName("withStat limita o valor ao intervalo valido")
    void withStatClamps() {
        assertEquals(0, PlayerStats.STARTING.withStat(StatType.VITALITY, -50).vitality());
        assertEquals(StatMath.MAX, PlayerStats.STARTING.withStat(StatType.VITALITY, 999).vitality());
    }

    @Test
    @DisplayName("ganhar XP suficiente sobe de nivel e entrega pontos")
    void gainXpLevelsUp() {
        PlayerStats stats = PlayerStats.STARTING.gainXp(LevelCurve.totalXpForLevel(2));
        assertEquals(2, stats.level());
        assertEquals(6, stats.statPoints());
        assertEquals(4, stats.skillPoints());
    }

    @Test
    @DisplayName("XP parcial nao sobe de nivel")
    void partialXpDoesNotLevel() {
        PlayerStats stats = PlayerStats.STARTING.gainXp(50);
        assertEquals(1, stats.level());
        assertEquals(50, stats.xp());
        assertEquals(5, stats.statPoints());
    }

    @Test
    @DisplayName("no nivel maximo, ganhar XP nao faz nada")
    void noGainAtMaxLevel() {
        PlayerStats maxed = new PlayerStats(10, 10, 10, 10, 10, LevelCurve.MAX_LEVEL,
                LevelCurve.totalXpForLevel(LevelCurve.MAX_LEVEL), 0, 0);
        assertSame(maxed, maxed.gainXp(1000));
    }

    @Test
    @DisplayName("XP total nunca ultrapassa o teto da curva")
    void xpIsCapped() {
        PlayerStats stats = PlayerStats.STARTING.gainXp(Integer.MAX_VALUE);
        assertEquals(LevelCurve.MAX_LEVEL, stats.level());
        assertEquals(LevelCurve.totalXpForLevel(LevelCurve.MAX_LEVEL), stats.xp());
    }
}
