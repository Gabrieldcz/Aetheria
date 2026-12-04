package com.aetheria.network;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
/** The ground trembles under the player for a few ticks (the pillar of the End rising); reduced motion still wins. */
public record CameraShakePayload(int ticks,float strength) implements CustomPayload {
    public static final Id<CameraShakePayload> ID=new Id<>(Identifier.of("aetheria","camera_shake"));
    public static final PacketCodec<RegistryByteBuf,CameraShakePayload> CODEC=PacketCodec.of((p,b)->{b.writeVarInt(p.ticks);b.writeFloat(p.strength);},b->new CameraShakePayload(b.readVarInt(),b.readFloat()));
    @Override public Id<? extends CustomPayload> getId(){return ID;}
    public static void send(ServerPlayerEntity p,int ticks,float strength){
        if(net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(p,ID))net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p,new CameraShakePayload(ticks,strength));
    }
}
