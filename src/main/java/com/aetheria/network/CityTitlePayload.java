package com.aetheria.network;
import net.minecraft.network.*;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
public record CityTitlePayload(String id,String name,String subtitle) implements CustomPayload {
    public static final Id<CityTitlePayload> ID=new Id<>(Identifier.of("aetheria","city_title"));
    public static final PacketCodec<RegistryByteBuf,CityTitlePayload> CODEC=PacketCodec.of((p,b)->{b.writeString(p.id,64);b.writeString(p.name,128);b.writeString(p.subtitle,256);},b->new CityTitlePayload(b.readString(64),b.readString(128),b.readString(256)));
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
