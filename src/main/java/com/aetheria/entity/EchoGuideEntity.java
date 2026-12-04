package com.aetheria.entity;

import com.aetheria.exploration.GuideService;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.world.World;

public final class EchoGuideEntity extends VillagerEntity {
    @Override protected net.minecraft.sound.SoundEvent getAmbientSound(){return com.aetheria.registry.ModSounds.creature("echo_guide","ambient");}
    @Override protected net.minecraft.sound.SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource source){return com.aetheria.registry.ModSounds.creature("echo_guide","hurt");}
    @Override protected net.minecraft.sound.SoundEvent getDeathSound(){return com.aetheria.registry.ModSounds.creature("echo_guide","death");}

    private long lastLookup = -1200;
    public EchoGuideEntity(EntityType<? extends VillagerEntity> type, World world) {
        super(type, world); setPersistent(); setInvulnerable(true);
        setCustomName(Text.translatable("entity.aetheria.echo_guide")); setCustomNameVisible(true);
        setVillagerData(getVillagerData().withProfession(net.minecraft.village.VillagerProfession.CARTOGRAPHER));
    }
    @Override public ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (hand != Hand.MAIN_HAND) return ActionResult.PASS;
        if (player instanceof ServerPlayerEntity serverPlayer) {
            if (serverPlayer.squaredDistanceTo(this) > 36) return ActionResult.FAIL;
            if (getWorld().getTime() - lastLookup < 60) return ActionResult.SUCCESS;
            lastLookup = getWorld().getTime();
            GuideService.talk(serverPlayer, this);
        }
        return ActionResult.SUCCESS;
    }
}
