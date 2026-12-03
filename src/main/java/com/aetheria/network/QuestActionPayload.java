package com.aetheria.network;

import com.aetheria.Aetheria;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Pedido do cliente sobre uma missao: retomar uma que ainda nao comecou (ou foi abandonada), resgatar a recompensa ou
 * abandonar. Ninguem "aceita" missao: elas comecam sozinhas (QuestTriggers).
 */
public record QuestActionPayload(String questId, int action) implements CustomPayload {
    public static final int RESUME = 0, CLAIM = 1, ABANDON = 2;

    public QuestActionPayload(String questId, boolean claim) { this(questId, claim ? CLAIM : RESUME); }

    public static final Id<QuestActionPayload> ID =
            new Id<>(Identifier.of(Aetheria.MOD_ID, "quest_action"));

    public static final PacketCodec<RegistryByteBuf, QuestActionPayload> CODEC = PacketCodec.of(
            (payload, buffer) -> {
                buffer.writeString(payload.questId());
                buffer.writeByte(payload.action());
            },
            buffer -> new QuestActionPayload(buffer.readString(), buffer.readByte()));

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
