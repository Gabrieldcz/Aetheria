package com.aetheria.util;

/** F13: when dolphins keep a player company at sea, and how often they leap. Pure, so it is tested without a world. */
public final class DolphinRules {
    private DolphinRules(){}
    /** How far (blocks) a dolphin notices a boat or a swimmer, and the most that come along at once. */
    public static final int NOTICE=24,MAX=3;

    /** A player is good company in a boat on open water, or swimming near the surface; not deep down, not on land. */
    public static boolean company(boolean boat,boolean swimming,double depthBelowSurface,boolean ocean){
        if(!ocean)return false;
        return boat||swimming&&depthBelowSurface<6;
    }

    /**
     * Where the k-th dolphin swims: ahead of the player and to one side, alternating sides, further out for a fast
     * boat (bow-riding). Returns {forward, side} in blocks.
     */
    public static double[] spot(int k,double speed){
        double ahead=(speed>.2?6:3)+k*1.5;
        double side=(k%2==0?1:-1)*(2.5+k*.8);
        return new double[]{ahead,side};
    }

    /** One in how many checks (every half second) a dolphin keeping company leaps: often beside a fast boat. */
    public static int leapOdds(double speed){
        return speed>.2?3:8;
    }
}
