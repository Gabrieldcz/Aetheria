package com.aetheria.network;

import com.aetheria.Aetheria;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Estado de vigor e mana enviado do servidor para o HUD do cliente. */
public record ResourcesSyncPayload(double vigor, double maxVigor, double mana, double maxMana)
        implements CustomPayload {

    public static final Id<ResourcesSyncPayload> ID =
            new Id<>(Identifier.of(Aetheria.MOD_ID, "resources_sync"));

    public static final PacketCodec<RegistryByteBuf, ResourcesSyncPayload> CODEC = PacketCodec.of(
            (payload, buffer) -> {
                buffer.writeDouble(payload.vigor());
                buffer.writeDouble(payload.maxVigor());
                buffer.writeDouble(payload.mana());
                buffer.writeDouble(payload.maxMana());
            },
            buffer -> new ResourcesSyncPayload(
                    buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble()));

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }

    /** Fracao de vigor no intervalo 0..1, segura para divisao por zero. */
    public double vigorFraction() {
        return this.maxVigor <= 0 ? 0 : Math.max(0.0, Math.min(1.0, this.vigor / this.maxVigor));
    }

    /** Fracao de mana no intervalo 0..1, segura para divisao por zero. */
    public double manaFraction() {
        return this.maxMana <= 0 ? 0 : Math.max(0.0, Math.min(1.0, this.mana / this.maxMana));
    }
}
