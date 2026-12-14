package com.aetheria.util;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
final class AbilityMathTest {
    @Test void impactDurationPreservesTechniqueRoundingAndBossControlLimits(){
        var roots=AbilityMath.impactStatus("roots");
        assertEquals("slowness",roots.kind());
        assertEquals(65,AbilityMath.statusTicks(roots.ticks(),false,false));
        assertEquals(75,AbilityMath.statusTicks(roots.ticks(),true,false));
        assertEquals(35,AbilityMath.statusTicks(roots.ticks(),true,true));
        assertEquals(0,AbilityMath.statusAmplifier(roots.amplifier(),true));
        assertEquals(3,AbilityMath.statusAmplifier(roots.amplifier(),false));
        assertEquals(23,AbilityMath.statusTicks(20,true,true));
        assertNull(AbilityMath.impactStatus("heal"));
    }
    @Test void castTimingRetainsMeleeProjectileAndAreaTelegraphs(){
        assertEquals(3,AbilityMath.windupTicks("strike"));
        assertEquals(6,AbilityMath.windupTicks("firebolt"));
        assertEquals(14,AbilityMath.windupTicks("meteor"));
        assertEquals(12,AbilityMath.recoveryTicks());
        assertTrue(AbilityMath.isProjectile("volley"));
        assertFalse(AbilityMath.isProjectile("wave"));
    }
    @Test void aWaveReachesItsEdgeAsItsRingIsDrawn(){
        assertEquals(0,AbilityMath.ringReach(0),1e-9);
        assertEquals(.75,AbilityMath.ringReach(AbilityMath.RING_TICKS/2),1e-9);
        assertEquals(1,AbilityMath.ringReach(AbilityMath.RING_TICKS),1e-9);
        assertTrue(AbilityMath.isRingWave("wave"));
        assertFalse(AbilityMath.isRingWave("nova"));
    }
    @Test void namedProjectilesLookLikeTheirNames(){
        assertEquals("spear",AbilityMath.orbLook("holybolt"));
        assertEquals("shard",AbilityMath.orbLook("frostbolt"));
        assertEquals("needle",AbilityMath.orbLook("thornbolt"));
        assertEquals("storm",AbilityMath.orbLook("stormbolt"));
        assertEquals("glow",AbilityMath.orbLook("firebolt"));
    }
    @Test void wideReachOnASinglePulseZonePromisesNoExtraPulse(){
        assertEquals("ui.aetheria.augment.zone_single",AbilityMath.augmentKey("curseburst"));
        assertEquals("ui.aetheria.augment.zone",AbilityMath.augmentKey("cyclone"));
        assertEquals("ui.aetheria.augment.projectile",AbilityMath.augmentKey("firebolt"));
    }
    @Test void aShoutThatNeverReadsItsPowerShowsNone(){
        assertFalse(AbilityMath.usesPower("rally"));
        assertTrue(AbilityMath.usesPower("strike"));
        assertTrue(AbilityMath.usesPower("fury"));
    }
    @Test void aComboHoldsTheRecoveryUntilItsLastBlow(){
        assertEquals(12,AbilityMath.recoveryTicks("strike"));
        assertEquals(12,AbilityMath.recoveryTicks("firebolt"));
        int flurry=AbilityMath.recoveryTicks("flurry");
        assertEquals(AbilityMath.windupTicks("flurry")+11+1,flurry);
        assertTrue(flurry>AbilityMath.recoveryTicks());
        for(String combo:new String[]{"flurry","lunge","leap","whirl","crescendo","galebarrage"})
            assertTrue(AbilityMath.recoveryTicks(combo)>AbilityMath.windupTicks(combo)+AbilityMath.followUpTicks(combo).getLast(),combo);
    }
    @Test void branchBonusesAffectTheRealResourceBudget(){
        assertEquals(18,AbilityMath.cost(20,true));
        assertEquals(184,AbilityMath.cooldown(200,true));
        assertEquals(13.8,AbilityMath.range(12,true),1e-8);
    }
    @Test void PowerFloorAndCeilingPreventNegativeStatsAndRunawayScaling(){
        assertEquals(8,AbilityMath.power(8,-10));
        assertEquals(9.6F,AbilityMath.power(8,10),1e-5);
        assertEquals(30,AbilityMath.power(8,1000));
        assertEquals(20,AbilityMath.cooldown(1,true));
    }
    @Test void cappedAreasShowTheirRealReach(){
        // Earthquake: 9 m range is the cap; balance 14/12: the Technique widens the cap by its 15%; a bolt keeps its bonus.
        assertEquals(9,AbilityMath.reach("earthquake",9,false),1e-9);
        assertEquals(9*1.15,AbilityMath.reach("earthquake",9,true),1e-9);
        assertEquals(7*1.15,AbilityMath.reach("wave",8,true),1e-9);
        assertEquals(7,AbilityMath.reach("rally",7,false),1e-9);
        assertEquals(7,AbilityMath.reach("wave",8,false),1e-9);
        assertEquals(AbilityMath.range(10,true),AbilityMath.reach("firebolt",10,true),1e-9);
        assertEquals(0,AbilityMath.areaCap("firebolt"),1e-9);
    }
    @Test void windStepRangeDrivesNothing(){
        assertFalse(AbilityMath.usesRange("dash"));
        assertTrue(AbilityMath.usesRange("lunge"));
        assertTrue(AbilityMath.usesRange("firebolt"));
    }
    @Test void healsStopAtTheirCap(){
        assertEquals(AbilityMath.HEAL_CAP,AbilityMath.usedPower("restoringtide",6,30),1e-4);
        assertEquals(AbilityMath.power(6,5),AbilityMath.usedPower("restoringtide",6,5),1e-4);
        assertEquals(0F,AbilityMath.healCap("firebolt"),1e-4);
        assertEquals(AbilityMath.power(6,20),AbilityMath.usedPower("firebolt",6,20),1e-4);
    }
    @Test void wardsHealByPower(){
        assertEquals(2.01F,AbilityMath.wardHeal(3),1e-4);
        assertEquals(1F,AbilityMath.wardHeal(.5F),1e-4);
    }
}
