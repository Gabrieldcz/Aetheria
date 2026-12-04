package com.aetheria.comfort;

/**
 * Death-point arithmetic with no Minecraft types, so it is unit-tested: how long the hint lasts, when the player is
 * close enough for it to go, and which way the HUD arrow points.
 */
public final class ComfortRules {
    /** The death-point hint lasts five minutes of game time. */
    public static final int DEATH_HINT_TICKS=5*60*20;
    /** Within this many blocks of the point the hint is done. */
    public static final double NEAR=4;

    public static boolean near(double dx,double dy,double dz){return dx*dx+dy*dy+dz*dz<=NEAR*NEAR;}
    public static boolean expired(long now,long until){return now>=until;}
    public static int ticksLeft(long now,long until){return (int)Math.max(0,Math.min(Integer.MAX_VALUE,until-now));}
    /** Whole blocks to the point, on the ground plane. */
    public static int metres(double dx,double dz){return (int)Math.round(Math.sqrt(dx*dx+dz*dz));}

    /**
     * Degrees the arrow turns clockwise from "straight ahead" to point at a target {@code (dx,dz)} away from a player
     * looking at {@code yaw} (Minecraft yaw: 0 faces +Z, 90 faces -X), in (-180, 180].
     */
    public static float arrow(double dx,double dz,float yaw){
        float toward=(float)Math.toDegrees(Math.atan2(-dx,dz));
        float d=(toward-yaw)%360F;if(d<=-180F)d+=360F;if(d>180F)d-=360F;
        return d;
    }
    private ComfortRules(){}
}
