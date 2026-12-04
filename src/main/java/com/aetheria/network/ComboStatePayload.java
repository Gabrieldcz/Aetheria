package com.aetheria.network;
import com.aetheria.util.ComboStateMask;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
/** O conjunto completo de estados elementais num inimigo, enviado só quando muda: um bit por estado e os ticks que restam
 *  a cada um (um varint por bit ligado, em ordem ordinal). Uma máscara zero significa que o conjunto foi consumido ou limpo. */
public record ComboStatePayload(int entityId,int mask,int[] ticks) implements CustomPayload {
    public static final Id<ComboStatePayload> ID=new Id<>(Identifier.of("aetheria","combo_state"));
    public static final PacketCodec<RegistryByteBuf,ComboStatePayload> CODEC=PacketCodec.of((p,b)->{b.writeVarInt(p.entityId);b.writeVarInt(p.mask&ComboStateMask.ALL);int n=Integer.bitCount(p.mask&ComboStateMask.ALL);for(int i=0;i<n;i++)b.writeVarInt(p.ticks!=null&&i<p.ticks.length?p.ticks[i]:0);},
        b->{int id=b.readVarInt(),mask=b.readVarInt()&ComboStateMask.ALL;int[] t=new int[Integer.bitCount(mask)];for(int i=0;i<t.length;i++)t[i]=b.readVarInt();return new ComboStatePayload(id,mask,t);});
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
