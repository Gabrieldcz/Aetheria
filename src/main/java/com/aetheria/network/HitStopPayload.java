package com.aetheria.network;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
/** A heavy blow of the player's own has landed: their picture of the world holds still for a few ticks. The client's options may refuse it. */
public record HitStopPayload(int ticks) implements CustomPayload {
    public static final Id<HitStopPayload> ID=new Id<>(Identifier.of("aetheria","hit_stop"));
    public static final PacketCodec<RegistryByteBuf,HitStopPayload> CODEC=PacketCodec.of((p,b)->b.writeVarInt(p.ticks),b->new HitStopPayload(b.readVarInt()));
    @Override public Id<? extends CustomPayload> getId(){return ID;}
    public static void send(ServerPlayerEntity p,int ticks){
        if(net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(p,ID))net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p,new HitStopPayload(ticks));
    }
}
