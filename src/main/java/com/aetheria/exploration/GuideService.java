package com.aetheria.exploration;

import com.aetheria.dungeon.EchoWorldState;
import com.aetheria.entity.*;
import com.aetheria.network.GuideDialoguePayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LodestoneTrackerComponent;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.*;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.world.gen.structure.Structure;
import java.util.Optional;

public final class GuideService {
    public static final TagKey<Structure> DUNGEONS = TagKey.of(RegistryKeys.STRUCTURE, Identifier.of("aetheria", "echo_dungeons"));
    public static void init() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents.CHUNK_LOAD.register((world,chunk) -> {
            for(var structure:chunk.getStructureStarts().values()) {
                if(!structure.hasChildren())continue;
                var registry=world.getRegistryManager().get(RegistryKeys.STRUCTURE);
                if(registry.getEntry(structure.getStructure()).isIn(StructureTags.VILLAGE)) {
                    var state=EchoWorldState.get(world);long key=structure.getBoundingBox().getCenter().asLong();
                    if(!state.guides.containsKey(key))state.pendingGuides.put(key,chunk.getPos().getCenterAtY(0));
                }
            }
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
            if(server.getTicks()%20!=0)return;
            for(ServerWorld world:server.getWorlds()) {
                var state=EchoWorldState.get(world);var iterator=state.pendingGuides.entrySet().iterator();int budget=4;
                while(iterator.hasNext() && budget-->0) {
                    var pending=iterator.next();
                    if(state.guides.containsKey(pending.getKey())) {iterator.remove();continue;}
                    if(!world.isChunkLoaded(pending.getValue()))continue;
                    BlockPos top=world.getTopPosition(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,pending.getValue());
                    if(world.getBlockState(top.down()).isLiquid())continue;
                    if(spawnGuide(world,top,pending.getKey()))iterator.remove();
                }
            }
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof VillagerEntity villager && !(entity instanceof EchoGuideEntity))
                world.getServer().execute(() -> populate(world, villager));
        });
    }
    private static void populate(ServerWorld world, VillagerEntity villager) {
        if (villager.isRemoved()) return;
        var start = world.getStructureAccessor().getStructureContaining(villager.getBlockPos(), StructureTags.VILLAGE);
        if (!start.hasChildren()) return;
        BlockPos center = start.getBoundingBox().getCenter();
        EchoWorldState state = EchoWorldState.get(world);
        if (state.guides.containsKey(center.asLong())) return;
        BlockPos spawn = null;
        for (int dx = -3; dx <= 3 && spawn == null; dx++) for (int dz = -3; dz <= 3; dz++) {
            BlockPos p = villager.getBlockPos().add(dx, 0, dz);
            if (world.getBlockState(p).isAir() && world.getBlockState(p.up()).isAir() && world.getBlockState(p.down()).isSolidBlock(world, p.down())) { spawn = p; break; }
        }
        if (spawn == null) return;
        spawnGuide(world,spawn,center.asLong());
    }
    private static boolean spawnGuide(ServerWorld world,BlockPos spawn,long villageKey) {
        EchoWorldState state=EchoWorldState.get(world);
        if(state.guides.containsKey(villageKey))return true;
        EchoGuideEntity guide = ModEntities.ECHO_GUIDE.create(world);
        if (guide == null) return false;
        guide.refreshPositionAndAngles(spawn.getX()+.5, spawn.getY(), spawn.getZ()+.5, 0, 0);
        guide.setPositionTarget(spawn, 24);
        if (world.spawnEntity(guide)) { state.guides.put(villageKey, guide.getUuid()); state.markDirty();return true; }
        return false;
    }
    public static BlockPos destination(ServerWorld world, BlockPos origin) {
        EchoWorldState state = EchoWorldState.get(world);
        // Versiona a chave da rota: rotas antigas em cache apontavam para a superfície acima
        // cofres enterrados. Mantém os dados salvos intactos enquanto resolve as rotas corrigidas.
        long key = new ChunkPos(origin).toLong() ^ 0x41455448524F5554L;
        if (state.destinations.containsKey(key)) {
            BlockPos cached=BlockPos.fromLong(state.destinations.get(key));
            if(cached.getY()!=0)return cached;
        }
        BlockPos target = world.locateStructure(DUNGEONS, origin, 64, false);
        if(target!=null) target=entrance(world,target);
        if (target != null) { state.destinations.put(key, target.asLong()); state.markDirty(); }
        return target;
    }
    private static BlockPos entrance(ServerWorld world,BlockPos start) {
        var chunk=world.getChunk(start);
        for(var structure:chunk.getStructureStarts().values()) {
            if(!structure.hasChildren())continue;
            var registry=world.getRegistryManager().get(RegistryKeys.STRUCTURE);
            if(!registry.getEntry(structure.getStructure()).isIn(DUNGEONS))continue;
            for(var piece:structure.getChildren()) if(piece instanceof net.minecraft.structure.PoolStructurePiece pool) {
                var id=world.getRegistryManager().get(RegistryKeys.STRUCTURE).getId(structure.getStructure());
                if(structure.getStructure() instanceof com.aetheria.worldcontent.RegionalTerrainStructure regional)
                    return regional.entranceOutside(pool);
                if(structure.getStructure() instanceof com.aetheria.ocean.SubmergedRegionalStructure ocean)
                    return ocean.entranceOutside(pool);
                if(Identifier.of("aetheria","raizfundia").equals(id)) {
                    BlockPos offset=net.minecraft.structure.StructureTemplate.transformAround(new BlockPos(39,19,0),
                            net.minecraft.util.BlockMirror.NONE,pool.getRotation(),BlockPos.ORIGIN);
                    return pool.getPos().add(offset);
                }
                var entry=com.aetheria.expansion.StructureRepairs.naturalEntrance(world,id,structure);
                if(entry!=null)return entry;
            }
        }
        return world.getTopPosition(net.minecraft.world.Heightmap.Type.WORLD_SURFACE,start);
    }
    public static void talk(ServerPlayerEntity player, EchoGuideEntity guide) {
        ServerWorld world = player.getServerWorld();
        BlockPos target = destination(world, guide.getBlockPos());
        if (target == null) { player.sendMessage(Text.translatable("guide.aetheria.not_found"), false); return; }
        if (!giveCompass(player, target)) return;
        int distance = (int) Math.sqrt(player.getBlockPos().getSquaredDistance(target));
        player.sendMessage(Text.translatable("guide.aetheria.coordinates", target.getX(), target.getY(), target.getZ()), false);
        world.playSound(null, guide.getBlockPos(), SoundEvents.ENTITY_VILLAGER_YES, SoundCategory.NEUTRAL, 1, .9F);
        ServerPlayNetworking.send(player, new GuideDialoguePayload(target, world.getRegistryKey().getValue().toString(), distance));
    }
    public static boolean giveCompass(ServerPlayerEntity player, BlockPos target) {
        Text name = Text.translatable("item.aetheria.echo_compass");
        ItemStack compass = null;
        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack candidate = player.getInventory().getStack(i);
            if (candidate.isOf(Items.COMPASS) && name.equals(candidate.get(DataComponentTypes.CUSTOM_NAME))) { compass = candidate; break; }
        }
        boolean existing=compass!=null;
        if (!existing) compass = new ItemStack(Items.COMPASS);
        compass.set(DataComponentTypes.CUSTOM_NAME, name);
        compass.set(DataComponentTypes.LODESTONE_TRACKER, new LodestoneTrackerComponent(Optional.of(GlobalPos.create(player.getWorld().getRegistryKey(), target)), false));
        if (!existing && (player.getInventory().getEmptySlot() < 0 || !player.getInventory().insertStack(compass))) {
            player.sendMessage(Text.translatable("guide.aetheria.inventory_full"), false);
            return false;
        }
        player.getInventory().markDirty();
        player.playerScreenHandler.sendContentUpdates();
        return true;
    }
    private GuideService() { }
}
