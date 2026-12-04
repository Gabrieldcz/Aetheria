package com.aetheria.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * One number to float above an entity, sent only to the player who caused it. {@code flags}: bits 0-3 the element
 * (see {@link #element}), bit 4 a critical hit, bit 5 an elemental reaction, bit 6 healing instead of damage.
 */
public record DamageNumberPayload(int entity,float amount,int flags) implements CustomPayload {
    public static final Id<DamageNumberPayload> ID=new Id<>(Identifier.of("aetheria","damage_number"));
    public static final int PHYSICAL=0,FIRE=1,EARTH=2,WATER=3,AIR=4,ICE=5,VOID=6,STORM=7,ARCANE=8,NATURE=9,CRIT=16,REACTION=32,HEAL=64;
    public static final PacketCodec<RegistryByteBuf,DamageNumberPayload> CODEC=PacketCodec.of(
        (p,b)->{b.writeVarInt(p.entity);b.writeFloat(p.amount);b.writeByte(p.flags);},
        b->{int id=b.readVarInt();float amount=b.readFloat();int flags=b.readByte()&0x7F;return new DamageNumberPayload(id,Float.isFinite(amount)?Math.clamp(amount,0,100000):0,flags);});
    public int element(){return flags&15;}
    public boolean crit(){return (flags&CRIT)!=0;}
    public boolean reaction(){return (flags&REACTION)!=0;}
    public boolean heal(){return (flags&HEAL)!=0;}
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
