package com.aetheria.city;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CityTerrainTest {
    @Test void smoothStepEndsFlatAndStaysInRange(){
        assertEquals(0,CityTerrain.smooth(-1));assertEquals(0,CityTerrain.smooth(0));
        assertEquals(1,CityTerrain.smooth(1));assertEquals(1,CityTerrain.smooth(2));
        assertEquals(0.5,CityTerrain.smooth(0.5),1e-9);
        for(double t=0;t<1;t+=0.01)assertTrue(CityTerrain.smooth(t+0.01)>=CityTerrain.smooth(t));
    }
    @Test void ringNoiseClosesRoundTheTown(){
        // Nenhuma emenda onde o ângulo dá a volta: a largura da borda precisa se fechar por toda a volta.
        for(long seed:new long[]{1,42,-7})for(int cycles:new int[]{5,6}){
            assertEquals(CityTerrain.noiseRing(seed,0,cycles),CityTerrain.noiseRing(seed,1,cycles),1e-9);
            assertEquals(CityTerrain.noiseRing(seed,0.999999,cycles),CityTerrain.noiseRing(seed,0,cycles),1e-4);
        }
    }
    @Test void noiseIsSmoothAndBounded(){
        for(int i=0;i<2000;i++){double x=i*0.37,z=i*0.11;double v=CityTerrain.noise2(9,x,z);
            assertTrue(v>=0&&v<=1);assertTrue(Math.abs(CityTerrain.noise2(9,x+0.01,z)-v)<0.05);}
        for(int i=0;i<1000;i++){double h=CityTerrain.hash01(3,i,-i);assertTrue(h>=0&&h<1);}
    }
}
