package com.aetheria.audit;

import com.aetheria.Aetheria;
import com.aetheria.wildlife.AetherCreatureEntity;
import com.aetheria.wildlife.CreatureCatalog;
import com.aetheria.wildlife.EcologyCatalog;
import com.google.gson.GsonBuilder;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Controlled final-placement regression; never counted as natural-spawn evidence. */
public final class EcologySpawnPlacementTest {
    private static boolean ran;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (ran || server.getTicks() < 100) return;
            ran = true;
            run(server);
        });
    }

    private static void run(MinecraftServer server) {
        var rows = new ArrayList<Map<String,Object>>();
        var result = new LinkedHashMap<String,Object>();
        try {
            var world = server.getOverworld();
            fixture(world,0,Blocks.WATER.getDefaultState());
            fixture(world,40,Blocks.LAVA.getDefaultState());
            fixture(world,80,Blocks.AIR.getDefaultState());
            fixture(world,120,Blocks.STONE.getDefaultState());
            for (var profile : EcologyCatalog.PROFILES.values()) {
                if (!profile.medium().equals("water") && !profile.medium().equals("lava") && !profile.amphibious()) continue;
                var entity = CreatureCatalog.TYPES.get(profile.id()).create(world);
                if (entity == null) throw new IllegalStateException("Cannot create " + profile.id());
                boolean lava = profile.medium().equals("lava");
                check(world,entity,profile.id(),lava ? "native_lava" : "native_water",
                        new BlockPos(lava ? 50 : 10,183,10),true,rows);
                check(world,entity,profile.id(),"solid_collision",new BlockPos(130,183,10),false,rows);
                entity.discard();
            }
            for (String id : List.of("bison","seagull")) {
                var entity = CreatureCatalog.TYPES.get(id).create(world);
                if (entity == null) throw new IllegalStateException("Cannot create " + id);
                check(world,entity,id,"dry_land",new BlockPos(90,180,10),true,rows);
                check(world,entity,id,"water_rejected",new BlockPos(10,183,10),false,rows);
                check(world,entity,id,"lava_rejected",new BlockPos(50,183,10),false,rows);
                check(world,entity,id,"solid_collision",new BlockPos(130,183,10),false,rows);
                entity.discard();
            }
            long failed=rows.stream().filter(row->!Boolean.TRUE.equals(row.get("passed"))).count();
            result.put("status",failed==0 ? "PASS" : "FAIL");
            result.put("checks",rows.size());
            result.put("failed",failed);
            result.put("world",server.getSaveProperties().getLevelName());
            result.put("seed",world.getSeed());
        } catch (Exception error) {
            result.put("status","ERROR");
            result.put("error",error.toString());
            Aetheria.LOGGER.error("[EcologyPlacementQA] Regression failed",error);
        }
        result.put("scope","Controlled fixtures test final instance placement and full block collisions; no natural spawn, habitat table, activity or visual approval is claimed.");
        result.put("results",rows);
        try {
            var directory=Path.of(System.getProperty("aetheria.auditOutput","../docs/runtime-audit"));
            Files.createDirectories(directory);
            Files.writeString(directory.resolve("ecology-spawn-placement-regression.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));
        } catch (Exception error) {
            Aetheria.LOGGER.error("[EcologyPlacementQA] Could not write report",error);
        }
        Aetheria.LOGGER.info("[EcologyPlacementQA] result={} checks={} failed={}",result.get("status"),rows.size(),result.get("failed"));
        server.stop(false);
    }

    private static void fixture(ServerWorld world,int startX,BlockState interior) {
        for(int cx=startX>>4;cx<=(startX+20)>>4;cx++)for(int cz=0;cz<=1;cz++)world.getChunk(cx,cz);
        for(var pos:BlockPos.iterate(startX,179,0,startX+20,194,20)) {
            boolean shell=pos.getY()==179 || pos.getX()==startX || pos.getX()==startX+20 || pos.getZ()==0 || pos.getZ()==20;
            world.setBlockState(pos,shell ? Blocks.STONE.getDefaultState() : interior,2);
        }
    }

    private static void check(ServerWorld world,AetherCreatureEntity entity,String species,String scenario,
                              BlockPos pos,boolean expected,List<Map<String,Object>> rows) {
        entity.refreshPositionAndAngles(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        boolean collisionFree=world.isSpaceEmpty(entity);
        boolean instanceAllowed=entity.canSpawn(world);
        boolean actual=collisionFree && instanceAllowed;
        var row=new LinkedHashMap<String,Object>();
        row.put("species",species);row.put("scenario",scenario);
        row.put("full_body_collision_free",collisionFree);row.put("instance_spawn_allowed",instanceAllowed);
        row.put("expected",expected);row.put("actual",actual);row.put("passed",actual==expected);
        rows.add(row);
    }

    private EcologySpawnPlacementTest() { }
}
