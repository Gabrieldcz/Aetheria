package com.aetheria.expansion;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.registry.*;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.block.*;
import net.minecraft.structure.*;
import net.minecraft.structure.pool.StructurePoolElement;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.world.chunk.WorldChunk;
import com.mojang.serialization.JsonOps;
import com.aetheria.Aetheria;
import java.util.*;
/** Reparo local explícito: preenche células estruturais vazias, nunca loot, entidades ou células ocupadas. */
public final class StructureRepairs {
    private record NaturalEntrance(BlockPos connector,BlockPos outside,net.minecraft.util.math.Direction outward,boolean doorBased) {}
    private static final Map<ServerWorld,com.aetheria.util.PendingChunkChecks> PENDING_ENTRANCE_CHECKS=new IdentityHashMap<>();
    private static boolean material(Block b){var s=b.getDefaultState();String id=Registries.BLOCK.getId(b).getPath();return b instanceof StairsBlock||b instanceof SlabBlock||b instanceof PillarBlock||s.isIn(BlockTags.LOGS)||s.isIn(BlockTags.PLANKS)||id.equals("glass")||b instanceof StainedGlassBlock||id.matches("(?:mossy_|cracked_|chiseled_)?stone_bricks")||id.matches("(?:smooth_|cut_)?(?:red_)?sandstone")||Set.of("calcite","smooth_stone","polished_blackstone_bricks","deepslate_tiles","runic_marble","moonstone_bricks","astral_tiles","carved_limestone","mossbound_bricks","etched_timber","bronze_grille").contains(id);}
    public static int repair(ServerPlayerEntity player){
        var w=player.getServerWorld();var origin=player.getBlockPos();int repaired=0;var seen=Collections.newSetFromMap(new IdentityHashMap<StructureStart,Boolean>());var materials=Registries.BLOCK.stream().filter(StructureRepairs::material).toList();
        for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++){
            var cp=new ChunkPos(origin.add(dx*16,0,dz*16));if(w.getChunkManager().getWorldChunk(cp.x,cp.z)==null)continue;
            for(var start:w.getStructureAccessor().getStructureStarts(cp,s->true)){
                if(!seen.add(start))continue;
                repaired+=repairNaturalSurfaceEntrance(w,w.getRegistryManager().get(RegistryKeys.STRUCTURE).getId(start.getStructure()),start);
                for(var piece:start.getChildren())if(piece instanceof PoolStructurePiece pool){
                    var json=StructurePoolElement.CODEC.encodeStart(JsonOps.INSTANCE,pool.getPoolElement()).result().orElse(null);if(json==null||!json.isJsonObject()||!json.getAsJsonObject().has("location"))continue;
                    var id=Identifier.tryParse(json.getAsJsonObject().get("location").getAsString());if(id==null||!id.getNamespace().equals("aetheria"))continue;
                    var optional=w.getStructureTemplateManager().getTemplate(id);if(optional.isEmpty())continue;var template=optional.get();int delta=Math.max(0,template.getSize().getY()-piece.getBoundingBox().getBlockCountY());var base=pool.getPos().down(delta);var settings=new StructurePlacementData().setRotation(pool.getRotation());
                    for(var block:materials)for(var cell:template.getInfosForBlock(base,settings,block)){
                        var at=cell.pos();if(at.getSquaredDistance(origin)>48*48||!w.isChunkLoaded(at)||!w.isAir(at)||w.getBlockEntity(at)!=null)continue;
                        w.setBlockState(at,cell.state(),3);if(++repaired>=4096)return repaired;
                    }
                }
            }
        }
        for(long saved:com.aetheria.dungeon.EchoWorldState.get(w).cores){var at=BlockPos.fromLong(saved);if(at.getSquaredDistance(origin)<80*80&&w.isChunkLoaded(at)&&w.getBlockEntity(at) instanceof com.aetheria.dungeon.DungeonCoreBlockEntity core)repaired+=core.clearEntrance();}
        return repaired;
    }
    private static boolean isNaturalSurfaceRegional(Identifier id) {
        return id!=null&&id.getNamespace().equals("aetheria")
                &&(id.getPath().startsWith("forest_")||id.getPath().startsWith("jungle_")
                ||id.getPath().startsWith("frozen_")||id.getPath().startsWith("swamp_")
                ||id.getPath().startsWith("desert_")||id.getPath().startsWith("plains_")
                ||id.getPath().startsWith("mountain_"));
    }
    private static boolean naturalVegetation(BlockState state) {
        return state.isIn(BlockTags.LEAVES)||state.isIn(BlockTags.LOGS)
                ||state.isOf(Blocks.BAMBOO)||state.isOf(Blocks.BAMBOO_SAPLING)
                ||state.isOf(Blocks.SHORT_GRASS)||state.isOf(Blocks.TALL_GRASS)
                ||state.isOf(Blocks.FERN)||state.isOf(Blocks.LARGE_FERN)||state.isOf(Blocks.DEAD_BUSH)
                ||state.isOf(Blocks.SNOW)||state.isOf(Blocks.POWDER_SNOW)
                ||state.isOf(Blocks.VINE)||state.isOf(Blocks.CAVE_VINES)
                ||state.isOf(Blocks.CAVE_VINES_PLANT);
    }
    private static boolean naturalEntranceObstruction(BlockState state) {
        if(naturalVegetation(state))return true;
        String id=Registries.BLOCK.getId(state.getBlock()).getPath();
        return Set.of("grass_block","dirt","coarse_dirt","rooted_dirt","podzol","mycelium",
                "sand","red_sand","gravel","stone","granite","diorite","andesite","deepslate",
                "tuff","calcite","dripstone_block","snow_block","ice","packed_ice","blue_ice").contains(id);
    }
    private static boolean safeNaturalEntrance(ServerWorld world,BlockPos entrance) {
        var feet=world.getBlockState(entrance);
        var floor=world.getBlockState(entrance.down());
        if(!feet.isAir()||!world.getBlockState(entrance.up()).isAir()
                ||!world.getFluidState(entrance).isEmpty()||!floor.getFluidState().isEmpty()
                ||floor.isOf(Blocks.MAGMA_BLOCK)||floor.isOf(Blocks.CAMPFIRE)||floor.isOf(Blocks.SOUL_CAMPFIRE)
                ||feet.isOf(Blocks.FIRE)||feet.isOf(Blocks.SOUL_FIRE))return false;
        var support=new Box(entrance.getX()+.2,entrance.getY()-.51,entrance.getZ()+.2,
                entrance.getX()+.8,entrance.getY()-.001,entrance.getZ()+.8);
        return world.getBlockCollisions(null,support).iterator().hasNext();
    }
    private static int repairNaturalSurfaceEntrance(ServerWorld world,Identifier id,StructureStart start) {
        if(!isNaturalSurfaceRegional(id)||!start.hasChildren()
                ||!(start.getChildren().getFirst() instanceof PoolStructurePiece piece))return 0;
        var entrance=naturalEntrance(world,id,start);
        if(entrance==null)return 0;
        if(world.getChunkManager().getWorldChunk(entrance.getX()>>4,entrance.getZ()>>4)==null)return 0;
        int changed=0;
        boolean swampEntrance=id.getPath().startsWith("swamp_");
        var geometry=naturalEntranceGeometry(world,start);
        if(geometry!=null&&world.getChunkManager().getWorldChunk(geometry.connector().getX()>>4,geometry.connector().getZ()>>4)==null)return 0;
        var clearCells=new LinkedHashSet<BlockPos>();
        clearCells.add(entrance);clearCells.add(entrance.up());
        if(geometry!=null){clearCells.add(geometry.connector());clearCells.add(geometry.connector().up());}
        for(var at:clearCells){
            var state=world.getBlockState(at);
            if(naturalEntranceObstruction(state)||(swampEntrance&&state.isIn(BlockTags.PLANKS))){
                world.setBlockState(at,Blocks.AIR.getDefaultState(),3);changed++;
            }
        }
        if(geometry!=null) {
            var inward=geometry.outward().getOpposite();
            for(int step=1;step<=2;step++)for(int dy=0;dy<=1;dy++) {
                var at=geometry.connector().offset(inward,step).up(dy);
                if(world.getChunkManager().getWorldChunk(at.getX()>>4,at.getZ()>>4)==null)continue;
                if(naturalVegetation(world.getBlockState(at))) {
                    world.setBlockState(at,Blocks.AIR.getDefaultState(),3);changed++;
                }
            }
        }
        var footing=entrance.down();
        var floor=world.getBlockState(footing);
        boolean waterFloor=floor.getFluidState().isIn(net.minecraft.registry.tag.FluidTags.WATER);
        if(floor.isAir()||floor.isOf(Blocks.POWDER_SNOW)||waterFloor){
            var material=id.getPath().startsWith("forest_")?Blocks.MOSSY_STONE_BRICKS
                    :id.getPath().startsWith("frozen_")?Blocks.SNOW_BLOCK
                    :swampEntrance?Blocks.MUD:Blocks.MOSSY_COBBLESTONE;
            world.setBlockState(footing,material.getDefaultState(),3);changed++;
        }
        return changed;
    }
    public static BlockPos naturalEntrance(ServerWorld world,Identifier id,StructureStart start) {
        var geometry=naturalEntranceGeometry(world,start);
        if(geometry!=null)return geometry.outside();
        if(!start.hasChildren()||!(start.getChildren().getFirst() instanceof PoolStructurePiece piece))return null;
        String kind=id.getPath().substring(id.getPath().lastIndexOf('_')+1);
        int x=switch(kind){case "waystation"->7;case "lookout"->5;case "ruin"->9;default->8;};
        boolean vault=kind.equals("vault");
        return piece.getPos().add(StructureTemplate.transformAround(new BlockPos(x,vault?9:1,vault?12:-1),
                BlockMirror.NONE,piece.getRotation(),BlockPos.ORIGIN));
    }
    /** A geometria depende só do início e do seu template; carregamentos de chunks vizinhos pedem o mesmo início repetidas vezes. */
    private static final Map<StructureStart,Optional<NaturalEntrance>> GEOMETRY=Collections.synchronizedMap(new WeakHashMap<>());
    private static List<net.minecraft.block.Block> doorBlocks;
    private static NaturalEntrance naturalEntranceGeometry(ServerWorld world,StructureStart start) {
        var known=GEOMETRY.get(start);if(known!=null)return known.orElse(null);
        var computed=computeEntranceGeometry(world,start);GEOMETRY.put(start,Optional.ofNullable(computed));return computed;
    }
    private static NaturalEntrance computeEntranceGeometry(ServerWorld world,StructureStart start) {
        if(!start.hasChildren()||!(start.getChildren().getFirst() instanceof PoolStructurePiece piece))return null;
        var json=StructurePoolElement.CODEC.encodeStart(JsonOps.INSTANCE,piece.getPoolElement()).result().orElse(null);
        if(json==null||!json.isJsonObject()||!json.getAsJsonObject().has("location"))return null;
        var templateId=Identifier.tryParse(json.getAsJsonObject().get("location").getAsString());
        if(templateId==null)return null;
        var optional=world.getStructureTemplateManager().getTemplate(templateId);
        if(optional.isEmpty())return null;
        var template=optional.get();
        int delta=Math.max(0,template.getSize().getY()-piece.getBoundingBox().getBlockCountY());
        var base=piece.getPos().down(delta);
        var settings=new StructurePlacementData().setRotation(piece.getRotation());
        var connectors=template.getInfosForBlock(base,settings,Blocks.JIGSAW);
        if(connectors.isEmpty())return null;
        var connector=connectors.getFirst();
        var outward=connector.state().get(JigsawBlock.ORIENTATION).getFacing();
        var outside=connector.pos().offset(outward);
        if(doorBlocks==null)doorBlocks=Registries.BLOCK.stream().filter(block->block instanceof DoorBlock).toList();
        var doors=new ArrayList<net.minecraft.structure.StructureTemplate.StructureBlockInfo>();
        for(var block:doorBlocks)doors.addAll(template.getInfosForBlock(base,settings,block));
        var nearestDoor=doors.stream().filter(door->{
                    var doorDelta=door.pos().subtract(connector.pos());
                    int forward=doorDelta.getX()*outward.getOffsetX()+doorDelta.getZ()*outward.getOffsetZ();
                    int lateral=Math.abs(doorDelta.getX()*outward.getOffsetZ()-doorDelta.getZ()*outward.getOffsetX());
                    return forward>=0&&forward<=3&&lateral<=2&&doorDelta.getY()>=0&&doorDelta.getY()<=8;
                })
                .min(Comparator.comparingInt(door->{
                    var doorDelta=door.pos().subtract(connector.pos());
                    return Math.abs(doorDelta.getX())+Math.abs(doorDelta.getZ())+Math.abs(doorDelta.getY())*2;
                })).orElse(null);
        boolean doorBased=nearestDoor!=null;
        if(doorBased)outside=nearestDoor.pos().offset(outward);
        return new NaturalEntrance(connector.pos(),outside,outward,doorBased);
    }
    private static final Identifier NETHER_LOOKOUT=Identifier.of("aetheria","nether_lookout");
    private static void queueLoadedSurfaceEntranceCheck(ServerWorld world,WorldChunk loaded) {
        PENDING_ENTRANCE_CHECKS.computeIfAbsent(world,key->new com.aetheria.util.PendingChunkChecks())
                .enqueue(loaded.getPos().toLong(),world.getTime());
    }
    private static void processPendingSurfaceEntranceChecks(ServerWorld world) {
            var pending=PENDING_ENTRANCE_CHECKS.get(world);
            if(pending==null||pending.isEmpty())return;
            var registry=world.getRegistryManager().get(RegistryKeys.STRUCTURE);
            pending.process(world.getTime(),32,queuedChunk->{
                boolean found=false,complete=true;
                var origin=new ChunkPos(queuedChunk);
                var seen=Collections.newSetFromMap(new IdentityHashMap<StructureStart,Boolean>());
                for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++) {
                    var pos=new ChunkPos(origin.x+dx,origin.z+dz);
                    var loaded=world.getChunkManager().getWorldChunk(pos.x,pos.z);
                    if(loaded==null)continue;
                    // StructureAccessor resolve os chunks de referência e pode carregar
                    // inícios adicionais, reentrando no callback de carregamento de chunk.
                    // Só inspeciona inícios em chunks que já estão carregados.
                    for(var start:loaded.getStructureStarts().values()) {
                        if(!seen.add(start))continue;
                        var id=registry.getId(start.getStructure());
                        boolean netherLookout=world.getRegistryKey().equals(net.minecraft.world.World.NETHER)
                                &&NETHER_LOOKOUT.equals(id);
                        if(!isNaturalSurfaceRegional(id)&&!netherLookout)continue;
                        found=true;
                        if(netherLookout) {
                            if(!start.hasChildren()||!(start.getChildren().getFirst() instanceof PoolStructurePiece tower)) {
                                complete=false;
                                continue;
                            }
                            var clearance=com.aetheria.worldcontent.RegionalTerrainStructure.netherLookoutStairClearance(tower);
                            boolean allChunksLoaded=clearance.stream().allMatch(at->world.getChunkManager().getWorldChunk(at.getX()>>4,at.getZ()>>4)!=null);
                            if(!allChunksLoaded) {
                                complete=false;
                                continue;
                            }
                            int changed=com.aetheria.worldcontent.RegionalTerrainStructure.clearNetherLookoutStairClearance(
                                    world,tower,tower.getBoundingBox(),3);
                            boolean clear=clearance.stream().allMatch(world::isAir);
                            if(!clear)complete=false;
                            if(changed>0||!clear)Aetheria.LOGGER.info("[NetherLookoutRepair] {} at {} cleared={} passable={}",id,tower.getPos(),changed,clear);
                            continue;
                        }
                        var entrance=naturalEntrance(world,id,start);
                        if(entrance==null||world.getChunkManager().getWorldChunk(entrance.getX()>>4,entrance.getZ()>>4)==null) {
                            complete=false;
                            continue;
                        }
                        var geometry=naturalEntranceGeometry(world,start);
                        if(geometry!=null&&world.getChunkManager().getWorldChunk(geometry.connector().getX()>>4,geometry.connector().getZ()>>4)==null) {
                            complete=false;
                            continue;
                        }
                        int changed=repairNaturalSurfaceEntrance(world,id,start);
                        boolean connectorClear=geometry==null||geometry.doorBased()||world.getBlockState(geometry.connector()).isAir()
                                &&world.getBlockState(geometry.connector().up()).isAir();
                        boolean clear=safeNaturalEntrance(world,entrance)&&connectorClear;
                        if(!clear)complete=false;
                        if(changed>0||!clear)Aetheria.LOGGER.info("[StructureEntranceRepair] {} at {} changed={} clear={}",id,entrance,changed,clear);
                    }
                }
                return complete&&found;
            });
            if(pending.isEmpty())PENDING_ENTRANCE_CHECKS.remove(world);
    }
    private static void repairLoadedSurfaceEntrances(ServerWorld world,WorldChunk loaded) {
        // Callbacks de carregamento de chunk podem rodar antes de os inícios de structure recém-gerados ficarem
        // visíveis pelo StructureAccessor. Aqui só a coordenada do chunk vai para a fila;
        // a passagem de fim de tick lê os blocos depois que a geração e o carregamento terminam.
        queueLoadedSurfaceEntranceCheck(world,loaded);
    }
    public static void init(){
        if(!com.aetheria.util.DevelopmentChecks.enabled("aetheria.noEntranceRepairQa")) {
            ServerChunkEvents.CHUNK_LOAD.register(StructureRepairs::repairLoadedSurfaceEntrances);
            ServerTickEvents.END_WORLD_TICK.register(StructureRepairs::processPendingSurfaceEntranceChecks);
        }
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server->PENDING_ENTRANCE_CHECKS.clear());
        CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(CommandManager.literal("aetheria").then(CommandManager.literal("reparar").requires(s->s.hasPermissionLevel(2)).then(CommandManager.literal("estruturas").executes(c->{int n=repair(c.getSource().getPlayerOrThrow());c.getSource().sendFeedback(()->net.minecraft.text.Text.translatable("command.aetheria.repair.structures",n),false);return n;})))));
    }
    private StructureRepairs(){}
}
