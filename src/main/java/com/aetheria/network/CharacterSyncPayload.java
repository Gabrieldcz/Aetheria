package com.aetheria.network;
import net.minecraft.network.*;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import java.util.*;
public record CharacterSyncPayload(String vocation,String lineage,List<String> slots,Map<String,Long> cooldowns) implements CustomPayload {
    public CharacterSyncPayload(String c,String l,List<String> s){this(c,l,s,Map.of());}
    /** Os dois conjuntos de habilidades viajam juntos: veja {@link com.aetheria.character.CharacterProfile#SLOTS}. */
    public static final int SLOTS=com.aetheria.character.CharacterProfile.SLOTS;
    public static final Id<CharacterSyncPayload> ID=new Id<>(Identifier.of("aetheria","character_sync"));
    public static final PacketCodec<RegistryByteBuf,CharacterSyncPayload> CODEC=PacketCodec.of((p,b)->{
        b.writeString(p.vocation());b.writeString(p.lineage());for(int i=0;i<SLOTS;i++)b.writeString(p.slots().get(i));b.writeVarInt(p.cooldowns().size());p.cooldowns().forEach((id,end)->{b.writeString(id);b.writeLong(end);});
    },b->{String c=b.readString(64),l=b.readString(64);var slots=new ArrayList<String>();for(int i=0;i<SLOTS;i++)slots.add(b.readString(96));int n=b.readVarInt();if(n<0||n>128)throw new IllegalArgumentException("Cooldown count");var cd=new HashMap<String,Long>();for(int i=0;i<n;i++)cd.put(b.readString(96),b.readLong());return new CharacterSyncPayload(c,l,slots,cd);});
    public CharacterSyncPayload {var safe=new ArrayList<String>();for(int i=0;i<SLOTS;i++)safe.add(i<slots.size()?slots.get(i):"");slots=List.copyOf(safe);cooldowns=Map.copyOf(cooldowns);}
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
