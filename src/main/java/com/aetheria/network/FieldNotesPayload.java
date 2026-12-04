package com.aetheria.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import java.util.*;

/** Só as observações são sincronizadas. A amostragem e as recompensas continuam autoritativas no servidor. */
public record FieldNotesPayload(Set<String> discovered,Set<String> defeated) implements CustomPayload {
    public static final Id<FieldNotesPayload> ID=new Id<>(Identifier.of("aetheria","field_notes"));
    public static final PacketCodec<RegistryByteBuf,FieldNotesPayload> CODEC=PacketCodec.of((p,b)->{write(b,p.discovered());write(b,p.defeated());},b->new FieldNotesPayload(read(b),read(b)));
    public FieldNotesPayload{discovered=Set.copyOf(discovered);defeated=Set.copyOf(defeated);}
    private static void write(RegistryByteBuf b,Set<String> ids){if(ids.size()>512)throw new IllegalArgumentException("Too many field entries");b.writeVarInt(ids.size());for(String id:ids)b.writeString(id,96);}
    private static Set<String> read(RegistryByteBuf b){int size=b.readVarInt();if(size<0||size>512)throw new IllegalArgumentException("Invalid field entry count");var out=new HashSet<String>();for(int n=0;n<size;n++)out.add(b.readString(96));return Set.copyOf(out);}
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
