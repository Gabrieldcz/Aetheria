package com.aetheria.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Definições escritas pelo servidor, enviadas antes do progresso do jogador. */
public record QuestCatalogPayload(String json,String locations) implements CustomPayload {
    public QuestCatalogPayload(String json){this(json,"{}");}
    public static final Id<QuestCatalogPayload> ID = new Id<>(Identifier.of("aetheria", "quest_catalog"));
    public static final PacketCodec<RegistryByteBuf, QuestCatalogPayload> CODEC = PacketCodec.of(
            (p, b) -> {b.writeString(p.json, 262144);b.writeString(p.locations,32768);}, b -> new QuestCatalogPayload(b.readString(262144),b.readString(32768)));
    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
