package com.aetheria.util;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * What the elemental equipment is worth: how much a ring, the Mask of Convergence, an elemental weapon or an elemental
 * inscription adds to abilities of an element, the numbers of the four weapons, and what the champions drop. Pure, so
 * the unit tests pin it without a game.
 */
public final class ElementalGearRules {
    /** The four elements that have essences, rings, weapons and champions. */
    public static final List<String> ELEMENTS=List.of("earth","fire","water","air");
    /** Accessory power id of each elemental ring, and the mask's. */
    public static final Map<String,String> RING_ELEMENT=Map.of("living_earth","earth","eternal_flame","fire","deep_tide","water","gale","air");
    public static final String MASK="convergence";
    /** Inscription (enchantment) id of each element. */
    public static final Map<String,String> ENCHANT_ELEMENT=Map.of("tectonic_edge","earth","ember_brand","fire","undertow","water","zephyr_stride","air");

    /** A ring's own element, the element kin to it, the mask on any element, the mask per different elemental ring worn. */
    public static final double RING=.12,RING_KIN=.06,MASK_ALL=.05,MASK_PER_RING=.02;
    /** An elemental weapon in the hand, and each level of an elemental inscription. */
    public static final double WEAPON=.10,ENCHANT_PER_LEVEL=.04;
    /** However much is worn, equipment never adds more than this. */
    public static final double CAP=.40;

    /** Ice answers to the ring of the tide as water's kin; nothing else is kin to anything. */
    public static boolean kin(String gearElement,String abilityElement){return "water".equals(gearElement)&&"ice".equals(abilityElement);}

    /**
     * The multiplier equipment gives to an ability of {@code element} ("earth", "fire", "water", "air", "ice", "void";
     * anything else, or nothing, is 1): rings by their power ids (each kind once), the mask, the element of the weapon
     * in hand and of the inscription on it or on the boots with its level.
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

    // ---- the four weapons: damage of the active, its cooldown in ticks, what it costs (vigor, or mana for the staff)
    public static final float HAMMER_SLAM=7,STAFF_BOLT=6,TRIDENT_THRUST=5,BLADE_GUST=3,HAMMER_TREMOR=2,TRIDENT_STEAM=3;
    public static final int HAMMER_COOLDOWN=160,STAFF_COOLDOWN=50,TRIDENT_COOLDOWN=140,BLADE_COOLDOWN=120;
    public static final double HAMMER_COST=14,STAFF_COST=10,TRIDENT_COST=12,BLADE_COST=10;
    public static final double HAMMER_RADIUS=3.5,STAFF_RANGE=16,TRIDENT_REACH=4.5,BLADE_RADIUS=3.2;

    /** Essences a fallen champion leaves: two, or three when the roll in [0,1) is in its upper half. */
    public static int championEssences(double roll){return roll>=.5?3:2;}
    /** Distance from a point to the segment a-b on the ground plane (lanes, thrusts, waves). */
    public static double toSegment(double px,double pz,double ax,double az,double bx,double bz){
        double abx=bx-ax,abz=bz-az,l2=abx*abx+abz*abz;
        double t=l2<1e-9?0:Math.max(0,Math.min(1,((px-ax)*abx+(pz-az)*abz)/l2));
        return Math.hypot(px-(ax+abx*t),pz-(az+abz*t));
    }

    private ElementalGearRules(){}
}
