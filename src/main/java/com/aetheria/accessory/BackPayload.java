package com.aetheria.accessory;

import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** The backpack a player wears on the back (empty when none), item only, sent to everyone who can see them. */
public record BackPayload(int entity,ItemStack pack) implements CustomPayload {
    public static final Id<BackPayload> ID=new Id<>(Identifier.of("aetheria","back"));
    public static final PacketCodec<RegistryByteBuf,BackPayload> CODEC=PacketCodec.tuple(PacketCodecs.VAR_INT,BackPayload::entity,ItemStack.OPTIONAL_PACKET_CODEC,BackPayload::pack,BackPayload::new);
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
