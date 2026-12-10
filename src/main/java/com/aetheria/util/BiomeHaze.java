package com.aetheria.util;

/**
 * F12: how hazy the air of a biome is. The view distance stays the same; the fog only starts closer, so a deep wood
 * or a marsh feels thick and the far landmarks fade into it instead of popping out of nothing. Pure (biome id paths
 * and numbers only), so the unit tests can hold every value in a safe range.
 */
public final class BiomeHaze {
    private BiomeHaze(){}
    /** Where the fog starts, as a share of where it ends; 1 means vanilla's thin band at the edge. */
    public static float startShare(String path,boolean night){
        if(path==null)return 1F;
        return switch(path){
            case "charco_profundo"->.30F;
            case "mata_fechada"->.40F;
            case "moonlit_forest"->night?.35F:.80F;  // F15: by day only a light haze, so the forest reads
            case "dunas_de_ossos"->.55F;
            case "desfiladeiro_rubro"->.70F;
            case "pico_das_tempestades"->.50F;
            case "cume_glacial"->.65F;
            case "selva_esmeralda","bosque_da_serpente"->.55F;
            case "cinder_forest"->.50F;
            case "swamp","mangrove_swamp"->.60F;
            default->1F;
        };
    }
    /** Never closer than this share, whatever the biome: the player must always see what is near. */
    public static final float FLOOR=.25F;
    /** One step of easing towards the target per frame, so crossing a border never snaps. */
    public static float ease(float current,float target){
        float t=Math.max(FLOOR,Math.min(1F,target));
        float next=current+(t-current)*.02F;
        return Math.abs(next-t)<.001F?t:next;
    }
}
