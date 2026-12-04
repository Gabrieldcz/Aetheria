package com.aetheria.audit;

import com.aetheria.Aetheria;
import com.aetheria.wildlife.AetherCreatureEntity;
import com.aetheria.wildlife.EcologyCatalog;
import com.aetheria.wildlife.EcologyPopulation;
import com.google.gson.GsonBuilder;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Observação real de spawn natural, ativada só pelo perfil isolado de QA. */
public final class EcologyNaturalSpawnSmokeTest {
    private static final BlockPos DEFAULT_SITE = new BlockPos(144, 72, -736);
    private static final long WARMUP_TICKS = 100;
    private static final long TICKS_PER_PHASE = 2400;
    private static final int SITE_SEARCH_STEP = 32;
    private static final int SITE_MIN_COVERAGE = 40;
    private static final int SITE_COVERAGE_HEIGHT_TOLERANCE = 8;
    private static final int SITE_EXPANDED_RADIUS = 2112;
    private static final int SITE_EXPANDED_STEP = 128;
    private static final int SITE_EXPANDED_REFINE_SEEDS = 16;
    // Limita a geração síncrona de terreno nas buscas próximas e nas ampliadas.
    private static final int SITE_SEARCH_MAX_CHUNKS = 8;
    private static final int SITE_SEARCH_MAX_COLUMNS = 96;
    private static Session active;
    private static final Map<AetherCreatureEntity, Boolean> pendingNatural = new java.util.WeakHashMap<>();

    private record SiteCandidate(BlockPos column, int approximateCoverage) { }

    private enum Phase { WARMUP, DAY, NIGHT }

    private static final class Session {
        final ServerWorld world;
        final String biome;
        final BlockPos site;
        final long startedAt;
        final List<Map<String, Object>> events = new ArrayList<>();
        final List<Map<String, Object>> populationSamples = new ArrayList<>();
        final Set<java.util.UUID> recordedEntities = new HashSet<>();
        final Map<String, Integer> daySpecies = new LinkedHashMap<>();
        final Map<String, Integer> nightSpecies = new LinkedHashMap<>();
        int dayPeaceful;
        int dayHostile;
        int nightPeaceful;
        int nightHostile;
        Phase phase = Phase.WARMUP;
        long phaseStarted;

        Session(ServerWorld world, String biome, BlockPos site, long tick) {
            this.world = world;
            this.biome = biome;
            this.site = site;
            this.startedAt = tick;
            this.phaseStarted = tick;
        }
    }

    public static void init() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof AetherCreatureEntity creature && pendingNatural.remove(creature) != null) {
                recordNaturalSpawn(world, creature, creature.getBlockPos());
            }
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> pendingNatural.clear());
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> dispatcher.register(
                net.minecraft.server.command.CommandManager.literal("ecologyspawnqa")
                        .then(net.minecraft.server.command.CommandManager.literal("start")
                                .executes(context -> {
                                    startSafely(context.getSource().getPlayerOrThrow(), DEFAULT_SITE);
                                    return 1;
                                })
                                .then(net.minecraft.server.command.CommandManager.argument("site", net.minecraft.command.argument.BlockPosArgumentType.blockPos())
                                        .executes(context -> {
                                            startSafely(context.getSource().getPlayerOrThrow(), net.minecraft.command.argument.BlockPosArgumentType.getBlockPos(context, "site"));
                                            return 1;
                                        })))));
        ServerTickEvents.END_SERVER_TICK.register(EcologyNaturalSpawnSmokeTest::tick);
    }

    private static void startSafely(ServerPlayerEntity player,BlockPos site) {
        try { start(player,site); }
        catch(Exception error) {
            Aetheria.LOGGER.error("[EcologySpawnQA] Could not select a natural observation site",error);
            try {
                var directory=Path.of(System.getProperty("aetheria.auditOutput","../docs/runtime-audit"));
                Files.createDirectories(directory);
                var result=Map.of("status","ERROR","world",player.getServer().getSaveProperties().getLevelName(),
                        "error",error.toString(),"events",List.of());
                Files.writeString(directory.resolve("ecology-natural-spawn-smoke.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));
            } catch(Exception writeError) { Aetheria.LOGGER.error("[EcologySpawnQA] Could not save site failure",writeError); }
            player.getServer().stop(false);
        }
    }

    private static void start(ServerPlayerEntity player, BlockPos site) {
        if (active != null) {
            player.sendMessage(Text.literal("A auditoria de spawns naturais já está em andamento."), false);
            return;
        }
        var server=player.getServer();
        var dimension=System.getProperty("aetheria.ecologySpawnDimension",player.getServerWorld().getRegistryKey().getValue().toString());
        var world=server.getWorld(net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.WORLD,
                net.minecraft.util.Identifier.of(dimension)));
        if(world==null)throw new IllegalArgumentException("Unknown QA dimension "+dimension);
        String requestedBiome=System.getProperty("aetheria.ecologySpawnBiome","");
        if(!requestedBiome.isBlank()) {
            var target=net.minecraft.util.Identifier.of(requestedBiome);
            var located=world.locateBiome(entry->entry.matchesId(target),site,6400,32,64);
            if(located==null)throw new IllegalStateException("No natural QA biome located: "+target);
            Aetheria.LOGGER.info("[EcologySpawnQA] native_biome_location biome={} dimension={} position={}",target,dimension,located.getFirst());
            site=observationSite(world,located.getFirst(),target,Boolean.getBoolean("aetheria.ecologySpawnPreferLava"));
        }
        world.getChunk(site);
        String biome = world.getBiome(site).getKey().map(key -> key.getValue().toString()).orElse("unknown");
        world.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(true, player.getServer());
        world.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE).set(false, player.getServer());
        world.getGameRules().get(EcologyPopulation.DENSITY).set(100, player.getServer());
        world.setTimeOfDay(6000);
        player.changeGameMode(GameMode.SURVIVAL);
        player.setInvulnerable(true);
        // Observações no oceano precisam de um observador estável acima da água, sem
        // colocar plataforma nem alterar superfícies e fluidos do spawn natural.
        if (Boolean.getBoolean("aetheria.ecologySpawnHover")) {
            player.getAbilities().allowFlying = true;
            player.getAbilities().flying = true;
            player.sendAbilitiesUpdate();
        }
        player.teleport(world, site.getX() + .5, site.getY(), site.getZ() + .5, Set.of(), player.getYaw(), player.getPitch());
        active = new Session(world, biome, site.toImmutable(), player.getServer().getTicks());
        player.sendMessage(Text.literal("QA de ecologia iniciado em " + biome + "; observação diurna/noturna em andamento."), false);
        Aetheria.LOGGER.info("[EcologySpawnQA] started biome={} position={} seed={} world={}",
                biome, site, world.getSeed(), player.getServer().getSaveProperties().getLevelName());
    }

    /** Acha espaço para o observador sem construir plataformas nem editar o habitat. */
    private static BlockPos observationSite(ServerWorld world,BlockPos located,net.minecraft.util.Identifier biome,boolean preferLava) {
        BlockPos best = null;
        int bestCoverage = -1;
        var candidatesByColumn=new HashMap<Long,SiteCandidate>();
        for(int radius=0;radius<=128;radius+=SITE_SEARCH_STEP) {
            for(int dx=-radius;dx<=radius;dx+=SITE_SEARCH_STEP) {
                for(int dz=-radius;dz<=radius;dz+=SITE_SEARCH_STEP) {
                    if(radius>0&&Math.max(Math.abs(dx),Math.abs(dz))!=radius)continue;
                    var column=located.add(dx,0,dz);
                    int approximate=BiomeSiteCoverage.score(column,sample->world.getBiome(sample).matchesId(biome));
                    long key=((long)column.getX()<<32)^(column.getZ()&0xffffffffL);
                    candidatesByColumn.putIfAbsent(key,new SiteCandidate(column,approximate));
                }
            }
        }

        var coarse=new ArrayList<SiteCandidate>();
        for(var column:BiomeSiteCoverage.perimeter(located,192,SITE_EXPANDED_RADIUS,SITE_EXPANDED_STEP)) {
            int approximate=BiomeSiteCoverage.score(column,sample->world.getBiome(sample).matchesId(biome));
            coarse.add(new SiteCandidate(column,approximate));
        }
        coarse.sort(Comparator.comparingInt(SiteCandidate::approximateCoverage).reversed()
                .thenComparingDouble(candidate->candidate.column().getSquaredDistance(located)));

        // Refina só os centros grosseiros mais fortes na resolução original de 32 blocos.
        for(int i=0;i<Math.min(SITE_EXPANDED_REFINE_SEEDS,coarse.size());i++) {
            var seed=coarse.get(i).column();
            for(int dx=-SITE_SEARCH_STEP;dx<=SITE_SEARCH_STEP;dx+=SITE_SEARCH_STEP) {
                for(int dz=-SITE_SEARCH_STEP;dz<=SITE_SEARCH_STEP;dz+=SITE_SEARCH_STEP) {
                    var column=seed.add(dx,0,dz);
                    long key=((long)column.getX()<<32)^(column.getZ()&0xffffffffL);
                    candidatesByColumn.computeIfAbsent(key,ignored->new SiteCandidate(column,
                            BiomeSiteCoverage.score(column,sample->world.getBiome(sample).matchesId(biome))));
                }
            }
        }

        var candidates=new ArrayList<>(candidatesByColumn.values());
        candidates.sort(Comparator.comparingInt(SiteCandidate::approximateCoverage).reversed()
                .thenComparingDouble(candidate->candidate.column().getSquaredDistance(located)));
        var visitedChunks=new HashSet<Long>();
        int inspectedColumns=0;
        for(var candidate:candidates) {
            if(candidate.approximateCoverage()+SITE_COVERAGE_HEIGHT_TOLERANCE<bestCoverage)break;
            if(inspectedColumns>=SITE_SEARCH_MAX_COLUMNS)break;
            var column=candidate.column();
            long chunkKey=((long)(column.getX()>>4)<<32)^((column.getZ()>>4)&0xffffffffL);
            if(!visitedChunks.contains(chunkKey)&&visitedChunks.size()>=SITE_SEARCH_MAX_CHUNKS)break;
            if(visitedChunks.add(chunkKey))world.getChunk(column);
            inspectedColumns++;
            int lower=world.getRegistryKey().equals(net.minecraft.world.World.NETHER)?32:
                    world.getTopPosition(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,column).getY()+4;
            int upper=world.getRegistryKey().equals(net.minecraft.world.World.NETHER)?100:lower;
            for(int y=lower;y<=upper;y+=4) {
                var at=column.withY(y);
                if(!world.getBiome(at).matchesId(biome)||!world.getFluidState(at).isEmpty()
                        ||!world.isSpaceEmpty(null,new Box(at.getX()+.2,y,at.getZ()+.2,at.getX()+.8,y+1.8,at.getZ()+.8)))continue;
                if(preferLava) {
                    boolean lava=false;
                    for(int below=1;below<=8;below++)if(world.getFluidState(at.down(below)).isIn(net.minecraft.registry.tag.FluidTags.LAVA)){lava=true;break;}
                    if(!lava)continue;
                }
                int coverage=BiomeSiteCoverage.score(at,sample->world.getBiome(sample).matchesId(biome));
                if(coverage>bestCoverage){best=at.toImmutable();bestCoverage=coverage;}
                if(bestCoverage>=SITE_MIN_COVERAGE)break;
            }
            if(bestCoverage>=SITE_MIN_COVERAGE)break;
        }
        Aetheria.LOGGER.info("[EcologySpawnQA] expanded_site_search biome={} radius={} step={} inspectedColumns={} loadedChunks={} best={}/48",
                biome,SITE_EXPANDED_RADIUS,SITE_EXPANDED_STEP,inspectedColumns,visitedChunks.size(),bestCoverage);
        if(best!=null){
            Aetheria.LOGGER.info("[EcologySpawnQA] natural_biome_coverage biome={} score={}/48 position={}",biome,bestCoverage,best);
            return best;
        }
        throw new IllegalStateException("No unobstructed natural observer site in "+biome+(preferLava?" above lava":""));
    }

    /** Só a inicialização não é prova: espera a inserção bem-sucedida no mundo do servidor. */
    public static void trackInitialization(AetherCreatureEntity entity, net.minecraft.entity.SpawnReason reason) {
        if (active != null && active.phase != Phase.WARMUP && entity.getWorld() == active.world
                && reason == net.minecraft.entity.SpawnReason.NATURAL) pendingNatural.put(entity, true);
    }

    /** A inserção nativa e a reposição compartilham este registrador sem duplicatas, posterior à inserção. */
    public static void recordNaturalSpawn(ServerWorld world, AetherCreatureEntity entity, BlockPos pos) {
        Session session = active;
        if (session == null || session.world != world || session.phase == Phase.WARMUP) return;
        if (!session.recordedEntities.add(entity.getUuid())) return;
        String biome = world.getBiome(pos).getKey().map(key -> key.getValue().toString()).orElse("unknown");
        boolean hostile = entity.spec().hostile();
        if (session.biome.equals(biome)) {
            Map<String, Integer> species = session.phase == Phase.DAY ? session.daySpecies : session.nightSpecies;
            species.merge(entity.spec().id(), 1, Integer::sum);
            if (session.phase == Phase.DAY) {
                if (hostile) session.dayHostile++;
                else session.dayPeaceful++;
            } else {
                if (hostile) session.nightHostile++;
                else session.nightPeaceful++;
            }
        }
        var event = new LinkedHashMap<String, Object>();
        event.put("phase", session.phase.name().toLowerCase());
        event.put("spawn_reason", "NATURAL");
        event.put("species", entity.spec().id());
        event.put("entity_uuid", entity.getUuid().toString());
        event.put("capture_basis", "NATURAL initialization followed by server entity insertion, or successful bounded replenishment; UUID deduplicated");
        event.put("role", hostile ? "hostile" : "peaceful");
        event.put("biome", biome);
        event.put("position", pos.toShortString());
        event.put("world_time", world.getTimeOfDay());
        event.put("server_tick", world.getServer().getTicks());
        event.put("dimension", world.getRegistryKey().getValue().toString());
        event.put("in_water", world.getFluidState(pos).isIn(net.minecraft.registry.tag.FluidTags.WATER));
        event.put("in_lava", world.getFluidState(pos).isIn(net.minecraft.registry.tag.FluidTags.LAVA));
        event.put("floor_solid", world.getBlockState(pos.down()).isSolidBlock(world,pos.down()));
        event.put("full_body_collision_free_at_spawn", world.isSpaceEmpty(entity));
        var nearestPlayer = world.getClosestPlayer(entity.getX(), entity.getY(), entity.getZ(), -1, false);
        event.put("nearest_player_distance", nearestPlayer == null ? null : Math.sqrt(entity.squaredDistanceTo(nearestPlayer)));
        event.put("block_light", world.getLightLevel(net.minecraft.world.LightType.BLOCK, pos));
        event.put("floor_block", net.minecraft.registry.Registries.BLOCK.getId(world.getBlockState(pos.down()).getBlock()).toString());
        var plan=EcologyCatalog.BIOMES.get(biome);
        int skyLight=world.getLightLevel(net.minecraft.world.LightType.SKY,pos);
        boolean underground=plan!=null && plan.underground() || pos.getY()<world.getSeaLevel() && skyLight==0;
        event.put("activity_context",Map.of("world_night",world.isNight(),"fixed_time",world.getDimension().hasFixedTime(),
                "underground",underground,"sky_light",skyLight,"sea_level",world.getSeaLevel()));
        session.events.add(event);
        Aetheria.LOGGER.info("[EcologySpawnQA] natural_spawn phase={} species={} role={} biome={} position={} worldTime={} serverTick={}",
                session.phase.name().toLowerCase(), entity.spec().id(), hostile ? "hostile" : "peaceful", biome, pos.toShortString(), world.getTimeOfDay(), world.getServer().getTicks());
    }

    private static void tick(MinecraftServer server) {
        Session session = active;
        if (session == null) return;
        long now = server.getTicks();
        if (now % 160 == 0) {
            for (var player : session.world.getPlayers()) {
                var mobs = session.world.getEntitiesByClass(net.minecraft.entity.mob.MobEntity.class,
                        player.getBoundingBox().expand(72), net.minecraft.entity.Entity::isAlive);
                long wildlife = mobs.stream().filter(entity -> entity instanceof AetherCreatureEntity).count();
                var sample = new LinkedHashMap<String, Object>();
                sample.put("server_tick", now);
                sample.put("phase", session.phase.name().toLowerCase());
                sample.put("player_position", player.getBlockPos().toShortString());
                sample.put("nearby_mobs", mobs.size());
                sample.put("nearby_wildlife", wildlife);
                sample.put("loaded_wildlife", EcologyPopulation.loadedCount(session.world));
                sample.put("local_cap", session.world.getGameRules().getInt(EcologyPopulation.LOCAL_CAP));
                sample.put("world_cap", session.world.getGameRules().getInt(EcologyPopulation.WORLD_CAP));
                session.populationSamples.add(sample);
                Aetheria.LOGGER.info("[EcologySpawnQA] population_sample {}", sample);
            }
        }
        if (session.phase == Phase.WARMUP && now - session.startedAt >= WARMUP_TICKS) {
            session.phase = Phase.DAY;
            session.phaseStarted = now;
            Aetheria.LOGGER.info("[EcologySpawnQA] phase=day biome={} durationTicks={}", session.biome, TICKS_PER_PHASE);
            return;
        }
        if (session.phase == Phase.DAY && now - session.phaseStarted >= TICKS_PER_PHASE) {
            session.phase = Phase.NIGHT;
            session.phaseStarted = now;
            session.world.setTimeOfDay(18000);
            Aetheria.LOGGER.info("[EcologySpawnQA] phase=night dayPeaceful={} dayHostile={} species={}", session.dayPeaceful, session.dayHostile, session.daySpecies);
            return;
        }
        if (session.phase == Phase.NIGHT && now - session.phaseStarted >= TICKS_PER_PHASE) finish(server, session);
    }

    private static void finish(MinecraftServer server, Session session) {
        boolean fixedTime=session.world.getDimension().hasFixedTime();
        boolean pass = EcologyCatalog.BIOMES.containsKey(session.biome)
                && (fixedTime ? !session.events.isEmpty() : session.dayPeaceful > 0 && session.nightHostile > 0);
        var result = new LinkedHashMap<String, Object>();
        result.put("status", pass ? "PASS" : "FAIL");
        result.put("biome_policy", "any biome registered in the loaded ecology catalog");
        result.put("world", server.getSaveProperties().getLevelName());
        result.put("seed", session.world.getSeed());
        result.put("observer_hover_enabled", Boolean.getBoolean("aetheria.ecologySpawnHover"));
        result.put("biome", session.biome);
        result.put("dimension",session.world.getRegistryKey().getValue().toString());
        result.put("requested_biome",System.getProperty("aetheria.ecologySpawnBiome",""));
        result.put("observer_preferred_lava",Boolean.getBoolean("aetheria.ecologySpawnPreferLava"));
        result.put("phase_clock_policy",fixedTime?"fixed_dimension_sampling_windows":"world_day_night");
        result.put("position", session.site.toShortString());
        result.put("ticks_per_phase", TICKS_PER_PHASE);
        result.put("day_peaceful_spawn_events", session.dayPeaceful);
        result.put("day_hostile_spawn_events", session.dayHostile);
        result.put("day_species", session.daySpecies);
        result.put("night_peaceful_spawn_events", session.nightPeaceful);
        result.put("night_hostile_spawn_events", session.nightHostile);
        result.put("night_species", session.nightSpecies);
        result.put("observed_natural_spawn_events", session.events.size());
        result.put("capture_policy", "NATURAL initialization plus successful ENTITY_LOAD, or successful EcologyPopulation insertion; UUID deduplicated; no chunk-generation, command, breeding or saved-entity loads");
        result.put("events", session.events);
        result.put("population_samples", session.populationSamples);
        result.put("scope", "A real server observation in one disposable, naturally selected biome site; this does not certify other biome associations.");
        try {
            Path directory = Path.of(System.getProperty("aetheria.auditOutput", "../docs/runtime-audit"));
            Files.createDirectories(directory);
            Files.writeString(directory.resolve("ecology-natural-spawn-smoke.json"), new GsonBuilder().setPrettyPrinting().create().toJson(result));
        } catch (Exception e) {
            Aetheria.LOGGER.error("[EcologySpawnQA] Could not save observation report", e);
            pass = false;
        }
        Aetheria.LOGGER.info("[EcologySpawnQA] result={} biome={} dayPeaceful={} dayHostile={} nightPeaceful={} nightHostile={} daySpecies={} nightSpecies={} events={}",
                pass ? "PASS" : "FAIL", session.biome, session.dayPeaceful, session.dayHostile, session.nightPeaceful, session.nightHostile, session.daySpecies, session.nightSpecies, session.events.size());
        active = null;
        server.stop(false);
    }

    private EcologyNaturalSpawnSmokeTest() { }
}
