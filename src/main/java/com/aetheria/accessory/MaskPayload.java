package com.aetheria.accessory;

import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** A máscara que o jogador usa (vazia quando não há), enviada a todos que podem vê-lo. */
public record MaskPayload(int entity,ItemStack mask) implements CustomPayload {
    public static final Id<MaskPayload> ID=new Id<>(Identifier.of("aetheria","mask"));
    public static final PacketCodec<RegistryByteBuf,MaskPayload> CODEC=PacketCodec.tuple(PacketCodecs.VAR_INT,MaskPayload::entity,ItemStack.OPTIONAL_PACKET_CODEC,MaskPayload::mask,MaskPayload::new);
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
