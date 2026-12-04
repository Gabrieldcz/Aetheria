package com.aetheria.audit;

import com.aetheria.Aetheria;
import com.google.gson.GsonBuilder;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.block.*;
import net.minecraft.command.argument.BlockPosArgumentType;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.registry.*;
import net.minecraft.server.command.CommandManager;
import net.minecraft.structure.*;
import net.minecraft.structure.pool.StructurePoolElement;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import java.nio.file.*;
import java.util.*;

/** Medições somente leitura de starts reais. Registrado só pelo QA isolado de desenvolvimento. */
public final class StructureDefectAudit {
    private static List<Integer> xyz(BlockPos p) { return List.of(p.getX(),p.getY(),p.getZ()); }
    public static void init() {
        StructureCandidateAudit.init();
        CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(CommandManager.literal("structuredefectqa")
            .requires(s->s.hasPermissionLevel(2))
            .then(CommandManager.argument("id",IdentifierArgumentType.identifier())
            .then(CommandManager.argument("pos",BlockPosArgumentType.blockPos()).executes(c->{
                long auditStarted=System.nanoTime();
                var w=c.getSource().getWorld();
                var id=IdentifierArgumentType.getIdentifier(c,"id");
                var p=BlockPosArgumentType.getBlockPos(c,"pos");
                var structure=w.getRegistryManager().get(RegistryKeys.STRUCTURE).get(id);
                var start=w.getChunk(p.getX()>>4,p.getZ()>>4).getStructureStarts().get(structure);
                if(start==null||!start.hasChildren())throw new IllegalArgumentException("No natural start: "+id+" "+p);
                var rows=new ArrayList<Map<String,Object>>();
                for(var child:start.getChildren()) {
                    if(!(child instanceof PoolStructurePiece piece))continue;
                    var encoded=StructurePoolElement.CODEC.encodeStart(JsonOps.INSTANCE,piece.getPoolElement()).result().orElseThrow();
                    if(!encoded.isJsonObject()||!encoded.getAsJsonObject().has("location"))continue;
                    var tid=Identifier.of(encoded.getAsJsonObject().get("location").getAsString());
                    if(!tid.getNamespace().equals("aetheria"))continue;
                    var t=w.getStructureTemplateManager().getTemplate(tid).orElseThrow();
                    var base=piece.getPos().down(Math.max(0,t.getSize().getY()-piece.getBoundingBox().getBlockCountY()));
                    var settings=new StructurePlacementData().setRotation(piece.getRotation());
                    var b=piece.getBoundingBox();
                    for(int x=b.getMinX()>>4;x<=b.getMaxX()>>4;x++)for(int z=b.getMinZ()>>4;z<=b.getMaxZ()>>4;z++)w.getChunk(x,z);
                    var row=new LinkedHashMap<String,Object>();
                    row.put("template",tid.toString());row.put("base",xyz(base));row.put("rotation",piece.getRotation().name());
                    row.put("projection",encoded);row.put("bounds",List.of(b.getMinX(),b.getMinY(),b.getMinZ(),b.getMaxX(),b.getMaxY(),b.getMaxZ()));
                    var templateNbt=t.writeNbt(new net.minecraft.nbt.NbtCompound());
                    var fluidAccess=new ArrayList<Map<String,Object>>();
                    var palette=templateNbt.getList("palette",10);
                    for(var value:templateNbt.getList("blocks",10)) {
                        var cell=(net.minecraft.nbt.NbtCompound)value;
                        String name=palette.getCompound(cell.getInt("state")).getString("Name");
                        if(!name.endsWith("_stairs")&&!name.endsWith("_door")&&!name.equals("minecraft:jigsaw"))continue;
                        var coords=cell.getList("pos",3);
                        var at=base.add(StructureTemplate.transformAround(new BlockPos(coords.getInt(0),coords.getInt(1),coords.getInt(2)),
                                net.minecraft.util.BlockMirror.NONE,piece.getRotation(),BlockPos.ORIGIN));
                        fluidAccess.add(Map.of("expected",name,"pos",xyz(at),"fluid_at_cell",!w.getFluidState(at).isEmpty(),
                                "fluid_at_feet",!w.getFluidState(at.up()).isEmpty(),"fluid_at_head",!w.getFluidState(at.up(2)).isEmpty()));
                    }
                    row.put("fluid_access_cells",fluidAccess);
                    var entries=new ArrayList<Map<String,Object>>();
                    for(var joint:t.getInfosForBlock(base,settings,Blocks.JIGSAW)) {
                        var outside=joint.pos().offset(joint.state().get(JigsawBlock.ORIENTATION).getFacing());
                        w.getChunk(outside.getX()>>4,outside.getZ()>>4);
                        entries.add(Map.of("outside",xyz(outside),"feet_state",w.getBlockState(outside).toString(),
                                "head_state",w.getBlockState(outside.up()).toString(),
                                "clear",w.getBlockState(outside).getCollisionShape(w,outside).isEmpty()
                                        &&w.getBlockState(outside.up()).getCollisionShape(w,outside.up()).isEmpty(),
                                "dry",w.getFluidState(outside).isEmpty()&&w.getFluidState(outside.up()).isEmpty()));
                    }
                    row.put("entry_approach",entries);
                    var expectedBosses=new ArrayList<String>();
                    for(var value:templateNbt.getList("entities",10)) {
                        var ent=(net.minecraft.nbt.NbtCompound)value;
                        String entityId=ent.getCompound("nbt").getString("id");
                        if(entityId.equals("aetheria:astral_sentinel")||entityId.equals("aetheria:cinder_archon"))expectedBosses.add(entityId);
                    }
                    var bosses=new ArrayList<Map<String,Object>>();
                    for(var entity:w.getEntitiesByClass(com.aetheria.expansion.RealmBossEntity.class,
                            new Box(b.getMinX(),b.getMinY(),b.getMinZ(),b.getMaxX()+1,b.getMaxY()+1,b.getMaxZ()+1).expand(32),entity->true)) {
                        var nbt=new net.minecraft.nbt.NbtCompound();entity.writeNbt(nbt);
                        bosses.add(Map.of("id",Registries.ENTITY_TYPE.getId(entity.getType()).toString(),"uuid",entity.getUuidAsString(),
                                "pos",xyz(entity.getBlockPos()),"alive",entity.isAlive(),"health",entity.getHealth(),
                                "persistent",entity.isPersistent(),"age",entity.age,"tags",entity.getCommandTags(),"nbt",nbt.toString()));
                    }
                    row.put("expected_template_bosses",expectedBosses);row.put("observed_bosses",bosses);
                    var doors=new ArrayList<Map<String,Object>>();
                    for(var block:Registries.BLOCK)if(block instanceof DoorBlock)for(var door:t.getInfosForBlock(base,settings,block)) {
                        if(door.state().get(DoorBlock.HALF)!=net.minecraft.block.enums.DoubleBlockHalf.LOWER)continue;
                        var facing=door.state().get(DoorBlock.FACING);var side=facing.rotateYClockwise();
                        var frame=new ArrayList<Map<String,Object>>();
                        for(int lateral=-1;lateral<=1;lateral++)for(int dy=0;dy<=2;dy++) {
                            if(lateral==0&&dy<2)continue;
                            var at=door.pos().offset(side,lateral).up(dy);var s=w.getBlockState(at);
                            frame.add(Map.of("pos",xyz(at),"state",s.toString(),"solid",s.isSolidBlock(w,at)));
                        }
                        doors.add(Map.of("pos",xyz(door.pos()),"frame",frame));
                    }
                    row.put("doors",doors);
                    if(tid.getPath().contains("plaza_")) {
                        var basin=new ArrayList<Map<String,Object>>();
                        for(int x=13;x<=21;x++)for(int z=13;z<=21;z++)if(Math.hypot(x-17,z-17)<4.8) {
                            var at=base.add(StructureTemplate.transformAround(new BlockPos(x,1,z),net.minecraft.util.BlockMirror.NONE,piece.getRotation(),BlockPos.ORIGIN));
                            var s=w.getBlockState(at);basin.add(Map.of("pos",xyz(at),"state",s.toString(),"solid",s.isSolidBlock(w,at)));
                        }
                        row.put("basin_base",basin);
                    }
                    var wet=new ArrayList<List<Integer>>();int obstructed=0,airCells=0;
                    for(var air:t.getInfosForBlock(base,settings,Blocks.AIR)) {
                        airCells++;if(!w.getFluidState(air.pos()).isEmpty())wet.add(xyz(air.pos()));
                        if(!w.getBlockState(air.pos()).isAir())obstructed++;
                    }
                    row.put("template_air_cells",airCells);row.put("occupied_air_cells",obstructed);row.put("fluid_in_template_air",wet);
                    var heights=new ArrayList<Integer>();
                    for(int x=b.getMinX();x<=b.getMaxX();x+=4)for(int z=b.getMinZ();z<=b.getMaxZ();z+=4)
                        heights.add(w.getChunkManager().getChunkGenerator().getHeight(x,z,net.minecraft.world.Heightmap.Type.OCEAN_FLOOR_WG,w,w.getChunkManager().getNoiseConfig()));
                    row.put("natural_ground_heights",heights);
                    var waterContext=new ArrayList<Map<String,Object>>();
                    for(int x:new int[]{b.getMinX(),b.getMaxX()})for(int z:new int[]{b.getMinZ(),b.getMaxZ()}) {
                        var column=w.getChunkManager().getChunkGenerator().getColumnSample(x,z,w,w.getChunkManager().getNoiseConfig());
                        var fluids=new ArrayList<Integer>();
                        for(int y=b.getMinY()-2;y<=b.getMaxY()+2;y++)if(!column.getState(y).getFluidState().isEmpty())fluids.add(y);
                        var at=new BlockPos(x,b.getMinY(),z);
                        waterContext.add(Map.of("xz",List.of(x,z),"natural_fluid_y",fluids,
                                "biome",w.getBiome(at).getKey().orElseThrow().getValue().toString()));
                    }
                    row.put("natural_corner_water_context",waterContext);
                    int above=0,total=0;
                    // O terreno de referência vem da densidade do gerador, nunca do
                    // heightmap já modificado pela estrutura colocada.
                    for(int h:heights)for(int y=b.getMinY();y<=b.getMaxY();y++) {
                        total++;if(y>=h)above++;
                    }
                    row.put("sampled_bbox_above_natural_terrain_fraction",total==0?0.0:(double)above/total);
                    row.put("exposure_metric_scope","bounding-box volume over sampled natural columns; not architectural-block percentage");
                    rows.add(row);
                }
                var report=new LinkedHashMap<String,Object>();report.put("seed",w.getSeed());report.put("structure",id.toString());report.put("start",xyz(p));report.put("dimension",w.getRegistryKey().getValue().toString());report.put("pieces",rows);
                report.put("audit_elapsed_ms",(System.nanoTime()-auditStarted)/1_000_000.0);
                report.put("timing_scope","audit plus requested chunk loads; not isolated structure generation time");
                var output=Path.of(System.getProperty("aetheria.auditOutput","docs/runtime-audit"));
                try {Files.createDirectories(output);Files.writeString(output.resolve(id.getPath()+"-"+(p.getX()>>4)+"-"+(p.getZ()>>4)+".json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));}
                catch(java.io.IOException ex){throw new java.io.UncheckedIOException(ex);}
                Aetheria.LOGGER.info("[StructureDefectQA] seed={} id={} start={} pieces={}",w.getSeed(),id,p,rows.size());
                return rows.size();
            })))));
    }
}
