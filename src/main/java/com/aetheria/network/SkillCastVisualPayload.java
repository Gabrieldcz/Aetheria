package com.aetheria.network;
import net.minecraft.network.*;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import java.util.UUID;
public record SkillCastVisualPayload(UUID player,String ability,long started,int duration,int cooldown) implements CustomPayload {
    public static final Id<SkillCastVisualPayload> ID=new Id<>(Identifier.of("aetheria","skill_cast_visual"));
    public static final PacketCodec<RegistryByteBuf,SkillCastVisualPayload> CODEC=PacketCodec.of((p,b)->{b.writeUuid(p.player());b.writeString(p.ability());b.writeLong(p.started());b.writeVarInt(p.duration());b.writeVarInt(p.cooldown());},b->new SkillCastVisualPayload(b.readUuid(),b.readString(96),b.readLong(),b.readVarInt(),b.readVarInt()));
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
