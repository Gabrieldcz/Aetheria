package com.aetheria.city;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * As regras de um ataque noturno a uma cidade, sem o mundo (CityRaidRulesTest): quando pode vir, quantas ondas,
 * quem marcha em cada uma e o que os defensores ganham. city/CityRaids as coloca em prática.
 */
public final class CityRaidRules {
    /** Noite pelo relógio do dia: os ataques começam entre o anoitecer e a madrugada, e se dissipam ao amanhecer. */
    public static boolean startHours(long time){long t=Math.floorMod(time,24000L);return t>=13000&&t<20000;}
    public static boolean dawn(long time){long t=Math.floorMod(time,24000L);return t>=23000||t<12500;}
    /** Noites entre dois ataques a uma mesma cidade depois de uma vitória, ou depois de um que se dissipou. */
    public static final int REST_AFTER_VICTORY=3,REST_AFTER_FADE=2;
    /** Uma chance em tantas a cada checagem de dez segundos, à noite e com alguém por perto: em cerca de metade das noites a cidade fica sujeita a um. */
    public static final int CHANCE=60;
    public static int waves(boolean capital){return capital?4:3;}
    /** Quantos vêm numa onda: mais a cada onda, alguns a mais para cada defensor extra e na capital; nunca passa de 16. */
    public static int size(int wave,int waves,int players,boolean capital){
        int n=4+2*wave+2*Math.max(0,Math.min(players,4)-1)+(capital?2:0);
        return Math.min(16,n);
    }
    /** Os atacantes de uma onda, por id de entidade; a última onda traz o capitão da horda. */
    public static List<String> wave(int wave,int waves,int players,boolean capital,long seed){
        var rnd=new Random(seed*31+wave);int n=size(wave,waves,players,capital);var out=new ArrayList<String>(n);
        if(wave==waves)out.add(CAPTAIN);
        while(out.size()<n){
            int roll=rnd.nextInt(100);
            String id=switch(wave){
                case 1->roll<55?"minecraft:zombie":roll<85?"minecraft:skeleton":"minecraft:spider";
                case 2->roll<35?"minecraft:zombie":roll<60?"minecraft:skeleton":roll<75?"minecraft:spider":roll<90?"minecraft:husk":"aetheria:crypt_ghoul";
                default->roll<25?"minecraft:zombie":roll<45?"minecraft:skeleton":roll<60?"minecraft:stray":roll<75?"minecraft:husk":roll<88?"minecraft:spider":"aetheria:crypt_ghoul";
            };
            out.add(id);
        }
        return out;
    }
    /** Representa o capitão numa lista de onda: um zumbi grande de ferro, com nome, brilhando. */
    public static final String CAPTAIN="captain";
    /** O que um defensor ganha por uma vitória: XP, esmeraldas, gemas e a gratidão da cidade (mais pelos próprios abates). */
    public record Reward(int xp,int emeralds,int gems,int gratitude){}
    public static Reward reward(int waves,int kills,boolean capital){
        int xp=150+90*waves+15*Math.min(kills,20)+(capital?150:0);
        return new Reward(xp,4+2*waves,1+Math.min(2,kills/5)+(capital?1:0),10+2*Math.min(kills,10));
    }
    private CityRaidRules(){}
}
