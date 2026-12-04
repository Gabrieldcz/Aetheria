package com.aetheria.audit;

import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Scores how much of the natural-spawn annulus belongs to the requested biome. */
final class BiomeSiteCoverage {
    private static final int[] RADII = {32, 40, 48};
    private static final int DIRECTIONS = 16;

    static int score(BlockPos center, Predicate<BlockPos> matchesBiome) {
        int score = 0;
        for (int radius : RADII) {
            for (int direction = 0; direction < DIRECTIONS; direction++) {
                double angle = Math.PI * 2 * direction / DIRECTIONS;
                var sample = center.add((int) Math.round(Math.cos(angle) * radius), 0,
                        (int) Math.round(Math.sin(angle) * radius));
                if (matchesBiome.test(sample)) score++;
            }
        }
        return score;
    }

    /** Coarse perimeter candidates used only when the nearby biome footprint is too narrow. */
    static List<BlockPos> perimeter(BlockPos origin, int firstRadius, int maxRadius, int step) {
        if (firstRadius < 0 || maxRadius < firstRadius || step <= 0) {
            throw new IllegalArgumentException("Invalid biome-site search radii");
        }
        var candidates = new ArrayList<BlockPos>();
        for (int radius = firstRadius; radius <= maxRadius; radius += step) {
            for (int dx = -radius; dx <= radius; dx += step) {
                for (int dz = -radius; dz <= radius; dz += step) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) == radius) {
                        candidates.add(origin.add(dx, 0, dz));
                    }
                }
            }
        }
        return List.copyOf(candidates);
    }

    private BiomeSiteCoverage() { }
}
