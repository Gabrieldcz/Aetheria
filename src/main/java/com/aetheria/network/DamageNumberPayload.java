package com.aetheria.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Um número para flutuar acima de uma entidade, enviado só ao jogador que o causou. {@code flags}: bits 0-3 o elemento
 * (veja {@link #element}), bit 4 um acerto crítico, bit 5 uma reação elemental, bit 6 cura em vez de dano.
 * {@code reactionKind} is the reaction that went off, as {@code ComboRules.Kind} ordinal + 1 (0 for none): its number
 * takes the reaction's own colour.
 */
public record DamageNumberPayload(int entity,float amount,int flags,int reactionKind) implements CustomPayload {
    public DamageNumberPayload(int entity,float amount,int flags){this(entity,amount,flags,0);}
    public static final Id<DamageNumberPayload> ID=new Id<>(Identifier.of("aetheria","damage_number"));
    public static final int PHYSICAL=0,FIRE=1,EARTH=2,WATER=3,AIR=4,ICE=5,VOID=6,STORM=7,ARCANE=8,NATURE=9,CRIT=16,REACTION=32,HEAL=64;
    public static final PacketCodec<RegistryByteBuf,DamageNumberPayload> CODEC=PacketCodec.of(
        (p,b)->{b.writeVarInt(p.entity);b.writeFloat(p.amount);b.writeByte(p.flags);b.writeByte(p.reactionKind);},
        b->{int id=b.readVarInt();float amount=b.readFloat();int flags=b.readByte()&0x7F;int reaction=b.readByte()&0x1F;return new DamageNumberPayload(id,Float.isFinite(amount)?Math.clamp(amount,0,100000):0,flags,reaction);});
    public int element(){return flags&15;}
    public boolean crit(){return (flags&CRIT)!=0;}
    public boolean reaction(){return (flags&REACTION)!=0;}
    public boolean heal(){return (flags&HEAL)!=0;}
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
