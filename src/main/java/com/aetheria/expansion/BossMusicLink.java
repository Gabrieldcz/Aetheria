package com.aetheria.expansion;
import com.aetheria.network.BossMusicPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import java.util.*;
import java.util.function.Predicate;

/** Server side of the boss music channel for encounters outside RealmBossEntity (Leviathan, Root Warden). */
public final class BossMusicLink {
    private final String event;
    private final Set<UUID> audience=new HashSet<>();
    public BossMusicLink(String event){this.event=event;}
    /** Call about once a second; the client keeps a track alive for 3 s after the last message. */
    public void sync(ServerWorld w,Entity boss,boolean engaged,Predicate<PlayerEntity> eligible){
        for(var p:w.getPlayers()){
            boolean active=engaged&&eligible.test(p);
            if(!active&&!audience.contains(p.getUuid()))continue;
            if(ServerPlayNetworking.canSend(p,BossMusicPayload.ID))ServerPlayNetworking.send(p,new BossMusicPayload(boss.getUuid(),event,active));
            if(active)audience.add(p.getUuid());else audience.remove(p.getUuid());
        }
    }
    /** Ends the track; on a victory the listeners also hear the fanfare. */
    public void stop(ServerWorld w,Entity boss,boolean victory){
        if(victory)for(var p:w.getPlayers())if(audience.contains(p.getUuid()))p.playSoundToPlayer(RealmBosses.VICTORY,SoundCategory.MUSIC,1,1);
        sync(w,boss,false,p->false);audience.clear();
    }
}
