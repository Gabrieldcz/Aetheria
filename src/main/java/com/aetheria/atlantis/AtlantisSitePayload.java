package com.aetheria.atlantis;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

/** Onde fica Atlântida e quanto sua construção já avançou: comanda a ambientação do cliente perto da cidade (e o QA). */
public record AtlantisSitePayload(BlockPos center,boolean built,float progress,long leaks) implements CustomPayload {
 public static final Id<AtlantisSitePayload> ID=new Id<>(Identifier.of("aetheria","atlantis_site"));
 public static final PacketCodec<RegistryByteBuf,AtlantisSitePayload> CODEC=PacketCodec.of((p,b)->{b.writeLong(p.center.asLong());b.writeBoolean(p.built);b.writeFloat(p.progress);b.writeVarLong(p.leaks);},
  b->new AtlantisSitePayload(BlockPos.fromLong(b.readLong()),b.readBoolean(),b.readFloat(),b.readVarLong()));
 @Override public Id<? extends CustomPayload> getId(){return ID;}
}
