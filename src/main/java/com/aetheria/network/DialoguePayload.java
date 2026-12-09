package com.aetheria.network;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import java.util.ArrayList;
import java.util.List;
/**
 * Uma página de conversa: quem fala (nome e tom de voz), o que diz e as respostas que o jogador pode escolher.
 * As tags nomeiam a ação de cada resposta para que os testes possam escolher "accept" sem depender do texto; quest/state descrevem a
 * missão principal da conversa. Uma lista de escolhas vazia encerra a conversa depois do texto.
 */
public record DialoguePayload(int entity,String name,float voice,String text,List<String> choices,List<String> tags,String quest,String state) implements CustomPayload {
    /** Lines and answers may be language keys with their fallback words and arguments (DialogueService.lineOr). */
    public static final int TEXT_MAX=1200,CHOICE_MAX=320;
    public static final Id<DialoguePayload> ID=new Id<>(Identifier.of("aetheria","dialogue"));
    public static final PacketCodec<RegistryByteBuf,DialoguePayload> CODEC=PacketCodec.of((p,b)->{
        b.writeVarInt(p.entity);b.writeString(p.name,64);b.writeFloat(p.voice);b.writeString(p.text,TEXT_MAX);
        b.writeVarInt(p.choices.size());for(int i=0;i<p.choices.size();i++){b.writeString(p.choices.get(i),CHOICE_MAX);b.writeString(p.tags.get(i),120);}
        b.writeString(p.quest,96);b.writeString(p.state,16);
    },b->{
        int entity=b.readVarInt();String name=b.readString(64);float voice=b.readFloat();String text=b.readString(TEXT_MAX);
        int n=Math.min(6,b.readVarInt());var choices=new ArrayList<String>();var tags=new ArrayList<String>();
        for(int i=0;i<n;i++){choices.add(b.readString(CHOICE_MAX));tags.add(b.readString(120));}
        return new DialoguePayload(entity,name,voice,text,choices,tags,b.readString(96),b.readString(16));
    });
    public Id<? extends CustomPayload> getId(){return ID;}
}
