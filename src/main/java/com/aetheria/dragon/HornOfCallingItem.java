package com.aetheria.dragon;

import com.aetheria.Aetheria;
import com.aetheria.util.MobSense;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AbstractHorseEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;

/**
 * Berrante de Vínculo (Horn of Calling): convoca dragões elementais aliados próximos (sem ordem de ficar)
 * e montarias/pets domados na mesma dimensão direto para o lado do jogador, com som de berrante e partículas.
 */
public final class HornOfCallingItem extends Item {
    public static final int COOLDOWN_TICKS = 100; // 5 segundos
    public static final double RANGE = 256.0;

    public HornOfCallingItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient()) {
            return TypedActionResult.success(stack);
        }
        if (!(user instanceof ServerPlayerEntity sp)) {
            return TypedActionResult.pass(stack);
        }
        ServerWorld w = sp.getServerWorld();
        sp.getItemCooldownManager().set(this, COOLDOWN_TICKS);
        w.playSound(null, sp.getBlockPos(), SoundEvents.EVENT_RAID_HORN.value(), SoundCategory.PLAYERS, 1.3F, 1.25F);
        w.playSound(null, sp.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.85F, 1.15F);
        for (int i = 0; i < 20; i++) {
            double a = i * Math.PI * 2.0 / 20.0;
            w.spawnParticles(ParticleTypes.END_ROD, sp.getX() + Math.cos(a) * 1.4, sp.getY() + 1.1, sp.getZ() + Math.sin(a) * 1.4, 1, 0, 0.05, 0, 0.06);
        }
        w.spawnParticles(ParticleTypes.NOTE, sp.getX(), sp.getY() + 2.1, sp.getZ(), 5, 0.6, 0.3, 0.6, 0.5);

        int dragonsCalled = 0;
        int mountsCalled = 0;
        for (ElementalDragonEntity d : List.copyOf(w.getEntitiesByType(Dragons.DRAGON,
                e -> e.isAlive() && e.ally() && sp.getUuid().equals(e.owner()) && !e.staying() && !e.hasPassengers()))) {
            if (d.squaredDistanceTo(sp) <= RANGE * RANGE && d.summonByHorn(w, sp)) {
                dragonsCalled++;
            }
        }

        Box box = sp.getBoundingBox().expand(Math.min(192.0, RANGE), 96.0, Math.min(192.0, RANGE));
        for (Entity e : w.getOtherEntities(sp, box, ent -> ent.isAlive() && !ent.hasPassengers())) {
            if (e instanceof AbstractHorseEntity horse && horse.isTame() && sp.getUuid().equals(horse.getOwnerUuid())) {
                if (bringEntityNear(w, sp, horse)) mountsCalled++;
            } else if (e instanceof TameableEntity pet && pet.isTamed() && !pet.isSitting() && sp.getUuid().equals(pet.getOwnerUuid())) {
                if (bringEntityNear(w, sp, pet)) mountsCalled++;
            }
        }

        int total = dragonsCalled + mountsCalled;
        if (total > 0) {
            sp.sendMessage(Text.translatable("message.aetheria.horn.called", total).formatted(Formatting.GOLD), true);
            Aetheria.LOGGER.info("[HornOfCalling] player={} dragons={} mounts={}", sp.getName().getString(), dragonsCalled, mountsCalled);
        } else {
            sp.sendMessage(Text.translatable("message.aetheria.horn.none_found").formatted(Formatting.GRAY), true);
        }
        return TypedActionResult.success(stack, false);
    }

    private static boolean bringEntityNear(ServerWorld w, ServerPlayerEntity owner, MobEntity entity) {
        if (entity.squaredDistanceTo(owner) < 25.0) return true;
        Vec3d spot = MobSense.beside(owner, entity, 6);
        if (spot == null) return false;
        entity.refreshPositionAndAngles(spot.x, spot.y, spot.z, owner.getYaw(), 0);
        entity.setVelocity(Vec3d.ZERO);
        entity.fallDistance = 0;
        w.spawnParticles(ParticleTypes.CLOUD, spot.x, spot.y + 0.6, spot.z, 10, 0.4, 0.3, 0.4, 0.03);
        return true;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("item.aetheria.horn_of_calling.desc").formatted(Formatting.GRAY));
    }
}
