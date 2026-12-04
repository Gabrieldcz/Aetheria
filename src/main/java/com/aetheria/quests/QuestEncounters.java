package com.aetheria.quests;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Os dois objetivos que acontecem no mundo e não num contador: o rito (INTERACT_RITUAL) e a breve
 * defesa de um lugar (DEFEND_POINT), além da vigia de um pacto com dragão. Tudo aqui é transitório: um rito dura
 * três segundos, uma defesa alguns minutos; o que o jogador conquistou fica em {@link PlayerQuestData}, então parar o servidor
 * no meio só custa a onda em andamento (seus guardiões são mobs comuns e se dispersam sozinhos).
 */
final class QuestEncounters {
    /** O feito que um dragão domado concede (um alvo CLEAR_TRIAL): lembrado depois de visto, como qualquer provação. */
    static final String DRAGON_PACT = "dragon_pact";
    private static final String GUARD_TAG = "aetheria_quest_guard";

    private record Rite(String quest, int index, RegistryKey<World> world, Vec3d at, Vec3d center, int color, long start) {}

    private static final class Defence {
        final String quest; final int index; final RegistryKey<World> world; final Vec3d center; final double radius; final String guardian; final int waves;
        final Set<UUID> guards = new HashSet<>(); int wave; long waveStart; long nextWave = -1;
        Defence(String quest, int index, RegistryKey<World> world, Vec3d center, double radius, String guardian, int waves, int wave) {
            this.quest = quest; this.index = index; this.world = world; this.center = center; this.radius = radius; this.guardian = guardian; this.waves = waves; this.wave = wave;
        }
    }

    private static final Map<UUID, Rite> RITES = new HashMap<>();
    private static final Map<UUID, Defence> DEFENCES = new HashMap<>();
    /** Tick do servidor antes do qual o jogador não pode iniciar outra defesa (depois de uma perdida). */
    private static final Map<UUID, Long> RETRY = new HashMap<>();

    static void clear() { RITES.clear(); DEFENCES.clear(); RETRY.clear(); }
    /** O jogador saiu: o rito é abandonado e os guardiões de uma defesa em andamento vão junto. */
    static void forget(MinecraftServer server, UUID player) {
        RITES.remove(player); RETRY.remove(player);
        var d = DEFENCES.remove(player);
        if (d != null) endDefence(null, d, server.getWorld(d.world), false);
    }
    static boolean busy(UUID player) { return RITES.containsKey(player) || DEFENCES.containsKey(player); }

    private static void title(ServerPlayerEntity p, Text title, Text subtitle) {
        p.networkHandler.sendPacket(new TitleFadeS2CPacket(8, 50, 16));
        p.networkHandler.sendPacket(new TitleS2CPacket(title));
        p.networkHandler.sendPacket(new SubtitleS2CPacket(subtitle));
    }
    private static Text stepName(QuestDefinition q, int index) {
        var step = q.objectives().get(index);
        return Text.literal(step.label().isEmpty() ? q.title() : step.label());
    }
    /** Uma cor para a luz do rito, a partir do tema da própria quest (o id diz a que elemento ou lugar ela pertence). */
    static int riteColor(String quest) {
        if (quest.contains("terra") || quest.contains("raiz")) return 0xD9A45B;
        if (quest.contains("fogo") || quest.contains("cinza") || quest.startsWith("drg_")) return 0xFF7A2E;
        if (quest.contains("agua") || quest.contains("mare") || quest.startsWith("atl_")) return 0x3F9BFF;
        if (quest.endsWith("_ar") || quest.contains("memoria")) return 0xBFF5E0;
        if (quest.contains("vazio")) return 0xA05CFF;
        return 0xE8C46A;
    }

    /** A luz e o sino de um selo se assentando, ao redor de quem o estabilizou (a entrega dos capítulos ao seu guardião). */
    static void flourish(ServerPlayerEntity p, int color) {
        var w = p.getServerWorld(); var at = p.getPos();
        var dust = new DustParticleEffect(Vec3d.unpackRgb(color).toVector3f(), 1.6F);
        for (int i = 0; i < 40; i++) {
            double a = i * Math.PI / 20;
            w.spawnParticles(dust, at.x + Math.cos(a) * 2.2, at.y + .15 + (i % 4) * .45, at.z + Math.sin(a) * 2.2, 1, 0, .03, 0, 0);
        }
        w.spawnParticles(ParticleTypes.END_ROD, at.x, at.y + 1, at.z, 30, .4, 1.2, .4, .06);
        w.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 1F, 1.2F);
        w.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_BELL_RESONATE, SoundCategory.PLAYERS, .9F, 1F);
    }

    // ------------------------------------------------------------------ INTERACT_RITUAL
    /** Chamado num clique direito real, do lado do servidor, num bloco: inicia o rito de um passo aberto cujo círculo o contém. */
    static boolean touch(ServerPlayerEntity p, BlockPos clicked) {
        if (!p.isAlive() || p.isSpectator() || busy(p.getUuid())) return false;
        var data = QuestDataAttachment.get(p);
        Map<String, StoryLocations.Anchor> anchors = null;
        for (String id : data.active()) {
            var q = Quests.byId(id).orElse(null); if (q == null) continue;
            for (int i = 0; i < q.objectives().size(); i++) {
                var step = q.objectives().get(i);
                if (step.type() != QuestObjectiveType.INTERACT_RITUAL || !QuestRules.stepOpen(q, data, i) || data.progress(id, i) >= step.count()) continue;
                if (anchors == null) anchors = StoryLocations.anchors(p.getServer());
                var anchor = StoryLocations.resolve(step.target(), anchors);
                if (anchor == null || !p.getWorld().getRegistryKey().getValue().toString().equals(anchor.dimension())) continue;
                double radius = Double.parseDouble(step.target().split(";")[4]);
                Vec3d c = anchor.position(), at = Vec3d.ofCenter(clicked);
                if (!QuestProgressRules.inCircle(at.x - c.x, at.y - c.y, at.z - c.z, radius)) continue;
                var w = p.getServerWorld();
                RITES.put(p.getUuid(), new Rite(id, i, w.getRegistryKey(), at.add(0, .5, 0), c, riteColor(id), w.getTime()));
                w.playSound(null, clicked, SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE, SoundCategory.PLAYERS, 1F, .7F);
                w.playSound(null, clicked, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1.4F, .8F);
                p.sendMessage(Text.translatable("quest.aetheria.rite.begun").formatted(Formatting.GOLD), true);
                return true;
            }
        }
        return false;
    }

    private static void tickRite(ServerPlayerEntity p, Rite r, ServerWorld w) {
        long age = w.getTime() - r.start();
        var dust = new DustParticleEffect(Vec3d.unpackRgb(r.color()).toVector3f(), 1.3F);
        // Um anel de luz subindo em volta da pedra tocada, mais apertado e mais rápido à medida que o rito se aproxima da resposta.
        double k = age / (double) QuestProgressRules.RITE_TICKS, radius = 1.6 - k * .9, turn = age * .45;
        for (int arm = 0; arm < 3; arm++) {
            double a = turn + arm * Math.PI * 2 / 3;
            w.spawnParticles(dust, r.at().x + Math.cos(a) * radius, r.at().y + k * 2.2, r.at().z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
        if (age % 4 == 0) w.spawnParticles(ParticleTypes.ENCHANT, r.at().x, r.at().y + 1.2, r.at().z, 6, .5, .4, .5, .6);
        if (age % 20 == 10) w.playSound(null, BlockPos.ofFloored(r.at()), SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.PLAYERS, 1F, (float) (.7 + k * .6));
    }

    private static void finishRite(ServerPlayerEntity p, Rite r, ServerWorld w) {
        var q = Quests.byId(r.quest()).orElse(null); if (q == null) return;
        var dust = new DustParticleEffect(Vec3d.unpackRgb(r.color()).toVector3f(), 1.8F);
        for (int i = 0; i < 36; i++) {
            double a = i * Math.PI / 18;
            w.spawnParticles(dust, r.at().x + Math.cos(a) * 2.4, r.at().y + .2, r.at().z + Math.sin(a) * 2.4, 1, 0, .05, 0, 0);
        }
        w.spawnParticles(ParticleTypes.END_ROD, r.at().x, r.at().y + 1, r.at().z, 40, .3, 1.4, .3, .08);
        w.spawnParticles(ParticleTypes.FLASH, r.at().x, r.at().y + 1.2, r.at().z, 1, 0, 0, 0, 0);
        w.playSound(null, BlockPos.ofFloored(r.at()), SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 1.2F, 1.1F);
        w.playSound(null, BlockPos.ofFloored(r.at()), SoundEvents.BLOCK_BELL_RESONATE, SoundCategory.PLAYERS, 1F, 1.2F);
        title(p, stepName(q, r.index()).copy().formatted(Formatting.GOLD), Text.translatable("quest.aetheria.rite.done"));
        QuestService.setStep(p, r.quest(), r.index(), QuestDataAttachment.get(p).progress(r.quest(), r.index()) + 1);
    }

    // ------------------------------------------------------------------ DEFEND_POINT
    /** Chamado enquanto o jogador está dentro do círculo do ponto com o passo aberto: os guardiões chegam. */
    static void defend(ServerPlayerEntity p, QuestDefinition q, int index, QuestObjective step, StoryLocations.Anchor anchor) {
        if (busy(p.getUuid()) || !p.isAlive() || p.isSpectator()) return;
        var w = p.getServerWorld(); long now = w.getServer().getTicks();
        if (now < RETRY.getOrDefault(p.getUuid(), 0L)) return;
        int cleared = QuestDataAttachment.get(p).progress(q.id(), index);
        if (cleared >= step.count()) return;
        double radius = Double.parseDouble(step.target().split(";")[4]);
        var d = new Defence(q.id(), index, w.getRegistryKey(), anchor.position(), radius, step.npc(), step.count(), cleared);
        DEFENCES.put(p.getUuid(), d);
        title(p, stepName(q, index).copy().formatted(Formatting.RED), Text.translatable("quest.aetheria.defence.begun", step.count() - cleared));
        w.playSound(null, p.getBlockPos(), SoundEvents.EVENT_RAID_HORN.value(), SoundCategory.HOSTILE, 2F, 1F);
        wave(p, d, w);
    }

    /** Um lugar para ficar perto do ponto: uma célula livre (ar ou água) com algo sólido embaixo. */
    private static Vec3d footing(ServerWorld w, Vec3d center, double angle, double distance) {
        int x = (int) Math.floor(center.x + Math.cos(angle) * distance), z = (int) Math.floor(center.z + Math.sin(angle) * distance), y0 = (int) Math.floor(center.y);
        var m = new BlockPos.Mutable();
        for (int dy = 4; dy >= -6; dy--) {
            m.set(x, y0 + dy, z);
            if (!w.isInBuildLimit(m) || !w.isChunkLoaded(m)) continue;
            var here = w.getBlockState(m); var above = w.getBlockState(m.up()); var below = w.getBlockState(m.down());
            boolean free = !here.blocksMovement() && !above.blocksMovement();
            if (free && below.blocksMovement()) return new Vec3d(x + .5, y0 + dy, z + .5);
        }
        return null;
    }

    private static void wave(ServerPlayerEntity p, Defence d, ServerWorld w) {
        d.guards.clear(); d.waveStart = w.getServer().getTicks(); d.nextWave = -1;
        var type = Registries.ENTITY_TYPE.get(Identifier.of(d.guardian));
        int size = QuestProgressRules.waveSize(d.wave); double turn = w.random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < size; i++) {
            Vec3d at = null;
            for (int attempt = 0; attempt < 6 && at == null; attempt++)
                at = footing(w, d.center, turn + (i + attempt * .37) * Math.PI * 2 / size, Math.min(d.radius, 7) + attempt * .8);
            if (at == null) at = d.center.add(Math.cos(turn + i) * 2, 0, Math.sin(turn + i) * 2);
            Entity e = type.create(w);
            if (!(e instanceof MobEntity mob)) { if (e != null) e.discard(); continue; }
            mob.refreshPositionAndAngles(at.x, at.y, at.z, w.random.nextFloat() * 360, 0);
            mob.initialize(w, w.getLocalDifficulty(mob.getBlockPos()), SpawnReason.EVENT, null);
            // Os mortos-vivos entre eles queimariam ao meio-dia e entregariam a vitória: qualquer coisa na cabeça bloqueia o sol.
            if (mob.getType().isIn(EntityTypeTags.UNDEAD) && mob.getEquippedStack(EquipmentSlot.HEAD).isEmpty()) {
                mob.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.STONE_BUTTON));
                mob.setEquipmentDropChance(EquipmentSlot.HEAD, 0);
            }
            mob.addCommandTag(GUARD_TAG);
            // Um nome próprio: distingue-os dos selvagens, e Atlantis (cujos condutos desfazem qualquer
            // hostil sem nome dentro da cidade) os deixa ficar. Ainda são mobs comuns e se dispersam se abandonados.
            mob.setCustomName(Text.translatable("quest.aetheria.guardian", mob.getType().getName()));
            mob.setTarget(p);
            if (!w.spawnEntity(mob)) continue;
            d.guards.add(mob.getUuid());
            w.spawnParticles(ParticleTypes.POOF, at.x, at.y + .8, at.z, 10, .3, .5, .3, .02);
        }
        p.sendMessage(Text.translatable("quest.aetheria.defence.wave", d.wave + 1, d.waves).formatted(Formatting.RED), true);
    }

    private static void endDefence(ServerPlayerEntity p, Defence d, ServerWorld w, boolean won) {
        if (w != null) for (UUID id : d.guards) { var e = w.getEntity(id); if (e != null && e.getCommandTags().contains(GUARD_TAG)) e.discard(); }
        d.guards.clear();
        if (p == null) return;
        if (won) {
            var q = Quests.byId(d.quest).orElse(null);
            if (q != null) title(p, stepName(q, d.index).copy().formatted(Formatting.GOLD), Text.translatable("quest.aetheria.defence.won"));
            if (w != null) w.playSound(null, p.getBlockPos(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, .8F, 1F);
        } else {
            RETRY.put(p.getUuid(), p.getServer().getTicks() + (long) QuestProgressRules.RETRY_TICKS);
            p.sendMessage(Text.translatable("quest.aetheria.defence.lost").formatted(Formatting.GRAY), false);
        }
    }

    private static void tickDefence(ServerPlayerEntity p, Defence d, ServerWorld w, long now) {
        if (d.nextWave >= 0) { if (now >= d.nextWave) wave(p, d, w); return; }
        d.guards.removeIf(id -> { var e = w.getEntity(id); return e == null || !e.isAlive(); });
        // Mantém-nos no defensor: um guardião que se afastou atrás de outra coisa volta.
        for (UUID id : d.guards) if (w.getEntity(id) instanceof MobEntity mob && mob.getTarget() == null) mob.setTarget(p);
        boolean defending = p.isAlive() && !p.isSpectator() && p.getServerWorld() == w
            && p.getPos().squaredDistanceTo(d.center) <= (d.radius + QuestProgressRules.LEASH) * (d.radius + QuestProgressRules.LEASH);
        switch (QuestProgressRules.defence(d.guards.size(), d.wave, d.waves, defending, (int) (now - d.waveStart))) {
            case HOLD -> { }
            case LOST -> { DEFENCES.remove(p.getUuid()); endDefence(p, d, w, false); }
            case NEXT_WAVE -> {
                d.wave++; QuestService.setStep(p, d.quest, d.index, d.wave);
                d.nextWave = now + 50;
                w.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), SoundCategory.PLAYERS, 1F, 1.3F);
            }
            case WON -> {
                d.wave++; DEFENCES.remove(p.getUuid()); endDefence(p, d, w, true);
                QuestService.setStep(p, d.quest, d.index, d.wave);
            }
        }
    }

    // ------------------------------------------------------------------ pacto do dragão
    /** Um dragão que este jogador domou está por perto: o pacto que a quest do dragão pede. */
    static boolean dragonPact(ServerPlayerEntity p) {
        return !p.getServerWorld().getEntitiesByClass(com.aetheria.dragon.ElementalDragonEntity.class, p.getBoundingBox().expand(32),
            d -> d.isAlive() && d.ally() && p.getUuid().equals(d.owner())).isEmpty();
    }

    // ------------------------------------------------------------------ clock
    static void tick(MinecraftServer server) {
        if (RITES.isEmpty() && DEFENCES.isEmpty()) return;
        long ticks = server.getTicks();
        for (var it = RITES.entrySet().iterator(); it.hasNext();) {
            var entry = it.next(); var r = entry.getValue(); var p = server.getPlayerManager().getPlayer(entry.getKey()); var w = server.getWorld(r.world());
            if (p == null || w == null || !p.isAlive() || p.getServerWorld() != w || p.getPos().squaredDistanceTo(r.at()) > QuestProgressRules.RITE_DRIFT * QuestProgressRules.RITE_DRIFT) {
                it.remove();
                if (p != null) p.sendMessage(Text.translatable("quest.aetheria.rite.broken").formatted(Formatting.GRAY), true);
                continue;
            }
            long age = w.getTime() - r.start();
            if (age >= QuestProgressRules.RITE_TICKS) { it.remove(); finishRite(p, r, w); } else tickRite(p, r, w);
        }
        if (ticks % 10 != 0 || DEFENCES.isEmpty()) return;
        for (var entry : java.util.List.copyOf(DEFENCES.entrySet())) {
            var d = entry.getValue(); var p = server.getPlayerManager().getPlayer(entry.getKey()); var w = server.getWorld(d.world);
            if (p == null || w == null) { DEFENCES.remove(entry.getKey()); endDefence(null, d, w, false); continue; }
            tickDefence(p, d, w, ticks);
        }
    }

    private QuestEncounters() {
    }
}
