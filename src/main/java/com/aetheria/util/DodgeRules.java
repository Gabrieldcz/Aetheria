package com.aetheria.util;

/**
 * The numbers of the universal dodge and the geometry of its direction. Pure, so the unit tests can pin them: every
 * class dodges the same way, for the same price.
 */
public final class DodgeRules {
    /** Ticks before the next dodge (1.5 s) and ticks during which a blow passes through the dodger. */
    public static final int COOLDOWN=30,IFRAMES=7;
    /** Vigor it costs; the push along the ground; the small hop that keeps the slide from being eaten by friction. */
    public static final double COST=12,SPEED=.82,HOP=.2,WATER=.7;

    /**
     * The world-space unit direction (x, z) of a dodge for the movement keys held (each -1, 0 or 1; strafe +1 is left)
     * and the yaw the dodger faces. With no key held the dodge is a step back, away from whatever is in front.
     */
    public static double[] direction(int forward,int strafe,float yaw){
        forward=Integer.signum(forward);strafe=Integer.signum(strafe);
        if(forward==0&&strafe==0)forward=-1;
        double rad=Math.toRadians(yaw),fx=-Math.sin(rad),fz=Math.cos(rad);
        // Left of someone facing (fx, fz) is (fz, -fx): facing south (+z), left is east (+x).
        double x=fx*forward+fz*strafe,z=fz*forward-fx*strafe,l=Math.hypot(x,z);
        return new double[]{x/l,z/l};
    }
    /** What a class leaves behind as it slips away: the dodge is the same for everyone, the trail belongs to the class. */
    public enum Trail { EMBER, STONE, WATER, WIND, SHADOW, LIGHT, FROST, ARCANE, NATURE, STEEL }
    public static Trail trail(String vocation){
        if(vocation==null)return Trail.STEEL;
        switch(vocation){
            case "pyromancer":return Trail.EMBER;
            case "geomancer":return Trail.STONE;
            case "hydromancer":return Trail.WATER;
            case "aeromancer":case "stormcaller":case "lancer":return Trail.WIND;
            case "assassin":case "voidblade":case "necromancer":return Trail.SHADOW;
            case "paladin":return Trail.LIGHT;
            case "cryomancer":return Trail.FROST;
            case "mage":case "chronomancer":case "artificer":case "bard":return Trail.ARCANE;
            case "druid":case "ranger":case "alchemist":return Trail.NATURE;
            default:return Trail.STEEL;
        }
    }
    public static boolean ready(long now,long readyAt){return now>=readyAt;}
    /** Whether a blow landing at {@code now} passes through someone who dodged at {@code dodgedAt}. */
    public static boolean untouchable(long now,long dodgedAt){return now>=dodgedAt&&now<dodgedAt+IFRAMES;}
    /** How far the cooldown has run, 0 (just dodged) to 1 (ready), for the HUD. */
    public static float recovered(long now,long readyAt){return now>=readyAt?1F:Math.max(0F,1F-(readyAt-now)/(float)COOLDOWN);}

    private DodgeRules(){}
}
