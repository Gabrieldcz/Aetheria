package com.aetheria.accessory;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Pede ao servidor para abrir os espaços de anel e máscara. */
public record OpenAccessoriesPayload() implements CustomPayload {
    public static final Id<OpenAccessoriesPayload> ID=new Id<>(Identifier.of("aetheria","open_accessories"));
    public static final PacketCodec<RegistryByteBuf,OpenAccessoriesPayload> CODEC=PacketCodec.unit(new OpenAccessoriesPayload());
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
