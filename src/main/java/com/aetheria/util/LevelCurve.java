package com.aetheria.util;

/** Curva de experiencia por nivel. Java puro, testavel. */
public final class LevelCurve {

    public static final int MAX_LEVEL = 30;

    /**
     * XP total acumulado necessario para chegar ao nivel informado.
     *
     * <p>Nivel 1 = 0. Para N &gt;= 2: {@code round(100 * N^1.6)}.</p>
     */
    public static int totalXpForLevel(int level) {
        if (level <= 1) {
            return 0;
        }
        int clamped = Math.min(level, MAX_LEVEL);
        return (int) Math.round(100.0 * Math.pow(clamped, 1.6));
    }

    /** XP restante entre o nivel informado e o proximo. Zero no nivel maximo. */
    public static int xpToNextLevel(int level) {
        if (level >= MAX_LEVEL) {
            return 0;
        }
        return totalXpForLevel(level + 1) - totalXpForLevel(level);
    }

    /** Nivel correspondente a um XP total acumulado. */
    public static int levelFromTotalXp(int totalXp) {
        if (totalXp <= 0) {
            return 1;
        }
        for (int level = MAX_LEVEL; level > 1; level--) {
            if (totalXp >= totalXpForLevel(level)) {
                return level;
            }
        }
        return 1;
    }

    /** Pontos de habilidade ganhos ao alcancar o nivel (1 a cada 2 niveis). */
    public static int skillPointsForLevel(int level) {
        return level / 2;
    }

    private LevelCurve() {
    }
}
