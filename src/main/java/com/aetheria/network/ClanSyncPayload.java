package com.aetheria.network;

import com.aetheria.Aetheria;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Retrato Servidor -> Cliente do clã do jogador (ou convite pendente) para abrir/atualizar a ClanScreen. */
public record ClanSyncPayload(
        String clanName,
        String motto,
        int color,
        boolean leader,
        String pendingClan,
        String pendingFrom,
        List<Member> members,
        List<String> inviteCandidates
) implements CustomPayload {
    public record Member(UUID id, String name, String vocation, int level, String dimension, boolean online, boolean leader) {}

    public static final Id<ClanSyncPayload> ID = new Id<>(Identifier.of(Aetheria.MOD_ID, "clan_sync"));
    public static final PacketCodec<RegistryByteBuf, ClanSyncPayload> CODEC = PacketCodec.of(
            (v, buf) -> {
                buf.writeString(v.clanName(), 32);
                buf.writeString(v.motto(), 64);
                buf.writeInt(v.color());
                buf.writeBoolean(v.leader());
                buf.writeString(v.pendingClan(), 32);
                buf.writeString(v.pendingFrom(), 32);
                buf.writeVarInt(v.members().size());
                for (Member m : v.members()) {
                    buf.writeUuid(m.id());
                    buf.writeString(m.name(), 32);
                    buf.writeString(m.vocation(), 32);
                    buf.writeVarInt(m.level());
                    buf.writeString(m.dimension(), 48);
                    buf.writeBoolean(m.online());
                    buf.writeBoolean(m.leader());
                }
                buf.writeVarInt(v.inviteCandidates().size());
                for (String c : v.inviteCandidates()) buf.writeString(c, 32);
            },
            buf -> {
                String clanName = buf.readString(32);
                String motto = buf.readString(64);
                int color = buf.readInt();
                boolean leader = buf.readBoolean();
                String pendingClan = buf.readString(32);
                String pendingFrom = buf.readString(32);
                int mn = Math.min(24, buf.readVarInt());
                List<Member> members = new ArrayList<>(mn);
                for (int i = 0; i < mn; i++) {
                    members.add(new Member(buf.readUuid(), buf.readString(32), buf.readString(32), buf.readVarInt(),
                            buf.readString(48), buf.readBoolean(), buf.readBoolean()));
                }
                int cn = Math.min(24, buf.readVarInt());
                List<String> cands = new ArrayList<>(cn);
                for (int i = 0; i < cn; i++) cands.add(buf.readString(32));
                return new ClanSyncPayload(clanName, motto, color, leader, pendingClan, pendingFrom, members, cands);
            }
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
