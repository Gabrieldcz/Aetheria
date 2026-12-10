package com.aetheria.city;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** F11 item 2: bowed streets keep their crossings, keep off the plaza and every fixed footprint, and differ by seed. */
class CityLayoutTest {
    static final List<Integer> XS=List.of(-58,-30,-2,26,58),ZS=List.of(-55,-23,9,37,60);
    /** Limiar's pieces with their template sizes (x, z, size x, size z), as read from the structure files. */
    static final int[][] PIECES={{-54,-52,15,19},{-26,-52,19,23},{2,-52,19,23},{30,-52,19,19},{-54,-20,19,23},{30,-20,19,19},
        {-54,12,15,19},{30,12,19,23},{-54,40,15,19},{-26,40,15,19},{2,40,19,23},{30,40,19,23}};
    static List<CityLayout.Box> kept(){
        var out=new ArrayList<CityLayout.Box>();
        for(var p:PIECES)out.add(new CityLayout.Box(p[0],p[1],p[0]+p[2]-1,p[1]+p[3]-1));
        out.add(new CityLayout.Box(-17,-17,17,17));
        out.add(new CityLayout.Box(-25,15,-19,21));out.add(new CityLayout.Box(19,-11,25,-5));
        for(int[] r:new int[][]{{-17,2},{40,-43},{0,56},{-17,48}})out.add(new CityLayout.Box(r[0]-2,r[1]-2,r[0]+2,r[1]+2));
        out.addAll(CityLayout.FURNITURE);
        return out;
    }

    @Test void noBendsMeansTheBlueprintGrid(){
        var L=new CityLayout(XS,ZS,null);
        assertTrue(L.straight());
        assertEquals(0,L.dx(-30,5));assertEquals(3,L.dx(-27,5));assertEquals(2,L.dz(0,-21));
    }

    @Test void bendsStayClearOfTheTownAndItsCrossings(){
        int bowed=0;var seen=new java.util.HashSet<String>();
        for(long seed=0;seed<200;seed++){
            var amps=CityLayout.draw(XS,ZS,kept(),seed*0x9E3779B97F4A7C15L+seed);
            assertEquals(XS.size()*(ZS.size()-1)+ZS.size()*(XS.size()-1),amps.length);
            seen.add(java.util.Arrays.toString(amps));
            var L=new CityLayout(XS,ZS,amps);
            for(int a:amps){assertTrue(a>=0&&a<=CityLayout.MAX_BEND);if(a>0)bowed++;}
            // Every crossing stays put: quests, walks and guards stand on them.
            for(int x:XS)for(int z:ZS)if(Math.abs(x)<=61&&Math.abs(z)<=61){assertEquals(0,L.dx(x,z));assertEquals(0,L.dz(x,z));}
            // The first street of each direction (the wall's avenue gardens) and the streets across the plaza stay straight.
            for(int t=-61;t<=61;t++){assertEquals(-58,L.nsAt(0,t));assertEquals(-55,L.ewAt(0,t));}
            for(int t=-21;t<=21;t++){assertEquals(-2,L.nsAt(2,t));assertEquals(9,L.ewAt(2,t));}
            // Nothing the town lays at fixed places comes within the new street, its kerb and its verge.
            for(int x=-61;x<=61;x++)for(int z=-61;z<=61;z++){
                boolean nowStreet=L.dx(x,z)<=3||L.dz(x,z)<=3;
                boolean wasStreet=near(XS,x)<=3||near(ZS,z)<=3;
                if(!nowStreet||wasStreet)continue;
                for(var b:kept())assertFalse(b.has(x,z),"seed "+seed+" street over a footprint at "+x+","+z);
            }
        }
        assertTrue(bowed>200,"too few stretches bow: "+bowed);
        assertTrue(seen.size()>50,"layouts barely change with the seed: "+seen.size());
    }

    @Test void aStretchBowsAsAHalfSine(){
        assertEquals(0,CityLayout.offset(3,-55,-23,-55));assertEquals(0,CityLayout.offset(3,-55,-23,-54));
        assertEquals(3,CityLayout.offset(3,-55,-23,-39));assertEquals(0,CityLayout.offset(3,-55,-23,-23));
    }
    private static int near(List<Integer> l,int v){int d=Integer.MAX_VALUE;for(int x:l)d=Math.min(d,Math.abs(v-x));return d;}
}
