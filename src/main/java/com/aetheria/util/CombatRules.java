package com.aetheria.util;

/** Limiares de chefes e limites de dano compartilhados, independentes do Minecraft. */
public final class CombatRules {
    public static int phase(float health, float maxHealth) {
        if (!(maxHealth > 0) || !Float.isFinite(health) || !Float.isFinite(maxHealth)) throw new IllegalArgumentException("Invalid boss health");
        // Exactly two thirds and one third: the marks on the boss bar sit there, as for the underworld (F5).
        return health > maxHealth*2F/3F ? 1 : health > maxHealth/3F ? 2 : 3;
    }
    public static float cappedDamage(float amount, float maxHealth) {
        if (!Float.isFinite(amount) || !Float.isFinite(maxHealth) || amount <= 0 || maxHealth <= 0) return 0;
        return Math.min(amount,maxHealth*.15F);
    }
    private CombatRules() { }
}
