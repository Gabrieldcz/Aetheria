package com.aetheria.skills;

import com.aetheria.Aetheria;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/** Persistencia do progresso de habilidades. */
public final class SkillDataAttachment {

    public static final AttachmentType<PlayerSkillData> SKILLS = AttachmentRegistry.<PlayerSkillData>create(
            Identifier.of(Aetheria.MOD_ID, "player_skills"),
            builder -> builder
                    .persistent(PlayerSkillData.CODEC)
                    .copyOnDeath()
                    .initializer(PlayerSkillData::starting));

    public static PlayerSkillData get(ServerPlayerEntity player) {
        return player.getAttachedOrCreate(SKILLS);
    }

    public static void set(ServerPlayerEntity player, PlayerSkillData data) {
        player.setAttached(SKILLS, data);
    }

    public static void init() {
        Aetheria.LOGGER.debug("[Aetheria] Attachment de skills registrado: {}", SKILLS.identifier());
    }

    private SkillDataAttachment() {
    }
}
