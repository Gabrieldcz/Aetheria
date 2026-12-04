package com.aetheria.network;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
/** O jogador escolheu a resposta {@code index} na página que o servidor enviou por último para {@code entity}. */
public record DialogueChoicePayload(int entity,int index) implements CustomPayload {
    public static final Id<DialogueChoicePayload> ID=new Id<>(Identifier.of("aetheria","dialogue_choice"));
    public static final PacketCodec<RegistryByteBuf,DialogueChoicePayload> CODEC=PacketCodec.of((p,b)->{b.writeVarInt(p.entity);b.writeVarInt(p.index);},b->new DialogueChoicePayload(b.readVarInt(),b.readVarInt()));
    public Id<? extends CustomPayload> getId(){return ID;}
}
