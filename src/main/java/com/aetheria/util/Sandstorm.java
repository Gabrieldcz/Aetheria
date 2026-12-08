package com.aetheria.util;

/**
 * F14: the sandstorm. Deserts never rain; when the weather turns to rain, a sandy land gets a storm instead: the haze
 * closes in, sand flies sideways and the wind gusts. Pure (numbers only) so the tests hold the limits: the view never
 * closes below BiomeHaze.FLOOR, and the storm never draws more than AmbienceRules.MAX_PER_TICK grains a tick.
 */
public final class Sandstorm {
    private Sandstorm(){}
    /** How thick the haze gets at the height of a storm, as a share of the fog's end. */
    public static final float STORM_SHARE=.12F;
    /** Below this strength nothing changes, so a passing shower at a desert's edge is not a storm. */
    public static final float THRESHOLD=.15F;

    /** Storm strength 0..1 from the rain level (0..1) and whether the camera is on sandy land. */
    public static float strength(float rain,boolean sandy){
        if(!sandy||!(rain>THRESHOLD))return 0F;
        return Math.min(1F,(rain-THRESHOLD)/(1F-THRESHOLD));
    }
    /** Where the fog starts during a storm, never further than the biome's own haze and never closer than the floor. */
    public static float hazeShare(float biomeShare,float storm){
        if(storm<=0)return biomeShare;
        float s=1F-(1F-STORM_SHARE)*storm;
        return Math.max(BiomeHaze.FLOOR,Math.min(biomeShare,s));
    }
    /** Grains of flying sand this tick: none in calm air, up to the particle cap at full strength (thinned with reduced motion). */
    public static int grains(float storm,float level){
        if(storm<=0||level<=0)return 0;
        return Math.min(AmbienceRules.MAX_PER_TICK,Math.round(AmbienceRules.MAX_PER_TICK*storm*level));
    }
    /** Ticks until the next gust of wind: frequent in a strong storm, rare in a weak one. */
    public static int gustDelay(float storm,double roll){
        int base=storm>.7F?50:storm>.35F?90:160;
        return base+(int)(roll*base);
    }
    /** The nearest the fog's end comes in a full storm (blocks): the view shrinks, it never closes. */
    public static final float MIN_END=40F;
    /** Where the fog ends during a storm: up to two thirds closer, never nearer than MIN_END (nor further than before). */
    public static float fogEnd(float end,float storm){
        if(!(storm>0)||!(end>MIN_END))return end;
        return Math.max(MIN_END,end*(1F-.65F*Math.min(1F,storm)));
    }
    /** How far the fog and sky colour turn to the colour of the sand at full strength. */
    public static final float TINT=.7F;
    /** The fog colour during a storm: blended toward sand (or red sand in the canyon). */
    public static float[] tint(float r,float g,float b,float storm,boolean redSand){
        float t=TINT*Math.max(0F,Math.min(1F,storm));
        float sr=redSand?.72F:.80F,sg=redSand?.46F:.70F,sb=redSand?.30F:.50F;
        return new float[]{r+(sr-r)*t,g+(sg-g)*t,b+(sb-b)*t};
    }
    /** Volume of a gust. */
    public static float gustVolume(float storm){return .25F+.55F*Math.max(0F,Math.min(1F,storm));}
}
