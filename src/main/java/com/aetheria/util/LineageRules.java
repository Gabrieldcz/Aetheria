package com.aetheria.util;

import java.util.Set;

/**
 * The numbers behind the six elemental lineages, with no Minecraft types so they are unit-tested as they are:
 * {@code character.Lineages} feeds the world's facts in (is the player standing on stone, is this damage fire) and
 * acts on what comes out. The descriptions in the catalog quote exactly these values.
 */
public final class LineageRules {
    public static final Set<String> NEW=Set.of("cinderborn","terran","atlantean","zephyr","echoborn","titanborn");
    /** Cinderborn: chance of a weapon blow or a fire ability to leave its target Em Chamas. */
    public static final float BURN_CHANCE=.25F;
    /** Echoborn: share of maximum mana a reaction returns, and the ticks before it can happen again. */
    public static final double ECHO_MANA=.12;
    public static final int ECHO_COOLDOWN=60;
    /** Echoborn: what is left of a fresh Wither, Darkness or Slowness. */
    public static final float CURSE_KEPT=.67F;
    /** Terran, with its feet on earth: armour and knockback resistance. */
    public static final double TERRAN_ARMOR=2,TERRAN_FOOTING=.25;
    /** Titanborn: maximum health and knockback resistance. */
    public static final double TITAN_HEALTH=4,TITAN_FOOTING=.15;
    /** Zephyr: movement speed (the player's base is .1, so this is +10%) and jump strength (base .42). */
    public static final double ZEPHYR_SPEED=.01,ZEPHYR_JUMP=.06;
    /** Atlantean: water movement efficiency (0 to 1), oxygen bonus (as levels of Respiration) and the health mended every two seconds in water or rain. */
    public static final double ATLANTEAN_SWIM=.6,ATLANTEAN_BREATH=3;
    public static final float ATLANTEAN_MEND=.5F;

    private static boolean heavy(String effect){
        return ComboRules.crusher(effect)||AbilityMath.EFFECTS.contains(effect)&&CastMotion.style(effect)==CastMotion.Style.HEAVY;
    }
    /** Multiplier on what an ability deals. {@code grounded}: the caster stands on earth, stone or sand. */
    public static float power(String lineage,String effect,boolean grounded){
        return switch(lineage){
            case "terran" -> grounded&&(AbilityMath.element(effect).equals("earth")||ComboRules.crusher(effect))?1.1F:1F;
            case "atlantean" -> AbilityMath.element(effect).equals("water")?1.1F:1F;
            case "titanborn" -> heavy(effect)?1.12F:1F;
            default -> 1F;
        };
    }
    /** Zephyr: air and mobility abilities reach a tenth farther. */
    public static double range(String lineage,String effect,double base){
        return lineage.equals("zephyr")&&(AbilityMath.element(effect).equals("air")||AbilityMath.augment(effect)==AbilityMath.Augment.MOBILITY)?base*1.1:base;
    }
    /** Multiplier on damage taken. */
    public static float taken(String lineage,boolean fire,boolean fall,boolean nether){
        float k=1;
        if(lineage.equals("cinderborn")){if(fire)k*=.5F;if(nether)k*=.9F;}
        else if(lineage.equals("zephyr")&&fall)k*=.35F;
        return k;
    }
    /** Whether a fire ability counts for the Cinderborn's chance to burn. */
    public static boolean kindles(String lineage,String effect){return lineage.equals("cinderborn")&&AbilityMath.element(effect).equals("fire");}
    private LineageRules(){}
}
