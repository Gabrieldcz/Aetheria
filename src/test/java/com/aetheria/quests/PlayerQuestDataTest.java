package com.aetheria.quests;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerQuestDataTest {

    @Test
    @DisplayName("estado vazio nao tem missoes")
    void emptyState() {
        PlayerQuestData data = PlayerQuestData.empty();
        assertTrue(data.active().isEmpty());
        assertTrue(data.claimed().isEmpty());
        assertFalse(data.isActive("despertar"));
        assertFalse(data.isClaimed("despertar"));
        assertEquals(0, data.progress("despertar", 0));
    }

    @Test
    @DisplayName("chave de progresso combina missao e indice do objetivo")
    void progressKey() {
        assertEquals("despertar#0", PlayerQuestData.key("despertar", 0));
        assertEquals("cacador#2", PlayerQuestData.key("cacador", 2));
    }

    @Test
    @DisplayName("progresso negativo e normalizado para zero")
    void negativeProgressClamped() {
        PlayerQuestData data = PlayerQuestData.empty().withProgress("cacador", 0, -5);
        assertEquals(0, data.progress("cacador", 0));
    }

    @Test
    @DisplayName("ativar e resgatar sao idempotentes")
    void activeAndClaimedAreIdempotent() {
        PlayerQuestData data = PlayerQuestData.empty()
                .withActive("despertar").withActive("despertar")
                .withClaimed("despertar").withClaimed("despertar");
        assertEquals(1, data.active().size());
        assertEquals(1, data.claimed().size());
    }

    @Test
    @DisplayName("remover da ativa nao apaga o progresso")
    void removingActiveKeepsProgress() {
        PlayerQuestData data = PlayerQuestData.empty()
                .withActive("despertar")
                .withProgress("despertar", 0, 1)
                .withoutActive("despertar");
        assertFalse(data.isActive("despertar"));
        assertEquals(1, data.progress("despertar", 0));
    }

    @Test
    @DisplayName("codec preserva ativas, resgatadas e progresso")
    void codecRoundTrip() {
        PlayerQuestData original = new PlayerQuestData(
                List.of("cacador"), List.of("despertar"), Map.of("cacador#0", 3));

        JsonElement json = PlayerQuestData.CODEC.encodeStart(JsonOps.INSTANCE, original)
                .result().orElseThrow(() -> new AssertionError("falha ao encodar"));
        PlayerQuestData decoded = PlayerQuestData.CODEC.parse(JsonOps.INSTANCE, json)
                .result().orElseThrow(() -> new AssertionError("falha ao decodificar"));

        assertEquals(original, decoded);
    }

    @Test
    @DisplayName("json vazio vira estado vazio")
    void emptyJson() {
        PlayerQuestData decoded = PlayerQuestData.CODEC.parse(JsonOps.INSTANCE, new JsonObject())
                .result().orElseThrow();
        assertEquals(PlayerQuestData.empty(), decoded);
    }
}
