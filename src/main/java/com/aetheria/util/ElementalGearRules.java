package com.aetheria.util;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Quanto vale o equipamento elemental: quanto um anel, a Máscara da Convergência, uma arma elemental ou uma inscrição
 * elemental somam às habilidades de um elemento, os números das quatro armas e o que os campeões deixam cair. Puro, para
 * que os testes unitários o fixem sem o jogo.
 */
public final class ElementalGearRules {
    /** Os quatro elementos que têm essências, anéis, armas e campeões. */
    public static final List<String> ELEMENTS=List.of("earth","fire","water","air");
    /** Id de poder de acessório de cada anel elemental, e o da máscara. */
    public static final Map<String,String> RING_ELEMENT=Map.of("living_earth","earth","eternal_flame","fire","deep_tide","water","gale","air");
    public static final String MASK="convergence";
    /** Id de inscrição (encantamento) de cada elemento. */
    public static final Map<String,String> ENCHANT_ELEMENT=Map.of("tectonic_edge","earth","ember_brand","fire","undertow","water","zephyr_stride","air");

    /** O próprio elemento de um anel, o elemento aparentado a ele, a máscara em qualquer elemento, a máscara por anel elemental diferente usado. */
    public static final double RING=.12,RING_KIN=.06,MASK_ALL=.05,MASK_PER_RING=.02;
    /** Uma arma elemental na mão, e cada nível de uma inscrição elemental. */
    public static final double WEAPON=.10,ENCHANT_PER_LEVEL=.04;
    /** Por mais que se use, o equipamento nunca soma mais do que isto. */
    public static final double CAP=.40;

    /** O gelo responde ao anel da maré como parente da água; nada mais é parente de nada. */
    public static boolean kin(String gearElement,String abilityElement){return "water".equals(gearElement)&&"ice".equals(abilityElement);}

    /**
     * O multiplicador que o equipamento dá a uma habilidade de {@code element} ("earth", "fire", "water", "air", "ice", "void";
     * qualquer outra coisa, ou nada, é 1): anéis pelos seus ids de poder (cada tipo uma vez), a máscara, o elemento da arma
     * na mão e da inscrição nela ou nas botas, com seu nível.
     */
    public static double power(String element,Collection<String> ringPowers,boolean mask,String weaponElement,String enchantElement,int enchantLevel){
        if(element==null||element.isEmpty())return 1;
        double bonus=0;int elementalRings=0;var seen=new java.util.HashSet<String>();
        if(ringPowers!=null)for(String id:ringPowers){
            String of=RING_ELEMENT.get(id);if(of==null||!seen.add(id))continue;
            elementalRings++;
            if(of.equals(element))bonus+=RING;else if(kin(of,element))bonus+=RING_KIN;
        }
        if(mask)bonus+=MASK_ALL+MASK_PER_RING*Math.min(4,elementalRings);
        if(weaponElement!=null&&(weaponElement.equals(element)||kin(weaponElement,element)))bonus+=weaponElement.equals(element)?WEAPON:WEAPON/2;
        if(enchantElement!=null&&enchantElement.equals(element))bonus+=ENCHANT_PER_LEVEL*Math.max(0,Math.min(2,enchantLevel));
        return 1+Math.min(CAP,bonus);
    }

    // ---- as quatro armas: dano da ativa, recarga em ticks, o que custa (vigor, ou mana no caso do cajado)
    public static final float HAMMER_SLAM=7,STAFF_BOLT=6,TRIDENT_THRUST=5,BLADE_GUST=3,HAMMER_TREMOR=2,TRIDENT_STEAM=3;
    public static final int HAMMER_COOLDOWN=160,STAFF_COOLDOWN=50,TRIDENT_COOLDOWN=140,BLADE_COOLDOWN=120;
    public static final double HAMMER_COST=14,STAFF_COST=10,TRIDENT_COST=12,BLADE_COST=10;
    public static final double HAMMER_RADIUS=3.5,STAFF_RANGE=16,TRIDENT_REACH=4.5,BLADE_RADIUS=3.2;

    /** Essências que um campeão abatido deixa: duas, ou três quando a rolagem em [0,1) cai na metade de cima. */
    public static int championEssences(double roll){return roll>=.5?3:2;}
    /** Distância de um ponto ao segmento a-b no plano do chão (faixas, estocadas, ondas). */
    public static double toSegment(double px,double pz,double ax,double az,double bx,double bz){
        double abx=bx-ax,abz=bz-az,l2=abx*abx+abz*abz;
        double t=l2<1e-9?0:Math.max(0,Math.min(1,((px-ax)*abx+(pz-az)*abz)/l2));
        return Math.hypot(px-(ax+abx*t),pz-(az+abz*t));
    }

    private ElementalGearRules(){}
}
