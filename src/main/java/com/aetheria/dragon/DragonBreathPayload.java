package com.aetheria.dragon;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** The rider asks their dragon to breathe. Carries nothing: the server checks the mount, the owner and the cooldown. */
public record DragonBreathPayload() implements CustomPayload {
    public static final Id<DragonBreathPayload> ID=new Id<>(Identifier.of("aetheria","dragon_breath"));
    public static final PacketCodec<RegistryByteBuf,DragonBreathPayload> CODEC=PacketCodec.unit(new DragonBreathPayload());
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
