package com.aetheria.ocean;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShipwreckLayoutTest {
    @Test void layoutIsDeterministicAndGraveyardsHoldSeveralHulls() {
        for(long seed=0;seed<40;seed++){
            assertEquals(ShipwreckLayout.layout(ShipwreckLayout.Kind.GALLEON,seed),ShipwreckLayout.layout(ShipwreckLayout.Kind.GALLEON,seed));
            var yard=ShipwreckLayout.layout(ShipwreckLayout.Kind.GRAVEYARD,seed);
            assertTrue(yard.size()>=3&&yard.size()<=5);
            for(var s:yard)assertTrue(Math.abs(s.dx())<=24&&Math.abs(s.dz())<=24,"hull stays near the site centre");
            var beached=ShipwreckLayout.layout(ShipwreckLayout.Kind.BEACHED,seed).getFirst();
            assertTrue(beached.kind()==ShipwreckLayout.Kind.CARAVEL||beached.kind()==ShipwreckLayout.Kind.FISHING_BOAT);
            assertTrue(beached.broken()<0,"beached hulls stay whole");
        }
    }
    @Test void rotationIsOrthonormal() {
        double[] r=ShipwreckLayout.rot(37,-9,170);
        for(int i=0;i<3;i++)for(int j=0;j<3;j++){
            double dot=r[i*3]*r[j*3]+r[i*3+1]*r[j*3+1]+r[i*3+2]*r[j*3+2];
            assertEquals(i==j?1:0,dot,1e-9);
        }
        // Yaw 0 aponta a proa (+X no referencial do navio) para +Z, como faz o yaw do Minecraft.
        double[] y0=ShipwreckLayout.rot(0,0,0);
        assertEquals(0,y0[0],1e-9);assertEquals(1,y0[6],1e-9);
    }
}
