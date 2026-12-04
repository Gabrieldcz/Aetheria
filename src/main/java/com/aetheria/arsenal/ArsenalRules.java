package com.aetheria.arsenal;

/** Fórmulas compartilhadas e limitadas usadas pelos poderes no servidor e pelas descrições dos itens. */
public final class ArsenalRules {
    public static float power(float base, int affinity) {
        return base + Math.min(6, Math.max(0, affinity - 5) * .25F);
    }
    public static float chainMultiplier(int jump) { return Math.max(.4F, 1 - Math.max(0,jump) * .2F); }
    public static double manaBonus(int pieces) { return Math.clamp(pieces,0,4) * .02; }
    public static float drain(float damage, float cap) { return Math.min(Math.max(0,cap),Math.max(0,damage) * .25F); }
    private ArsenalRules() { }
}
