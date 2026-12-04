package com.aetheria.network;

import com.aetheria.Aetheria;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Estado de missoes enviado ao cliente para a tela. */
public record QuestSyncPayload(
        int level,
        List<String> active,
        List<String> claimed,
        Map<String, Integer> progress) implements CustomPayload {

    public static final Id<QuestSyncPayload> ID =
            new Id<>(Identifier.of(Aetheria.MOD_ID, "quest_sync"));

    public static final PacketCodec<RegistryByteBuf, QuestSyncPayload> CODEC = PacketCodec.of(
            (payload, buffer) -> {
                buffer.writeVarInt(payload.level());
                writeList(buffer, payload.active());
                writeList(buffer, payload.claimed());
                buffer.writeVarInt(payload.progress().size());
                for (Map.Entry<String, Integer> entry : payload.progress().entrySet()) {
                    buffer.writeString(entry.getKey());
                    buffer.writeVarInt(entry.getValue());
                }
            },
            buffer -> {
                int level = buffer.readVarInt();
                List<String> active = readList(buffer);
                List<String> claimed = readList(buffer);
                int size = Math.min(buffer.readVarInt(), 4096);
                Map<String, Integer> progress = new LinkedHashMap<>();
                for (int index = 0; index < size; index++) {
                    progress.put(buffer.readString(), buffer.readVarInt());
                }
                return new QuestSyncPayload(level, active, claimed, progress);
            });

    public QuestSyncPayload {
        active = List.copyOf(active);
        claimed = List.copyOf(claimed);
        progress = Map.copyOf(progress);
    }

    private static void writeList(RegistryByteBuf buffer, List<String> values) {
        buffer.writeVarInt(values.size());
        for (String value : values) {
            buffer.writeString(value);
        }
    }

    private static List<String> readList(RegistryByteBuf buffer) {
        int count = Math.min(buffer.readVarInt(), 4096);
        List<String> values = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            values.add(buffer.readString());
        }
        return values;
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
