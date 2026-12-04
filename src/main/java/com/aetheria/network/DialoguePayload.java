package com.aetheria.network;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import java.util.ArrayList;
import java.util.List;
/**
 * One page of a conversation: who speaks (name and voice pitch), what they say and the answers the player may pick.
 * Tags name each answer's action so tests can pick "accept" without matching wording; quest/state describe the
 * conversation's main quest. An empty choice list ends the conversation after the text.
 */
public record DialoguePayload(int entity,String name,float voice,String text,List<String> choices,List<String> tags,String quest,String state) implements CustomPayload {
    public static final Id<DialoguePayload> ID=new Id<>(Identifier.of("aetheria","dialogue"));
    public static final PacketCodec<RegistryByteBuf,DialoguePayload> CODEC=PacketCodec.of((p,b)->{
        b.writeVarInt(p.entity);b.writeString(p.name,64);b.writeFloat(p.voice);b.writeString(p.text,600);
        b.writeVarInt(p.choices.size());for(int i=0;i<p.choices.size();i++){b.writeString(p.choices.get(i),120);b.writeString(p.tags.get(i),120);}
        b.writeString(p.quest,96);b.writeString(p.state,16);
    },b->{
        int entity=b.readVarInt();String name=b.readString(64);float voice=b.readFloat();String text=b.readString(600);
        int n=Math.min(6,b.readVarInt());var choices=new ArrayList<String>();var tags=new ArrayList<String>();
        for(int i=0;i<n;i++){choices.add(b.readString(120));tags.add(b.readString(120));}
        return new DialoguePayload(entity,name,voice,text,choices,tags,b.readString(96),b.readString(16));
    });
    public Id<? extends CustomPayload> getId(){return ID;}
}
