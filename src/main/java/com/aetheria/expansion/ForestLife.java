package com.aetheria.expansion;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.*;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.*;
import net.minecraft.world.*;
/** Geração de copas; a reposição da fauna fica centralizada em EcologyPopulation. */
public final class ForestLife {
    public static boolean forest(String id){return id.equals("mata_fechada")||id.equals("bosque_da_serpente")||id.equals("selva_esmeralda")||id.contains("forest")||id.contains("taiga")||id.contains("jungle")||id.contains("swamp")||id.equals("cherry_grove")||id.equals("grove");}
    public static void init(){
        net.fabricmc.fabric.api.biome.v1.BiomeModifications.addFeature(c->forest(c.getBiomeKey().getValue().getPath())&&!c.getBiomeKey().getValue().getNamespace().equals("aetheria"),net.minecraft.world.gen.GenerationStep.Feature.VEGETAL_DECORATION,net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.PLACED_FEATURE,net.minecraft.util.Identifier.of("aetheria","native_canopy")));
        // Pedregulhos, troncos caídos, círculos de fadas, menires e marcos de pedra sobre um baú enterrado, em todo bioma terrestre do overworld.
        net.fabricmc.fabric.api.biome.v1.BiomeModifications.addFeature(net.fabricmc.fabric.api.biome.v1.BiomeSelectors.foundInOverworld().and(c->{String p=c.getBiomeKey().getValue().getPath();return !p.contains("ocean")&&!p.contains("river")&&!p.contains("cave")&&!p.equals("deep_dark");}),net.minecraft.world.gen.GenerationStep.Feature.LOCAL_MODIFICATIONS,net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.PLACED_FEATURE,net.minecraft.util.Identifier.of("aetheria","landscape_detail")));
        // Árvores de todos os tamanhos, de arbustos a gigantes raras com um baú escondido num oco na base.
        net.fabricmc.fabric.api.biome.v1.BiomeModifications.addFeature(c->forest(c.getBiomeKey().getValue().getPath())&&!c.getBiomeKey().getValue().getNamespace().equals("aetheria"),net.minecraft.world.gen.GenerationStep.Feature.VEGETAL_DECORATION,net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.PLACED_FEATURE,net.minecraft.util.Identifier.of("aetheria","wildwood")));
    }
    static{
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(net.minecraft.server.command.CommandManager.literal("aetheria").requires(s->s.hasPermissionLevel(2))
            .then(net.minecraft.server.command.CommandManager.literal("tree").then(net.minecraft.server.command.CommandManager.argument("size",com.mojang.brigadier.arguments.StringArgumentType.word())
                .suggests((c,b)->net.minecraft.command.CommandSource.suggestMatching(java.util.List.of("bush","small","medium","great","giant"),b))
                .executes(c->WildwoodTreeFeature.grow(c.getSource().getWorld(),BlockPos.ofFloored(c.getSource().getPosition()),c.getSource().getWorld().random,com.mojang.brigadier.arguments.StringArgumentType.getString(c,"size"))?1:0)))
            .then(net.minecraft.server.command.CommandManager.literal("goto").then(net.minecraft.server.command.CommandManager.argument("structure",net.minecraft.command.argument.IdentifierArgumentType.identifier()).executes(c->{
                // QA: teleporta para o lado da instância natural mais próxima de uma structure, virado para o centro dela.
                var p=c.getSource().getPlayerOrThrow();var w=c.getSource().getWorld();
                var key=net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.STRUCTURE,net.minecraft.command.argument.IdentifierArgumentType.getIdentifier(c,"structure"));
                var entry=w.getRegistryManager().get(net.minecraft.registry.RegistryKeys.STRUCTURE).getEntry(key);if(entry.isEmpty())return 0;
                var found=w.getChunkManager().getChunkGenerator().locateStructure(w,net.minecraft.registry.entry.RegistryEntryList.of(entry.get()),p.getBlockPos(),64,false);
                if(found==null)return 0;var at=found.getFirst();
                var start=w.getStructureAccessor().getStructureAt(at,entry.get().value());
                var box=start.hasChildren()?start.getBoundingBox():new net.minecraft.util.math.BlockBox(at);
                double cx=(box.getMinX()+box.getMaxX())/2.0,cz=(box.getMinZ()+box.getMaxZ())/2.0;
                p.teleport(w,cx,box.getMaxY()+14,box.getMinZ()-18,java.util.Set.of(),0,35);
                c.getSource().sendFeedback(()->net.minecraft.text.Text.literal("[goto] "+key.getValue()+" box="+box),false);
                com.aetheria.Aetheria.LOGGER.info("[Goto] {} box={}",key.getValue(),box);return 1;})))
            .then(net.minecraft.server.command.CommandManager.literal("lairscan").then(net.minecraft.server.command.CommandManager.argument("structure",net.minecraft.command.argument.IdentifierArgumentType.identifier()).executes(c->{
                // QA: percorre a grade de distribuição aleatória de um structure set e testa o bioma de cada candidato direto na
                // fonte de biomas (sem carregar chunks), depois teleporta para o candidato mais próximo que possa ser gerado.
                var p=c.getSource().getPlayerOrThrow();var w=c.getSource().getWorld();var id=net.minecraft.command.argument.IdentifierArgumentType.getIdentifier(c,"structure");
                var structure=w.getRegistryManager().get(net.minecraft.registry.RegistryKeys.STRUCTURE).get(id);
                var set=w.getRegistryManager().get(net.minecraft.registry.RegistryKeys.STRUCTURE_SET).stream().filter(x->x.structures().stream().anyMatch(se->se.structure().value()==structure)).findFirst().orElse(null);
                if(set==null||structure==null||!(set.placement() instanceof net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement spread))return 0;
                var gen=w.getChunkManager().getChunkGenerator();var noise=w.getChunkManager().getNoiseConfig();long seed=w.getChunkManager().getStructurePlacementCalculator().getStructureSeed();
                int origin=p.getChunkPos().x,originZ=p.getChunkPos().z,valid=0,total=0;net.minecraft.util.math.ChunkPos best=null;double bestD=Double.MAX_VALUE;
                for(int rx=-20;rx<=20;rx++)for(int rz=-20;rz<=20;rz++){
                    var start=spread.getStartChunk(seed,Math.floorDiv(origin,spread.getSpacing())*spread.getSpacing()+rx*spread.getSpacing(),Math.floorDiv(originZ,spread.getSpacing())*spread.getSpacing()+rz*spread.getSpacing());total++;
                    int bx=start.getStartX(),bz=start.getStartZ(),by=gen.getHeightOnGround(bx,bz,net.minecraft.world.Heightmap.Type.WORLD_SURFACE_WG,w,noise);
                    var biome=gen.getBiomeSource().getBiome(net.minecraft.world.biome.source.BiomeCoords.fromBlock(bx),net.minecraft.world.biome.source.BiomeCoords.fromBlock(by),net.minecraft.world.biome.source.BiomeCoords.fromBlock(bz),noise.getMultiNoiseSampler());
                    if(!structure.getValidBiomes().contains(biome))continue;valid++;
                    double dist=p.getPos().squaredDistanceTo(bx,p.getY(),bz);if(dist<bestD){bestD=dist;best=start;}
                }
                com.aetheria.Aetheria.LOGGER.info("[LairScan] {} candidates={} in_biome={} nearest={} dist={}",id,total,valid,best,best==null?-1:Math.round(Math.sqrt(bestD)));
                if(best!=null)p.teleport(w,best.getStartX(),gen.getHeightOnGround(best.getStartX(),best.getStartZ(),net.minecraft.world.Heightmap.Type.WORLD_SURFACE_WG,w,noise)+24,best.getStartZ()-24,java.util.Set.of(),0,40);
                return valid;})))
            .then(net.minecraft.server.command.CommandManager.literal("lairhere").then(net.minecraft.server.command.CommandManager.argument("structure",net.minecraft.command.argument.IdentifierArgumentType.identifier()).executes(c->{
                // QA: lista os inícios de uma structure nos chunks carregados em volta do jogador.
                var p=c.getSource().getPlayerOrThrow();var w=c.getSource().getWorld();var id=net.minecraft.command.argument.IdentifierArgumentType.getIdentifier(c,"structure");
                var structure=w.getRegistryManager().get(net.minecraft.registry.RegistryKeys.STRUCTURE).get(id);if(structure==null)return 0;int found=0;int[] loaded={0};var others=new java.util.ArrayList<String>();
                for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++){var cp=new net.minecraft.util.math.ChunkPos(p.getChunkPos().x+dx,p.getChunkPos().z+dz);
                    if(!w.isChunkLoaded(cp.x,cp.z))continue;loaded[0]++;
                    var starts=w.getChunk(cp.x,cp.z).getStructureStarts();
                    starts.forEach((k,v)->{if(v.hasChildren())others.add(w.getRegistryManager().get(net.minecraft.registry.RegistryKeys.STRUCTURE).getId(k)+"@"+cp);});
                    for(var st:starts.entrySet().stream().filter(en->en.getKey()==structure&&en.getValue().hasChildren()).map(java.util.Map.Entry::getValue).toList()){found++;com.aetheria.Aetheria.LOGGER.info("[LairHere] {} start chunk={} box={}",id,cp,st.getBoundingBox());
                        var b=st.getBoundingBox();p.teleport(w,(b.getMinX()+b.getMaxX())/2.0,b.getMaxY()+16,b.getMinZ()-14,java.util.Set.of(),0,45);}}
                if(found==0)com.aetheria.Aetheria.LOGGER.info("[LairHere] {} none near {} loaded={} other_starts={}",id,p.getBlockPos(),loaded[0],others);
                return found;})))
            .then(net.minecraft.server.command.CommandManager.literal("zoo").executes(c->{
                // QA: toda criatura do catálogo no seu meio; as que nadam na piscina em x 0..80, o resto no campo a oeste dela.
                var w=c.getSource().getWorld();int sw=0,ot=0;
                for(var id:net.minecraft.registry.Registries.ENTITY_TYPE.getIds().stream().filter(i->i.getNamespace().equals("aetheria")).sorted().toList()){
                    var type=net.minecraft.registry.Registries.ENTITY_TYPE.get(id);var spec=com.aetheria.wildlife.CreatureCatalog.spec(type);if(spec==null)continue;
                    var mob=type.create(w);if(mob==null)continue;
                    if(spec.aquatic()){mob.refreshPositionAndAngles(6+(sw%7)*11,-52,6+(sw/7)*11,0,0);sw++;}
                    else{mob.refreshPositionAndAngles(-88+(ot%9)*9,spec.flying()?-50:-60,4+(ot/9)*9,0,0);ot++;}
                    if(mob instanceof net.minecraft.entity.mob.MobEntity m)m.setPersistent();
                    w.spawnEntity(mob);
                }
                com.aetheria.Aetheria.LOGGER.info("[Behavior] zoo swimmers={} others={}",sw,ot);return sw+ot;}))
            .then(net.minecraft.server.command.CommandManager.literal("forest").executes(c->{
                var p=c.getSource().getPlayerOrThrow();var w=c.getSource().getWorld();
                var found=w.locateBiome(b->b.getKey().map(k->forest(k.getValue().getPath())&&!k.getValue().getPath().contains("aetheria")).orElse(false),p.getBlockPos(),3200,32,64);
                if(found==null)return 0;var at=found.getFirst();w.getChunk(at.getX()>>4,at.getZ()>>4);
                int y=w.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,at.getX(),at.getZ());
                p.teleport(w,at.getX()+.5,y,at.getZ()+.5,java.util.Set.of(),p.getYaw(),0);return 1;}))));
    }
    private ForestLife(){}
}
