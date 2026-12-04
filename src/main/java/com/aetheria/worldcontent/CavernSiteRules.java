package com.aetheria.worldcontent;

import java.util.function.IntPredicate;

/** Terrain-only rules, shared by generation and synthetic regression tests. */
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
        // One uneven terrain block may be replaced by the building's floor.
        for (int y = floor + 1; y <= floor + height; y++) if (!air.test(y)) return false;
        return true;
    }

    /** Underground masonry may excavate dry rock; its entrance still needs an open cave. */
    public static boolean supportedDryExcavation(int floor,int height,int minFloor,int maxTop,
                                                IntPredicate solid,IntPredicate air,IntPredicate dryRockOrAir) {
        if(floor+height>maxTop || !supportedDrySpace(floor,0,minFloor,maxTop,solid,air))return false;
        for(int y=floor+1;y<=floor+height;y++)if(!dryRockOrAir.test(y))return false;
        return true;
    }

    private CavernSiteRules() { }
}
