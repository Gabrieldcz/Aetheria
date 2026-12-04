package com.aetheria.util;

import java.util.Set;

/**
 * Os números por trás das seis linhagens elementais, sem tipos do Minecraft, para serem testados como estão:
 * {@code character.Lineages} fornece os fatos do mundo (o jogador está sobre pedra, este dano é de fogo) e
 * age sobre o resultado. As descrições do catálogo citam exatamente estes valores.
 */
public final class LineageRules {
    public static final Set<String> NEW=Set.of("cinderborn","terran","atlantean","zephyr","echoborn","titanborn");
    /** Cinderborn: chance de um golpe de arma ou de uma habilidade de fogo deixar o alvo Em Chamas. */
    public static final float BURN_CHANCE=.25F;
    /** Echoborn: fração da mana máxima que uma reação devolve, e os ticks até ela poder acontecer de novo. */
    public static final double ECHO_MANA=.12;
    public static final int ECHO_COOLDOWN=60;
    /** Echoborn: o que sobra de um Wither, Escuridão ou Lentidão recém-aplicados. */
    public static final float CURSE_KEPT=.67F;
    /** Terran, com os pés na terra: armadura e resistência a repulsão. */
    public static final double TERRAN_ARMOR=2,TERRAN_FOOTING=.25;
    /** Titanborn: vida máxima e resistência a repulsão. */
    public static final double TITAN_HEALTH=4,TITAN_FOOTING=.15;
    /** Zephyr: velocidade de movimento (a base do jogador é .1, então isto é +10%) e força do pulo (base .42). */
    public static final double ZEPHYR_SPEED=.01,ZEPHYR_JUMP=.06;
    /** Atlantean: eficiência de movimento na água (0 a 1), bônus de oxigênio (em níveis de Respiração) e a vida recuperada a cada dois segundos na água ou na chuva. */
    public static final double ATLANTEAN_SWIM=.6,ATLANTEAN_BREATH=3;
    public static final float ATLANTEAN_MEND=.5F;

    private static boolean heavy(String effect){
        return ComboRules.crusher(effect)||AbilityMath.EFFECTS.contains(effect)&&CastMotion.style(effect)==CastMotion.Style.HEAVY;
    }
    /** Multiplicador sobre o que uma habilidade causa. {@code grounded}: o conjurador está sobre terra, pedra ou areia. */
    public static float power(String lineage,String effect,boolean grounded){
        return switch(lineage){
            case "terran" -> grounded&&(AbilityMath.element(effect).equals("earth")||ComboRules.crusher(effect))?1.1F:1F;
            case "atlantean" -> AbilityMath.element(effect).equals("water")?1.1F:1F;
            case "titanborn" -> heavy(effect)?1.12F:1F;
            default -> 1F;
        };
    }
    /** Zephyr: habilidades de ar e de mobilidade alcançam um décimo mais longe. */
    public static double range(String lineage,String effect,double base){
        return lineage.equals("zephyr")&&(AbilityMath.element(effect).equals("air")||AbilityMath.augment(effect)==AbilityMath.Augment.MOBILITY)?base*1.1:base;
    }
    /** Multiplicador sobre o dano recebido. */
    public static float taken(String lineage,boolean fire,boolean fall,boolean nether){
        float k=1;
        if(lineage.equals("cinderborn")){if(fire)k*=.5F;if(nether)k*=.9F;}
        else if(lineage.equals("zephyr")&&fall)k*=.35F;
        return k;
    }
    /** Se uma habilidade de fogo conta para a chance de queimar do Cinderborn. */
    public static boolean kindles(String lineage,String effect){return lineage.equals("cinderborn")&&AbilityMath.element(effect).equals("fire");}
    private LineageRules(){}
}
