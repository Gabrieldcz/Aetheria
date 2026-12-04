package com.aetheria.util;

/** Regras compartilhadas mantêm a hostilidade aquática e terrestre sob as mesmas verificações de dificuldade. */
public final class CreatureSpawnRules {
    public static boolean allowed(boolean hostile, boolean peaceful, boolean aquatic, boolean water,
                                  boolean support, int blockLight, int skyLight, boolean night,
                                  boolean fixedTime, int ambientLight) {
        if (hostile && peaceful) return false;
        if (aquatic && !water || !aquatic && !support) return false;
        if (hostile) return blockLight < 8 && (fixedTime || skyLight < 8 || night);
        return aquatic || fixedTime || ambientLight > 8;
    }
    private CreatureSpawnRules() { }
}
