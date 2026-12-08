package com.aetheria.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SandstormTest {
    @Test void onlySandyLandInRealRainHasAStorm(){
        assertEquals(0F,Sandstorm.strength(1F,false));
        assertEquals(0F,Sandstorm.strength(.1F,true));
        assertEquals(0F,Sandstorm.strength(Float.NaN,true));
        assertEquals(1F,Sandstorm.strength(1F,true),1e-6);
        float half=Sandstorm.strength(.6F,true);assertTrue(half>.4F&&half<.6F,""+half);
    }
    @Test void hazeClosesInButNeverBelowTheFloor(){
        assertEquals(.55F,Sandstorm.hazeShare(.55F,0F));
        assertEquals(Math.max(BiomeHaze.FLOOR,Sandstorm.STORM_SHARE),Sandstorm.hazeShare(.55F,1F),1e-6);
        for(float s=0;s<=1F;s+=.05F){float v=Sandstorm.hazeShare(1F,s);assertTrue(v>=BiomeHaze.FLOOR&&v<=1F);}
        assertTrue(Sandstorm.hazeShare(1F,.5F)<1F);
    }
    @Test void grainsRespectTheParticleCap(){
        for(float s=0;s<=1F;s+=.1F)for(float l=0;l<=1F;l+=.25F)assertTrue(Sandstorm.grains(s,l)<=AmbienceRules.MAX_PER_TICK);
        assertEquals(0,Sandstorm.grains(0F,1F));
        assertEquals(AmbienceRules.MAX_PER_TICK,Sandstorm.grains(1F,1F));
        assertTrue(Sandstorm.grains(1F,AmbienceRules.CALM)<AmbienceRules.MAX_PER_TICK);
    }
    @Test void gustsComeMoreOftenAndLouderInAStrongStorm(){
        assertTrue(Sandstorm.gustDelay(1F,0)<Sandstorm.gustDelay(.2F,0));
        assertTrue(Sandstorm.gustVolume(1F)>Sandstorm.gustVolume(.2F));
        assertTrue(Sandstorm.gustVolume(5F)<=.8F+1e-6);
    }
    @Test void viewShrinksButNeverCloses(){
        assertEquals(192F,Sandstorm.fogEnd(192F,0F));
        assertEquals(Sandstorm.MIN_END,Sandstorm.fogEnd(64F,1F),1e-6);
        assertTrue(Sandstorm.fogEnd(256F,1F)<256F*.4F);
        assertEquals(30F,Sandstorm.fogEnd(30F,1F));
        for(float s=0;s<=1F;s+=.1F)assertTrue(Sandstorm.fogEnd(128F,s)>=Sandstorm.MIN_END);
    }
    @Test void fogTurnsTheColourOfTheSand(){
        float[] none=Sandstorm.tint(.2F,.3F,.9F,0F,false);assertArrayEquals(new float[]{.2F,.3F,.9F},none,1e-6F);
        float[] full=Sandstorm.tint(.2F,.3F,.9F,1F,false);assertTrue(full[0]>.55F&&full[2]<.7F,"a blue sky turns warm");
        float[] red=Sandstorm.tint(.2F,.3F,.9F,1F,true);assertTrue(red[0]-red[1]>full[0]-full[1]);
    }
}
