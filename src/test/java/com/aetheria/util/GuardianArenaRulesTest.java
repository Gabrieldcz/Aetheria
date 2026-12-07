package com.aetheria.util;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class GuardianArenaRulesTest {
    @Test void guardiansGrowTougherAlongTheCampaign(){
        assertEquals(630,BossEncounterRules.guardianHealth(0));assertEquals(690,BossEncounterRules.guardianHealth(1));
        assertTrue(BossEncounterRules.guardianHealth(BossEncounterRules.TIDE)<BossEncounterRules.guardianHealth(BossEncounterRules.ROOT));
        assertTrue(BossEncounterRules.guardianHealth(BossEncounterRules.ROOT)<BossEncounterRules.guardianHealth(BossEncounterRules.VOID));
    }
    @Test void tideFloodsOneHalfTwiceThenTheOtherAfterAWarning(){
        for(int t=0;t<30;t++)assertEquals(0,BossEncounterRules.tideSide(t),"nothing floods during the first warning");
        assertEquals(1,BossEncounterRules.tideSide(30));assertEquals(1,BossEncounterRules.tideSide(48));
        assertEquals(-1,BossEncounterRules.tideSide(66));assertEquals(-1,BossEncounterRules.tideSide(84));
        assertTrue(BossEncounterRules.tideFlooded(5,0,0,1));assertFalse(BossEncounterRules.tideFlooded(-5,0,0,1));
        assertTrue(BossEncounterRules.tideFlooded(-5,0,0,-1));
        assertFalse(BossEncounterRules.tideFlooded(.3,0,0,1),"the seam stays dry");assertFalse(BossEncounterRules.tideFlooded(-.3,0,0,-1));
        assertFalse(BossEncounterRules.tideFlooded(5,0,0,0));
    }
    @Test void rootsEruptOnlyAfterTheirWarningAndInsideTheArena(){
        int marks=0;for(int t=0;t<BossEncounterRules.ELEMENT_ARENA_END;t++)if(BossEncounterRules.rootMark(t)){marks++;assertTrue(t+BossEncounterRules.ROOT_DELAY<BossEncounterRules.ELEMENT_ARENA_END);}
        assertEquals(3,marks);assertTrue(BossEncounterRules.ROOT_DELAY>=20,"at least one second to step away");
        // As the arena runs: its first tick is 1, and RealmBossEntity asks rootMark(t-1); all three volleys erupt in time
        // (F5: asked with t, the volley of tick 0 never came).
        int inArena=0;for(int t=1;t<BossEncounterRules.ELEMENT_ARENA_END;t++)if(BossEncounterRules.rootMark(t-1)){inArena++;assertTrue(t+BossEncounterRules.ROOT_DELAY<BossEncounterRules.ELEMENT_ARENA_END);}
        assertEquals(3,inArena);
    }
    @Test void voidPullsAreBoundedAndLeaveTimeToEscape(){
        int pulses=0;for(int t=0;t<BossEncounterRules.ELEMENT_ARENA_END;t++)if(BossEncounterRules.voidPulse(t)){pulses++;assertTrue(t>=30);}
        assertEquals(4,pulses);
        assertEquals(0,BossEncounterRules.voidPull(.5));assertEquals(0,BossEncounterRules.voidPull(20));
        for(double d=1;d<=18;d+=.5)assertTrue(BossEncounterRules.voidPull(d)<=.36,"a sprinting player can still leave the well");
        int strikes=0;for(int t=0;t<BossEncounterRules.ELEMENT_ARENA_END;t++)if(BossEncounterRules.voidStrike(t)){strikes++;assertTrue(BossEncounterRules.voidPulse(t));}
        assertEquals(2,strikes,"the core strikes only on every second pull");
        assertTrue(BossEncounterRules.voidCore(3)<6,"core stays well inside the 18-block pull");
    }
}
