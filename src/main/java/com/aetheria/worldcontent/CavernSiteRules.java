package com.aetheria.worldcontent;

import java.util.function.IntPredicate;

/** Regras só de terreno, compartilhadas pela geração e pelos testes de regressão sintéticos. */
public final class CavernSiteRules {
    public static final int MIN_FLOOR = 34;
    public static final int MAX_TOP = 116;
    public static final int MAX_FOUNDATION_DEPTH = 3;

    public static boolean supportedDrySpace(int floor, int height, IntPredicate solid, IntPredicate air) {
        return supportedDrySpace(floor,height,MIN_FLOOR,MAX_TOP,solid,air);
    }

    public static boolean supportedDrySpace(int floor, int height, int minFloor, int maxTop, IntPredicate solid, IntPredicate air) {
        if (floor < minFloor || floor + height > maxTop) return false;
        boolean supported = false;
        for (int y = floor; y >= floor - MAX_FOUNDATION_DEPTH; y--) {
            if (solid.test(y)) { supported = true; break; }
            if (!air.test(y)) return false;
        }
        if (!supported) return false;
        // Um bloco de terreno irregular pode ser substituído pelo piso da construção.
        for (int y = floor + 1; y <= floor + height; y++) if (!air.test(y)) return false;
        return true;
    }

    /** Alvenaria subterrânea pode escavar rocha seca; a entrada dela ainda precisa de uma caverna aberta. */
    public static boolean supportedDryExcavation(int floor,int height,int minFloor,int maxTop,
                                                IntPredicate solid,IntPredicate air,IntPredicate dryRockOrAir) {
        if(floor+height>maxTop || !supportedDrySpace(floor,0,minFloor,maxTop,solid,air))return false;
        for(int y=floor+1;y<=floor+height;y++)if(!dryRockOrAir.test(y))return false;
        return true;
    }

    private CavernSiteRules() { }
}
