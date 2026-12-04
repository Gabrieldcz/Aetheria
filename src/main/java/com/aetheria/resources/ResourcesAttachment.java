package com.aetheria.resources;

import com.aetheria.Aetheria;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/**
 * Persistencia de vigor e mana.
 *
 * <p>Persistir e proposital: se o recurso enchesse ao relogar, sair e voltar seria a
 * forma mais barata de burlar cooldown de mana.</p>
 */
public final class ResourcesAttachment {

    public static final AttachmentType<PlayerResources> RESOURCES =
            AttachmentRegistry.<PlayerResources>create(
                    Identifier.of(Aetheria.MOD_ID, "player_resources"),
                    builder -> builder
                            .persistent(PlayerResources.CODEC)
                            .copyOnDeath()
                            .initializer(() -> PlayerResources.FULL));

    public static PlayerResources get(ServerPlayerEntity player) {
        return player.getAttachedOrCreate(RESOURCES);
    }

    public static void set(ServerPlayerEntity player, PlayerResources resources) {
        player.setAttached(RESOURCES, resources);
    }

    public static void init() {
        Aetheria.LOGGER.debug("[Aetheria] Attachment de recursos registrado: {}", RESOURCES.identifier());
    }

    private ResourcesAttachment() {
    }
}
