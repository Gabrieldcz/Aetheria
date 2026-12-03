package com.aetheria.exploration;

import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureSet;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.ChunkRandom;
import net.minecraft.world.StructurePresence;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.gen.structure.Structure;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds where a structure will stand, a few candidates per tick and without loading or generating a single chunk.
 *
 * <p>The game's own search ({@code ChunkGenerator.locateStructure}) does it all in one call on the server thread: it
 * samples the terrain under every candidate and generates the chunks it is unsure about. For a structure that is far
 * away (a wreck looked for from the middle of a continent) that call held the server for more than a minute. This
 * search walks the same rings of candidates, but it can stop after each one and go on in the next tick, it looks at
 * the biome (cheap) before the terrain (costly), and where the game would generate a chunk to see which structure of
 * a set was drawn there it throws the same dice instead.
 */
final class StructureSeeker {
    /** Farther than this a map is not worth drawing. */
    static final int REACH = 6400;

    /** One way the structure is spread over the world: the set it belongs to, with its brothers and their weights. */
    private record Lane(RandomSpreadStructurePlacement placement, List<StructureSet.WeightedEntry> family, int rings) {
    }

    private final ServerWorld world;
    private final Structure target;
    private final BlockPos origin;
    private final int centerX, centerZ;
    private final List<Lane> lanes = new ArrayList<>();
    private int ring, lane;
    private final int[] cell = {0, 0};
    private BlockPos best;
    private double bestDistance;
    private boolean finished;
    private int looked;

    StructureSeeker(ServerWorld world, RegistryEntry<Structure> target, BlockPos origin) {
        this.world = world;
        this.target = target.value();
        this.origin = origin;
        this.centerX = ChunkSectionPos.getSectionCoord(origin.getX());
        this.centerZ = ChunkSectionPos.getSectionCoord(origin.getZ());
        if (world.getStructureAccessor().shouldGenerateStructures()) {
            for (var set : world.getChunkManager().getStructurePlacementCalculator().getStructureSets()) {
                var value = set.value();
                if (!(value.placement() instanceof RandomSpreadStructurePlacement spread)) continue;
                if (value.structures().stream().noneMatch(e -> e.structure().value() == this.target)) continue;
                lanes.add(new Lane(spread, value.structures(), Math.max(1, REACH / (spread.getSpacing() * 16))));
            }
        }
        finished = lanes.isEmpty();
    }

    /** Looks at candidates until that moment (always at least one); true when the search is over. */
    boolean work(long deadlineNanos) {
        while (!finished) {
            look();
            next();
            if (System.nanoTime() >= deadlineNanos) break;
        }
        return finished;
    }

    /** Where the nearest one will stand, or null when there is none within reach. Only meaningful once the search is over. */
    BlockPos found() {
        return best;
    }

    int looked() {
        return looked;
    }

    private void look() {
        Lane l = lanes.get(lane);
        if (ring > l.rings()) return;
        int spacing = l.placement().getSpacing();
        long seed = world.getChunkManager().getStructurePlacementCalculator().getStructureSeed();
        ChunkPos pos = l.placement().getStartChunk(seed, centerX + spacing * cell[0], centerZ + spacing * cell[1]);
        looked++;
        if (!stands(l, pos)) return;
        BlockPos at = l.placement().getLocatePos(pos);
        double dx = at.getX() - origin.getX(), dz = at.getZ() - origin.getZ();
        double distance = dx * dx + dz * dz;
        if (best == null || distance < bestDistance) {
            best = at;
            bestDistance = distance;
        }
    }

    /** Moves on: the next cell of the ring, then the next lane, then (with nothing found on this ring) the next ring. */
    private void next() {
        if (advance(cell, ring)) return;
        if (++lane < lanes.size()) { cell[0] = -ring; cell[1] = -ring; return; }
        lane = 0;
        if (best != null) { finished = true; return; }
        ring++;
        cell[0] = -ring;
        cell[1] = -ring;
        boolean any = false;
        for (Lane l : lanes) any |= ring <= l.rings();
        if (!any) finished = true;
    }

    /** The next cell on the edge of the square of that ring ({j, k}, which starts at {-ring, -ring}); false after the last. */
    static boolean advance(int[] cell, int ring) {
        if (ring <= 0) return false;
        boolean edge = cell[0] == -ring || cell[0] == ring;
        if (edge && cell[1] < ring) { cell[1]++; return true; }
        if (!edge && cell[1] == -ring) { cell[1] = ring; return true; }
        if (cell[0] < ring) { cell[0]++; cell[1] = -ring; return true; }
        return false;
    }

    /** Whether the target is the structure that stands, or will stand, in that chunk. */
    private boolean stands(Lane l, ChunkPos pos) {
        var calculator = world.getChunkManager().getStructurePlacementCalculator();
        if (!l.placement().shouldGenerate(calculator, pos.x, pos.z)) return false;
        if (!rightBiome(pos)) return false;
        var accessor = world.getStructureAccessor();
        if (accessor.getStructurePresence(pos, target, l.placement(), false) == StructurePresence.START_NOT_PRESENT) return false;
        if (l.family().size() == 1) return true;
        // The chunk draws one of the set with its own dice and keeps the first that fits, exactly as the generator will.
        var family = new ArrayList<>(l.family());
        var dice = new ChunkRandom(new CheckedRandom(0L));
        dice.setCarverSeed(calculator.getStructureSeed(), pos.x, pos.z);
        int total = 0;
        for (var e : family) total += e.weight();
        while (!family.isEmpty()) {
            int roll = dice.nextInt(total), index = 0;
            for (var e : family) {
                if ((roll -= e.weight()) < 0) break;
                index++;
            }
            var drawn = family.get(index);
            if (drawn.structure().value() == target) return true;
            if (accessor.getStructurePresence(pos, drawn.structure().value(), l.placement(), false) != StructurePresence.START_NOT_PRESENT) return false;
            family.remove(index);
            total -= drawn.weight();
        }
        return false;
    }

    /** A cheap look before the costly one: the biome in the middle of the chunk, at the surface and deep below. */
    private boolean rightBiome(ChunkPos pos) {
        var generator = world.getChunkManager().getChunkGenerator();
        var sampler = world.getChunkManager().getStructurePlacementCalculator().getNoiseConfig().getMultiNoiseSampler();
        var valid = target.getValidBiomes();
        int x = BiomeCoords.fromBlock(pos.getCenterX()), z = BiomeCoords.fromBlock(pos.getCenterZ());
        return valid.contains(generator.getBiomeSource().getBiome(x, BiomeCoords.fromBlock(generator.getSeaLevel() + 8), z, sampler))
                || valid.contains(generator.getBiomeSource().getBiome(x, BiomeCoords.fromBlock(0), z, sampler));
    }
}
