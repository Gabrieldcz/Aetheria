package com.aetheria.stats;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StatAllocationTest {
    @Test void appliesAllFiveAttributesAtomically() {
        var original = PlayerStats.STARTING;
        var result = StatAllocation.allocate(original, 1, 1, 1, 1, 1);
        assertEquals(0, result.statPoints());
        for (var type : StatType.values()) assertEquals(6, result.get(type));
        assertEquals(original.skillPoints(), result.skillPoints());
    }
    @Test void rejectsOverspendingWithoutPartialChanges() {
        assertSame(PlayerStats.STARTING, StatAllocation.allocate(PlayerStats.STARTING, 3, 3, 0, 0, 0));
    }
    @Test void rejectsNegativeAndOverflowAmounts() {
        assertSame(PlayerStats.STARTING, StatAllocation.allocate(PlayerStats.STARTING, -1, 1, 0, 0, 0));
        assertSame(PlayerStats.STARTING, StatAllocation.allocate(PlayerStats.STARTING, Integer.MAX_VALUE, 0, 0, 0, 0));
    }
    @Test void rejectsCapAndAcceptsExactCap() {
        var at39 = PlayerStats.STARTING.withStat(StatType.STRENGTH, 39);
        assertSame(at39, StatAllocation.allocate(at39, 2, 0, 0, 0, 0));
        var accepted = StatAllocation.allocate(at39, 1, 0, 0, 0, 0);
        assertEquals(40, accepted.strength());
        assertEquals(4, accepted.statPoints());
    }
    @Test void rejectsRepeatedSpendingWhenPointsAreExhausted() {
        var spent = StatAllocation.allocate(PlayerStats.STARTING, 5, 0, 0, 0, 0);
        assertSame(spent, StatAllocation.allocate(spent, 5, 0, 0, 0, 0));
    }
    @Test void rejectsEmptyAndWrongLengthAllocations() {
        assertSame(PlayerStats.STARTING, StatAllocation.allocate(PlayerStats.STARTING, 0, 0, 0, 0, 0));
        assertSame(PlayerStats.STARTING, StatAllocation.allocate(PlayerStats.STARTING, 1));
    }
}
