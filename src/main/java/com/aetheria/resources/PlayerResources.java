package com.aetheria.resources;

import com.aetheria.stats.StatMath;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Recursos momentaneos do jogador: vigor e mana.
 *
 * <p>Separado de {@code PlayerStats} porque muda a cada tick. Manter os dois no mesmo
 * record faria o estado persistente ser regravado 20 vezes por segundo.</p>
 */
public record PlayerResources(double vigor, double mana, long lastUseTick) {

    /** Ultimo uso "muito tempo atras", para a regeneracao valer ja no primeiro tick. */
    public static final long NO_RECENT_USE = -100_000L;

    public static final PlayerResources FULL =
            new PlayerResources(StatMath.MAX_VIGOR, StatMath.BASE_MANA, NO_RECENT_USE);

    public static final Codec<PlayerResources> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("schema_version", 0).forGetter(value -> 1),
            Codec.DOUBLE.optionalFieldOf("vigor", StatMath.MAX_VIGOR).forGetter(PlayerResources::vigor),
            Codec.DOUBLE.optionalFieldOf("mana", StatMath.BASE_MANA).forGetter(PlayerResources::mana),
            Codec.LONG.optionalFieldOf("last_use_tick", NO_RECENT_USE).forGetter(PlayerResources::lastUseTick)
    ).apply(instance, (version,vigor,mana,last) -> new PlayerResources(vigor,mana,last)));

    public PlayerResources withVigor(double value, double max) {
        return new PlayerResources(clamp(value, max), this.mana, this.lastUseTick);
    }

    public PlayerResources withMana(double value, double max) {
        return new PlayerResources(this.vigor, clamp(value, max), this.lastUseTick);
    }

    public PlayerResources withLastUseTick(long tick) {
        return new PlayerResources(this.vigor, this.mana, tick);
    }

    private static double clamp(double value, double max) {
        return Math.max(0.0, Math.min(max, value));
    }
}
