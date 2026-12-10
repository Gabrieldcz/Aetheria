package com.aetheria.util;

/** F13: when a sea turtle comes ashore to lay its eggs. Pure, so it is tested without a world. */
public final class NestRules {
    private NestRules(){}
    /** The most nesting turtles near a player at once, and the ticks between two nights' arrivals for one player. */
    public static final int MAX_NEAR=2,COOLDOWN_MIN=4800,COOLDOWN_SPAN=4800;

    /** Turtles come ashore in the dark: from dusk (13000) to before dawn (22000), leaving time to dig before day. */
    public static boolean night(long timeOfDay){
        long t=Math.floorMod(timeOfDay,24000L);
        return t>=13000&&t<22000;
    }

    /** A night's arrival happens if it is dark, the player is by a beach, fewer than two are already nesting, and the roll is won (1 in 3). */
    public static boolean arrive(long timeOfDay,boolean beach,int nestingNear,int roll){
        return night(timeOfDay)&&beach&&nestingNear<MAX_NEAR&&roll==0;
    }
}
