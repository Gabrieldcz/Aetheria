package com.aetheria.atlantis;

import com.aetheria.Aetheria;
import com.aetheria.city.CityReputation;
import com.aetheria.city.CityServices;
import com.aetheria.stats.StatsAttachment;
import com.aetheria.stats.StatsService;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.DrownedEntity;
import net.minecraft.entity.mob.GuardianEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

import java.util.*;

/**
 * Encontro opcional "Defesa dos Domos", de defesa contra ondas no porto de Atlântida (3 ondas de afogados e guardiões
 * perto da Cúpula do Porto, iniciado pelo diálogo da Rainha Nerissa / Guarda do Porto ou por {@code /aetheria atlantis defense}).
 */
public final class AtlantisDefense {
    public static final String ENTITY_TAG = "aetheria_atlantis_defense";
    public static final int TOTAL_WAVES = 3;
    public static final long COOLDOWN_TICKS = 6_000L; // 5 minutos entre defesas

    private static boolean active;
    private static int wave;
    private static int waveDelay;
    private static int emptyTicks;
    private static long cooldownUntil;
    private static BlockPos anchor;
    private static final List<UUID> attackers = new ArrayList<>();
    private static final Set<UUID> participants = new HashSet<>();

    public static void init() {
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> reset(null));
        ServerTickEvents.END_SERVER_TICK.register(AtlantisDefense::tick);
    }

    public static boolean isActive() {
        return active;
    }

    /** Tamanho puro da composição das ondas: onda 1 -> 4, onda 2 -> 6, onda 3 -> 8. */
    public static int waveSize(int waveIndex) {
        return 4 + Math.clamp(waveIndex, 0, TOTAL_WAVES - 1) * 2;
    }

    public static boolean start(ServerPlayerEntity starter) {
        ServerWorld w = starter.getServer().getOverworld();
        AtlantisState st = AtlantisState.get(w);
        if (!st.built || st.center == null) {
            starter.sendMessage(Text.translatable("message.aetheria.atlantis.defense_unbuilt").formatted(Formatting.RED), true);
            return false;
        }
        if (active) {
            starter.sendMessage(Text.translatable("message.aetheria.atlantis.defense_busy").formatted(Formatting.YELLOW), true);
            return false;
        }
        if (w.getTime() < cooldownUntil && !starter.isCreative()) {
            long mins = Math.max(1L, (cooldownUntil - w.getTime() + 1199L) / 1200L);
            starter.sendMessage(Text.translatable("message.aetheria.atlantis.defense_cooldown", mins).formatted(Formatting.GRAY), true);
            return false;
        }
        anchor = st.center.add(AtlantisLayout.HARBOR.x(), 1, AtlantisLayout.HARBOR.z());
        active = true;
        wave = 0;
        waveDelay = 30;
        emptyTicks = 0;
        attackers.clear();
        participants.clear();
        participants.add(starter.getUuid());

        for (ServerPlayerEntity p : nearbyPlayers(w)) {
            participants.add(p.getUuid());
            p.sendMessage(Text.translatable("message.aetheria.atlantis.defense_start").formatted(Formatting.AQUA, Formatting.BOLD), false);
        }
        w.playSound(null, anchor, SoundEvents.BLOCK_CONDUIT_ACTIVATE, SoundCategory.HOSTILE, 1.3F, 0.75F);
        Aetheria.LOGGER.info("[AtlantisDefense] started at {} by {}", anchor, starter.getName().getString());
        return true;
    }

    private static List<ServerPlayerEntity> nearbyPlayers(ServerWorld w) {
        if (anchor == null) return List.of();
        return w.getPlayers(p -> p.isAlive() && !p.isSpectator() && p.squaredDistanceTo(anchor.getX() + 0.5, anchor.getY(), anchor.getZ() + 0.5) < 96 * 96);
    }

    private static void tick(MinecraftServer server) {
        if (!active || server.getTicks() % 10 != 3) return;
        ServerWorld w = server.getOverworld();
        if (anchor == null || !w.isChunkLoaded(anchor)) {
            reset(w);
            return;
        }
        List<ServerPlayerEntity> near = nearbyPlayers(w);
        if (near.isEmpty()) {
            emptyTicks += 10;
            if (emptyTicks >= 400) {
                reset(w);
            }
            return;
        }
        emptyTicks = 0;
        for (ServerPlayerEntity p : near) participants.add(p.getUuid());

        attackers.removeIf(id -> {
            Entity e = w.getEntity(id);
            return e == null || !e.isAlive();
        });

        if (!attackers.isEmpty()) {
            if (server.getTicks() % 40 == 3) {
                Text hud = Text.translatable("message.aetheria.atlantis.defense_wave", Math.min(wave + 1, TOTAL_WAVES), TOTAL_WAVES, attackers.size())
                        .formatted(Formatting.AQUA);
                for (ServerPlayerEntity p : near) p.sendMessage(hud, true);
            }
            return;
        }

        if (waveDelay > 0) {
            waveDelay -= 10;
            if (waveDelay <= 0) {
                spawnWave(w, near);
            }
            return;
        }

        wave++;
        if (wave >= TOTAL_WAVES) {
            complete(w, near);
        } else {
            waveDelay = 50;
            for (ServerPlayerEntity p : near) {
                p.sendMessage(Text.translatable("message.aetheria.atlantis.defense_next", wave + 1, TOTAL_WAVES).formatted(Formatting.DARK_AQUA), true);
            }
        }
    }

    private static void spawnWave(ServerWorld w, List<ServerPlayerEntity> near) {
        int count = waveSize(wave);
        ServerPlayerEntity focus = near.get(w.random.nextInt(near.size()));
        for (int i = 0; i < count; i++) {
            double angle = i * (Math.PI * 2.0 / count) + w.random.nextDouble() * 0.4;
            double dist = 5.0 + w.random.nextDouble() * 5.0;
            double x = anchor.getX() + 0.5 + Math.cos(angle) * dist;
            double z = anchor.getZ() + 0.5 + Math.sin(angle) * dist;
            double y = anchor.getY() + 0.2;

            MobEntity mob;
            if (wave >= 1 && i % 3 == 0) {
                GuardianEntity g = EntityType.GUARDIAN.create(w);
                mob = g;
            } else {
                DrownedEntity d = EntityType.DROWNED.create(w);
                if (d != null && (wave == 2 || i % 3 == 1)) {
                    d.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.TRIDENT));
                    d.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0.05F);
                }
                mob = d;
            }
            if (mob == null) continue;
            mob.refreshPositionAndAngles(x, y, z, w.random.nextFloat() * 360.0F, 0);
            mob.initialize(w, w.getLocalDifficulty(BlockPos.ofFloored(x, y, z)), SpawnReason.EVENT, null);
            mob.addCommandTag(ENTITY_TAG);
            mob.setPersistent();
            mob.setTarget(focus);
            if (w.spawnEntity(mob)) {
                attackers.add(mob.getUuid());
                w.spawnParticles(ParticleTypes.BUBBLE_POP, x, y + 0.8, z, 10, 0.3, 0.5, 0.3, 0.05);
            }
        }
        w.playSound(null, anchor, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.HOSTILE, 0.65F, 1.25F);
    }

    private static void complete(ServerWorld w, List<ServerPlayerEntity> near) {
        cooldownUntil = w.getTime() + COOLDOWN_TICKS;
        Set<UUID> winners = new HashSet<>(participants);
        for (ServerPlayerEntity p : near) winners.add(p.getUuid());
        for (UUID uid : winners) {
            ServerPlayerEntity p = w.getServer().getPlayerManager().getPlayer(uid);
            if (p == null || !p.isAlive()) continue;
            for (ItemStack gift : List.of(
                    new ItemStack(Items.PRISMARINE_CRYSTALS, 6),
                    new ItemStack(Items.EMERALD, 8),
                    new ItemStack(AtlantisItems.CONCHA_DA_MARE, 2),
                    new ItemStack(AtlantisItems.PEROLA_GUIA, 1)
            )) {
                if (!p.giveItemStack(gift)) p.dropItem(gift, false);
            }
            int xp = CityServices.applyXpBonus(p, 180);
            StatsService.set(p, StatsAttachment.get(p).gainXp(xp));
            CityReputation.award(w, "atlantida", p, 35);
            p.sendMessage(Text.translatable("message.aetheria.atlantis.defense_victory", xp).formatted(Formatting.AQUA, Formatting.BOLD), false);
            w.playSound(null, p.getBlockPos(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.9F, 1.15F);
            w.spawnParticles(ParticleTypes.NAUTILUS, p.getX(), p.getY() + 1.2, p.getZ(), 36, 0.8, 0.9, 0.8, 0.4);
        }
        Aetheria.LOGGER.info("[AtlantisDefense] completed winners={}", winners.size());
        reset(w);
    }

    private static void reset(ServerWorld w) {
        if (w != null) {
            for (UUID id : attackers) {
                Entity e = w.getEntity(id);
                if (e != null && e.isAlive()) e.discard();
            }
        }
        active = false;
        wave = 0;
        waveDelay = 0;
        emptyTicks = 0;
        anchor = null;
        attackers.clear();
        participants.clear();
    }

    private AtlantisDefense() {
    }
}
