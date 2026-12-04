package com.aetheria.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * "Apertei esquiva com estas teclas de movimento seguradas": forward e strafe são cada um -1, 0 ou 1 (strafe +1 é esquerda, como na
 * própria entrada do jogo). O cliente nunca envia um vetor de direção nem uma distância; o servidor calcula os dois a partir do próprio
 * registro de para onde o jogador está olhando, e decide sozinho se a esquiva acontece.
 */
public record DodgePayload(int forward,int strafe) implements CustomPayload {
    public static final Id<DodgePayload> ID=new Id<>(Identifier.of("aetheria","dodge"));
    public static final PacketCodec<RegistryByteBuf,DodgePayload> CODEC=PacketCodec.of(
        (p,b)->{b.writeByte(p.forward);b.writeByte(p.strafe);},
        b->new DodgePayload(b.readByte(),b.readByte()));
    public DodgePayload {forward=Integer.signum(forward);strafe=Integer.signum(strafe);}
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
