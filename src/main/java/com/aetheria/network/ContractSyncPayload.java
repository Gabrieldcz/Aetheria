package com.aetheria.network;
import net.minecraft.network.*;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import java.util.*;
/** village/capital: ids das ofertas de hoje por quadro; capitalOpen: o jogador está em Valcoroa; open: um quadro que o cliente deve mostrar agora ("" = só atualizar). */
public record ContractSyncPayload(long day,String active,int progress,List<String> claimed,List<String> village,List<String> capital,boolean capitalOpen,int total,String open) implements CustomPayload {
    public static final Id<ContractSyncPayload> ID=new Id<>(Identifier.of("aetheria","contract_sync"));
    private static void ids(RegistryByteBuf b,List<String> ids){b.writeCollection(ids,(bb,id)->bb.writeString(id));}
    public static final PacketCodec<RegistryByteBuf,ContractSyncPayload> CODEC=PacketCodec.of((p,b)->{b.writeLong(p.day());b.writeString(p.active());b.writeVarInt(p.progress());ids(b,p.claimed());ids(b,p.village());ids(b,p.capital());b.writeBoolean(p.capitalOpen());b.writeVarInt(p.total());b.writeString(p.open());},
        b->new ContractSyncPayload(b.readLong(),b.readString(32),b.readVarInt(),b.readList(bb->bb.readString(32)),b.readList(bb->bb.readString(32)),b.readList(bb->bb.readString(32)),b.readBoolean(),b.readVarInt(),b.readString(16)));
    public ContractSyncPayload {claimed=List.copyOf(claimed);village=List.copyOf(village);capital=List.copyOf(capital);}
    public static ContractSyncPayload empty(){return new ContractSyncPayload(0,"",0,List.of(),List.of(),List.of(),false,0,"");}
    public ContractSyncPayload opening(String board){return new ContractSyncPayload(day,active,progress,claimed,village,capital,capitalOpen,total,board);}
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
