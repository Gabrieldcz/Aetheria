package com.aetheria.trial;

import com.aetheria.Aetheria;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/** Persistencia do estado de provacao. */
public final class TrialDataAttachment {

    public static final AttachmentType<PlayerTrialData> TRIAL = AttachmentRegistry.<PlayerTrialData>create(
            Identifier.of(Aetheria.MOD_ID, "player_trial"),
            builder -> builder
                    .persistent(PlayerTrialData.CODEC)
                    .copyOnDeath()
                    .initializer(PlayerTrialData::empty));

    public static PlayerTrialData get(ServerPlayerEntity player) {
        return player.getAttachedOrCreate(TRIAL);
    }

    public static void set(ServerPlayerEntity player, PlayerTrialData data) {
        player.setAttached(TRIAL, data);
    }

    public static void init() {
        Aetheria.LOGGER.debug("[Aetheria] Attachment de provacao registrado: {}", TRIAL.identifier());
    }

    private TrialDataAttachment() {
    }
}
