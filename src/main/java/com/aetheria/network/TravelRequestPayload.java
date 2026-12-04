package com.aetheria.network;

import com.aetheria.Aetheria;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Client -> Server request to fast-travel to a discovered city or Atlantis. */
public record TravelRequestPayload(String destination) implements CustomPayload {
    public static final Id<TravelRequestPayload> ID = new Id<>(Identifier.of(Aetheria.MOD_ID, "travel_request"));
    public static final PacketCodec<RegistryByteBuf, TravelRequestPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.STRING, TravelRequestPayload::destination, TravelRequestPayload::new
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
