package com.aetheria.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BiomeHazeTest {
    static final String[] MOD={"prism_forest","moonlit_forest","cinder_forest","mata_fechada","charco_profundo","selva_esmeralda",
            "bosque_da_serpente","dunas_de_ossos","desfiladeiro_rubro","cume_glacial","pico_das_tempestades"};
    @Test void everyValueIsInRange(){
        for(String b:MOD)for(boolean n:new boolean[]{false,true}){float s=BiomeHaze.startShare(b,n);assertTrue(s>=BiomeHaze.FLOOR&&s<=1F,b);}
        assertEquals(1F,BiomeHaze.startShare("plains",false));
        assertEquals(1F,BiomeHaze.startShare(null,true));
    }
    @Test void thickPlacesAreThickerThanOpenOnes(){
        assertTrue(BiomeHaze.startShare("charco_profundo",false)<BiomeHaze.startShare("desfiladeiro_rubro",false));
        assertTrue(BiomeHaze.startShare("moonlit_forest",true)<BiomeHaze.startShare("moonlit_forest",false));
    }
    @Test void easingIsGradualAndArrives(){
        float v=1F;v=BiomeHaze.ease(v,.3F);assertTrue(v<1F&&v>.95F);
        for(int i=0;i<2000;i++)v=BiomeHaze.ease(v,.3F);assertEquals(.3F,v,1e-6);
        assertEquals(BiomeHaze.FLOOR,BiomeHaze.ease(BiomeHaze.FLOOR,0F),1e-6);
    }
}
