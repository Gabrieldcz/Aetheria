package com.aetheria.network;

import com.aetheria.Aetheria;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Pedido do cliente: iniciar (claim=false) ou resgatar (claim=true) uma missao. */
public record QuestActionPayload(String questId, boolean claim) implements CustomPayload {

    public static final Id<QuestActionPayload> ID =
            new Id<>(Identifier.of(Aetheria.MOD_ID, "quest_action"));

    public static final PacketCodec<RegistryByteBuf, QuestActionPayload> CODEC = PacketCodec.of(
            (payload, buffer) -> {
                buffer.writeString(payload.questId());
                buffer.writeBoolean(payload.claim());
            },
            buffer -> new QuestActionPayload(buffer.readString(), buffer.readBoolean()));

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
