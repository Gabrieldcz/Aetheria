package com.aetheria.network;
import net.minecraft.network.*;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/**
 * Um visual de habilidade de jogador (veja character.AbilityFx para os tipos). O cliente o anima a cada frame a partir desta
 * única mensagem: os projéteis são simulados a partir da velocidade de lançamento, então o servidor nunca transmite posições.
 * entity &gt;= 0 faz o efeito seguir aquela entidade; id permite que uma mensagem END posterior encerre um projétil ou uma armadilha.
 */
public record AbilityFxPayload(int kind,int id,int entity,Vec3d from,Vec3d to,float radius,int color,int style,int delay,int duration) implements CustomPayload {
    public static final Id<AbilityFxPayload> ID=new Id<>(Identifier.of("aetheria","ability_fx"));
    public static final PacketCodec<RegistryByteBuf,AbilityFxPayload> CODEC=PacketCodec.of((p,b)->{
        b.writeByte(p.kind());b.writeVarInt(p.id());b.writeVarInt(p.entity()+1);
        b.writeDouble(p.from().x);b.writeDouble(p.from().y);b.writeDouble(p.from().z);b.writeDouble(p.to().x);b.writeDouble(p.to().y);b.writeDouble(p.to().z);
        b.writeFloat(p.radius());b.writeInt(p.color());b.writeVarInt(p.style());b.writeVarInt(p.delay());b.writeVarInt(p.duration());
    },b->{
        int kind=b.readByte(),id=b.readVarInt(),entity=b.readVarInt()-1;Vec3d from=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());Vec3d to=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());
        float radius=b.readFloat();int color=b.readInt(),style=b.readVarInt(),delay=b.readVarInt(),duration=b.readVarInt();
        if(!Float.isFinite(radius)||duration<0||duration>1200||delay<0||delay>400)throw new IllegalArgumentException("Ability fx");
        return new AbilityFxPayload(kind,id,entity,from,to,Math.clamp(radius,0,32),color,style,delay,duration);
    });
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
