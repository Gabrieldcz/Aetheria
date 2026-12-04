package com.aetheria.audit;

import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Auditoria somente leitura e limitada de caminhar/pular usando as formas de colisão reais do jogo. */
final class StructureAccessAudit {
    private static final int MAX_NODES = 30_000;
    private static final int[][] DIRECTIONS = {{1,0},{-1,0},{0,1},{0,-1}};
    private static final int[][] SWIM_DIRECTIONS = {{1,0},{-1,0},{0,1},{0,-1},{0,0}};

    static Box actor(BlockPos feet) {
        return new Box(feet.getX()+.2,feet.getY(),feet.getZ()+.2,
                feet.getX()+.8,feet.getY()+1.8,feet.getZ()+.8);
    }

    private static boolean spaceEmpty(ServerWorld world,Box box) {
        int minX=(int)Math.floor(box.minX),minY=(int)Math.floor(box.minY),minZ=(int)Math.floor(box.minZ);
        int maxX=(int)Math.floor(box.maxX-1.0E-7),maxY=(int)Math.floor(box.maxY-1.0E-7),maxZ=(int)Math.floor(box.maxZ-1.0E-7);
        for(int x=minX;x<=maxX;x++)for(int y=minY;y<=maxY;y++)for(int z=minZ;z<=maxZ;z++) {
            var pos=new BlockPos(x,y,z);var state=world.getBlockState(pos);
            if(state.getBlock() instanceof DoorBlock)continue;
            for(var local:state.getCollisionShape(world,pos,ShapeContext.absent()).getBoundingBoxes())
                if(local.offset(pos).intersects(box))return false;
        }
        return true;
    }

    private static boolean safeStand(ServerWorld world, BlockPos feet) {
        var floor = world.getBlockState(feet.down());
        if (!world.getFluidState(feet).isEmpty() || !floor.getFluidState().isEmpty()
                || floor.isOf(Blocks.MAGMA_BLOCK) || floor.isOf(Blocks.CAMPFIRE)
                || floor.isOf(Blocks.SOUL_CAMPFIRE) || world.getBlockState(feet).isOf(Blocks.FIRE)
                || world.getBlockState(feet).isOf(Blocks.SOUL_FIRE)) return false;
        return spaceEmpty(world,actor(feet)) && world.getBlockCollisions(null,
                new Box(feet.getX()+.2,feet.getY()-.51,feet.getZ()+.2,
                        feet.getX()+.8,feet.getY()-.001,feet.getZ()+.8)).iterator().hasNext();
    }

    private static boolean transition(ServerWorld world, BlockPos from, BlockPos to) {
        // Subir antes de um pulo de um bloco, depois atravessar, depois descer. Um teto baixo
        // ou uma parede entre células válidas de resto precisa impedir a conexão.
        int top = Math.max(from.getY(),to.getY());
        var raisedFrom = new BlockPos(from.getX(),top,from.getZ());
        var raisedTo = new BlockPos(to.getX(),top,to.getZ());
        return spaceEmpty(world,actor(from).union(actor(raisedFrom)))
                && spaceEmpty(world,actor(raisedFrom).union(actor(raisedTo)))
                && spaceEmpty(world,actor(raisedTo).union(actor(to)));
    }

    private static boolean safeSwim(ServerWorld world,BlockPos feet) {
        if(!spaceEmpty(world,actor(feet)))return false;
        if(world.getFluidState(feet).isIn(net.minecraft.registry.tag.FluidTags.WATER))return true;
        return world.getBlockState(feet).isAir() && (world.getFluidState(feet.down()).isIn(net.minecraft.registry.tag.FluidTags.WATER)
                || safeStand(world,feet));
    }

    static Map<String,Object> inspect(ServerWorld world, BlockBox structureBounds, BlockPos entrance) {
        return inspect(world,structureBounds,entrance,false);
    }

    static Map<String,Object> inspect(ServerWorld world, BlockBox structureBounds, BlockPos entrance,boolean swimming) {
        return inspect(world,structureBounds,entrance,swimming,null);
    }

    static Map<String,Object> inspect(ServerWorld world, BlockBox structureBounds, BlockPos entrance,boolean swimming,BlockPos breathingRefuge) {
        return inspect(world,structureBounds,entrance,swimming,breathingRefuge,Set.of());
    }

    static Map<String,Object> inspect(ServerWorld world, BlockBox structureBounds, BlockPos entrance,boolean swimming,BlockPos breathingRefuge,Set<BlockPos> templateContainers) {
        var bounds = new BlockBox(structureBounds.getMinX()-2,structureBounds.getMinY(),structureBounds.getMinZ()-2,
                structureBounds.getMaxX()+2,structureBounds.getMaxY()+2,structureBounds.getMaxZ()+2);
        var standCache = new HashMap<BlockPos,Boolean>();
        var reached = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        boolean entrySafe = swimming?safeSwim(world,entrance):safeStand(world,entrance);
        if(entrySafe) { reached.add(entrance);queue.add(entrance); }
        while(!queue.isEmpty() && reached.size()<MAX_NODES) {
            var from = queue.removeFirst();
            for(var direction:swimming?SWIM_DIRECTIONS:DIRECTIONS)for(int dy:new int[]{0,1,-1}) {
                var to=from.add(direction[0],dy,direction[1]);
                if(!bounds.contains(to) || reached.contains(to))continue;
                if(standCache.computeIfAbsent(to,p -> swimming?safeSwim(world,p):safeStand(world,p)) && transition(world,from,to)) {
                    reached.add(to);queue.addLast(to);
                }
            }
        }
        var containers = new ArrayList<Map<String,Object>>();
        for(var pos:templateContainers) {
            boolean present=world.getBlockEntity(pos) instanceof LootableContainerBlockEntity;
            boolean adjacent=present;
            if(adjacent) {
                adjacent=false;
                for(var direction:DIRECTIONS)for(int dy=-1;dy<=1;dy++)
                    if(reached.contains(pos.add(direction[0],dy,direction[1])))adjacent=true;
            }
            boolean lidFree=!(world.getBlockState(pos).getBlock() instanceof ChestBlock)
                    || !world.getBlockState(pos.up()).isSolidBlock(world,pos.up());
            boolean supported=world.getBlockCollisions(null,new Box(pos.getX()+.1,pos.getY()-.51,pos.getZ()+.1,
                    pos.getX()+.9,pos.getY()-.001,pos.getZ()+.9)).iterator().hasNext();
            var row=new LinkedHashMap<String,Object>();
            row.put("position",List.of(pos.getX(),pos.getY(),pos.getZ()));
            row.put("present_in_world",present);
            row.put("world_block",net.minecraft.registry.Registries.BLOCK.getId(world.getBlockState(pos).getBlock()).toString());
            row.put("route_found",adjacent);row.put("walking_route_found",adjacent && !swimming);
            row.put("swimming_route_found",adjacent && swimming);row.put("lid_unblocked",lidFree);row.put("supported",supported);
            row.put("loot_not_opened_or_modified",true);
            containers.add(row);
        }
        var report=new LinkedHashMap<String,Object>();
        report.put("method",swimming?"bounded collision-shape search; swimming and walking at waterline/air refuges; 0.6 x 1.8 player; no flight or terrain edits"
                :"bounded collision-shape search; 0.6 x 1.8 player; one-block jumps; no flight or terrain edits");
        report.put("movement_mode",swimming?"swimming":"walking");
        if(swimming)report.put("breathing_refuge_reachable",breathingRefuge!=null && reached.contains(breathingRefuge)
                && safeStand(world,breathingRefuge) && world.getFluidState(breathingRefuge).isEmpty()
                && world.getFluidState(breathingRefuge.up()).isEmpty());
        report.put("entrance_clear_for_movement",entrySafe);
        report.put("entrance_safe_to_stand",entrySafe && !swimming);
        report.put("reachable_movement_cells",reached.size());
        if(!swimming)report.put("reachable_standing_cells",reached.size());
        report.put("search_limit_reached",!queue.isEmpty());
        report.put("container_scope","lootable blocks declared by the structure template; unrelated containers in terrain-adaptation bounds are excluded");
        report.put("containers",containers);
        report.put("all_containers_accessible",!containers.isEmpty() && containers.stream().allMatch(c ->
                Boolean.TRUE.equals(c.get("present_in_world")) && Boolean.TRUE.equals(c.get("route_found")) && Boolean.TRUE.equals(c.get("lid_unblocked"))
                        && Boolean.TRUE.equals(c.get("supported"))));
        return report;
    }

    private StructureAccessAudit() { }
}
