package com.aetheria.entity;

import net.minecraft.entity.*;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.*;
import net.minecraft.world.World;
import net.minecraft.text.Text;

/** Os residentes são colocados explicitamente; nenhum gancho de geração de mundo ou spawn natural. */
public final class StoryNpcEntity extends VillagerEntity {
    public StoryNpcEntity(EntityType<? extends VillagerEntity> type, World world) {
        super(type, world);
        setPersistent(); setInvulnerable(true); setAiDisabled(true);
        addCommandTag("aetheria_npc_" + identity());
        setCustomName(Text.literal(com.aetheria.quests.StoryNpcs.NAMES.get(identity())));
        setCustomNameVisible(true);
    }
    public String identity() { return net.minecraft.registry.Registries.ENTITY_TYPE.getId(getType()).getPath().replace("npc_", ""); }
    @Override public boolean isInvulnerableTo(net.minecraft.entity.damage.DamageSource source) {
        return source.getAttacker() instanceof PlayerEntity || super.isInvulnerableTo(source);
    }
    // O povo da história fala com um murmúrio humano próprio, nunca o grunhido de um aldeão.
    @Override protected net.minecraft.sound.SoundEvent getAmbientSound(){return com.aetheria.registry.ModSounds.creature("story_npc","ambient");}
    @Override protected net.minecraft.sound.SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource s){return com.aetheria.registry.ModSounds.creature("story_npc","hurt");}
    @Override protected net.minecraft.sound.SoundEvent getDeathSound(){return com.aetheria.registry.ModSounds.creature("story_npc","death");}
    @Override public net.minecraft.sound.SoundEvent getYesSound(){return com.aetheria.registry.ModSounds.creature("story_npc","ambient");}
    @Override protected net.minecraft.sound.SoundEvent getTradingSound(boolean sold){return com.aetheria.registry.ModSounds.creature("story_npc","ambient");}
    @Override public void playCelebrateSound(){}
    @Override public int getMinAmbientSoundDelay(){return 500;}
    @Override public ActionResult interactMob(PlayerEntity player, Hand hand) {
        if(hand != Hand.MAIN_HAND) return ActionResult.PASS;
        if(player instanceof ServerPlayerEntity p) com.aetheria.quests.StoryNpcs.open(p,this,0);
        return ActionResult.SUCCESS;
    }
}
