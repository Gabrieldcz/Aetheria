package com.aetheria.exploration;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The search for a structure walks ring after ring of candidates; each ring is the edge of a square, once. */
class StructureSeekerTest {
    @Test
    void theFirstRingIsTheCellOfTheOriginAlone() {
        assertFalse(StructureSeeker.advance(new int[]{0, 0}, 0));
    }

    @Test
    void everyRingVisitsEachCellOfItsEdgeExactlyOnce() {
        for (int ring = 1; ring <= 40; ring++) {
            var seen = new HashSet<Long>();
            int[] cell = {-ring, -ring};
            do {
                assertTrue(Math.max(Math.abs(cell[0]), Math.abs(cell[1])) == ring, "inside the ring " + ring + ": " + cell[0] + "," + cell[1]);
                assertTrue(seen.add(((long) cell[0] << 32) ^ (cell[1] & 0xFFFFFFFFL)), "seen twice on ring " + ring + ": " + cell[0] + "," + cell[1]);
            } while (StructureSeeker.advance(cell, ring));
            assertEquals(8 * ring, seen.size(), "cells on the edge of ring " + ring);
        }
    }

    @Test
    void theReachIsNeverWiderThanAMapIsWorth() {
        // 20 chunks between candidates (the wrecks): twenty rings and no more.
        assertEquals(20, StructureSeeker.REACH / (20 * 16));
    }
}
