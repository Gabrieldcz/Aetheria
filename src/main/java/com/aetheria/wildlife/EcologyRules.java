package com.aetheria.wildlife;

/** Regras ambientais puras, usadas tanto pelo spawn nativo quanto pela reposição limitada. */
public final class EcologyRules {
    public static boolean allowed(boolean hostile,boolean peaceful,String medium,boolean amphibious,boolean water,
                                  boolean lava,boolean supported,boolean free,boolean active,int light,int lightLimit){
        if(!free||!active||hostile&&peaceful||hostile&&light>lightLimit)return false;
        return switch(medium){
            case "lava"->lava;
            case "water"->water;
            case "air"->!lava&&!water;
            case "land"->!lava&&(supported&&!water||amphibious&&water);
            default->false;
        };
    }
    public static float chainDamage(float damage,float targetMaxHealth){return Math.min(Math.max(0,damage),Math.max(2,targetMaxHealth*.28F));}
    public static int sampleDay(long monotonicTicks){return (int)Math.min(Integer.MAX_VALUE,Math.max(0,monotonicTicks)/24000);}
    private EcologyRules(){}
}
