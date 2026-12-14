package com.aetheria.character;
import com.aetheria.tree.TreeRules;
import com.aetheria.util.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class TalentRulesTest {
    private static CharacterCatalog.Talent t(String id){return CharacterCatalog.talent(id);}
    @Test void prerequisitesLevelPointsAndOwnershipAreCheckedInOrder(){
        var have=Set.of("warrior_origin");
        assertEquals(TreeRules.Result.OK,TalentRules.check(t("warrior_b0_1"),"warrior",have,1,1));
        assertEquals(TreeRules.Result.NOT_ENOUGH_POINTS,TalentRules.check(t("warrior_b0_1"),"warrior",have,0,1));
        assertEquals(TreeRules.Result.MISSING_PREREQUISITE,TalentRules.check(t("warrior_b0_2"),"warrior",have,5,30));
        assertEquals(TreeRules.Result.LEVEL_TOO_LOW,TalentRules.check(t("warrior_b0_4"),"warrior",Set.of("warrior_origin","warrior_b0_1","warrior_b0_2","warrior_b0_3"),5,5));
        assertEquals(TreeRules.Result.MISSING_PREREQUISITE,TalentRules.check(t("mage_b0_1"),"warrior",Set.of("mage_origin"),5,30),"another class's tree");
        assertEquals(TreeRules.Result.OK,TalentRules.check(t("general_vit_1"),"lancer",Set.of("lancer_origin"),1,1),"shared tree is open to all");
        assertEquals(TreeRules.Result.UNKNOWN_NODE,TalentRules.check(null,"warrior",have,5,30));
    }
    @Test void keystonesOfABranchAreMutuallyExclusive(){
        var path=new HashSet<>(List.of("bard_origin","bard_b1_1","bard_b1_2","bard_b1_3","bard_b1_4","bard_b1_5"));
        assertEquals(TalentRules.State.AVAILABLE,TalentRules.state(t("bard_b1_k1"),"bard",path,10,30));
        assertEquals(TalentRules.State.AVAILABLE,TalentRules.state(t("bard_b1_k2"),"bard",path,10,30));
        path.add("bard_b1_k1");
        assertEquals(TalentRules.State.UNLOCKED,TalentRules.state(t("bard_b1_k1"),"bard",path,10,30));
        assertEquals(TalentRules.State.EXCLUDED,TalentRules.state(t("bard_b1_k2"),"bard",path,10,30));
        assertNotEquals(TreeRules.Result.OK,TalentRules.check(t("bard_b1_k2"),"bard",path,10,30));
        assertNotEquals(t("bard_b1_k1").skill(),t("bard_b1_k2").skill(),"the two choices differ");
    }
    @Test void stateExplainsWhyANodeIsClosed(){
        assertEquals(TalentRules.State.NEEDS_PREREQUISITE,TalentRules.state(t("monk_b2_4"),"monk",Set.of("monk_origin"),9,30));
        assertEquals(TalentRules.State.NEEDS_LEVEL,TalentRules.state(t("general_eru_7"),"monk",Set.of("monk_origin","general_eru_1","general_eru_2","general_eru_4","general_eru_5"),9,2));
        assertEquals(TalentRules.State.NEEDS_POINTS,TalentRules.state(t("monk_b2_1"),"monk",Set.of("monk_origin"),0,30));
        assertEquals(TalentRules.State.FOREIGN,TalentRules.state(t("monk_b2_1"),"mage",Set.of("mage_origin"),9,30));
    }
    @Test void repairKeepsValidSavesUntouchedAndIsIdempotent(){
        var saved=List.of("warrior_origin","warrior_b0_1","warrior_b0_2","warrior_b0_3","general_agi_1");
        var fixed=TalentRules.repair(saved,"warrior",CharacterCatalog::talent);
        assertEquals(Set.copyOf(saved),Set.copyOf(fixed.nodes()));assertEquals(0,fixed.refund());assertTrue(fixed.dropped().isEmpty());
        assertEquals(fixed,TalentRules.repair(fixed.nodes(),"warrior",CharacterCatalog::talent));
    }
    @Test void repairDropsUnknownForeignOrphanedAndConflictingNodesWithoutCrashing(){
        // Fora de ordem de propósito: um filho antes do pai ainda precisa ser mantido.
        var saved=List.of("warrior_b0_2","warrior_b0_1","removed_in_an_update","mage_b0_1","warrior_b1_3","bard_b0_5","general_vit_1");
        var fixed=TalentRules.repair(saved,"warrior",CharacterCatalog::talent);
        assertTrue(fixed.nodes().containsAll(List.of("warrior_origin","warrior_b0_1","warrior_b0_2","general_vit_1")));
        assertFalse(fixed.nodes().contains("warrior_b1_3"),"orphan without its parents");
        assertFalse(fixed.nodes().contains("mage_b0_1"));assertFalse(fixed.nodes().contains("removed_in_an_update"));
        // id desconhecido devolve o ponto padrão, o órfão devolve o próprio custo, nós de outra árvore não devolvem nada.
        assertEquals(TalentRules.UNKNOWN_REFUND+t("warrior_b1_3").cost(),fixed.refund());
        var both=List.of("lancer_origin","lancer_b0_1","lancer_b0_2","lancer_b0_3","lancer_b0_4","lancer_b0_5","lancer_b0_k1","lancer_b0_k2");
        var one=TalentRules.repair(both,"lancer",CharacterCatalog::talent);
        assertTrue(one.nodes().contains("lancer_b0_k1"));assertFalse(one.nodes().contains("lancer_b0_k2"));assertEquals(3,one.refund());
    }
    @Test void summaryFoldsBranchTalentsKeystonesAndSharedBonuses(){
        var nodes=List.of("alchemist_origin","alchemist_b0_1","alchemist_b0_p","alchemist_b0_a","alchemist_b0_2","alchemist_b0_3","alchemist_b0_4","alchemist_b0_5","alchemist_b0_k1","alchemist_b0_6","alchemist_b0_c","general_eru_1","general_eru_2","general_eru_4","general_eru_5");
        var s=new TalentSummary("alchemist",nodes);
        assertEquals(1,s.count("power",0));assertEquals(0,s.count("power",1));assertEquals(1,s.count("flow",-1));
        assertTrue(s.augmented("alchemist_0_0"));assertFalse(s.augmented("alchemist_0_1"));
        assertEquals(t("alchemist_b0_k1").skill(),s.keystone(0));assertTrue(s.capstone(0));assertFalse(s.capstone(1));
        assertEquals(20,s.general("g_mana"),1e-9);assertEquals(.08,s.general("g_cooldown"),1e-9);
        double expected=1.08*(t("alchemist_b0_k1").skill().equals("overload")?1.25:t("alchemist_b0_k1").skill().equals("haste")?.9:1)*1.1;
        assertEquals(expected,s.powerFactor(0),1e-9);assertEquals(1,s.powerFactor(1),1e-9);
        assertEquals((t("alchemist_b0_k1").skill().equals("haste")?.8:1)*.92,s.cooldownFactor(0),1e-9);
        assertEquals(0,new TalentSummary("mage",nodes).count("power",0),"another class's nodes are ignored");
    }
    @Test void everyAbilityIsExecutableAnimatedAndAugmentable(){
        for(var a:CharacterCatalog.abilities()){
            assertTrue(AbilityMath.EFFECTS.contains(a.effect()),a.effect());
            assertNotNull(CastMotion.style(a.effect()));assertNotNull(AbilityMath.augment(a.effect()));
            assertTrue(AbilityMath.windupTicks(a.effect())>=3&&AbilityMath.windupTicks(a.effect())<=14,a.id());
            assertTrue(a.power()>=0&&a.power()<=15&&a.cost()>0&&a.cooldown()>=40,a.id());
            // The weight is the catalog's own, but finishers stay heavy and many small blows stay light whatever the tuning.
            int rule=AbilityMath.impactWeight(a.effect(),0),heavyRule=AbilityMath.impactWeight(a.effect(),99);
            if(rule==heavyRule)assertEquals(rule,a.weight(),a.id()+" weight is fixed by its kind");
            assertTrue(a.weight()>=AbilityMath.LIGHT&&a.weight()<=AbilityMath.HEAVY,a.id());
        }
        var augments=new HashSet<AbilityMath.Augment>();for(var c:CharacterCatalog.classes())for(var n:c.nodes())if(n.kind().equals("augment"))augments.add(AbilityMath.augment(CharacterCatalog.ability(n.skill()).effect()));
        assertEquals(EnumSet.allOf(AbilityMath.Augment.class),augments,"every augment family is reachable");
    }
    @Test void newChoreographyStaysBoundedIncludingLegs(){
        for(var a:CharacterCatalog.abilities())for(float time=0;time<=AbilityMath.visualTicks(a.effect());time+=.2F){
            var pose=CastMotion.sample(a.effect(),time);
            for(var r:List.of(pose.main(),pose.support(),pose.torso(),pose.legs()))assertTrue(Math.abs(r.pitch())<3&&Math.abs(r.yaw())<3&&Math.abs(r.roll())<1.2,a.id());
        }
        assertNotEquals(CastMotion.sample("whirl",4).torso(),CastMotion.sample("whirl",8).torso(),"the spin turns the body");
        assertNotEquals(CastMotion.sample("jumpslam",2).legs(),CastMotion.sample("jumpslam",5).legs());
    }
    @Test void combosConsumeStatesAndNameTheReaction(){
        assertEquals(ComboRules.State.SHOCK,ComboRules.applies("stormbolt"));assertEquals(ComboRules.State.BURN,ComboRules.applies("flask"));
        var overload=ComboRules.react("thunder",false,EnumSet.of(ComboRules.State.BURN));assertEquals("Sobrecarga",overload.name());assertTrue(overload.splash());assertTrue(overload.consumed().contains(ComboRules.State.BURN));
        var shatter=ComboRules.react("strike",true,EnumSet.of(ComboRules.State.CHILL));assertEquals(1.5F,shatter.multiplier());
        assertEquals("Golpe Certeiro",ComboRules.react("impale",true,EnumSet.of(ComboRules.State.STAGGER)).name());
        // Balance 14/12: the Crescendo finishes what the Echo staggers, so every damage skill of the bard takes part in a combo.
        assertEquals("Golpe Certeiro",ComboRules.react("crescendo",false,EnumSet.of(ComboRules.State.STAGGER)).name());
        // Balance 14/12: the ice shard shatters what it froze before.
        assertEquals("Estilhaço",ComboRules.react("iceshard",false,EnumSet.of(ComboRules.State.CHILL)).name());
        assertNull(ComboRules.react("strike",true,EnumSet.noneOf(ComboRules.State.class)));
        assertNull(ComboRules.react("heal",false,EnumSet.allOf(ComboRules.State.class)));
        assertFalse(ComboRules.describe("firebolt",false).isEmpty());
        // every inspector line reads in both languages (language keys since F17), for every ability and both styles of use
        for(var ab:CharacterCatalog.abilities())for(boolean melee:new boolean[]{false,true})for(var l:ComboRules.describe(ab.effect(),melee)){assertFalse(com.aetheria.LangLines.pt(l).isBlank());assertFalse(com.aetheria.LangLines.en(l).isBlank());}
        assertTrue(com.aetheria.LangLines.en(ComboRules.describe("firebolt",false).get(0)).contains("Burning"));
    }
    @Test void everyAbilitySoundExists(){
        for(var a:CharacterCatalog.abilities())assertTrue(com.aetheria.registry.ModSounds.NAMES.contains(com.aetheria.registry.ModSounds.cast(a.effect())),a.effect());
    }
}
