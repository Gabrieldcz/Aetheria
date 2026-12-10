package com.aetheria.util;

/**
 * F13: the numbers behind the sea's client-side life (AmbientSea), pure so tests hold the limits. Everything here is
 * drawn by the client only: it costs the server nothing.
 */
public final class SeaRules {
    private SeaRules(){}
    /** Never more shoals than this around one camera, whatever the water. */
    public static final int MAX_SCHOOLS=10;
    /** Never more fish leaping at once. */
    public static final int MAX_LEAPS=3;

    /** Shoals wanted around the camera: dense on warm reefs, fewer in cold seas, a couple seen from a boat. */
    public static int schoolsWanted(boolean submerged,boolean ocean,boolean warm,boolean cold,int depth){
        if(!submerged)return ocean?2:0;
        if(!ocean)return 3;
        if(warm&&depth<20)return MAX_SCHOOLS;
        return cold?6:8;
    }
    /** Which fish: 0 sardines, 1 to 4 reef fish, 5 lanternfish (glowing; the deep, and the open sea at night). */
    public static int species(int depth,boolean warm,boolean cold,boolean night,int roll){
        if(depth>28||night&&depth>12&&!warm)return 5;
        if(warm)return 1+Math.floorMod(roll,4);
        if(cold)return 0;
        return Math.floorMod(roll,3)==0?4:0;
    }
    /** Fish in a new shoal. */
    public static int shoalSize(int species,int roll){
        int r=Math.floorMod(roll,1000);
        return species==0?18+r%18:species==5?10+r%10:7+r%9;
    }
    /** A creature shoals flee from, by its registry path. */
    public static boolean predator(String path){
        if(path==null)return false;
        for(String p:new String[]{"shark","orca","barracuda","guardian","drowned","pike","eel","leviathan","dolphin"})if(path.contains(p))return true;
        return false;
    }
    /** Ticks between leaping fish seen from the surface: often on a calm warm sea, never under the water. */
    public static int leapEvery(boolean submerged,boolean ocean,boolean warm){
        if(submerged||!ocean)return 0;
        return warm?50:90;
    }
    /** Spray particles a tick over a stormy sea: none when calm, more in thunder. */
    public static int spray(boolean raining,boolean thunder,boolean ocean,boolean nearSurface){
        if(!raining||!ocean||!nearSurface)return 0;
        return thunder?14:6;
    }
    /** One in how many ticks a breaking crest (a burst of spray along a wave) shows over a stormy sea; 0 for never. */
    public static int crestOdds(boolean raining,boolean thunder,boolean ocean,boolean nearSurface){
        if(!raining||!ocean||!nearSurface)return 0;
        return thunder?6:15;
    }
    /** One in how many ticks a glow speck shows around a submerged camera: the deep glows, more so at night. */
    public static int glowOdds(int depth,boolean night){
        if(night&&depth>8)return 1;
        if(depth>22)return 4;
        return 0;
    }
}
