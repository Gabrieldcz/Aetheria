package com.aetheria.network;
import net.minecraft.network.*;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
public record CharacterActionPayload(String action,String first,String second) implements CustomPayload {
    public static final Id<CharacterActionPayload> ID=new Id<>(Identifier.of("aetheria","character_action"));
    public static final PacketCodec<RegistryByteBuf,CharacterActionPayload> CODEC=PacketCodec.of((p,b)->{b.writeString(p.action());b.writeString(p.first());b.writeString(p.second());},b->new CharacterActionPayload(b.readString(24),b.readString(96),b.readString(64)));
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
