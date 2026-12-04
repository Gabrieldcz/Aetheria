package com.aetheria.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Os colegas de clã do jogador que recebe (nunca o próprio jogador), enviados ao entrar e sempre que um clã muda. O cliente
 * só usa isso para manter os amigos fora da própria trava de mira e para marcá-los; quem pode ferir quem continua sendo decidido
 * apenas pelo servidor.
 */
public record AlliesPayload(List<UUID> mates) implements CustomPayload {
    public static final Id<AlliesPayload> ID=new Id<>(Identifier.of("aetheria","allies"));
    public static final int MAX=64;
    public static final PacketCodec<RegistryByteBuf,AlliesPayload> CODEC=PacketCodec.of(
        (p,b)->{b.writeVarInt(p.mates.size());for(var id:p.mates)b.writeUuid(id);},
        b->{int n=b.readVarInt();if(n<0||n>MAX)throw new IllegalArgumentException("Ally count");var list=new ArrayList<UUID>(n);for(int i=0;i<n;i++)list.add(b.readUuid());return new AlliesPayload(list);});
    public AlliesPayload {mates=List.copyOf(mates.size()>MAX?mates.subList(0,MAX):mates);}
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
