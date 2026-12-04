package com.aetheria.wildlife;

import com.aetheria.network.FieldNotesPayload;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.entity.event.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import java.util.*;

/** Observar criaturas vivas é um caminho pacífico completo para o diário de campo. */
public final class FieldJournal {
    public static final AttachmentType<FieldNotes> NOTES=AttachmentRegistry.<FieldNotes>create(Identifier.of("aetheria","field_notes"),b->b.persistent(FieldNotes.CODEC).copyOnDeath().initializer(FieldNotes::empty));
    private static final Map<UUID,Map<String,Integer>> WATCHING=new HashMap<>();
    private static final Set<String> KNOWN=known();
    private static Set<String> known(){var ids=new HashSet<>(CreatureCatalog.BY_ID.keySet());ids.addAll(Set.of("astral_sentinel","cinder_archon","tide_warden","root_herald","void_echo","abyssal_leviathan","root_warden","root_stalker","crystal_deer","songbird","glowfinch"));ids.addAll(Set.of("hades","cerberus","charon","zeus","brood_mother","headless_knight","scorpion_king","wendigo","swamp_hag","cronos","medusa"));
        for(String el:com.aetheria.dragon.ElementalDragonEntity.ELEMENTS)ids.add("dragon_"+el);
        for(String kind:com.aetheria.lair.BeastBossEntity.KINDS)ids.add("beast_"+kind);
        return Set.copyOf(ids);}
    /** A página do bestiário de uma entidade: o tipo dela, ou a variante, no caso dos dragões elementais e das feras de covil. */
    public static String noteId(net.minecraft.entity.Entity e){
        if(e instanceof com.aetheria.dragon.ElementalDragonEntity d)return "dragon_"+d.elementId();
        if(e instanceof com.aetheria.lair.BeastBossEntity b)return "beast_"+b.kindId();
        return Registries.ENTITY_TYPE.getId(e.getType()).getPath();
    }
    public static FieldNotes get(ServerPlayerEntity p){return p.getAttachedOrCreate(NOTES);}
    public static void sync(ServerPlayerEntity p){var d=get(p);ServerPlayNetworking.send(p,new FieldNotesPayload(d.discovered(),d.defeated()));}
    public static void observe(ServerPlayerEntity p,String id,boolean won){
        if(!KNOWN.contains(id))return;
        var old=get(p);if(old.discovered().contains(id)&&(!won||old.defeated().contains(id)))return;
        var data=old.observe(id,won);int[] milestones={5,15,30,60,100};int tier=0;for(int m:milestones)if(data.discovered().size()>=m)tier++;
        int claimed=old.rewards();
        p.setAttached(NOTES,data.reward(tier)); // Persiste o resgate antes da entrega, e então concede só os níveis recém-alcançados.
        for(int t=claimed;t<tier;t++)deliverMilestone(p,t);
        sync(p);
    }
    private static void deliverMilestone(ServerPlayerEntity p,int tier){
        switch(tier){
            case 0 -> {give(p,"trail_ration",3);give(p,"silver_salve",2);}
            case 1 -> {give(p,"herbal_antidote",2);give(p,"owlsight_draught",1);}
            case 2 -> {give(p,"pathfinder_compass",1);give(p,"moon_draught",2);}
            case 3 -> {give(p,"gill_charm",1);give(p,"cinder_draught",2);}
            case 4 -> {give(p,"moonblade",1);give(p,"amber_draught",2);}
            default -> { }
        }
    }
    private static void give(ServerPlayerEntity p,String id,int count){
        var item=Registries.ITEM.get(Identifier.of("aetheria",id));if(item==Items.AIR)throw new IllegalStateException("Unknown field journal reward: "+id);p.getInventory().offerOrDrop(new ItemStack(item,count));
    }
    public static boolean sample(ServerPlayerEntity p,AetherCreatureEntity e){
        var profile=e.ecology();long now=p.getServer().getOverworld().getTime();var data=get(p);
        if(e.spec().hostile()||!data.canSample(e.spec().id(),now)||e.isBaby()||e.getTarget()!=null)return false;
        var material=EcologyContent.ITEMS.get(profile.drop());if(material==null)return false;
        p.setAttached(NOTES,data.sample(e.spec().id(),now));observe(p,e.spec().id(),false);
        p.getInventory().offerOrDrop(new ItemStack(material));return true;
    }
    public static void init(){
        PayloadTypeRegistry.playS2C().register(FieldNotesPayload.ID,FieldNotesPayload.CODEC);
        ServerPlayerEvents.JOIN.register(FieldJournal::sync);
        ServerPlayerEvents.AFTER_RESPAWN.register((old,p,alive)->sync(p));
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->WATCHING.remove(handler.player.getUuid()));
        ServerLifecycleEvents.SERVER_STOPPED.register(s->WATCHING.clear());
        ServerLivingEntityEvents.AFTER_DEATH.register((entity,source)->{if(source.getAttacker() instanceof ServerPlayerEntity p){var id=Registries.ENTITY_TYPE.getId(entity.getType());if(id.getNamespace().equals("aetheria")&&entity instanceof MobEntity)observe(p,noteId(entity),true);}});
        ServerTickEvents.END_SERVER_TICK.register(server->{if(server.getTicks()%20!=0)return;for(var p:server.getPlayerManager().getPlayerList()){
            if(!p.isAlive()||p.isSpectator())continue;var previous=WATCHING.getOrDefault(p.getUuid(),Map.of());var next=new HashMap<String,Integer>();
            for(var e:p.getServerWorld().getEntitiesByClass(MobEntity.class,p.getBoundingBox().expand(12),MobEntity::isAlive)){
                var type=Registries.ENTITY_TYPE.getId(e.getType());if(!type.getNamespace().equals("aetheria"))continue;
                String id=noteId(e);if(!KNOWN.contains(id)||get(p).discovered().contains(id)||!p.canSee(e))continue;
                int seen=Math.min(3,previous.getOrDefault(id,0)+1);next.put(id,seen);if(seen==3)observe(p,id,false);
            }
            WATCHING.put(p.getUuid(),next);
        }});
    }
    private FieldJournal(){}
}
