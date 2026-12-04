package com.aetheria.expansion;

import com.aetheria.Aetheria;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.registry.*;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.nbt.NbtCompound;

/** Sondas de evidência só para desenvolvimento; nenhum comando de teste é registrado por um loader de produção. */
public final class RealmTestCommands {
    public static void init(){
        CommandRegistrationCallback.EVENT.register((dispatcher,registry,env)->{
            var root=CommandManager.literal("realmqa").requires(s->s.hasPermissionLevel(4));
            root.then(CommandManager.literal("generation").executes(ctx->{
                var w=ctx.getSource().getServer().getOverworld();
                for(String id:java.util.List.of("astral_sanctum","moon_archive","cinder_citadel")){
                    BlockPos origin=id.equals("cinder_citadel")?new BlockPos(-1376,100,1376):BlockPos.ORIGIN;
                    var pos=w.locateStructure(TagKey.of(RegistryKeys.STRUCTURE,Identifier.of("aetheria",id)),origin,8,false);
                    if(pos==null)throw new IllegalStateException("RealmQA: natural structure missing: "+id);
                    var chunk=w.getChunk(pos);boolean valid=false;
                    for(var start:chunk.getStructureStarts().values())if(start.hasChildren()&&Identifier.of("aetheria",id).equals(w.getRegistryManager().get(RegistryKeys.STRUCTURE).getId(start.getStructure()))){valid=true;Aetheria.LOGGER.info("[RealmQA] generationProbe={} pieces={} position={}",id,start.getChildren().size(),pos.toShortString());}
                    if(!valid)throw new IllegalStateException("RealmQA: empty structure "+id);
                }
                return 1;
            }));
            for(String id:java.util.List.of("prism_forest","moonlit_forest","cinder_forest"))root.then(CommandManager.literal(id).executes(ctx->{
                var p=ctx.getSource().getPlayerOrThrow();var w=p.getServerWorld();
                var found=w.locateBiome(b->b.matchesKey(RegistryKey.of(RegistryKeys.BIOME,Identifier.of("aetheria",id))),new BlockPos(0,80,0),12000,32,64);
                if(found==null)throw new IllegalStateException("RealmQA: naturally generated biome absent: "+id);
                var pos=found.getFirst();w.getChunk(pos);pos=w.getTopPosition(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,pos);
                p.teleport(w,pos.getX()+.5,pos.getY()+18,pos.getZ()+.5,180,32);p.getAbilities().flying=true;p.sendAbilitiesUpdate();
                int logs=0;for(var at:BlockPos.iterate(pos.add(-24,-40,-24),pos.add(24,30,24)))if(w.isChunkLoaded(at)&&RealmNature.BLOCKS.values().contains(w.getBlockState(at).getBlock()))logs++;
                if(logs==0)throw new IllegalStateException("RealmQA: biome generated without custom woodland");
                Aetheria.LOGGER.info("[RealmQA] naturalBiome={} position={} woodlandBlocks={}",id,pos.toShortString(),logs);return 1;
            }));
            for(String id:java.util.List.of("astral_sanctum","moon_archive","cinder_citadel"))root.then(CommandManager.literal(id).executes(ctx->{
                var p=ctx.getSource().getPlayerOrThrow();var w=p.getServerWorld();
                var at=w.locateStructure(TagKey.of(RegistryKeys.STRUCTURE,Identifier.of("aetheria",id)),BlockPos.ORIGIN,8,false);
                if(at==null)throw new IllegalStateException("RealmQA: natural structure missing: "+id);
                w.getChunk(at);for(var start:w.getChunk(at).getStructureStarts().values())if(w.getRegistryManager().get(RegistryKeys.STRUCTURE).getId(start.getStructure()).equals(Identifier.of("aetheria",id))&&start.hasChildren()){
                    var box=start.getBoundingBox();var c=box.getCenter();p.teleport(w,c.getX()+42,box.getMinY()+34,c.getZ()-40,45,28);p.getAbilities().flying=true;p.sendAbilitiesUpdate();
                    Aetheria.LOGGER.info("[RealmQA] naturalStructure={} bounds={}",id,box);return 1;
                }throw new IllegalStateException("RealmQA: natural structure start unavailable");
            }));
            root.then(CommandManager.literal("assertbosses").executes(ctx->{
                var p=ctx.getSource().getPlayerOrThrow();var list=p.getServerWorld().getEntitiesByClass(RealmBossEntity.class,new Box(-10,90,-10,210,160,80),e->e.isAlive());
                if(list.size()!=2)throw new IllegalStateException("RealmQA: expected two persistent test bosses: "+list.size());
                for(var b:list){var n=new NbtCompound();b.writeCustomDataToNbt(n);if(!n.contains("RealmHome")||b.casts()<2||b.phase()!=3)throw new IllegalStateException("RealmQA: encounter did not complete all phases/spell types: "+b.casts());b.readCustomDataFromNbt(n);Aetheria.LOGGER.info("[RealmQA] boss={} casts={} phase={} persistence=PASS",b.getType(),b.casts(),b.phase());}
                return 1;
            }));
            dispatcher.register(root);
        });
    }
    private RealmTestCommands(){}
}
