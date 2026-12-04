package com.aetheria.audit;

import com.aetheria.Aetheria;
import com.aetheria.wildlife.AetherCreatureEntity;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.gen.noise.NoiseParametersKeys;
import java.nio.file.Files;
import java.util.*;
import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * Optimisation checks for QA: climate scale, biome run lengths (sampled from the biome source, no chunk
 * loads), server tick times and how wildlife settles. Results go to the log and to the caller's XP level.
 */
public final class PerfAudit {
    private static long tickStart, worstNanos, totalNanos, ticks;

    public static void init() {
        // Two clock reads per tick; always on so a QA run measures the real build.
        ServerTickEvents.START_SERVER_TICK.register(s -> tickStart = System.nanoTime());
        ServerTickEvents.END_SERVER_TICK.register(s -> {
            long n = System.nanoTime() - tickStart;
            worstNanos = Math.max(worstNanos, n); totalNanos += n; ticks++;
        });
        CommandRegistrationCallback.EVENT.register((d, reg, env) -> d.register(literal("aetheria").requires(s -> s.hasPermissionLevel(2)).then(literal("perf")
            .then(literal("noise").executes(c -> noise(c.getSource().getPlayerOrThrow())))
            .then(literal("biomes").executes(c -> biomes(c.getSource().getPlayerOrThrow())))
            .then(literal("tick").executes(c -> tick(c.getSource().getPlayerOrThrow(), false))
                .then(literal("reset").executes(c -> tick(c.getSource().getPlayerOrThrow(), true))))
            .then(literal("goto").then(argument("biome", StringArgumentType.greedyString()).executes(c -> go(c.getSource().getPlayerOrThrow(), StringArgumentType.getString(c, "biome")))))
            .then(literal("spawns").then(argument("radius", IntegerArgumentType.integer(8, 256)).executes(c -> spawns(c.getSource().getPlayerOrThrow(), IntegerArgumentType.getInteger(c, "radius"))))))));
    }

    private static int level(ServerPlayerEntity p, int value) { p.addExperienceLevels(value - p.experienceLevel); return value; }

    /** 1 when the four climate noises are at vanilla scale (no override widens them) and TerraBlender's regions are at the mod's size. */
    private static int noise(ServerPlayerEntity p) {
        var reg = p.getServer().getRegistryManager().get(RegistryKeys.NOISE_PARAMETERS);
        int t = reg.getOrThrow(NoiseParametersKeys.TEMPERATURE).firstOctave(), v = reg.getOrThrow(NoiseParametersKeys.VEGETATION).firstOctave();
        int c = reg.getOrThrow(NoiseParametersKeys.CONTINENTALNESS).firstOctave(), e = reg.getOrThrow(NoiseParametersKeys.EROSION).firstOctave();
        String region = "?";
        try { var text = Files.readString(FabricLoader.getInstance().getConfigDir().resolve("terrablender.toml")); var m = java.util.regex.Pattern.compile("overworld_region_size\\s*=\\s*(\\d+)").matcher(text); if (m.find()) region = m.group(1); }
        catch (Exception ex) { region = "missing"; }
        boolean ok = t == -10 && v == -8 && c == -9 && e == -9 && region.equals(String.valueOf(com.aetheria.AetheriaPreLaunch.REGION_SIZE));
        Aetheria.LOGGER.info("[PerfQA] noise temperature={} vegetation={} continentalness={} erosion={} terrablenderRegionSize={} ok={}", t, v, c, e, region, ok);
        return level(p, ok ? 1 : 0);
    }

    /** Mean length (blocks) of same-biome runs along four 6 km lines from the player, straight from the biome source. */
    private static int biomes(ServerPlayerEntity p) {
        var w = p.getServerWorld(); var source = w.getChunkManager().getChunkGenerator().getBiomeSource();
        var sampler = w.getChunkManager().getNoiseConfig().getMultiNoiseSampler();
        int step = 16, length = 6144, runs = 0, samples = 0, realmRuns = 0, realmLength = 0, realmLongest = 0, current = 0; var seen = new TreeSet<String>(); var aetheria = new TreeSet<String>();
        int[][] dirs = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
        for (var d : dirs) {
            String last = null;
            for (int i = 0; i <= length; i += step) {
                int x = p.getBlockX() + d[0] * i, z = p.getBlockZ() + d[1] * i;
                var key = source.getBiome(BiomeCoords.fromBlock(x), BiomeCoords.fromBlock(80), BiomeCoords.fromBlock(z), sampler).getKey().map(k -> k.getValue().toString()).orElse("?");
                if (!key.equals(last)) { runs++; if (last != null && last.startsWith("aetheria:")) { realmRuns++; realmLength += current; realmLongest = Math.max(realmLongest, current); } current = 0; last = key; }
                current += step;
                samples++; seen.add(key); if (key.startsWith("aetheria:")) aetheria.add(key);
            }
        }
        int mean = samples * step / Math.max(1, runs);
        Aetheria.LOGGER.info("[PerfQA] biomes meanRun={} blocks runs={} distinct={} realmRuns={} realmMeanRun={} realmLongestRun={} aetheria={} all={}", mean, runs, seen.size(), realmRuns, realmLength / Math.max(1, realmRuns), realmLongest, aetheria, seen);
        return level(p, mean);
    }

    /** Worst server tick in ms since the last reset (average logged). */
    private static int tick(ServerPlayerEntity p, boolean reset) {
        double worst = worstNanos / 1e6, avg = ticks == 0 ? 0 : totalNanos / 1e6 / ticks;
        Aetheria.LOGGER.info("[PerfQA] ticks={} avgMs={} worstMs={} reset={}", ticks, String.format(Locale.ROOT, "%.2f", avg), String.format(Locale.ROOT, "%.1f", worst), reset);
        if (reset) { worstNanos = totalNanos = ticks = 0; }
        return level(p, (int) Math.round(worst));
    }

    /** Teleports to the surface of the nearest biome among a comma-separated list, tried in order (ids, or tags with #). */
    private static int go(ServerPlayerEntity p, String biomes) {
        for (String biome : biomes.split(",")) if (goOne(p, biome.trim()) == 1) return 1;
        return level(p, 0);
    }
    private static int goOne(ServerPlayerEntity p, String biome) {
        var w = p.getServerWorld(); var id = Identifier.tryParse(biome.replace("#", ""));
        var found = w.locateBiome(b -> biome.startsWith("#") ? b.isIn(net.minecraft.registry.tag.TagKey.of(RegistryKeys.BIOME, id)) : b.matchesId(id), p.getBlockPos(), 6400, 32, 64);
        if (found == null) { Aetheria.LOGGER.info("[PerfQA] goto {} not found", biome); return level(p, 0); }
        var at = found.getFirst(); w.getChunk(at.getX() >> 4, at.getZ() >> 4);
        int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING, at.getX(), at.getZ());
        p.teleport(w, at.getX() + .5, y + 1, at.getZ() + .5, p.getYaw(), p.getPitch());
        Aetheria.LOGGER.info("[PerfQA] goto {} at {} {} {} distance={}", biome, at.getX(), y + 1, at.getZ(), (int) Math.sqrt(at.getSquaredDistance(p.getBlockPos())));
        return level(p, 1);
    }

    /**
     * Wildlife around the player. Level: Aetheria land creatures * 1000 + vanilla land creatures (each capped at 999).
     * Logged too: monsters, and land mobs left hovering (not on ground, not in a fluid, not a flier).
     */
    private static int spawns(ServerPlayerEntity p, int radius) {
        var w = p.getServerWorld(); var box = p.getBoundingBox().expand(radius, 96, radius);
        int custom = 0, vanilla = 0, monsters = 0, hovering = 0, landCustom = 0, landVanilla = 0; var kinds = new TreeMap<String, Integer>();
        for (var e : w.getEntitiesByClass(MobEntity.class, box, MobEntity::isAlive)) {
            var id = Registries.ENTITY_TYPE.getId(e.getType());
            kinds.merge(id.toString(), 1, Integer::sum);
            // Land animals compete for the same CREATURE cap; sea and sky life is counted apart.
            if (e.getType().getSpawnGroup() == net.minecraft.entity.SpawnGroup.CREATURE) { if (id.getNamespace().equals("minecraft")) landVanilla++; else landCustom++; }
            if (e instanceof AetherCreatureEntity c) custom++;
            else if (e instanceof AnimalEntity && id.getNamespace().equals("minecraft")) vanilla++;
            if (e instanceof HostileEntity || e instanceof AetherCreatureEntity c2 && c2.spec().hostile()) monsters++;
            boolean flier = e instanceof AetherCreatureEntity c3 && (c3.spec().flying() || c3.spec().aquatic() || c3.ecology().amphibious() || !c3.ecology().medium().equals("land"));
            boolean land = !flier && (e instanceof AetherCreatureEntity || id.getNamespace().equals("aetheria") && (id.getPath().equals("root_stalker") || id.getPath().equals("crystal_deer")));
            if (land && e.age > 200 && !e.isOnGround() && !e.isTouchingWater() && !e.isInLava() && !e.hasVehicle() && Math.abs(e.getVelocity().y) < .01) {
                hovering++; Aetheria.LOGGER.warn("[PerfQA] hovering {} at {}", id, e.getBlockPos());
            }
        }
        Aetheria.LOGGER.info("[PerfQA] spawns radius={} biome={} aetheria={} vanillaAnimals={} landCreatures aetheria={} vanilla={} monsters={} hovering={} kinds={}", radius,
            w.getBiome(p.getBlockPos()).getKey().map(k -> k.getValue().toString()).orElse("?"), custom, vanilla, landCustom, landVanilla, monsters, hovering, kinds);
        return level(p, Math.min(999, landCustom) * 1000 + Math.min(999, landVanilla));
    }

    private PerfAudit() {}
}
