package com.aetheria.network;

import com.aetheria.Aetheria;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Pedido do cliente para conjurar uma habilidade.
 *
 * <p>Carrega o id da skill e a mira: o id da entidade sob a trava de mira ({@code -1} sem trava) e se a
 * assistencia leve de mira esta ligada nas opcoes. Nada de custo, dano ou cooldown vem do cliente, e o
 * alvo travado e so uma sugestao: o servidor confere distancia, angulo e linha de visao antes de usa-lo.
 * A direcao do olhar nao viaja aqui: o servidor ja a recebe a cada tick e usa a do instante em que a
 * habilidade e solta, nao a do aperto da tecla.</p>
 */
public record CastSkillPayload(String skillId, int lock, boolean assist) implements CustomPayload {

    /** Sem trava e com a assistencia padrao. */
    public CastSkillPayload(String skillId) {
        this(skillId, -1, true);
    }

    public static final Id<CastSkillPayload> ID =
            new Id<>(Identifier.of(Aetheria.MOD_ID, "cast_skill"));

    public static final PacketCodec<RegistryByteBuf, CastSkillPayload> CODEC = PacketCodec.of(
            (payload, buffer) -> {
                buffer.writeString(payload.skillId());
                buffer.writeVarInt(payload.lock() + 1);
                buffer.writeBoolean(payload.assist());
            },
            buffer -> new CastSkillPayload(buffer.readString(), Math.max(-1, buffer.readVarInt() - 1), buffer.readBoolean()));

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
