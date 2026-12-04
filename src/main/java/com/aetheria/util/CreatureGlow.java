package com.aetheria.util;

import java.util.Set;

/**
 * As criaturas que têm uma camada emissiva própria (olhos, núcleos, veios de magma, bioluminescência), desenhada com brilho
 * máximo sobre o corpo iluminado para que mantenham a silhueta à noite. Cada camada é {@code <id>_glow.png}, recortada da
 * própria textura da criatura por {@code tools/generate_creature_glow.py}; os testes de unidade verificam que todo id aqui tem uma
 * e que ela não mostra nada que a textura já não tivesse.
 */
public final class CreatureGlow {
    public static final Set<String> IDS=Set.of(
        "comb_jelly","cosmic_cod","crimson_mosquito","crypt_ghoul","ember_drake","endergrade","enderiophage","farseer","flutter","frost_drake",
        "froststalker","glade_pixie","laviathan","moon_gorgon","mungus","root_scuttler","runic_cyclops","skreecher","soul_vulture");

    /** Com que intensidade a camada aparece num dado momento: uma respiração lenta e rasa, estável quando o movimento é reduzido. */
    public static int alpha(float age,int entityId,boolean reducedMotion){
        if(reducedMotion)return 235;
        return Math.max(0,Math.min(255,Math.round(225+30*(float)Math.sin(age*.07F+(entityId%64)*.4F))));
    }

    private CreatureGlow(){}
}
