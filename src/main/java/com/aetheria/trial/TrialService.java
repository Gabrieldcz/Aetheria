package com.aetheria.trial;

import com.aetheria.Aetheria;
import com.aetheria.region.Region;
import com.aetheria.region.RegionService;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Provação de Ondas.
 *
 * <p>O gatilho no jogo e clicar com o botao direito numa lodestone da arena: a regiao e
 * descoberta pela tag de bioma e a provacao correspondente comeca. Tambem ha comando
 * para testes.</p>
 *
 * <p>A sala ja e fechada por arquitetura (a arena da dungeon tem paredes de pedra).
 * Colocar barreiras artificiais seria redundante e apareceria como bloco estranho.</p>
 */
public final class TrialService {

    public enum StartResult {
        OK,
        UNKNOWN,
        ALREADY_RUNNING,
        ALREADY_COMPLETED
    }

    /** Ticks entre verificacoes (1 segundo). */
    public static final int CHECK_INTERVAL_TICKS = 20;

    public static StartResult start(ServerPlayerEntity player, String trialId) {
        Optional<TrialDefinition> maybe = Trials.byId(trialId);
        if (maybe.isEmpty()) {
            return StartResult.UNKNOWN;
        }
        TrialDefinition definition = maybe.get();
        PlayerTrialData data = TrialDataAttachment.get(player);

        if (data.isRunning()) {
            return StartResult.ALREADY_RUNNING;
        }
        if (data.isCompleted(definition.id())) {
            return StartResult.ALREADY_COMPLETED;
        }

        PlayerTrialData started = data.withStart(definition.id());
        TrialDataAttachment.set(player, started);
        player.sendMessage(Text.translatable("message.aetheria.trial.started", definition.waves().size(),
                definition.totalMobs()), false);
        spawnWave(player, definition, 0);
        return StartResult.OK;
    }

    public static void reset(ServerPlayerEntity player) {
        TrialDataAttachment.set(player, PlayerTrialData.empty());
        player.sendMessage(Text.translatable("message.aetheria.trial.reset"), true);
    }

    private static void spawnWave(ServerPlayerEntity player, TrialDefinition definition, int waveIndex) {
        PlayerTrialData data = TrialDataAttachment.get(player);
        if (waveIndex >= definition.waves().size()) {
            complete(player, definition);
            return;
        }

        TrialWave wave = definition.waves().get(waveIndex);
        Identifier entityId = Identifier.tryParse(wave.mobId());
        EntityType<?> type = entityId == null ? null : Registries.ENTITY_TYPE.get(entityId);
        if (type == null) {
            Aetheria.LOGGER.error("[Aetheria] Onda com entidade inexistente: {}", wave.mobId());
            TrialDataAttachment.set(player, data.finish(false));
            return;
        }

        ServerWorld world = (ServerWorld) player.getWorld();
        Vec3d origin = player.getPos();
        List<String> spawned = new ArrayList<>(wave.count());

        for (int index = 0; index < wave.count(); index++) {
            double angle = (Math.PI * 2 / wave.count()) * index;
            double x = origin.x + Math.cos(angle) * 4.0;
            double z = origin.z + Math.sin(angle) * 4.0;
            double y = origin.y;

            Entity entity = type.create(world);
            if (entity == null) {
                continue;
            }
            entity.refreshPositionAndAngles(x, y, z, world.getRandom().nextFloat() * 360.0F, 0.0F);
            if (world.spawnEntity(entity)) {
                spawned.add(entity.getUuidAsString());
            }
        }

        TrialDataAttachment.set(player, data.withWave(waveIndex).withMobs(spawned));
        player.sendMessage(Text.translatable("message.aetheria.trial.wave", waveIndex + 1, definition.waves().size(),
                spawned.size()), true);
        world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_BELL_USE,
                SoundCategory.PLAYERS, 0.8F, 1.2F);
    }

    private static void complete(ServerPlayerEntity player, TrialDefinition definition) {
        PlayerTrialData data = TrialDataAttachment.get(player);
        TrialDataAttachment.set(player, data.finish(true));
        player.sendMessage(Text.translatable("message.aetheria.trial.completed", definition.id()), false);
        com.aetheria.quests.QuestService.onTrialComplete(player, definition.id());
        com.aetheria.registry.ModSounds.song(player, "trial");
        Aetheria.LOGGER.info("[Aetheria] {} concluiu a provacao {}", player.getName().getString(), definition.id());
    }

    /** Verifica se a onda atual terminou. Roda uma vez por segundo. */
    public static void checkProgress(ServerPlayerEntity player) {
        PlayerTrialData data = TrialDataAttachment.get(player);
        if (!data.isRunning()) {
            return;
        }
        Optional<TrialDefinition> maybe = Trials.byId(data.activeTrial());
        if (maybe.isEmpty()) {
            TrialDataAttachment.set(player, data.finish(false));
            return;
        }
        TrialDefinition definition = maybe.get();

        if (data.mobs().isEmpty()) {
            spawnWave(player, definition, data.waveIndex());
            return;
        }

        ServerWorld world = (ServerWorld) player.getWorld();
        int alive = 0;
        for (String uuid : data.mobs()) {
            Entity entity;
            try {
                entity = world.getEntity(UUID.fromString(uuid));
            } catch (IllegalArgumentException invalid) {
                continue;
            }
            if (entity != null && entity.isAlive()) {
                alive++;
            }
        }

        if (alive > 0) {
            return;
        }

        int next = data.waveIndex() + 1;
        if (next >= definition.waves().size()) {
            complete(player, definition);
        } else {
            TrialDataAttachment.set(player, data.withWave(next));
            spawnWave(player, definition, next);
        }
    }

    public static void init() {
        TrialDataAttachment.init();

        ServerTickEvents.END_SERVER_TICK.register(TrialService::tickServer);

        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (world.isClient() || !(player instanceof ServerPlayerEntity serverPlayer)) {
                return ActionResult.PASS;
            }
            BlockPos pos = hitResult.getBlockPos();
            if (!world.getBlockState(pos).isOf(Blocks.LODESTONE)) {
                return ActionResult.PASS;
            }
            Region region = RegionService.regionAt((ServerWorld) world, pos);
            if (region == null) {
                return ActionResult.PASS;
            }
            Optional<TrialDefinition> definition = Trials.forRegion(region);
            if (definition.isEmpty()) {
                return ActionResult.PASS;
            }
            StartResult result = start(serverPlayer, definition.get().id());
            if (result != StartResult.OK) {
                serverPlayer.sendMessage(switch (result) {
                    case ALREADY_RUNNING -> Text.translatable("message.aetheria.trial.already_running");
                    case ALREADY_COMPLETED -> Text.translatable("message.aetheria.trial.already_completed");
                    default -> Text.translatable("message.aetheria.trial.cannot_start");
                }, true);
            }
            return ActionResult.SUCCESS;
        });

        Aetheria.LOGGER.info("[Aetheria] Servico de provacao ativo ({} provacoes).", Trials.all().size());
    }

    private static void tickServer(MinecraftServer server) {
        if (server.getTicks() % CHECK_INTERVAL_TICKS != 0) {
            return;
        }
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            checkProgress(player);
        }
    }

    private TrialService() {
    }
}
