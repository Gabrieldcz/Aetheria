package com.aetheria.network;

import com.aetheria.Aetheria;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Estado dos atributos enviado ao cliente para a tela de aprimoramento. */
public record StatsSyncPayload(
        int strength, int vitality, int dexterity, int arcane, int luck,
        int points, int level, int xp) implements CustomPayload {

    public static final Id<StatsSyncPayload> ID =
            new Id<>(Identifier.of(Aetheria.MOD_ID, "stats_sync"));

    public static final PacketCodec<RegistryByteBuf, StatsSyncPayload> CODEC = PacketCodec.of(
            (payload, buffer) -> {
                buffer.writeVarInt(payload.strength());
                buffer.writeVarInt(payload.vitality());
                buffer.writeVarInt(payload.dexterity());
                buffer.writeVarInt(payload.arcane());
                buffer.writeVarInt(payload.luck());
                buffer.writeVarInt(payload.points());
                buffer.writeVarInt(payload.level());
                buffer.writeVarInt(payload.xp());
            },
            buffer -> new StatsSyncPayload(
                    buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                    buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt()));

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
