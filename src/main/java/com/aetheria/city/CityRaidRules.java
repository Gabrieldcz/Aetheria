package com.aetheria.city;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The rules of a night attack on a city, without the world (CityRaidRulesTest): when one may come, how many waves,
 * who marches in each, and what the defenders earn. city/CityRaids plays them out.
 */
public final class CityRaidRules {
    /** Night by the day's clock: raids start between dusk and the small hours, and fade at dawn. */
    public static boolean startHours(long time){long t=Math.floorMod(time,24000L);return t>=13000&&t<20000;}
    public static boolean dawn(long time){long t=Math.floorMod(time,24000L);return t>=23000||t<12500;}
    /** Nights between two attacks on one city after a victory, or after one that faded. */
    public static final int REST_AFTER_VICTORY=3,REST_AFTER_FADE=2;
    /** One chance in this many per ten-second check, at night with someone near: about half the nights the city is open to one. */
    public static final int CHANCE=60;
    public static int waves(boolean capital){return capital?4:3;}
    /** How many come in a wave: more each wave, a couple more for each extra defender and in the capital; never past 16. */
    public static int size(int wave,int waves,int players,boolean capital){
        int n=4+2*wave+2*Math.max(0,Math.min(players,4)-1)+(capital?2:0);
        return Math.min(16,n);
    }
    /** The marchers of a wave, by entity id; the last wave brings the horde's captain. */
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
    /** Stands for the captain in a wave list: a big zombie in iron, named, glowing. */
    public static final String CAPTAIN="captain";
    /** What a defender earns for a victory: XP, emeralds, gems and the city's gratitude (more for their own kills). */
    public record Reward(int xp,int emeralds,int gems,int gratitude){}
    public static Reward reward(int waves,int kills,boolean capital){
        int xp=150+90*waves+15*Math.min(kills,20)+(capital?150:0);
        return new Reward(xp,4+2*waves,1+Math.min(2,kills/5)+(capital?1:0),10+2*Math.min(kills,10));
    }
    private CityRaidRules(){}
}
