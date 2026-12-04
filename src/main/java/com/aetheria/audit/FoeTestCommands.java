package com.aetheria.audit;

import com.aetheria.Aetheria;
import com.aetheria.dungeon.DungeonCoreBlockEntity;
import com.aetheria.dungeon.EchoWorldState;
import com.aetheria.entity.RootWardenEntity;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.*;

/** Só desenvolvimento: a arena do Guardião das Raízes aberta direto para o QA bigfoes- (o Leviatã usa /oceanqa seals). */
public final class FoeTestCommands {
    private static DungeonCoreBlockEntity core(ServerPlayerEntity p){
        var w=p.getServerWorld();DungeonCoreBlockEntity best=null;double d=Double.MAX_VALUE;
        var c=p.getChunkPos();
        for(int x=c.x-8;x<=c.x+8;x++)for(int z=c.z-8;z<=c.z+8;z++){var chunk=w.getChunkManager().getWorldChunk(x,z);if(chunk==null)continue;
            for(var be:chunk.getBlockEntities().values())if(be instanceof DungeonCoreBlockEntity k&&k.getPos().getSquaredDistance(p.getPos())<d){best=k;d=k.getPos().getSquaredDistance(p.getPos());}}
        return best;
    }
    public static void init(){CommandRegistrationCallback.EVENT.register((d,r,e)->{
        var root=CommandManager.literal("foeqa").requires(s->s.hasPermissionLevel(4));
        // As duas provas da masmorra contadas como feitas, depois a porta do chefe: o guardião desperta na sua arena.
        root.then(CommandManager.literal("warden").executes(c->{var p=c.getSource().getPlayerOrThrow();var k=core(p);
            if(k==null){Aetheria.LOGGER.error("[FoeQA] FAIL no dungeon core near the player");return 0;}
            var saved=EchoWorldState.get(p.getServerWorld());saved.grant(k.getPos(),p.getUuid(),"puzzle");saved.grant(k.getPos(),p.getUuid(),"waves");
            boolean ok=k.openBoss(p)&&k.boss().isPresent();
            if(ok)Aetheria.LOGGER.info("[FoeQA] PASS the Root Warden wakes in its arena (core {})",k.getPos());else Aetheria.LOGGER.error("[FoeQA] FAIL the Root Warden did not wake");
            return ok?1:0;}));
        // As três âncoras atingidas: o escudo do guardião cai (de novo a cada mudança de fase).
        root.then(CommandManager.literal("anchors").executes(c->{var k=core(c.getSource().getPlayerOrThrow());if(k==null)return 0;
            var b=k.boss();if(b.isEmpty()||!b.get().shielded())return 0;b.get().breakShield();return 1;}));
        root.then(CommandManager.literal("status").executes(c->{var p=c.getSource().getPlayerOrThrow();
            for(var b:p.getServerWorld().getEntitiesByClass(RootWardenEntity.class,p.getBoundingBox().expand(60),v->true))
                Aetheria.LOGGER.info("[FoeQA] warden alive={} health={}/{} phase={} shielded={}",b.isAlive(),Math.round(b.getHealth()),Math.round(b.getMaxHealth()),b.phase(),b.shielded());
            for(var b:p.getServerWorld().getEntitiesByClass(com.aetheria.ocean.LeviathanEntity.class,p.getBoundingBox().expand(60),v->true))
                Aetheria.LOGGER.info("[FoeQA] leviathan alive={} health={}/{} phase={} casts={} air={}",b.isAlive(),Math.round(b.getHealth()),Math.round(b.getMaxHealth()),b.phase(),b.casts(),b.getAir());
            return 1;}));
        // Nenhuma Cripta Esquecida começa sob uma cidade: a mais próxima do centro de cada cidade construída fica além das muralhas.
        root.then(CommandManager.literal("crypts").executes(c->{var w=c.getSource().getServer().getOverworld();int bad=0,checked=0;
            var key=net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.STRUCTURE,net.minecraft.util.Identifier.of("aetheria","cripta_esquecida"));
            var entry=w.getRegistryManager().get(net.minecraft.registry.RegistryKeys.STRUCTURE).getEntry(key).orElse(null);if(entry==null){Aetheria.LOGGER.error("[FoeQA] FAIL crypt structure missing");return 0;}
            for(var city:com.aetheria.city.CityWorldState.get(w).cities.values()){if(!city.built())continue;checked++;
                var found=w.getChunkManager().getChunkGenerator().locateStructure(w,net.minecraft.registry.entry.RegistryEntryList.of(entry),new BlockPos(city.x(),city.y(),city.z()),12,false);
                double dist=found==null?Double.POSITIVE_INFINITY:Math.sqrt(found.getFirst().getSquaredDistance(city.x(),found.getFirst().getY(),city.z()));
                int limit=city.radius()+40;
                if(dist<limit){bad++;Aetheria.LOGGER.error("[FoeQA] FAIL a Forgotten Crypt starts {} blocks from the centre of {}",Math.round(dist),city.id());}
                else Aetheria.LOGGER.info("[FoeQA] PASS nearest Forgotten Crypt to {} is {} blocks away",city.id(),Double.isInfinite(dist)?"over 190":Math.round(dist));}
            Aetheria.LOGGER.info("[FoeQA] crypts checked={} under a city={}",checked,bad);return bad==0?1:0;}));
        d.register(root);
    });}
    private FoeTestCommands(){}
}
