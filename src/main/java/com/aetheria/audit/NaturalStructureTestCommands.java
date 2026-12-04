package com.aetheria.audit;

import com.aetheria.Aetheria;
import com.aetheria.worldcontent.RegionalTerrainStructure;
import com.google.gson.GsonBuilder;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.command.argument.BlockPosArgumentType;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.pool.StructurePoolElement;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import com.mojang.serialization.JsonOps;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;

/** Carrega starts naturais para inspeção; não coloca templates nem modifica o terreno. */
public final class NaturalStructureTestCommands {
    private static final List<Map<String,Object>> RECORDS = new ArrayList<>();
    private static final Deque<String> QUEUED_INSPECTIONS = new ArrayDeque<>();
    private static boolean queueActive;
    private static boolean stopAfterQueue;
    private static int queueDelayTicks;

    public static void init() {
        StructureDefectAudit.init();
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            var queueProperty = System.getProperty("aetheria.structureAuditQueue");
            if (queueProperty == null || queueProperty.isBlank()) return;
            try {
                QUEUED_INSPECTIONS.clear();
                Files.readAllLines(Path.of(queueProperty)).stream().map(String::trim)
                        .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                        .forEach(QUEUED_INSPECTIONS::addLast);
                queueActive = !QUEUED_INSPECTIONS.isEmpty();
                queueDelayTicks = 100;
                Aetheria.LOGGER.info("[NaturalStructureQAQueue] {} natural inspections queued", QUEUED_INSPECTIONS.size());
                if (!queueActive) stopAfterQueue = true;
            } catch (java.io.IOException error) {
                throw new java.io.UncheckedIOException("Cannot read natural structure audit queue " + queueProperty, error);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (stopAfterQueue) {
                stopAfterQueue = false;
                Aetheria.LOGGER.info("[NaturalStructureQAQueue] Audit queue complete; stopping disposable server.");
                server.stop(false);
                return;
            }
            if (!queueActive) return;
            if (queueDelayTicks-- > 0) return;
            queueDelayTicks = 100;
            var command = QUEUED_INSPECTIONS.removeFirst();
            Aetheria.LOGGER.info("[NaturalStructureQAQueue] Running inspection; {} remain; command={}", QUEUED_INSPECTIONS.size(), command);
            server.getCommandManager().executeWithPrefix(server.getCommandSource(), command);
            if (QUEUED_INSPECTIONS.isEmpty()) {
                queueActive = false;
                stopAfterQueue = true;
            }
        });
        CommandRegistrationCallback.EVENT.register((dispatcher,access,environment) -> dispatcher.register(
                CommandManager.literal("structureqa").requires(source -> source.hasPermissionLevel(2))
                        .then(CommandManager.literal("inspect")
                                .then(CommandManager.argument("id",IdentifierArgumentType.identifier())
                                        .then(CommandManager.argument("pos",BlockPosArgumentType.blockPos())
                                                .executes(c -> {
                                                    var source = c.getSource();
                                                    var world = source.getWorld();
                                                    var id = IdentifierArgumentType.getIdentifier(c,"id");
                                                    var pos = BlockPosArgumentType.getBlockPos(c,"pos");
                                                    var structure = world.getRegistryManager().get(RegistryKeys.STRUCTURE).get(id);
                                                    if (structure == null) throw new IllegalArgumentException("Unregistered structure " + id);
                                                    var chunk = world.getChunk(pos.getX() >> 4,pos.getZ() >> 4);
                                                    var start = chunk.getStructureStarts().get(structure);
                                                    if (start == null || !start.hasChildren()) {
                                                        var row = new LinkedHashMap<String,Object>();
                                                        row.put("id",id.toString());
                                                        row.put("dimension",world.getRegistryKey().getValue().toString());
                                                        row.put("start_chunk",List.of(chunk.getPos().x,chunk.getPos().z));
                                                        row.put("natural_start_loaded",false);
                                                        row.put("inspection_status","no_natural_start_after_chunk_generation");
                                                        RECORDS.add(row);
                                                        persist(world.getServer());
                                                        var message = "No natural start for " + id + " in " + world.getRegistryKey().getValue() + " at " + chunk.getPos();
                                                        Aetheria.LOGGER.warn("[NaturalStructureQA] {}",message);
                                                        source.sendError(Text.literal(message));
                                                        return 0;
                                                    }
                                                    // O envelope de adaptação ao terreno do jigsaw se estende doze blocos
                                                    // além da construção em si e pode incluir baús sem relação.
                                                    var bounds = net.minecraft.util.math.BlockBox.encompass(start.getChildren().stream()
                                                            .map(net.minecraft.structure.StructurePiece::getBoundingBox).toList()).orElseThrow();
                                                    for(int cx=(bounds.getMinX()-2)>>4;cx<=(bounds.getMaxX()+2)>>4;cx++)
                                                        for(int cz=(bounds.getMinZ()-2)>>4;cz<=(bounds.getMaxZ()+2)>>4;cz++)world.getChunk(cx,cz);
                                                    var row = new LinkedHashMap<String,Object>();
                                                    row.put("id",id.toString());
                                                    var templateId=Identifier.of(id.getNamespace(),"structure/regional/"+id.getPath()+".nbt");
                                                    try(var input=world.getServer().getResourceManager().getResource(templateId).orElseThrow().getInputStream()) {
                                                        row.put("template_sha256",java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(input.readAllBytes())));
                                                    } catch(java.io.IOException | java.security.NoSuchAlgorithmException error) {
                                                        throw new IllegalStateException("Cannot fingerprint loaded template "+templateId,error);
                                                    }
                                                    row.put("dimension",world.getRegistryKey().getValue().toString());
                                                    row.put("start_chunk",List.of(chunk.getPos().x,chunk.getPos().z));
                                                    row.put("bounds",List.of(bounds.getMinX(),bounds.getMinY(),bounds.getMinZ(),bounds.getMaxX(),bounds.getMaxY(),bounds.getMaxZ()));
                                                    row.put("pieces",start.getChildren().size());
                                                    row.put("natural_start_loaded",true);
                                                    if (!(structure instanceof com.aetheria.ocean.SubmergedRegionalStructure) && id.getPath().endsWith("_lookout") && start.getChildren().getFirst() instanceof PoolStructurePiece tower) {
                                                        int clear = 0;
                                                        var stairFailures = new ArrayList<Map<String,Object>>();
                                                        int dz = structure instanceof RegionalTerrainStructure ? 3 : 0;
                                                        for(int flight=0;flight<3;flight++)for(int n=0;n<4;n++)for(int lane=0;lane<2;lane++) {
                                                            int x=flight%2==0 ? 2+n : 5-n;
                                                            int z=(flight%2==0 ? 2 : 5)+lane+dz;
                                                            var stair=tower.getPos().add(net.minecraft.structure.StructureTemplate.transformAround(
                                                                    new net.minecraft.util.math.BlockPos(x,flight*4+n+1,z),
                                                                    net.minecraft.util.BlockMirror.NONE,tower.getRotation(),net.minecraft.util.math.BlockPos.ORIGIN));
                                                            var actor=new net.minecraft.util.math.Box(stair.getX()+.2,stair.getY()+1,
                                                                    stair.getZ()+.2,stair.getX()+.8,stair.getY()+2.8,stair.getZ()+.8);
                                                            boolean stairBlock=world.getBlockState(stair).getBlock() instanceof net.minecraft.block.StairsBlock;
                                                            boolean headroom=world.isSpaceEmpty(null,actor);
                                                            if(stairBlock && headroom)clear++;
                                                            else {
                                                                var failure=new LinkedHashMap<String,Object>();
                                                                failure.put("local_position",List.of(x,flight*4+n+1,z));
                                                                failure.put("world_position",List.of(stair.getX(),stair.getY(),stair.getZ()));
                                                                failure.put("stair_block",net.minecraft.registry.Registries.BLOCK.getId(world.getBlockState(stair).getBlock()).toString());
                                                                failure.put("feet_block",net.minecraft.registry.Registries.BLOCK.getId(world.getBlockState(stair.up()).getBlock()).toString());
                                                                failure.put("head_block",net.minecraft.registry.Registries.BLOCK.getId(world.getBlockState(stair.up(2)).getBlock()).toString());
                                                                failure.put("third_clearance_block",net.minecraft.registry.Registries.BLOCK.getId(world.getBlockState(stair.up(3)).getBlock()).toString());
                                                                failure.put("is_stair",stairBlock);
                                                                failure.put("player_headroom_clear",headroom);
                                                                stairFailures.add(failure);
                                                            }
                                                        }
                                                        row.put("tower_stair_cells_clear_for_player",clear);
                                                        row.put("tower_stair_cells_required",24);
                                                        if(!stairFailures.isEmpty())row.put("tower_stair_clearance_failures",stairFailures);
                                                    }
                                                    net.minecraft.util.math.BlockPos routeEntrance = null;
                                                    boolean swimming=false;
                                                    net.minecraft.util.math.BlockPos breathingRefuge=null;
                                                    if (structure instanceof RegionalTerrainStructure cavern && start.getChildren().getFirst() instanceof PoolStructurePiece piece) {
                                                        var entry = cavern.entranceOutside(piece);
                                                        routeEntrance = entry;
                                                        world.getChunk(entry);
                                                        row.put("entrance_outside",List.of(entry.getX(),entry.getY(),entry.getZ()));
                                                        row.put("entrance_feet_air",world.getBlockState(entry).isAir());
                                                        row.put("entrance_head_air",world.getBlockState(entry.up()).isAir());
                                                        row.put("entrance_floor_solid",world.getBlockState(entry.down()).isSolidBlock(world,entry.down()));
                                                        row.put("entrance_feet_block",net.minecraft.registry.Registries.BLOCK.getId(world.getBlockState(entry).getBlock()).toString());
                                                        row.put("entrance_head_block",net.minecraft.registry.Registries.BLOCK.getId(world.getBlockState(entry.up()).getBlock()).toString());
                                                        row.put("entrance_floor_block",net.minecraft.registry.Registries.BLOCK.getId(world.getBlockState(entry.down()).getBlock()).toString());
                                                        row.put("biome_at_entrance",world.getBiome(entry).getKey().orElseThrow().getValue().toString());
                                                        if(world.getRegistryKey().equals(net.minecraft.world.World.NETHER))row.put("below_bedrock",bounds.getMaxY() < 120);
                                                        if(cavern.isVault()) {
                                                            int clear = 0;
                                                            for(int lane=8;lane<=9;lane++)for(int rise=1;rise<=8;rise++) {
                                                                var stair=cavern.vaultStair(piece,lane,rise);
                                                                var actor=new net.minecraft.util.math.Box(stair.getX()+.2,stair.getY()+1,
                                                                        stair.getZ()+.2,stair.getX()+.8,stair.getY()+2.8,stair.getZ()+.8);
                                                                if(world.getBlockState(stair).getBlock() instanceof net.minecraft.block.StairsBlock
                                                                        && world.isSpaceEmpty(null,actor))clear++;
                                                            }
                                                            row.put("vault_stair_cells_clear_for_player",clear);
                                                            row.put("vault_stair_cells_required",16);
                                                        }
                                                    }
                                                    else if(structure instanceof com.aetheria.ocean.SubmergedRegionalStructure ocean && start.getChildren().getFirst() instanceof PoolStructurePiece piece) {
                                                        swimming=true;routeEntrance=ocean.entranceOutside(piece);world.getChunk(routeEntrance);
                                                        row.put("entrance_outside",List.of(routeEntrance.getX(),routeEntrance.getY(),routeEntrance.getZ()));
                                                        row.put("biome_at_entrance",world.getBiome(routeEntrance).getKey().orElseThrow().getValue().toString());
                                                        row.put("entrance_underwater",world.getFluidState(routeEntrance).isIn(net.minecraft.registry.tag.FluidTags.WATER));
                                                        row.put("water_cover_above_roof",world.getChunkManager().getChunkGenerator().getSeaLevel()-bounds.getMaxY());
                                                        row.put("minimum_water_cover",ocean.minWaterCover());
                                                        var refuge=ocean.airRefuge(piece);breathingRefuge=refuge;
                                                        row.put("air_refuge_position",List.of(refuge.getX(),refuge.getY(),refuge.getZ()));
                                                        var refugeActor=new net.minecraft.util.math.Box(refuge.getX()+.2,refuge.getY(),refuge.getZ()+.2,
                                                                refuge.getX()+.8,refuge.getY()+1.8,refuge.getZ()+.8);
                                                        var refugeFloor=new net.minecraft.util.math.Box(refuge.getX()+.2,refuge.getY()-.51,refuge.getZ()+.2,
                                                                refuge.getX()+.8,refuge.getY()-.001,refuge.getZ()+.8);
                                                        boolean refugeClear=world.getBlockState(refuge).isAir() && world.getBlockState(refuge.up()).isAir()
                                                                && world.getFluidState(refuge).isEmpty() && world.getFluidState(refuge.up()).isEmpty()
                                                                && world.isSpaceEmpty(null,refugeActor);
                                                        boolean refugeSupported=!world.getBlockState(refuge.down()).isAir()
                                                                && world.getFluidState(refuge.down()).isEmpty()
                                                                && world.getBlockCollisions(null,refugeFloor).iterator().hasNext();
                                                        row.put("air_refuge_player_clear",refugeClear);
                                                        row.put("air_refuge_floor_supported",refugeSupported);
                                                        row.put("air_refuge_floor_block",net.minecraft.registry.Registries.BLOCK.getId(
                                                                world.getBlockState(refuge.down()).getBlock()).toString());
                                                        row.put("air_refuge_intact",refugeClear && refugeSupported);
                                                    }
                                                    else if(start.getChildren().getFirst() instanceof PoolStructurePiece piece) {
                                                        routeEntrance=com.aetheria.expansion.StructureRepairs.naturalEntrance(world,id,start);
                                                        if(routeEntrance==null) {
                                                            String kind=id.getPath().substring(id.getPath().lastIndexOf('_')+1);
                                                            int x=switch(kind) { case "waystation" -> 7;case "lookout" -> 5;case "ruin" -> 9;default -> 8; };
                                                            routeEntrance=piece.getPos().add(net.minecraft.structure.StructureTemplate.transformAround(
                                                                    new net.minecraft.util.math.BlockPos(x,kind.equals("vault")?9:1,kind.equals("vault")?12:-1),
                                                                    net.minecraft.util.BlockMirror.NONE,piece.getRotation(),net.minecraft.util.math.BlockPos.ORIGIN));
                                                        }
                                                        world.getChunk(routeEntrance);
                                                        row.put("entrance_outside",List.of(routeEntrance.getX(),routeEntrance.getY(),routeEntrance.getZ()));
                                                        row.put("biome_at_entrance",world.getBiome(routeEntrance).getKey().orElseThrow().getValue().toString());
                                                    }
                                                    if(routeEntrance!=null) {
                                                        row.put("entrance_feet_air",world.getBlockState(routeEntrance).isAir());
                                                        row.put("entrance_head_air",world.getBlockState(routeEntrance.up()).isAir());
                                                        row.put("entrance_floor_solid",world.getBlockState(routeEntrance.down()).isSolidBlock(world,routeEntrance.down()));
                                                        row.put("entrance_feet_block",net.minecraft.registry.Registries.BLOCK.getId(world.getBlockState(routeEntrance).getBlock()).toString());
                                                        row.put("entrance_head_block",net.minecraft.registry.Registries.BLOCK.getId(world.getBlockState(routeEntrance.up()).getBlock()).toString());
                                                        row.put("entrance_floor_block",net.minecraft.registry.Registries.BLOCK.getId(world.getBlockState(routeEntrance.down()).getBlock()).toString());
                                                        var templateContainers=templateContainerPositions(world,start);
                                                        row.put("template_container_positions",templateContainers.stream()
                                                                .map(p->List.of(p.getX(),p.getY(),p.getZ())).toList());
                                                        var missingContainerDiagnostics=new ArrayList<Map<String,Object>>();
                                                        for(var containerPos:templateContainers) {
                                                            var state=world.getBlockState(containerPos);
                                                            if(state.isOf(Blocks.CHEST)||state.isOf(Blocks.TRAPPED_CHEST)||state.isOf(Blocks.BARREL))continue;
                                                            var neighbors=new LinkedHashMap<String,String>();
                                                            for(var direction:List.of(net.minecraft.util.math.Direction.DOWN,net.minecraft.util.math.Direction.UP,
                                                                    net.minecraft.util.math.Direction.NORTH,net.minecraft.util.math.Direction.SOUTH,
                                                                    net.minecraft.util.math.Direction.WEST,net.minecraft.util.math.Direction.EAST)) {
                                                                var neighbor=containerPos.offset(direction);
                                                                neighbors.put(direction.getName(),net.minecraft.registry.Registries.BLOCK.getId(
                                                                        world.getBlockState(neighbor).getBlock()).toString());
                                                            }
                                                            var diagnostic=new LinkedHashMap<String,Object>();
                                                            diagnostic.put("position",List.of(containerPos.getX(),containerPos.getY(),containerPos.getZ()));
                                                            diagnostic.put("actual_block",net.minecraft.registry.Registries.BLOCK.getId(state.getBlock()).toString());
                                                            diagnostic.put("neighbors",neighbors);
                                                            var overlappingStarts=new ArrayList<String>();
                                                            var seenStarts=java.util.Collections.newSetFromMap(
                                                                    new java.util.IdentityHashMap<net.minecraft.structure.StructureStart,Boolean>());
                                                            var chunkPos=new net.minecraft.util.math.ChunkPos(containerPos);
                                                            for(int cx=chunkPos.x-2;cx<=chunkPos.x+2;cx++)for(int cz=chunkPos.z-2;cz<=chunkPos.z+2;cz++) {
                                                                var nearby=new net.minecraft.util.math.ChunkPos(cx,cz);
                                                                for(var candidate:world.getStructureAccessor().getStructureStarts(nearby,s->true)) {
                                                                    if(!seenStarts.add(candidate)||!candidate.hasChildren())continue;
                                                                    for(var candidatePiece:candidate.getChildren())if(candidatePiece.getBoundingBox().contains(containerPos)) {
                                                                        var candidateId=world.getRegistryManager().get(RegistryKeys.STRUCTURE).getId(candidate.getStructure());
                                                                        overlappingStarts.add(candidateId+"@"+nearby+":"+candidatePiece.getBoundingBox());
                                                                        break;
                                                                    }
                                                                }
                                                            }
                                                            diagnostic.put("structure_starts_covering_position",overlappingStarts);
                                                            missingContainerDiagnostics.add(diagnostic);
                                                        }
                                                        if(!missingContainerDiagnostics.isEmpty()) {
                                                            row.put("missing_container_diagnostics",missingContainerDiagnostics);
                                                            var actualContainers=new ArrayList<Map<String,Object>>();
                                                            for(var actualPos:BlockPos.iterate(bounds.getMinX(),bounds.getMinY(),bounds.getMinZ(),
                                                                    bounds.getMaxX(),bounds.getMaxY(),bounds.getMaxZ())) {
                                                                var actualState=world.getBlockState(actualPos);
                                                                if(!actualState.isOf(Blocks.CHEST)&&!actualState.isOf(Blocks.TRAPPED_CHEST)&&!actualState.isOf(Blocks.BARREL))continue;
                                                                var actual=new LinkedHashMap<String,Object>();
                                                                actual.put("position",List.of(actualPos.getX(),actualPos.getY(),actualPos.getZ()));
                                                                actual.put("block",net.minecraft.registry.Registries.BLOCK.getId(actualState.getBlock()).toString());
                                                                actualContainers.add(actual);
                                                            }
                                                            row.put("actual_containers_in_bounds",actualContainers);
                                                        }
                                                        row.put("access",StructureAccessAudit.inspect(world,bounds,routeEntrance,swimming,breathingRefuge,templateContainers));
                                                        if (Boolean.getBoolean("aetheria.guideRouteAudit") && routeEntrance != null
                                                                && id.getPath().endsWith("_vault")) {
                                                            var target=com.aetheria.exploration.GuideService.destination(world,pos);
                                                            var cached=com.aetheria.exploration.GuideService.destination(world,pos);
                                                            row.put("guide_route",Map.of(
                                                                "target",target==null?List.of():List.of(target.getX(),target.getY(),target.getZ()),
                                                                "matches_natural_entrance",routeEntrance.equals(target),
                                                                "cached_lookup_stable",target!=null&&target.equals(cached)));
                                                        }
                                                        if (id.getPath().endsWith("_lookout") && !id.getPath().startsWith("ocean_"))
                                                            row.put("tower_block_light", towerBlockLight(world, bounds));
                                                    }
                                                    RECORDS.add(row);
                                                    persist(world.getServer());
                                                    String text = row.toString();
                                                    Aetheria.LOGGER.info("[NaturalStructureQA] {}",text);
                                                    source.sendFeedback(() -> Text.literal(text),false);
                                                    return 1;
                                                }))))));
    }

    private static void persist(net.minecraft.server.MinecraftServer server) {
        try {
            var outputProperty = System.getProperty("aetheria.structureAuditOutput");
            var output = outputProperty == null || outputProperty.isBlank()
                    ? Path.of("../docs/runtime-audit/nether-cavern-sites.json")
                    : Path.of(outputProperty);
            Files.createDirectories(output.toAbsolutePath().getParent());
            var data = Map.of("minecraft","1.21.1","world",server.getSaveProperties().getLevelName(),
                    "method","native locate followed by loading natural start chunks; no forced placement","observations",RECORDS);
            Files.writeString(output,new GsonBuilder().setPrettyPrinting().create().toJson(data));
        } catch (java.io.IOException error) { throw new java.io.UncheckedIOException(error); }
    }

    private static Map<String,Object> towerBlockLight(net.minecraft.server.world.ServerWorld world,
                                                     net.minecraft.util.math.BlockBox bounds) {
        int[] histogram = new int[16];
        var darkPositions = new ArrayList<List<Integer>>();
        var floors = new ArrayList<Map<String,Object>>();
        for (int level : new int[]{1,5,9,13}) {
            int y = bounds.getMinY() + level;
            int count = 0, minimum = 15, maximum = 0, zero = 0;
            for (int x = bounds.getMinX()+1; x < bounds.getMaxX(); x++) {
                for (int z = bounds.getMinZ()+1; z < bounds.getMaxZ(); z++) {
                    var pos = new BlockPos(x,y,z);
                    if (!world.getBlockState(pos).getCollisionShape(world,pos).isEmpty()
                            || !world.getBlockState(pos.up()).getCollisionShape(world,pos.up()).isEmpty()
                            || !world.getBlockState(pos.down()).isSideSolidFullSquare(world,pos.down(),net.minecraft.util.math.Direction.UP)) continue;
                    int light = world.getLightLevel(net.minecraft.world.LightType.BLOCK,pos);
                    histogram[light]++; count++; minimum = Math.min(minimum,light); maximum = Math.max(maximum,light);
                    if (light == 0) {
                        zero++;
                        if (darkPositions.size()<12) darkPositions.add(List.of(x,y,z));
                    }
                }
            }
            floors.add(Map.of("feet_y",y,"sampled_cells",count,"minimum",count==0?-1:minimum,"maximum",count==0?-1:maximum,"zero_light_cells",zero));
        }
        var result = new LinkedHashMap<String,Object>();
        result.put("scope","four floor elevations inside piece bounds; clear feet/head above full supporting face; excludes stairs and does not prove route reachability or all mob spawn rules");
        result.put("source","server BLOCK light only; excludes skylight and client night vision");
        result.put("histogram",histogram);
        result.put("floors",floors);
        result.put("first_zero_light_positions",darkPositions);
        return result;
    }

    private static Set<BlockPos> templateContainerPositions(net.minecraft.server.world.ServerWorld world,
                                                             net.minecraft.structure.StructureStart start) {
        var positions=new HashSet<BlockPos>();
        List<Block> containerBlocks=List.of(Blocks.CHEST,Blocks.TRAPPED_CHEST,Blocks.BARREL);
        for(var child:start.getChildren()) {
            if(!(child instanceof PoolStructurePiece piece))continue;
            var encoded=StructurePoolElement.CODEC.encodeStart(JsonOps.INSTANCE,piece.getPoolElement()).result().orElse(null);
            if(encoded==null||!encoded.isJsonObject()||!encoded.getAsJsonObject().has("location"))continue;
            var templateId=Identifier.tryParse(encoded.getAsJsonObject().get("location").getAsString());
            if(templateId==null)continue;
            var template=world.getStructureTemplateManager().getTemplate(templateId).orElse(null);
            if(template==null)continue;
            int delta=Math.max(0,template.getSize().getY()-piece.getBoundingBox().getBlockCountY());
            var base=piece.getPos().down(delta);
            var settings=new StructurePlacementData().setRotation(piece.getRotation());
            for(var block:containerBlocks)for(var cell:template.getInfosForBlock(base,settings,block))
                positions.add(cell.pos().toImmutable());
        }
        return Set.copyOf(positions);
    }

    private NaturalStructureTestCommands() { }
}
