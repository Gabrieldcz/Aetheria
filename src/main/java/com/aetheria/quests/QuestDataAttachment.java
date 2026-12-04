package com.aetheria.quests;

import com.aetheria.Aetheria;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/** Persistencia do progresso de missoes. */
public final class QuestDataAttachment {

    public static final AttachmentType<PlayerQuestData> QUESTS = AttachmentRegistry.<PlayerQuestData>create(
            Identifier.of(Aetheria.MOD_ID, "player_quests"),
            builder -> builder
                    .persistent(PlayerQuestData.CODEC)
                    .copyOnDeath()
                    .initializer(PlayerQuestData::empty));

    public static PlayerQuestData get(ServerPlayerEntity player) {
        return player.getAttachedOrCreate(QUESTS);
    }

    public static void set(ServerPlayerEntity player, PlayerQuestData data) {
        player.setAttached(QUESTS, data);
    }

    public static void init() {
        Aetheria.LOGGER.debug("[Aetheria] Attachment de missoes registrado: {}", QUESTS.identifier());
    }

    private QuestDataAttachment() {
    }
}
