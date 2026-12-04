package com.aetheria.network;

import com.aetheria.Aetheria;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/** Lista Servidor -> Cliente dos destinos de viagem rápida descobertos, com distância, tarifa e posto de reputação na cidade. */
public record TravelSyncPayload(String origin, List<Entry> entries) implements CustomPayload {
    public record Entry(String id, int distance, int cost, int rankOrdinal, boolean current) {}

    public static final Id<TravelSyncPayload> ID = new Id<>(Identifier.of(Aetheria.MOD_ID, "travel_sync"));
    public static final PacketCodec<RegistryByteBuf, TravelSyncPayload> CODEC = PacketCodec.of(
            (value, buf) -> {
                buf.writeString(value.origin(), 48);
                buf.writeVarInt(value.entries().size());
                for (Entry e : value.entries()) {
                    buf.writeString(e.id(), 48);
                    buf.writeVarInt(e.distance());
                    buf.writeVarInt(e.cost());
                    buf.writeVarInt(e.rankOrdinal());
                    buf.writeBoolean(e.current());
                }
            },
            buf -> {
                String origin = buf.readString(48);
                int n = Math.min(32, buf.readVarInt());
                List<Entry> list = new ArrayList<>(n);
                for (int i = 0; i < n; i++) {
                    list.add(new Entry(buf.readString(48), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean()));
                }
                return new TravelSyncPayload(origin, list);
            }
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
