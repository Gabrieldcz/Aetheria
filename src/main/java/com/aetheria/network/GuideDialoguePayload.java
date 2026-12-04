package com.aetheria.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

public record GuideDialoguePayload(BlockPos destination, String dimension, int distance) implements CustomPayload {
    public static final Id<GuideDialoguePayload> ID = new Id<>(Identifier.of("aetheria", "guide_dialogue"));
    public static final PacketCodec<RegistryByteBuf, GuideDialoguePayload> CODEC = PacketCodec.of(
            (p,b) -> { b.writeBlockPos(p.destination); b.writeString(p.dimension, 128); b.writeVarInt(p.distance); },
            b -> new GuideDialoguePayload(b.readBlockPos(), b.readString(128), b.readVarInt()));
    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
