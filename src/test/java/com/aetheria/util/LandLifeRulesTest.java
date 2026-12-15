package com.aetheria.util;

import org.junit.jupiter.api.Test;
import static com.aetheria.util.LandLifeRules.Life.*;
import static org.junit.jupiter.api.Assertions.*;

class LandLifeRulesTest {
    @Test void flocksOnlyByDayUnderOpenSky(){
        assertEquals(LandLifeRules.MAX_FLOCKS,LandLifeRules.wanted(FLOCK,"plains",false,false,true,1F));
        assertEquals(0,LandLifeRules.wanted(FLOCK,"plains",true,false,true,1F));
        assertEquals(0,LandLifeRules.wanted(FLOCK,"plains",false,false,false,1F));
    }
    @Test void butterfliesOverFlowersFirefliesInDampNights(){
        assertEquals(LandLifeRules.MAX_BUTTERFLIES,LandLifeRules.wanted(BUTTERFLY,"flower_forest",false,false,true,1F));
        assertTrue(LandLifeRules.wanted(BUTTERFLY,"forest",false,false,true,1F)>0);
        assertEquals(0,LandLifeRules.wanted(BUTTERFLY,"forest",true,false,true,1F));
        assertEquals(LandLifeRules.MAX_FIREFLIES,LandLifeRules.wanted(FIREFLY,"charco_profundo",true,false,true,1F));
        assertEquals(LandLifeRules.MAX_FIREFLIES,LandLifeRules.wanted(FIREFLY,"swamp",true,false,true,1F));
        assertEquals(0,LandLifeRules.wanted(FIREFLY,"swamp",false,false,true,1F));
    }
    @Test void barrenLandRainAndTheSettingClearEverything(){
        for(var life:LandLifeRules.Life.values())for(String b:new String[]{"desert","dunas_de_ossos","cume_glacial","ocean","deep_ocean","cinder_forest","basalt_deltas","crimson_forest","warped_forest","soul_sand_valley","the_end","jagged_peaks"}){
            assertEquals(0,LandLifeRules.wanted(life,b,false,false,true,1F),life+" in "+b);
            assertEquals(0,LandLifeRules.wanted(life,b,true,false,true,1F),life+" at night in "+b);
        }
        for(var life:LandLifeRules.Life.values()){
            assertEquals(0,LandLifeRules.wanted(life,"swamp",life==FIREFLY,true,true,1F));
            assertEquals(0,LandLifeRules.wanted(life,"swamp",life==FIREFLY,false,true,0F));
        }
        assertTrue(LandLifeRules.wanted(FIREFLY,"swamp",true,false,true,.4F)<LandLifeRules.MAX_FIREFLIES);
    }
    @Test void countsStayWithinTheirCaps(){
        for(double r=0;r<=1.0;r+=.01){int n=LandLifeRules.flockSize(r);assertTrue(n>=5&&n<=11);}
        assertEquals(11,LandLifeRules.flockSize(1));
        for(long t=0;t<400;t++)for(int s=0;s<20;s++){float g=LandLifeRules.glow(t,s);assertTrue(g>=0&&g<=1);}
    }
    @Test void aFireflyNeverFillsTheScreen(){
        assertEquals(1,LandLifeRules.sparkle(16));assertEquals(1,LandLifeRules.sparkle(24));
        // The halo is 3.4 blocks wide at its brightest; with a 70 degree view some 1.4 blocks a block away fill the height.
        for(double d=.5;d<24;d+=.1)assertTrue(3.4*LandLifeRules.sparkle(d)/(1.4*d)<=.25,"at "+d);
    }
}
