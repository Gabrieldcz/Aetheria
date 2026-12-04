package com.aetheria.network;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
public record NpcActionPayload(int entity,int page,String quest,String action) implements CustomPayload {
    public static final Id<NpcActionPayload> ID=new Id<>(Identifier.of("aetheria","npc_action"));
    public static final PacketCodec<RegistryByteBuf,NpcActionPayload> CODEC=PacketCodec.of((p,b)->{b.writeVarInt(p.entity);b.writeVarInt(p.page);b.writeString(p.quest,96);b.writeString(p.action,16);},b->new NpcActionPayload(b.readVarInt(),b.readVarInt(),b.readString(96),b.readString(16)));
    public Id<? extends CustomPayload> getId(){return ID;}
}
