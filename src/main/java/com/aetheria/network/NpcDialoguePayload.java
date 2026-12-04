package com.aetheria.network;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
public record NpcDialoguePayload(int entity,int page,String name,String quest,String state,String text) implements CustomPayload {
    public static final Id<NpcDialoguePayload> ID=new Id<>(Identifier.of("aetheria","npc_dialogue"));
    public static final PacketCodec<RegistryByteBuf,NpcDialoguePayload> CODEC=PacketCodec.of((p,b)->{b.writeVarInt(p.entity);b.writeVarInt(p.page);b.writeString(p.name,64);b.writeString(p.quest,96);b.writeString(p.state,16);b.writeString(p.text,240);},b->new NpcDialoguePayload(b.readVarInt(),b.readVarInt(),b.readString(64),b.readString(96),b.readString(16),b.readString(240)));
    public Id<? extends CustomPayload> getId(){return ID;}
}
