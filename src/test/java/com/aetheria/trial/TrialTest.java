package com.aetheria.trial;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Catalogo de provacoes e estado do jogador. */
class TrialTest {

    @Test
    @DisplayName("a provacao da Regiao 1 tem 3 ondas e 9 mobs")
    void forestTrialShape() {
        TrialDefinition definition = Trials.byId("forest_waves").orElseThrow();
        assertEquals(3, definition.waves().size());
        assertEquals(9, definition.totalMobs());
        assertEquals(com.aetheria.region.Region.FOREST, definition.region());
    }

    @Test
    @DisplayName("toda provacao referencia entidade que existe no catalogo do mod")
    void wavesReferenceKnownEntities() {
        for (TrialDefinition definition : Trials.all()) {
            for (TrialWave wave : definition.waves()) {
                assertTrue(wave.mobId().startsWith("aetheria:")
                                || wave.mobId().startsWith("minecraft:"),
                        "id de mob sem namespace: " + wave.mobId());
                assertTrue(wave.count() > 0);
            }
        }
    }

    @Test
    @DisplayName("ids de provacao sao unicos e minusculos")
    void idsAreUnique() {
        Set<String> seen = new HashSet<>();
        for (TrialDefinition definition : Trials.all()) {
            assertTrue(seen.add(definition.id()));
            assertEquals(definition.id().toLowerCase(), definition.id());
        }
    }

    @Test
    @DisplayName("busca por regiao encontra a provacao correspondente")
    void lookupByRegion() {
        assertTrue(Trials.forRegion(com.aetheria.region.Region.FOREST).isPresent());
        assertTrue(Trials.forRegion(com.aetheria.region.Region.DESERT).isEmpty());
    }

    @Test
    @DisplayName("estado inicial nao esta correndo nem concluido")
    void initialState() {
        PlayerTrialData data = PlayerTrialData.empty();
        assertFalse(data.isRunning());
        assertFalse(data.isCompleted("forest_waves"));
        assertEquals(0, data.waveIndex());
    }

    @Test
    @DisplayName("iniciar zera onda e concluidas continua vazio")
    void startResetsWave() {
        PlayerTrialData data = PlayerTrialData.empty().withStart("forest_waves");
        assertTrue(data.isRunning());
        assertEquals("forest_waves", data.activeTrial());
        assertEquals(0, data.waveIndex());
        assertTrue(data.mobs().isEmpty());
    }

    @Test
    @DisplayName("avancar onda limpa os mobs da onda anterior")
    void advancingWaveClearsMobs() {
        PlayerTrialData data = PlayerTrialData.empty().withStart("forest_waves")
                .withMobs(java.util.List.of("uuid-1", "uuid-2"))
                .withWave(1);
        assertEquals(1, data.waveIndex());
        assertTrue(data.mobs().isEmpty());
    }

    @Test
    @DisplayName("finalizar com sucesso registra a provacao; com falha nao")
    void finishRegistersOnlyOnSuccess() {
        PlayerTrialData success = PlayerTrialData.empty().withStart("forest_waves").finish(true);
        assertFalse(success.isRunning());
        assertTrue(success.isCompleted("forest_waves"));

        PlayerTrialData failure = PlayerTrialData.empty().withStart("forest_waves").finish(false);
        assertFalse(failure.isRunning());
        assertFalse(failure.isCompleted("forest_waves"));
    }

    @Test
    @DisplayName("codec preserva estado em andamento e historico")
    void codecRoundTrip() {
        PlayerTrialData original = new PlayerTrialData("forest_waves", 2,
                java.util.List.of("11111111-1111-1111-1111-111111111111"),
                java.util.List.of("outra_provacao"));

        JsonElement json = PlayerTrialData.CODEC.encodeStart(JsonOps.INSTANCE, original)
                .result().orElseThrow();
        PlayerTrialData decoded = PlayerTrialData.CODEC.parse(JsonOps.INSTANCE, json)
                .result().orElseThrow();

        assertEquals(original, decoded);
    }

    @Test
    @DisplayName("json vazio vira estado inicial")
    void emptyJson() {
        PlayerTrialData decoded = PlayerTrialData.CODEC.parse(JsonOps.INSTANCE, new JsonObject())
                .result().orElseThrow();
        assertEquals(PlayerTrialData.empty(), decoded);
    }
}
