package com.aetheria.util;

/** Bounds include the walkable half-block at a wall, not just block centers. */
public final class DungeonGeometry {
    public static boolean arena(double x,double y,double z) { return x>=-15.5 && x<=15.5 && z>=32.5 && z<=54.5 && y>=-1 && y<=15; }
    public static boolean waves(double x,double y,double z) { return x>=14.5 && x<=35.5 && z>=-8.5 && z<=11.5 && y>=-1 && y<=15; }
    private DungeonGeometry() { }
}
