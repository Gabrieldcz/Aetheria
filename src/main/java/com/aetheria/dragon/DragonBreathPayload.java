package com.aetheria.dragon;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** O cavaleiro pede ao seu dragão que solte o sopro. Não carrega nada: o servidor confere a montaria, o dono e o tempo de recarga. */
public record DragonBreathPayload() implements CustomPayload {
    public static final Id<DragonBreathPayload> ID=new Id<>(Identifier.of("aetheria","dragon_breath"));
    public static final PacketCodec<RegistryByteBuf,DragonBreathPayload> CODEC=PacketCodec.unit(new DragonBreathPayload());
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
