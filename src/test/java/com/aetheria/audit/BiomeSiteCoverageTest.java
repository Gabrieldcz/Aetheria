package com.aetheria.audit;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BiomeSiteCoverageTest {
    @Test
    void broadBiomeScoresTheEntireSpawnAnnulus() {
        var center = new BlockPos(0, 64, 0);
        assertEquals(48, BiomeSiteCoverage.score(center,
                pos -> Math.abs(pos.getX()) <= 56 && Math.abs(pos.getZ()) <= 56));
    }

    @Test
    void narrowBiomeScoresBelowARepresentativeSpawnArea() {
        var center = new BlockPos(0, 64, 0);
        int broad = BiomeSiteCoverage.score(center,
                pos -> Math.abs(pos.getX()) <= 56 && Math.abs(pos.getZ()) <= 56);
        int narrow = BiomeSiteCoverage.score(center,
                pos -> Math.abs(pos.getX()) <= 8 && Math.abs(pos.getZ()) <= 56);
        assertTrue(narrow < broad);
    }

    @Test
    void expandedPerimeterReachesBeyondTheInitialLocalSearchWithoutLeavingItsGrid() {
        var origin = new BlockPos(0, 64, 0);
        var candidates = BiomeSiteCoverage.perimeter(origin, 192, 2112, 128);

        assertTrue(candidates.stream().anyMatch(pos -> Math.max(Math.abs(pos.getX()), Math.abs(pos.getZ())) == 2112));
        assertTrue(candidates.stream().allMatch(pos -> pos.getY() == origin.getY()
                && Math.max(Math.abs(pos.getX()), Math.abs(pos.getZ())) >= 192
                && Math.max(Math.abs(pos.getX()), Math.abs(pos.getZ())) <= 2112));
        assertEquals(candidates.size(), candidates.stream().map(pos -> pos.getX() + ":" + pos.getZ()).distinct().count());
    }
}
