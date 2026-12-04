package com.aetheria.stats;

/**
 * Matematica de conversao atributo -> efeito.
 *
 * <p>Java puro: nenhuma dependencia do Minecraft. Toda formula de balanceamento vive aqui,
 * e aqui e o unico lugar que deve mudar quando os numeros mudarem.</p>
 *
 * <p>Base 5 em todos os atributos. Cada ponto acima da base gera um bonus, nunca uma
 * penalidade: valores abaixo da base nao reduzem nada.</p>
 */
public final class StatMath {

    /** Valor inicial e neutro de cada atributo. */
    public static final int BASE = 5;

    /** Teto de qualquer atributo. */
    public static final int MAX = 40;

    /** Vida maxima extra: +2 HP por ponto acima da base. */
    public static final double HEALTH_PER_POINT = 2.0;

    /** Dano de ataque extra: +1 a cada 2 pontos acima da base. */
    public static final double ATTACK_DAMAGE_PER_TWO_POINTS = 1.0;

    /** Velocidade de movimento: +0,4% da base (0.1) por ponto. */
    public static final double MOVEMENT_SPEED_PER_POINT = 0.0004;

    /** Sorte: +0,3 por ponto (atributo vanilla generic.luck). */
    public static final double LUCK_PER_POINT = 0.3;

    /** Mana maxima extra: +2 por ponto de Arcano acima da base. */
    public static final double MANA_PER_POINT = 2.0;

    public static final double MAX_VIGOR = 100.0;
    public static final double BASE_MANA = 50.0;

    public static int clamp(int value) {
        return Math.max(0, Math.min(MAX, value));
    }

    public static boolean isBetweenBaseAndCap(int value) {
        return value >= BASE && value <= MAX;
    }

    /** Bonus de vida maxima, para usar como modificador ADD_VALUE em generic.max_health. */
    public static double bonusHealth(int vitality) {
        return aboveBase(vitality) * HEALTH_PER_POINT;
    }

    /** Bonus de dano de ataque, para usar como modificador ADD_VALUE em generic.attack_damage. */
    public static double bonusAttackDamage(int strength) {
        return aboveBase(strength) / 2.0 * ATTACK_DAMAGE_PER_TWO_POINTS;
    }

    /** Bonus absoluto de velocidade, para generic.movement_speed (base vanilla 0.1). */
    public static double bonusMovementSpeed(int dexterity) {
        return aboveBase(dexterity) * MOVEMENT_SPEED_PER_POINT;
    }

    /** Bonus absoluto de sorte, para generic.luck. */
    public static double bonusLuck(int luck) {
        return aboveBase(luck) * LUCK_PER_POINT;
    }

    /** Mana maxima total para o valor de Arcano informado. */
    public static double maxMana(int arcane) {
        return BASE_MANA + aboveBase(arcane) * MANA_PER_POINT;
    }

    private static int aboveBase(int value) {
        return Math.max(0, value - BASE);
    }

    private StatMath() {
    }
}
