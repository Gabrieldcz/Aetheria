package com.aetheria.network;

import com.aetheria.Aetheria;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Client -> Server clan UI action (open, create, invite, accept, decline, leave, kick, promote, motto, color). */
public record ClanActionPayload(String action, String arg) implements CustomPayload {
    public static final Id<ClanActionPayload> ID = new Id<>(Identifier.of(Aetheria.MOD_ID, "clan_action"));
    public static final PacketCodec<RegistryByteBuf, ClanActionPayload> CODEC = PacketCodec.of(
            (v, buf) -> {
                buf.writeString(v.action(), 24);
                buf.writeString(v.arg(), 64);
            },
            buf -> new ClanActionPayload(buf.readString(24), buf.readString(64))
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
