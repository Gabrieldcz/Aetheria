package com.aetheria.util;

import com.aetheria.util.CitySiteRules.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CitySiteRulesTest {
    static final int SEA=63;
    static List<Sample> flat(Spec s,int h,Land land){
        var out=new ArrayList<Sample>();for(int[] o:CitySiteRules.footprint(s))out.add(new Sample(o[0],o[1],h,land));return out;
    }
    @Test void candidatesFollowTheSeedAndStayInTheirBand(){
        for(var s:CitySiteRules.SPECS){
            var a=CitySiteRules.candidates(s,1234L);var b=CitySiteRules.candidates(s,1234L);var c=CitySiteRules.candidates(s,98765L);
            assertEquals(a.size(),b.size());for(int i=0;i<a.size();i++)assertArrayEquals(a.get(i),b.get(i),s.id());
            boolean differ=false;for(int i=0;i<a.size();i++)if(!Arrays.equals(a.get(i),c.get(i)))differ=true;
            assertTrue(differ,s.id()+" moves with the seed");
            for(int[] p:a){
                double d=Math.hypot(p[0],p[1]);assertTrue(d>=s.minDist()-2&&d<=s.maxDist()+2,s.id()+" distance "+d);
                double ang=Math.toDegrees(Math.atan2(p[1],p[0]));double off=Math.abs(((ang-s.bearing())%360+540)%360-180);
                assertTrue(off<=s.spread()+8,s.id()+" swings "+off);
            }
        }
    }
    @Test void theWideSearchGoesAllRoundAndFurther(){
        for(var s:CitySiteRules.SPECS){
            var wide=CitySiteRules.candidates(s,7L,true);double maxOff=0,maxD=0,minD=1e9;
            for(int[] p:wide){double ang=Math.toDegrees(Math.atan2(p[1],p[0]));maxOff=Math.max(maxOff,Math.abs(((ang-s.bearing())%360+540)%360-180));
                double d=Math.hypot(p[0],p[1]);maxD=Math.max(maxD,d);minD=Math.min(minD,d);}
            assertTrue(maxOff>170,s.id()+" turns all round");
            assertTrue(maxD>s.maxDist()*1.5&&minD<s.minDist(),s.id()+" reaches past its band, both ways");
        }
    }
    @Test void waterUnderTheTownOrACliffRulesASiteOut(){
        var s=CitySiteRules.spec("limiar");
        assertFalse(Double.isNaN(CitySiteRules.score(s,flat(s,70,Land.PLAIN),SEA,300,false)));
        var wet=flat(s,70,Land.PLAIN);wet.set(3,new Sample(wet.get(3).dx(),wet.get(3).dz(),70,Land.WATER));
        assertTrue(Double.isNaN(CitySiteRules.score(s,wet,SEA,300,false)));
        var cliff=flat(s,70,Land.PLAIN);cliff.set(5,new Sample(cliff.get(5).dx(),cliff.get(5).dz(),70+CitySiteRules.MAX_RELIEF+1,Land.PLAIN));
        assertTrue(Double.isNaN(CitySiteRules.score(s,cliff,SEA,300,false)));
        assertFalse(Double.isNaN(CitySiteRules.score(s,cliff,SEA,300,true)),"the relaxed pass takes steeper land");
        assertTrue(Double.isNaN(CitySiteRules.score(s,wet,SEA,300,true)),"never water under the town");
    }
    @Test void flatterLikedNearerLandScoresHigher(){
        var s=CitySiteRules.spec("limiar");
        var rough=flat(s,70,Land.PLAIN);rough.set(4,new Sample(rough.get(4).dx(),rough.get(4).dz(),90,Land.PLAIN));
        assertTrue(CitySiteRules.score(s,flat(s,70,Land.PLAIN),SEA,310,false)>CitySiteRules.score(s,rough,SEA,310,false));
        assertTrue(CitySiteRules.score(s,flat(s,70,Land.PLAIN),SEA,310,false)>CitySiteRules.score(s,flat(s,70,Land.WET),SEA,310,false));
        assertTrue(CitySiteRules.score(s,flat(s,70,Land.PLAIN),SEA,310,false)>CitySiteRules.score(s,flat(s,70,Land.PLAIN),SEA,415,false));
    }
    @Test void thePortMustTouchTheSea(){
        var s=CitySiteRules.spec("mare_vela");assertTrue(s.coast());
        assertTrue(Double.isNaN(CitySiteRules.score(s,flat(s,68,Land.PLAIN),SEA,950,false)),"inland port");
        var coast=new ArrayList<Sample>();
        for(int[] o:CitySiteRules.footprint(s)){boolean town=Math.hypot(o[0],o[1])<=s.radius()+1;
            coast.add(town?new Sample(o[0],o[1],68,Land.PLAIN):new Sample(o[0],o[1],o[1]>0?50:68,o[1]>0?Land.WATER:Land.PLAIN));}
        assertFalse(Double.isNaN(CitySiteRules.score(s,coast,SEA,950,false)),"sea to the south");
        assertFalse(Double.isNaN(CitySiteRules.score(s,flat(s,68,Land.PLAIN),SEA,950,true)),"inland only on the relaxed pass");
    }
    @Test void townsKeepApartAndAwayFromTheFarSites(){
        var limiar=CitySiteRules.spec("limiar");var placed=new LinkedHashMap<String,Site>();
        assertTrue(CitySiteRules.clear(limiar,300,0,placed));
        placed.put("vidral",new Site("vidral",300,-200,1));
        assertFalse(CitySiteRules.clear(limiar,300,0,placed));
        assertFalse(CitySiteRules.clear(CitySiteRules.spec("vidral"),1000,-1000,Map.of()),"seal of memory");
    }
    @Test void everyCityCanFindRoomBesideTheOthers(){
        // On open flat land the five towns, placed in order, all fit inside their bands.
        var placed=new LinkedHashMap<String,Site>();
        for(var s:CitySiteRules.SPECS){Site best=null;
            for(int[] c:CitySiteRules.candidates(s,42L)){if(!CitySiteRules.clear(s,c[0],c[1],placed))continue;
                var samples=new ArrayList<Sample>();for(int[] o:CitySiteRules.footprint(s)){boolean town=Math.hypot(o[0],o[1])<=s.radius()+1;samples.add(new Sample(o[0],o[1],town?70:55,town?Land.PLAIN:Land.WATER));}
                double sc=CitySiteRules.score(s,samples,SEA,(int)Math.hypot(c[0],c[1]),false);
                if(!Double.isNaN(sc)&&(best==null||sc>best.score()))best=new Site(s.id(),c[0],c[1],sc);}
            assertNotNull(best,s.id());placed.put(s.id(),best);}
        assertEquals(5,placed.size());
    }
    @Test void largePiecesAreLaidInLayers(){
        assertEquals(1,CitySiteRules.layers(16,16,16));          // 4 096 blocks: whole
        assertEquals(1,CitySiteRules.layers(32,16,32));          // exactly the budget
        assertEquals(2,CitySiteRules.layers(32,17,32));          // just over it
        assertEquals(5,CitySiteRules.layers(40,40,48));          // 76 800 blocks
        assertEquals(3,CitySiteRules.layers(200,3,200));         // never more layers than blocks of height
        assertEquals(1,CitySiteRules.layers(0,0,0));
    }
}
