package com.aetheria.city;

/** What levelling a town's land reaches, without a world (CityOutskirts). */
public final class CityGroundRules {
    /** A room this far under the new ground keeps its roof: the earthworks replace three blocks of soil and fill open air only. */
    public static final int DEPTH=6;
    private CityGroundRules(){}
    /**
     * Whether the earthworks would reach something at height y. The new ground lies between the land's own surface and the
     * town's floor, so only what is well under the lower of the two is out of reach (a cellar, the catacombs, a mine).
     */
    public static boolean reached(int y,int surface,int townFloor){return y>=Math.min(surface,townFloor)-DEPTH;}
}
