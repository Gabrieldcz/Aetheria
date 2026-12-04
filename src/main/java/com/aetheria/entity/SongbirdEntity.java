package com.aetheria.entity;

import com.aetheria.util.MobSense;
import com.aetheria.util.Tactics;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.FleeEntityGoal;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.passive.ParrotEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import java.util.EnumSet;

/**
 * Pequenos pássaros dos bosques do mod. Além do vagar do papagaio, eles pousam num galho por um tempo, cantam dali
 * (uma nota e o próprio chamado), pulam para outro poleiro e disparam para longe de quem corre na direção deles. Um voo que não chega
 * a lugar nenhum é abandonado depois de um segundo, para que não fiquem mais parados contra um bloco.
 */
public final class SongbirdEntity extends ParrotEntity {
    private final Tactics.Stuck stuck = new Tactics.Stuck();
    public SongbirdEntity(EntityType<? extends ParrotEntity> type, World world) { super(type, world); }
    @Override public SoundEvent getAmbientSound() { return com.aetheria.registry.ModSounds.creature("songbird","ambient"); }
    @Override protected SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource source) { return com.aetheria.registry.ModSounds.creature("songbird","hurt"); }
    @Override protected SoundEvent getDeathSound() { return com.aetheria.registry.ModSounds.creature("songbird","death"); }
    @Override public float getSoundPitch() { return 1.35F + getRandom().nextFloat() * .35F; }
    @Override protected void initGoals() {
        super.initGoals();
        goalSelector.add(1, new FleeEntityGoal<>(this, PlayerEntity.class, 6, 1.3, 1.6,
            e -> !isTamed() && e instanceof PlayerEntity p && p.isSprinting() && !p.isCreative() && !p.isSpectator()));
        goalSelector.add(2, new PerchGoal());
    }
    @Override public void tickMovement() {
        super.tickMovement();
        if (!(getWorld() instanceof ServerWorld world)) return;
        if (getType() == ModEntities.GLOWFINCH && age % 30 == 0)
            world.spawnParticles(ParticleTypes.GLOW, getX(), getY()+.3, getZ(), 2, .2, .15, .2, .01);
        // Um voo que não foi a lugar nenhum por um segundo (um galho no caminho, um caminho que não pode terminar) é descartado, e
        // o pássaro desce até o que estiver embaixo dele em vez de ficar batendo asas contra o mesmo bloco.
        if ((age + getId()) % 5 == 0 && stuck.sample(getX(), getZ(), !getNavigation().isIdle() && !isOnGround(), Tactics.STUCK_SAMPLES)) {
            stuck.reset(); getNavigation().stop(); setVelocity(getVelocity().multiply(.4).add(0, -.12, 0));
        }
    }
    private void sing(ServerWorld world) {
        var call = getAmbientSound(); if (call != null) playSound(call, .9F, getSoundPitch());
        // Count 0 faz o primeiro offset ser a cor da nota.
        world.spawnParticles(ParticleTypes.NOTE, getX(), getY() + .75, getZ(), 0, random.nextInt(24) / 24.0, 0, 0, 1);
    }
    /** Um galho ou copa de árvore a um voo curto em que o pássaro realmente consegue ficar. */
    private Vec3d findPerch(ServerWorld world) {
        for (int i = 0; i < 8; i++) {
            BlockPos column = getBlockPos().add(random.nextInt(17) - 8, 0, random.nextInt(17) - 8);
            if (!world.isChunkLoaded(column)) continue;
            BlockPos top = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING, column);
            var under = world.getBlockState(top.down());
            if (Math.abs(top.getY() - getY()) > 10 || !(under.isIn(BlockTags.LEAVES) || under.isIn(BlockTags.LOGS) || under.isIn(BlockTags.FENCES))) continue;
            Vec3d at = Vec3d.ofBottomCenter(top);
            if (MobSense.flightRoom(this, at)) return at;
        }
        return null;
    }
    /** Pousar, cantar uma ou duas vezes, depois voar para outro poleiro; cada etapa tem o próprio relógio, então nenhuma pode travar. */
    private final class PerchGoal extends Goal {
        private int rest, flight; private Vec3d perch;
        PerchGoal() { setControls(EnumSet.of(Control.MOVE)); }
        @Override public boolean canStart() { return !isTamed() && !isInSittingPose() && isOnGround() && !hasVehicle() && random.nextInt(toGoalTicks(60)) == 0; }
        @Override public boolean shouldRunEveryTick() { return true; }
        @Override public void start() { rest = 60 + random.nextInt(120); flight = 0; perch = null; getNavigation().stop(); }
        @Override public boolean shouldContinue() { return (rest > 0 || flight > 0) && hurtTime == 0; }
        @Override public void tick() {
            if (!(getWorld() instanceof ServerWorld world)) return;
            if (rest > 0) {
                if (--rest % 40 == 20 && random.nextBoolean()) sing(world);
                if (rest == 0) {
                    perch = findPerch(world);
                    flight = perch != null && getNavigation().startMovingTo(perch.x, perch.y, perch.z, 1) ? 90 : 0;
                }
                return;
            }
            if (flight > 0 && (--flight == 0 || perch == null || squaredDistanceTo(perch) < 2.2 || getNavigation().isIdle())) flight = 0;
        }
        @Override public void stop() { getNavigation().stop(); }
    }
}
