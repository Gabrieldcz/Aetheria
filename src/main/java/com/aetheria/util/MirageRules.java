package com.aetheria.util;

/**
 * F14: when and how the desert's mirage shows (client/AmbientDesert draws it). Only in the hot hours of a clear day;
 * it lies far ahead, brightest at a middle distance and gone as the walker comes near - a mirage never lets itself be
 * reached. Its top edge trembles with the heat. Pure, so the tests pin it.
 */
public final class MirageRules {
    /** Where a new mirage is put, and the distances at which it shows. */
    public static final double PLACE=50,NEAR=20,FULL=42,FAR=150;
    private MirageRules(){}

    /** From mid-morning to late afternoon (ticks 2000 to 10000 of the day), and not while it rains. */
    public static boolean hot(long timeOfDay,boolean raining){long t=Math.floorMod(timeOfDay,24000L);return !raining&&t>=2000&&t<=10000;}

    /** How strongly it shows at this distance: 0 nearer than NEAR, full from FULL to 100 (the Dunas' sand-coloured fog eats it beyond ~70), fading out by FAR. */
    public static float fade(double distance){
        if(distance<=NEAR||distance>=FAR)return 0;
        if(distance<FULL)return (float)((distance-NEAR)/(FULL-NEAR));
        if(distance<=100)return 1;
        return (float)((FAR-distance)/(FAR-100));
    }

    /** The heat's tremor at one of the band's columns: a few tenths of a block up or down, never still for long. */
    public static float shimmer(long tick,float delta,int column){
        double t=tick+delta;
        return (float)(Math.sin(t*.31+column*1.7)*.18+Math.sin(t*.83+column*.6)*.09);
    }
}
