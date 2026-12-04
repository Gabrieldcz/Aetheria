package com.aetheria.stats;

import com.aetheria.Aetheria;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/**
 * Onde o estado do jogador vive de verdade.
 *
 * <p>{@code copyOnDeath} garante que os atributos sobrevivem a morte; o codec garante que
 * sobrevivem a relog e a reinicio de servidor.</p>
 */
public final class StatsAttachment {

    public static final AttachmentType<PlayerStats> STATS = AttachmentRegistry.<PlayerStats>create(
            Identifier.of(Aetheria.MOD_ID, "player_stats"),
            builder -> builder
                    .persistent(PlayerStats.CODEC)
                    .copyOnDeath()
                    .initializer(() -> PlayerStats.STARTING));

    public static PlayerStats get(ServerPlayerEntity player) {
        return player.getAttachedOrCreate(STATS);
    }

    public static void set(ServerPlayerEntity player, PlayerStats stats) {
        player.setAttached(STATS, stats);
    }

    /** Chamado no boot do mod para forcar o carregamento desta classe. */
    public static void init() {
        Aetheria.LOGGER.debug("[Aetheria] Attachment de status registrado: {}", STATS.identifier());
    }

    private StatsAttachment() {
    }
}
