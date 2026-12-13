package com.aetheria.skills;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/**
 * Efeitos mecanicos das habilidades.
 *
 * <p>Recebem origem e direcao em vez de ler a rotacao do jogador: assim o mesmo codigo
 * roda em teste com um mob como conjurador, sem cliente conectado.</p>
 */
public final class SkillEffects {

    /** Cosseno do angulo do cone (0,5 = 60 graus de abertura total). */
    public static final double CONE_COS = 0.5;

    /** Aplica dano em cone a frente do conjurador. Devolve quantos alvos foram atingidos. */
    public static int echoStrike(ServerWorld world, LivingEntity caster, Vec3d origin, Vec3d direction,
                                 float damage, double reach) {
        DamageSource source = damageSource(caster);
        Box area = new Box(
                origin.x - reach, origin.y - reach, origin.z - reach,
                origin.x + reach, origin.y + reach, origin.z + reach);

        List<LivingEntity> candidates = world.getEntitiesByClass(LivingEntity.class, area,
                entity -> entity != caster && entity.isAlive() && (!(caster instanceof net.minecraft.server.network.ServerPlayerEntity sp) || com.aetheria.util.AbilityTargets.valid(sp, entity)));

        int hits = 0;
        for (LivingEntity target : candidates) {
            Vec3d toTarget = target.getPos().add(0.0, target.getHeight() / 2.0, 0.0).subtract(origin);
            if (toTarget.lengthSquared() < 1.0E-6) {
                continue;
            }
            if (toTarget.lengthSquared() <= reach * reach && caster.canSee(target) && direction.dotProduct(toTarget.normalize()) >= CONE_COS) {
                target.damage(source, damage);
                hits++;
            }
        }
        return hits;
    }

    /** Primeiro alvo atingido por um raio a frente do conjurador, ou {@code null}. */
    public static LivingEntity findTarget(ServerWorld world, LivingEntity caster, Vec3d origin, Vec3d direction,
                                          double range, double minDot) {
        Box area = new Box(
                origin.x - range, origin.y - range, origin.z - range,
                origin.x + range, origin.y + range, origin.z + range);

        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;

        for (LivingEntity candidate : world.getEntitiesByClass(LivingEntity.class, area,
                entity -> entity != caster && entity.isAlive() && (!(caster instanceof net.minecraft.server.network.ServerPlayerEntity sp) || com.aetheria.util.AbilityTargets.valid(sp, entity)))) {
            Vec3d toTarget = candidate.getPos().add(0.0, candidate.getHeight() / 2.0, 0.0).subtract(origin);
            double distance = toTarget.length();
            if (distance < 1.0E-6 || distance > range) {
                continue;
            }
            if (direction.dotProduct(toTarget.normalize()) < minDot) {
                continue;
            }
            if (!caster.canSee(candidate)) continue;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best;
    }

    /** Dano instantaneo no primeiro alvo do raio. Devolve {@code true} se acertou algo. */
    public static boolean arcaneBolt(ServerWorld world, LivingEntity caster, Vec3d origin, Vec3d direction,
                                     double range, float damage) {
        LivingEntity target = findTarget(world, caster, origin, direction, range, 0.92);
        if (target == null) {
            return false;
        }
        target.damage(world.getDamageSources().magic(), damage);
        return true;
    }

    /** Invisibilidade temporaria no conjurador. */
    public static void mistVeil(LivingEntity caster, int durationTicks) {
        caster.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, durationTicks, 0, false, false));
    }

    /** Impulso na direcao do olhar. */
    public static void dash(ServerPlayerEntity player, double power, double upward) {
        dash(player, player.getRotationVector(), power, upward);
    }

    /** A dash along {@code direction} (flattened): the look, or the way to the foe the aim service picked. */
    public static void dash(ServerPlayerEntity player, Vec3d direction, double power, double upward) {
        Vec3d look = direction;
        Vec3d horizontal = new Vec3d(look.x, 0.0, look.z);
        // F2: looking straight up or down the look has no way across; the body's facing gives it, so the dash still goes (and its cost buys something).
        if (horizontal.lengthSquared() < 1.0E-2) {
            horizontal = Vec3d.fromPolar(0.0F, player.getYaw());
        }
        horizontal = horizontal.normalize();
        player.setVelocity(horizontal.multiply(power).add(0.0, upward, 0.0));
        player.velocityModified = true;
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 20, 0, false, false));
    }

    private static DamageSource damageSource(LivingEntity caster) {
        if (caster instanceof PlayerEntity player) {
            return player.getDamageSources().playerAttack(player);
        }
        return caster.getDamageSources().mobAttack(caster);
    }

    private SkillEffects() {
    }
}
