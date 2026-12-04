package com.aetheria.util;

import java.util.Set;

/**
 * The creatures that carry an emissive layer of their own (eyes, cores, magma seams, bioluminescence), drawn at full
 * brightness over the lit body so they keep a silhouette at night. Each layer is {@code <id>_glow.png}, cut out of the
 * creature's own texture by {@code tools/generate_creature_glow.py}; the unit tests check that every id here has one
 * and that it shows nothing the texture did not already have.
 */
public final class CreatureGlow {
    public static final Set<String> IDS=Set.of(
        "comb_jelly","cosmic_cod","crimson_mosquito","crypt_ghoul","ember_drake","endergrade","enderiophage","farseer","flutter","frost_drake",
        "froststalker","glade_pixie","laviathan","moon_gorgon","mungus","root_scuttler","runic_cyclops","skreecher","soul_vulture");

    /** How strongly the layer shows at a given moment: a slow, shallow breath, steady when motion is reduced. */
    public static int alpha(float age,int entityId,boolean reducedMotion){
        if(reducedMotion)return 235;
        return Math.max(0,Math.min(255,Math.round(225+30*(float)Math.sin(age*.07F+(entityId%64)*.4F))));
    }

    private CreatureGlow(){}
}
