package com.aetheria.arsenal;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class ArsenalRulesTest {
    @Test void affinityIsBoundedAndCannotReduceBase(){assertEquals(8,ArsenalRules.power(8,-10));assertEquals(8.25F,ArsenalRules.power(8,6));assertEquals(14,ArsenalRules.power(8,10000));}
    @Test void chainedHitsHaveDiminishingReturns(){assertEquals(1,ArsenalRules.chainMultiplier(0));assertEquals(.8F,ArsenalRules.chainMultiplier(1));assertEquals(.4F,ArsenalRules.chainMultiplier(20));}
    @Test void armorCannotExceedFourPieces(){assertEquals(0,ArsenalRules.manaBonus(-1));assertEquals(.08,ArsenalRules.manaBonus(4));assertEquals(.08,ArsenalRules.manaBonus(100));}
    @Test void drainingNeverHealsOnFailedDamage(){assertEquals(0,ArsenalRules.drain(0,3));assertEquals(0,ArsenalRules.drain(-4,3));assertEquals(2,ArsenalRules.drain(100,2));assertEquals(1,ArsenalRules.drain(4,3));}
}
