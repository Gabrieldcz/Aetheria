package com.aetheria.network;

import com.aetheria.Aetheria;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/** Retrato compacto Servidor -> Cliente do HUD do grupo/clã (enviado a cada 10 ticks só quando há aliados online na mesma dimensão). */
public record PartyHudPayload(String clanName, int clanColor, List<Ally> allies) implements CustomPayload {
    public record Ally(String name, String vocation, int classColor, float hp, float maxHp, int distance) {}

    public static final Id<PartyHudPayload> ID = new Id<>(Identifier.of(Aetheria.MOD_ID, "party_hud"));
    public static final PacketCodec<RegistryByteBuf, PartyHudPayload> CODEC = PacketCodec.of(
            (v, buf) -> {
                buf.writeString(v.clanName(), 32);
                buf.writeInt(v.clanColor());
                buf.writeVarInt(v.allies().size());
                for (Ally a : v.allies()) {
                    buf.writeString(a.name(), 32);
                    buf.writeString(a.vocation(), 32);
                    buf.writeInt(a.classColor());
                    buf.writeFloat(a.hp());
                    buf.writeFloat(a.maxHp());
                    buf.writeVarInt(a.distance());
                }
            },
            buf -> {
                String clanName = buf.readString(32);
                int color = buf.readInt();
                int n = Math.min(8, buf.readVarInt());
                List<Ally> allies = new ArrayList<>(n);
                for (int i = 0; i < n; i++) {
                    allies.add(new Ally(buf.readString(32), buf.readString(32), buf.readInt(),
                            buf.readFloat(), buf.readFloat(), buf.readVarInt()));
                }
                return new PartyHudPayload(clanName, color, allies);
            }
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
