package com.aetheria.network;

import com.aetheria.Aetheria;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Só intenção: o servidor confere os pontos disponíveis e cada teto de atributo. */
public record AllocateStatsPayload(int strength, int vitality, int dexterity, int arcane, int luck) implements CustomPayload {
    public static final Id<AllocateStatsPayload> ID = new Id<>(Identifier.of(Aetheria.MOD_ID, "allocate_stats"));
    public static final PacketCodec<RegistryByteBuf, AllocateStatsPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeVarInt(p.strength()); b.writeVarInt(p.vitality()); b.writeVarInt(p.dexterity()); b.writeVarInt(p.arcane()); b.writeVarInt(p.luck()); },
            b -> new AllocateStatsPayload(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt()));
    @Override
    public Id<? extends CustomPayload> getId() { return ID; }
}
