package com.aetheria.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

/**
 * What the Echo Guide said: the rumor it passed on ("" when it had none left), and the way to the nearest dungeon of
 * the Echoes. {@code route}: {@link #ROUTED} (the compass points at {@code destination}), {@link #SEARCHING} (still
 * working it out) or {@link #NONE} (nothing within reach).
 */
public record GuideDialoguePayload(BlockPos destination, String dimension, int distance, String rumor, int route) implements CustomPayload {
    public static final int ROUTED = 0, SEARCHING = 1, NONE = 2;
    public static final Id<GuideDialoguePayload> ID = new Id<>(Identifier.of("aetheria", "guide_dialogue"));
    public static final PacketCodec<RegistryByteBuf, GuideDialoguePayload> CODEC = PacketCodec.of(
            (p,b) -> { b.writeBlockPos(p.destination); b.writeString(p.dimension, 128); b.writeVarInt(p.distance); b.writeString(p.rumor, 64); b.writeVarInt(p.route); },
            b -> new GuideDialoguePayload(b.readBlockPos(), b.readString(128), b.readVarInt(), b.readString(64), b.readVarInt()));
    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
