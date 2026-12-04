package com.aetheria.util;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CreaturePoseRulesTest {
    @Test void insectGaitUsesUpperJointsOnEveryPair(){assertTrue(CreaturePoseRules.primaryLeg("legtopr3_1"));assertFalse(CreaturePoseRules.primaryLeg("legmidr2_1"));assertNotEquals(CreaturePoseRules.phase("legtopr2"),CreaturePoseRules.phase("legtopr2_1"));}
    @Test void kneesAndDuplicateCubeChildrenRemainAttached(){assertTrue(CreaturePoseRules.primaryLeg("backlegl1"));assertFalse(CreaturePoseRules.primaryLeg("backlegl2"));assertTrue(CreaturePoseRules.primaryLeg("leg4"));assertFalse(CreaturePoseRules.primaryLeg("leg4_f1fe882e"));}
    @Test void quadrupedGaitAlternatesDiagonalPairs(){assertEquals(CreaturePoseRules.phase("leg_fr"),CreaturePoseRules.phase("leg_bl"));assertNotEquals(CreaturePoseRules.phase("leg_fl"),CreaturePoseRules.phase("leg_fr"));}
    @Test void feathersAndSecondaryWingBonesAreNotIndependentShoulders(){assertTrue(CreaturePoseRules.primaryWing("left_wing"));assertTrue(CreaturePoseRules.primaryWing("wingleft"));assertFalse(CreaturePoseRules.primaryWing("wingl21"));}
}
