package com.aetheria.network;
import net.minecraft.network.*;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import java.util.UUID;
public record BossMusicPayload(UUID boss,String event,boolean active) implements CustomPayload {
    public static final Id<BossMusicPayload> ID=new Id<>(Identifier.of("aetheria","boss_music"));
    public static final PacketCodec<RegistryByteBuf,BossMusicPayload> CODEC=PacketCodec.of((p,b)->{b.writeUuid(p.boss);b.writeString(p.event);b.writeBoolean(p.active);},b->new BossMusicPayload(b.readUuid(),b.readString(128),b.readBoolean()));
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
