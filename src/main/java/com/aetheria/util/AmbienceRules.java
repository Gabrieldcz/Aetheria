package com.aetheria.util;

/**
 * Which air a place has and how much of it is drawn. Pure (biome ids as text, no game types), so the unit tests can
 * prove that every biome of the mod has an atmosphere of its own and that the particle budget stays small.
 */
public final class AmbienceRules {
    public enum Mood {
        /** Anywhere else: the faint motes in the dark the mod always had. */
        PLAIN(.2F),
        /** Bosque Prismático: iridescent motes and soft bright petals. */
        PRISM(1.3F),
        /** Floresta Lunar: silver-blue fireflies and low mist, at night. */
        MOON(1.1F),
        /** Floresta de Cinzas: embers rising slowly and drifting ash. */
        CINDER(1.4F),
        /** Céu do Olimpo: sparse golden sparks and thin cloud on the wind. */
        OLYMPUS(.9F),
        /** The Nether and the halls under it: ash and sparks of soul. */
        NETHER(.8F),
        END(.35F),
        /** Open sea, Atlântida, Maré-Vela: streams of bubbles and, in the deep dark, glowing plankton. */
        SEA(.6F),
        /** Deserts and dunes: sand lifted by the wind. */
        DESERT(.8F),
        /** Desfiladeiro Rubro: red dust. */
        CANYON(.8F),
        /** Dunas de Ossos: pale bone dust. */
        BONE(.7F),
        /** Swamps and the Charco Profundo: spores, and will-o'-the-wisps at night. */
        SWAMP(.9F),
        /** Snowy mountains and the Cume Glacial: a few flakes on the air. */
        SNOW(.9F),
        /** Jungles and deep woods: pollen by day, fireflies by night. */
        JUNGLE(.8F),
        /** Pico das Tempestades: static in the air. */
        STORM(.7F);

        /** Particles per tick at full intensity. */
        public final float rate;
        Mood(float rate){this.rate=rate;}
    }
    /** Never more than this many particles in one tick, whatever the carry-over. */
    public static final int MAX_PER_TICK=5;
    /** With reduced motion the air is kept, thinned to this share. */
    public static final float CALM=.4F;

    /** The atmosphere of a biome by its id path ("prism_forest", "desert", ...); dimensions are decided by the caller. */
    public static Mood ofBiome(String path){
        if(path==null)return Mood.PLAIN;
        switch(path){
            case "prism_forest":return Mood.PRISM;
            case "moonlit_forest":return Mood.MOON;
            case "cinder_forest":return Mood.CINDER;
            case "olympus_heights":return Mood.OLYMPUS;
            case "cume_glacial":return Mood.SNOW;
            case "desfiladeiro_rubro":return Mood.CANYON;
            case "dunas_de_ossos":return Mood.BONE;
            case "charco_profundo":return Mood.SWAMP;
            case "pico_das_tempestades":return Mood.STORM;
            case "selva_esmeralda":case "mata_fechada":case "bosque_da_serpente":return Mood.JUNGLE;
            default:break;
        }
        if(path.contains("ocean")||path.contains("mare_vela")||path.contains("atlantis"))return Mood.SEA;
        if(path.contains("desert")||path.contains("badlands"))return Mood.DESERT;
        if(path.contains("swamp"))return Mood.SWAMP;
        if(path.contains("snowy")||path.contains("frozen")||path.contains("ice_spikes")||path.equals("grove")||path.endsWith("_peaks"))return Mood.SNOW;
        if(path.contains("jungle"))return Mood.JUNGLE;
        return Mood.PLAIN;
    }
    /** The share of the full rate drawn for the player's settings: the intensity slider, thinned by reduced motion. */
    public static float level(float intensity,boolean reducedMotion){
        if(!Float.isFinite(intensity))return 0;
        return Math.max(0,Math.min(1,intensity))*(reducedMotion?CALM:1F);
    }
    /**
     * How many particles to draw this tick. {@code carry[0]} holds the fraction left over from earlier ticks and is
     * updated, so a rate of 0.2 gives one particle every five ticks instead of none.
     */
    public static int spawn(Mood mood,float level,float[] carry){
        if(level<=0){carry[0]=0;return 0;}
        float total=carry[0]+mood.rate*level;int n=Math.min(MAX_PER_TICK,(int)total);
        carry[0]=Math.min(1F,total-n);
        return n;
    }
    /** Night as the eye sees it: from dusk to dawn of the day's 24000 ticks. */
    public static boolean night(long timeOfDay){long t=Math.floorMod(timeOfDay,24000L);return t>=12800&&t<23200;}

    private AmbienceRules(){}
}
