package com.aetheria.audit;

import com.google.gson.GsonBuilder;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.argument.BlockPosArgumentType;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.util.math.ChunkPos;
import java.nio.file.*;
import java.util.*;

/** QA-only direct invocation of the real start generator. Does not place blocks. */
final class StructureCandidateAudit {
    static void init() {
        CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(CommandManager.literal("structurechunkqa")
            .requires(s->s.hasPermissionLevel(2)).then(CommandManager.argument("pos",BlockPosArgumentType.blockPos()).executes(c->{
                var w=c.getSource().getWorld();var p=BlockPosArgumentType.getBlockPos(c,"pos");var chunk=new ChunkPos(p);
                boolean loaded=w.getChunkManager().isChunkLoaded(chunk.x,chunk.z);
                long begin=System.nanoTime();w.getChunk(chunk.x,chunk.z);
                double ms=(System.nanoTime()-begin)/1_000_000.0;
                var report=Map.of("seed",w.getSeed(),"chunk",List.of(chunk.x,chunk.z),"loaded_before",loaded,
                        "full_chunk_request_ms",ms,"scope","synchronous FULL chunk request; caller must independently prove no prior chunk file",
                        "control_without_water_rule",com.aetheria.util.DevelopmentChecks.enabled("aetheria.waterSiteControl"));
                var output=Path.of(System.getProperty("aetheria.auditOutput","docs/runtime-audit")).resolve("chunks");
                try {Files.createDirectories(output);Files.writeString(output.resolve(chunk.x+"-"+chunk.z+".json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));}
                catch(java.io.IOException ex){throw new java.io.UncheckedIOException(ex);}return 1;
            }))));
        CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(CommandManager.literal("structurecolumnqa")
            .requires(s->s.hasPermissionLevel(2)).then(CommandManager.argument("pos",BlockPosArgumentType.blockPos()).executes(c->{
                var w=c.getSource().getWorld();var p=BlockPosArgumentType.getBlockPos(c,"pos");
                var col=w.getChunkManager().getChunkGenerator().getColumnSample(p.getX(),p.getZ(),w,w.getChunkManager().getNoiseConfig());
                var rows=new ArrayList<Map<String,Object>>();
                for(int y=p.getY()-10;y<=p.getY()+20;y++)rows.add(Map.of("y",y,"natural",col.getState(y).toString(),
                        "placed",w.getBlockState(new net.minecraft.util.math.BlockPos(p.getX(),y,p.getZ())).toString()));
                var path=Path.of(System.getProperty("aetheria.auditOutput","docs/runtime-audit")).resolve("column-"+p.getX()+"-"+p.getZ()+".json");
                try {Files.writeString(path,new GsonBuilder().setPrettyPrinting().create().toJson(rows));}
                catch(java.io.IOException ex){throw new java.io.UncheckedIOException(ex);}return 1;
            }))));
        CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(CommandManager.literal("structurecandidateqa")
            .requires(s->s.hasPermissionLevel(2))
            .then(CommandManager.argument("id",IdentifierArgumentType.identifier())
            .then(CommandManager.argument("pos",BlockPosArgumentType.blockPos()).executes(c->{
                var w=c.getSource().getWorld();var id=IdentifierArgumentType.getIdentifier(c,"id");
                var p=BlockPosArgumentType.getBlockPos(c,"pos");var chunk=new ChunkPos(p);
                var structure=w.getRegistryManager().get(RegistryKeys.STRUCTURE).get(id);
                var generator=w.getChunkManager().getChunkGenerator();
                var times=new ArrayList<Double>();boolean accepted=false;
                for(int repeat=0;repeat<3;repeat++) {
                    long begin=System.nanoTime();
                    var start=structure.createStructureStart(w.getRegistryManager(),generator,generator.getBiomeSource(),
                            w.getChunkManager().getNoiseConfig(),w.getStructureTemplateManager(),w.getSeed(),chunk,0,w,
                            structure.getValidBiomes()::contains);
                    double elapsed=(System.nanoTime()-begin)/1_000_000.0;
                    if(repeat>0)times.add(elapsed);accepted=start.hasChildren();
                }
                var report=new LinkedHashMap<String,Object>();report.put("seed",w.getSeed());report.put("structure",id.toString());
                report.put("chunk",List.of(chunk.x,chunk.z));report.put("accepted",accepted);report.put("warm_start_generation_ms",times);
                report.put("scope","real createStructureStart including biome and site selection, warm-up omitted; not full chunk generation or actual weighted structure-set frequency");
                var output=Path.of(System.getProperty("aetheria.auditOutput","docs/runtime-audit")).resolve("candidates");
                try {Files.createDirectories(output);Files.writeString(output.resolve(id.getPath()+"-"+chunk.x+"-"+chunk.z+".json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));}
                catch(java.io.IOException ex){throw new java.io.UncheckedIOException(ex);}
                return accepted?1:0;
            })))));
    }
}
