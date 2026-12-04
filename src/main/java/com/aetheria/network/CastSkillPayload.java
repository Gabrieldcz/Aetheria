package com.aetheria.network;

import com.aetheria.Aetheria;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Pedido do cliente para conjurar uma habilidade.
 *
 * <p>So carrega o id da skill: nada de custo, dano ou cooldown vem do cliente. O servidor
 * recalcula tudo.</p>
 */
public record CastSkillPayload(String skillId) implements CustomPayload {

    public static final Id<CastSkillPayload> ID =
            new Id<>(Identifier.of(Aetheria.MOD_ID, "cast_skill"));

    public static final PacketCodec<RegistryByteBuf, CastSkillPayload> CODEC = PacketCodec.of(
            (payload, buffer) -> buffer.writeString(payload.skillId()),
            buffer -> new CastSkillPayload(buffer.readString()));

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
