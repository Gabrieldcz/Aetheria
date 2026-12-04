package com.aetheria.accessory;

import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** A mochila que o jogador leva nas costas (vazia quando não há), só o item, enviada a todos que podem vê-lo. */
public record BackPayload(int entity,ItemStack pack) implements CustomPayload {
    public static final Id<BackPayload> ID=new Id<>(Identifier.of("aetheria","back"));
    public static final PacketCodec<RegistryByteBuf,BackPayload> CODEC=PacketCodec.tuple(PacketCodecs.VAR_INT,BackPayload::entity,ItemStack.OPTIONAL_PACKET_CODEC,BackPayload::pack,BackPayload::new);
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
