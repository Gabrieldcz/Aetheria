package com.aetheria.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Notes of the Traveler's Diary. {@code reset} replaces everything the client knows (on joining); otherwise the notes
 * are added or replace the ones of the same name. {@code announce} asks for the mark in the corner of the screen.
 */
public record DiaryPayload(List<Entry> notes, boolean reset, boolean announce) implements CustomPayload {
    /** One note as the client draws it (see com.aetheria.journey.TravelerDiary.Note). */
    public record Entry(String id, long day, int x, int z, String dimension, String arg) {
    }

    public static final int MAX = 2048;
    public static final Id<DiaryPayload> ID = new Id<>(Identifier.of("aetheria", "diary"));
    public static final PacketCodec<RegistryByteBuf, DiaryPayload> CODEC = PacketCodec.of(DiaryPayload::write, DiaryPayload::read);

    public DiaryPayload {
        notes = List.copyOf(notes);
    }

    private static void write(DiaryPayload p, RegistryByteBuf b) {
        if (p.notes.size() > MAX) throw new IllegalArgumentException("Too many diary notes");
        b.writeBoolean(p.reset);
        b.writeBoolean(p.announce);
        b.writeVarInt(p.notes.size());
        for (var n : p.notes) {
            b.writeString(n.id(), 160);
            b.writeVarLong(n.day());
            b.writeVarInt(n.x());
            b.writeVarInt(n.z());
            b.writeString(n.dimension(), 96);
            b.writeString(n.arg(), 256);
        }
    }

    private static DiaryPayload read(RegistryByteBuf b) {
        boolean reset = b.readBoolean(), announce = b.readBoolean();
        int size = b.readVarInt();
        if (size < 0 || size > MAX) throw new IllegalArgumentException("Invalid diary note count");
        var notes = new ArrayList<Entry>(size);
        for (int i = 0; i < size; i++)
            notes.add(new Entry(b.readString(160), b.readVarLong(), b.readVarInt(), b.readVarInt(), b.readString(96), b.readString(256)));
        return new DiaryPayload(notes, reset, announce);
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
