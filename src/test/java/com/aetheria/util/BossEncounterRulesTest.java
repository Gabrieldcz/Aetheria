package com.aetheria.util;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class BossEncounterRulesTest {
    @Test void exactPhaseBoundariesAndEveryStrongAttackHasFairWarning(){
        assertEquals(1,BossEncounterRules.phase(100,100));assertEquals(2,BossEncounterRules.phase(66,100));assertEquals(3,BossEncounterRules.phase(33,100));
        for(int p=1;p<=3;p++)for(int a=1;a<=6;a++)assertTrue(BossEncounterRules.windup(a,p)>=14&&BossEncounterRules.windup(a,p)<=30);
    }
    @Test void shuffledBagsCoverAllPatternsWithoutAdjacentRepeats(){
        var deck=new BossEncounterRules.Deck();var rng=new Random(19);int last=0;
        for(int cycle=0;cycle<100;cycle++){var seen=new HashSet<Integer>();for(int i=0;i<6;i++){int n=deck.next(rng);assertNotEquals(last,n);last=n;assertTrue(seen.add(n));}assertEquals(6,seen.size());}
    }
    @Test void scalingAndEnrageAreBounded(){
        assertEquals(1,BossEncounterRules.healthScale(0));assertEquals(1.6,BossEncounterRules.healthScale(2),.0001);
        assertEquals(BossEncounterRules.healthScale(8),BossEncounterRules.healthScale(100));assertEquals(1,BossEncounterRules.enrage(2400));assertEquals(1.35,BossEncounterRules.enrage(99999),.0001);
    }
    @Test void transientEntitiesExpireOnOwnerLossAndAtExactDeadline(){
        assertFalse(BossEncounterRules.expired(79,80,true));assertTrue(BossEncounterRules.expired(80,80,true));assertTrue(BossEncounterRules.expired(0,80,false));
    }
    @Test void phaseChangesCannotMutateAnAlreadyWarnedPattern(){
        var warned=new BossEncounterRules.Pattern(BossEncounterRules.METEOR,1);
        int nextPhase=BossEncounterRules.phase(30,100);
        assertEquals(3,nextPhase);assertEquals(1,warned.meteorCount());assertEquals(28,warned.warningTicks());
        var next=new BossEncounterRules.Pattern(BossEncounterRules.METEOR,nextPhase);
        assertEquals(3,next.meteorCount());assertEquals(22,next.warningTicks());
        assertEquals(2,new BossEncounterRules.Pattern(BossEncounterRules.COMBO,1).comboHits());
        assertEquals(4,new BossEncounterRules.Pattern(BossEncounterRules.COMBO,3).comboHits());
    }
    @Test void administrativeAndVoidDeathMustBypassPerHitCap(){
        assertEquals(50.4F,BossEncounterRules.incomingDamage(100,420,false),.001F);
        assertEquals(Float.MAX_VALUE,BossEncounterRules.incomingDamage(Float.MAX_VALUE,420,true));
        assertEquals(100,BossEncounterRules.incomingDamage(100,420,true));
    }
    @Test void bossesRemainHittableWhileCastingAndFullArenaObeys30sCooldown(){
        assertFalse(BossEncounterRules.guarded(false,1,1));
        assertFalse(BossEncounterRules.guarded(true,1,0));
        assertFalse(BossEncounterRules.guarded(true,0,69));
        assertFalse(BossEncounterRules.guarded(true,0,70));
        assertFalse(BossEncounterRules.guarded(true,0,0));
        assertFalse(BossEncounterRules.guarded(true,2,40,90));
        assertEquals(600,BossEncounterRules.ARENA_COOLDOWN_TICKS);
        assertEquals(1312,BossEncounterRules.nextArenaTick(712));
        for(int p=1;p<=3;p++)assertTrue(BossEncounterRules.recovery(p,0)>=22);
    }
    @Test void archonQuietRecoveryStartsAfterTheLastPulse(){
        assertTrue(BossEncounterRules.arenaPulse(66,true));
        assertFalse(BossEncounterRules.arenaPulse(84,true));
        assertTrue(BossEncounterRules.arenaPulse(84,false));
        assertFalse(BossEncounterRules.guarded(true,0,66));
        assertFalse(BossEncounterRules.guarded(true,0,70));
    }
    @Test void arenaNeverHitsBeforeWarningAndHasThreeOrFiveSpacedPulses(){
        for(boolean fire:List.of(false,true)){
            var pulses=new ArrayList<Integer>();
            for(int t=0;t<=112;t++)if(BossEncounterRules.arenaPulse(t,fire))pulses.add(t);
            assertEquals(fire?3:5,pulses.size());assertEquals(30,pulses.getFirst());
            for(int i=1;i<pulses.size();i++)assertEquals(18,pulses.get(i)-pulses.get(i-1));
        }
    }
}
