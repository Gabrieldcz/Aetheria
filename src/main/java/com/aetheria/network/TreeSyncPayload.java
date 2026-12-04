package com.aetheria.network;

import com.aetheria.Aetheria;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/** Estado da arvore de habilidades enviado ao cliente (pontos, nivel, nos desbloqueados). */
public record TreeSyncPayload(int skillPoints, int level, List<String> unlocked) implements CustomPayload {

    public static final Id<TreeSyncPayload> ID =
            new Id<>(Identifier.of(Aetheria.MOD_ID, "tree_sync"));

    public static final PacketCodec<RegistryByteBuf, TreeSyncPayload> CODEC = PacketCodec.of(
            (payload, buffer) -> {
                buffer.writeVarInt(payload.skillPoints());
                buffer.writeVarInt(payload.level());
                buffer.writeVarInt(payload.unlocked().size());
                for (String nodeId : payload.unlocked()) {
                    buffer.writeString(nodeId);
                }
            },
            buffer -> {
                int points = buffer.readVarInt();
                int level = buffer.readVarInt();
                int count = Math.min(buffer.readVarInt(), 512);
                List<String> unlocked = new ArrayList<>(count);
                for (int index = 0; index < count; index++) {
                    unlocked.add(buffer.readString());
                }
                return new TreeSyncPayload(points, level, List.copyOf(unlocked));
            });

    public TreeSyncPayload {
        unlocked = List.copyOf(unlocked);
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
