package com.aetheria.arsenal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
final class BowPowerRulesTest {
    @Test void impactMustBeInsideTheDisplayedRange(){assertTrue(BowPowerRules.allowed("a","a","a",32*32,32));assertFalse(BowPowerRules.allowed("a","a","a",32*32+.01,32));}
    @Test void dimensionChangesAndInvalidDistancesCancelExtraPower(){assertFalse(BowPowerRules.allowed("a","b","a",1,32));assertFalse(BowPowerRules.allowed("a","a","b",1,32));assertFalse(BowPowerRules.allowed("a","a","a",Double.NaN,32));assertFalse(BowPowerRules.allowed("a","a","a",1,Double.POSITIVE_INFINITY));}
}
