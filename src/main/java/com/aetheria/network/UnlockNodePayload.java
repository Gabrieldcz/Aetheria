package com.aetheria.network;

import com.aetheria.Aetheria;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Pedido do cliente para desbloquear um no da arvore. */
public record UnlockNodePayload(String nodeId) implements CustomPayload {

    public static final Id<UnlockNodePayload> ID =
            new Id<>(Identifier.of(Aetheria.MOD_ID, "unlock_node"));

    public static final PacketCodec<RegistryByteBuf, UnlockNodePayload> CODEC = PacketCodec.of(
            (payload, buffer) -> buffer.writeString(payload.nodeId()),
            buffer -> new UnlockNodePayload(buffer.readString()));

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
