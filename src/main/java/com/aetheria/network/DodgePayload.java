package com.aetheria.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * "I pressed dodge with these movement keys held": forward and strafe are each -1, 0 or 1 (strafe +1 is left, as in the
 * game's own input). The client never sends a direction vector or a distance; the server works both out from its own
 * record of where the player faces, and decides alone whether the dodge happens.
 */
public record DodgePayload(int forward,int strafe) implements CustomPayload {
    public static final Id<DodgePayload> ID=new Id<>(Identifier.of("aetheria","dodge"));
    public static final PacketCodec<RegistryByteBuf,DodgePayload> CODEC=PacketCodec.of(
        (p,b)->{b.writeByte(p.forward);b.writeByte(p.strafe);},
        b->new DodgePayload(b.readByte(),b.readByte()));
    public DodgePayload {forward=Integer.signum(forward);strafe=Integer.signum(strafe);}
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
