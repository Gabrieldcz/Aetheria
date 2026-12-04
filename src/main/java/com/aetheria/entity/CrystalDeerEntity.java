package com.aetheria.entity;

import com.aetheria.util.MobSense;
import com.aetheria.util.Tactics;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.NoPenaltyTargeting;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.passive.CowEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import java.util.EnumSet;

/**
 * Cervo Cristalino: passivo da Regiao 1.
 *
 * <p>Reaproveita o modelo de vaca com textura de cristal. Mais rapido e mais arisco
 * que a vaca: o bando inteiro foge junto quando um deles e ferido, e nao pode ser ordenhado.</p>
 */
public class CrystalDeerEntity extends CowEntity {
    @Override protected net.minecraft.sound.SoundEvent getAmbientSound(){return com.aetheria.registry.ModSounds.creature("crystal_deer","ambient");}
    @Override protected net.minecraft.sound.SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource source){return com.aetheria.registry.ModSounds.creature("crystal_deer","hurt");}
    @Override protected net.minecraft.sound.SoundEvent getDeathSound(){return com.aetheria.registry.ModSounds.creature("crystal_deer","death");}

    /** De onde veio o alarme da manada, e os ticks em que ainda foge dele. */
    private Vec3d alarm;
    private int alarmTicks;

    public CrystalDeerEntity(EntityType<? extends CowEntity> entityType, World world) {
        super(entityType, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return CowEntity.createCowAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 14.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.26)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 24.0);
    }

    /** Dispara para longe de um jogador correndo bem antes de ele chegar (não de um que vem andando ou agachado com cristal na mão). */
    @Override protected void initGoals() {
        super.initGoals();
        goalSelector.add(1, new HerdFleeGoal());
        goalSelector.add(1, new net.minecraft.entity.ai.goal.FleeEntityGoal<>(this, PlayerEntity.class, 12, 1.25, 1.6,
            e -> e instanceof PlayerEntity p && p.isSprinting() && !p.isCreative() && !p.isSpectator() && !isBreedingItem(p.getMainHandStack())));
    }

    /**
     * Ele herda o corpo da vaca, não o úbere: um balde vazio não faz nada aqui. (A interação da própria vaca
     * daria leite, o que a descrição do animal sempre negou.)
     */
    @Override public ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (player.getStackInHand(hand).isOf(Items.BUCKET)) return ActionResult.PASS;
        return super.interactMob(player, hand);
    }

    /**
     * Um cervo ferido e a manada inteira foge do mesmo lugar. Desde a 1.21 o pânico vanilla só lê o dano recente do próprio
     * animal, então avisar os outros sobre quem era o atacante não os movia mais: agora cada companheiro recebe o alarme ele mesmo.
     */
    @Override public boolean damage(net.minecraft.entity.damage.DamageSource source, float amount) {
        boolean took = super.damage(source, amount);
        if (took && !getWorld().isClient()) {
            Vec3d from = source.getAttacker() != null ? source.getAttacker().getPos() : source.getPosition() != null ? source.getPosition() : getPos();
            alarm(from);
            for (var deer : getWorld().getEntitiesByClass(CrystalDeerEntity.class, getBoundingBox().expand(12), d -> d != this && d.isAlive())) deer.alarm(from);
        }
        return took;
    }
    private void alarm(Vec3d from) { alarm = from; alarmTicks = Math.max(alarmTicks, 100); }

    @Override protected void mobTick() {
        super.mobTick();
        if (alarmTicks > 0) alarmTicks--;
    }

    /** Foge do alarme, puxando para o resto da manada para continuar uma manada só, e só por terreno seguro. */
    private final class HerdFleeGoal extends Goal {
        HerdFleeGoal() { setControls(EnumSet.of(Control.MOVE)); }
        @Override public boolean canStart() { return alarmTicks > 0 && alarm != null && !isLeashed() && !hasVehicle(); }
        @Override public boolean shouldContinue() { return alarmTicks > 0; }
        @Override public void start() { run(); }
        @Override public void tick() { if (getNavigation().isIdle()) run(); }
        @Override public void stop() { getNavigation().stop(); alarm = null; }
        private void run() {
            double hx = 0, hz = 0; int n = 0;
            for (var d : getWorld().getEntitiesByClass(CrystalDeerEntity.class, getBoundingBox().expand(12), d -> d != CrystalDeerEntity.this && d.isAlive())) { hx += d.getX(); hz += d.getZ(); n++; }
            double[] dir = Tactics.fleeDirection(getX(), getZ(), alarm.x, alarm.z, n > 0 ? hx / n : 0, n > 0 ? hz / n : 0, n > 0);
            Vec3d goal = getPos().add(dir[0] * 12, 0, dir[1] * 12);
            for (int i = 0; i < 4; i++) {
                Vec3d to = i < 2 ? NoPenaltyTargeting.findTo(CrystalDeerEntity.this, 16, 7, goal, Math.PI / 2.5) : NoPenaltyTargeting.findFrom(CrystalDeerEntity.this, 16, 7, alarm);
                if (to == null || MobSense.footing(getWorld(), to.x, to.y, to.z, 2, true) == null) continue;
                if (getNavigation().startMovingTo(to.x, to.y, to.z, 1.6)) return;
            }
        }
    }

    @Override
    public boolean isBreedingItem(net.minecraft.item.ItemStack stack) {
        return stack.isOf(com.aetheria.registry.ModItems.FRAGMENTO_DE_CRISTAL);
    }
}
