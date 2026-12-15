package com.aetheria.util;

/**
 * F12: the small life of the land, drawn by the client only (it costs the server nothing): flocks of birds crossing
 * the sky by day, butterflies over flowers and grass by day, fireflies low over the ground at night. Pure (biome ids as
 * text), so the tests can hold every count to its cap and every biome to a sensible answer.
 */
public final class LandLifeRules {
    public enum Life{FLOCK,BUTTERFLY,FIREFLY}
    /** Most of each drawn at once around the camera. */
    public static final int MAX_FLOCKS=2,MAX_BUTTERFLIES=6,MAX_FIREFLIES=16;

    /** Land where nothing of this lives: sea, deserts, dunes, ice, peaks, the Nether and the End are left alone. */
    static boolean barren(String path){
        return path==null||path.contains("ocean")||path.contains("river")||path.contains("beach")||path.contains("desert")||path.contains("badlands")
                ||path.equals("dunas_de_ossos")||path.equals("desfiladeiro_rubro")||path.equals("cume_glacial")||path.equals("pico_das_tempestades")
                ||path.contains("frozen")||path.contains("snowy")||path.contains("ice")||path.endsWith("_peaks")||path.contains("cinder")
                ||path.contains("nether")||path.contains("basalt")||path.contains("soul_sand")||path.contains("crimson")||path.contains("warped")||path.contains("end")||path.contains("void")||path.contains("deep_dark")||path.contains("dripstone")||path.contains("lush_caves");
    }
    static boolean flowery(String path){
        return path.contains("flower")||path.contains("meadow")||path.contains("plains")||path.contains("cherry")||path.equals("prism_forest")||path.contains("savanna")||path.contains("forest")||path.equals("selva_esmeralda");
    }
    static boolean damp(String path){
        return path.contains("swamp")||path.equals("charco_profundo")||path.contains("jungle")||path.equals("mata_fechada")||path.equals("moonlit_forest")||path.contains("forest")||path.equals("bosque_da_serpente")||path.contains("plains")||path.contains("meadow")||path.contains("taiga");
    }

    /**
     * How many of one kind of life this place wants now. Rain clears them all; the setting's level (0 to 1, from
     * {@link AmbienceRules#level}) scales them down, and at zero there is none.
     */
    public static int wanted(Life life,String path,boolean night,boolean raining,boolean underSky,float level){
        if(level<=0||raining||barren(path))return 0;
        int full=switch(life){
            case FLOCK->!night&&underSky?MAX_FLOCKS:0;
            case BUTTERFLY->!night&&flowery(path)?(path.contains("flower")||path.contains("meadow")||path.equals("prism_forest")?MAX_BUTTERFLIES:3):0;
            case FIREFLY->night&&damp(path)?(path.contains("swamp")||path.equals("charco_profundo")||path.equals("moonlit_forest")?MAX_FIREFLIES:10):0;
        };
        return Math.round(full*Math.min(1F,level));
    }
    /** Birds in one flock: 5 to 11, from a roll in [0,1). */
    public static int flockSize(double roll){return 5+(int)(Math.max(0,Math.min(.999,roll))*7);}
    /** A firefly's glow at a tick: slow pulses with long dark gaps, 0 to 1. */
    public static float glow(long tick,int seed){
        // Lit for 40 of every 70 to 110 ticks: shorter flashes were caught dark in most frames.
        int period=70+Math.floorMod(seed,40);int t=(int)Math.floorMod(tick+seed*13L,(long)period);
        return t<40?(float)Math.sin(t/40.0*Math.PI):0F;
    }
    /** How large a firefly is drawn at a distance: whole from 16 blocks on, a small spark beside the eye (its halo, 3.4 blocks wide, filled the screen with squares). */
    public static float sparkle(double distance){return (float)Math.max(.05,Math.min(1,distance/16));}

    private LandLifeRules(){}
}
