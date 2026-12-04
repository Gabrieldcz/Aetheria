package com.aetheria.entity;

import com.aetheria.character.ClassCombat;
import com.aetheria.util.ComboRules;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Boneco de treino de combate imortal posicionado nos pátios dos guardas das cidades e na arena de Valcoroa.
 * Aceita golpes de todas as armas, habilidades das 21 classes e 12 reações elementais,
 * preserva as diferenças reais de HP durante {@link #damage} para que os DamageNumbers flutuantes mostrem valores exatos,
 * e mostra o DPS recente de 5 segundos na actionbar de quem golpeia.
 */
public final class TrainingDummyEntity extends MobEntity {
    public static final float MAX_HP = 1000.0F;
    public static final long DPS_WINDOW_TICKS = 100L; // 5 segundos
    private String city = "";
    private long lastHitTick = -1000L;
    private final Map<UUID, DpsMeter> meters = new HashMap<>();

    public TrainingDummyEntity(EntityType<? extends MobEntity> type, World world) {
        super(type, world);
        setPersistent();
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, MAX_HP)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.0)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 1.0)
                .add(EntityAttributes.GENERIC_ARMOR, 0.0);
    }

    public void setCity(String city) {
        this.city = city == null ? "" : city;
    }

    public String city() {
        return city;
    }

    @Override
    protected void initGoals() {
        // Alvo de treino parado: sem IA de vagar nem de combate.
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void pushAway(Entity entity) {
        // Preso ao seu poste.
    }

    @Override
    public void takeKnockback(double strength, double x, double z) {
        // Preso ao seu poste.
    }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return false;
    }

    @Override
    public boolean cannotDespawn() {
        return true;
    }

    @Override
    protected boolean isDisallowedInPeaceful() {
        return false;
    }

    @Override
    public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        return false;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BLOCK_WOOD_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BLOCK_WOOD_BREAK;
    }

    @Override
    public void tick() {
        super.tick();
        setVelocity(0, getVelocity().y < 0 && !isOnGround() ? getVelocity().y : 0, 0);
        if (!(getWorld() instanceof ServerWorld w)) return;
        // Restaura a vida em silêncio depois que o tick do acerto passou (ou quando está baixa) para que os DamageNumbers sempre leiam diferenças exatas.
        if (getHealth() < getMaxHealth() && (getHealth() < 250.0F || w.getTime() - lastHitTick >= 2L)) {
            setHealth(getMaxHealth());
        }
        if (age % 200 == 0 && !meters.isEmpty()) {
            long now = w.getTime();
            meters.values().removeIf(m -> m.stale(now));
        }
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        boolean forced = source.isOf(DamageTypes.GENERIC_KILL) || source.isOf(DamageTypes.OUT_OF_WORLD);
        if (forced) return super.damage(source, amount);
        if (!Float.isFinite(amount) || amount <= 0.0F) return false;
        // Mantém espaço para a diferença inteira de dano real antes de super.damage rodar.
        if (getHealth() <= amount + 2.0F) {
            setHealth(getMaxHealth());
        }
        float before = getHealth() + getAbsorptionAmount();
        // Permite multi-acertos rápidos de combo sem que os i-frames engulam reações elementais.
        this.timeUntilRegen = 0;
        boolean hit = super.damage(source, Math.min(amount, getHealth() - 1.0F));
        if (getHealth() < 1.0F) setHealth(1.0F);
        if (hit && getWorld() instanceof ServerWorld sw) {
            lastHitTick = sw.getTime();
            float actual = Math.max(0.0F, before - (getHealth() + getAbsorptionAmount()));
            sw.spawnParticles(ParticleTypes.CRIT, getX(), getBodyY(0.65), getZ(), 5, 0.25, 0.3, 0.25, 0.05);
            ServerPlayerEntity striker = resolveStriker(source);
            if (striker != null && actual > 0.0F) {
                DpsMeter meter = meters.computeIfAbsent(striker.getUuid(), k -> new DpsMeter());
                DpsSnapshot snap = meter.record(sw.getTime(), actual);
                sendReadout(striker, snap);
            }
        }
        return hit;
    }

    private static ServerPlayerEntity resolveStriker(DamageSource source) {
        if (source.getAttacker() instanceof ServerPlayerEntity p) return p;
        if (source.getSource() instanceof ServerPlayerEntity p) return p;
        return null;
    }

    private void sendReadout(ServerPlayerEntity player, DpsSnapshot snap) {
        MutableText line = Text.translatable(
                "message.aetheria.dummy.dps",
                format(snap.lastHit()),
                format(snap.dps()),
                format(snap.windowTotal())
        ).formatted(Formatting.GOLD);
        Set<ComboRules.State> states = ClassCombat.statesFor(this);
        if (!states.isEmpty()) {
            MutableText suffix = Text.literal(" [");
            boolean first = true;
            for (ComboRules.State st : states) {
                if (!first) suffix.append(Text.literal(", "));
                suffix.append(Text.translatable("combo.aetheria.state." + st.name().toLowerCase(Locale.ROOT)));
                first = false;
            }
            suffix.append(Text.literal("]"));
            line.append(suffix.formatted(Formatting.AQUA));
        }
        player.sendMessage(line, true);
    }

    private static String format(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }

    @Override
    protected ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (hand != Hand.MAIN_HAND) return ActionResult.PASS;
        if (getWorld().isClient) return ActionResult.SUCCESS;
        if (player instanceof ServerPlayerEntity sp) {
            if (sp.isCreative() && sp.isSneaking() && sp.getMainHandStack().isEmpty() && city.isEmpty()) {
                discard();
                return ActionResult.SUCCESS;
            }
            meters.remove(sp.getUuid());
            clearStatusEffects();
            extinguish();
            setHealth(getMaxHealth());
            sp.getServerWorld().playSound(null, getBlockPos(), SoundEvents.BLOCK_WOOD_PLACE, SoundCategory.NEUTRAL, 0.8F, 1.2F);
            sp.sendMessage(Text.translatable("message.aetheria.dummy.reset").formatted(Formatting.GRAY), true);
        }
        return ActionResult.SUCCESS;
    }

    @Override
    public Vec3d getVelocity() {
        return super.getVelocity();
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        if (!city.isEmpty()) nbt.putString("DummyCity", city);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        city = nbt.getString("DummyCity");
    }

    /** Rastreador puro de DPS em janela deslizante (testado em TrainingDummyDpsTest). */
    public record DpsSnapshot(double lastHit, double dps, double windowTotal, int hits) {}

    public static final class DpsMeter {
        private record Hit(long tick, double damage) {}
        private final Deque<Hit> hits = new ArrayDeque<>();
        private long lastTick = Long.MIN_VALUE / 2;

        public DpsSnapshot record(long tick, double damage) {
            if (!Double.isFinite(damage) || damage <= 0.0) {
                return snapshot(tick, 0.0);
            }
            lastTick = tick;
            hits.addLast(new Hit(tick, damage));
            prune(tick);
            return snapshot(tick, damage);
        }

        private void prune(long now) {
            while (!hits.isEmpty() && now - hits.peekFirst().tick() > DPS_WINDOW_TICKS) {
                hits.removeFirst();
            }
        }

        private DpsSnapshot snapshot(long now, double lastHit) {
            prune(now);
            double total = 0.0;
            for (Hit h : hits) total += h.damage();
            if (hits.isEmpty()) return new DpsSnapshot(lastHit, 0.0, 0.0, 0);
            long elapsedTicks = Math.max(20L, now - hits.peekFirst().tick() + 1L);
            double seconds = Math.min(DPS_WINDOW_TICKS / 20.0, elapsedTicks / 20.0);
            double dps = total / Math.max(1.0, seconds);
            return new DpsSnapshot(lastHit, dps, total, hits.size());
        }

        public boolean stale(long now) {
            return now - lastTick > DPS_WINDOW_TICKS * 2L;
        }

        public void reset() {
            hits.clear();
            lastTick = Long.MIN_VALUE / 2;
        }
    }
}
