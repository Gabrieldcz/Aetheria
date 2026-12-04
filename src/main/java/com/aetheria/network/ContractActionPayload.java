package com.aetheria.network;
import net.minecraft.network.*;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
public record ContractActionPayload(String action,String id) implements CustomPayload {
    public static final Id<ContractActionPayload> ID=new Id<>(Identifier.of("aetheria","contract_action"));
    public static final PacketCodec<RegistryByteBuf,ContractActionPayload> CODEC=PacketCodec.of((p,b)->{b.writeString(p.action());b.writeString(p.id());},b->new ContractActionPayload(b.readString(16),b.readString(32)));
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
