package com.aetheria.stats;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Garante que o estado do jogador sobrevive a serializacao — a base do "relog preserva".
 */
class PlayerStatsCodecTest {

    @Test
    @DisplayName("ida e volta pelo codec preserva todos os campos")
    void roundTripPreservesEverything() {
        PlayerStats original = new PlayerStats(12, 18, 7, 22, 9, 14, 4200, 3, 5);

        JsonElement json = PlayerStats.CODEC.encodeStart(JsonOps.INSTANCE, original)
                .result().orElseThrow(() -> new AssertionError("falha ao encodar"));

        PlayerStats decoded = PlayerStats.CODEC.parse(JsonOps.INSTANCE, json)
                .result().orElseThrow(() -> new AssertionError("falha ao decodificar"));

        assertEquals(original, decoded);
    }

    @Test
    @DisplayName("json vazio produz o estado inicial")
    void emptyJsonFallsBackToDefaults() {
        PlayerStats decoded = PlayerStats.CODEC.parse(JsonOps.INSTANCE, new JsonObject())
                .result().orElseThrow();

        assertEquals(PlayerStats.STARTING, decoded);
    }

    @Test
    @DisplayName("campo ausente usa o padrao sem derrubar o decode")
    void partialJsonUsesDefaults() {
        JsonObject json = new JsonObject();
        json.addProperty("strength", 25);

        PlayerStats decoded = PlayerStats.CODEC.parse(JsonOps.INSTANCE, json)
                .result().orElseThrow();

        assertEquals(25, decoded.strength());
        assertEquals(StatMath.BASE, decoded.vitality());
        assertEquals(1, decoded.level());
    }
}
