package com.aetheria.skills;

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

class PlayerSkillDataTest {

    @Test
    @DisplayName("estado inicial comeca com o no raiz e sem skills liberadas")
    void startingIsRootOnly() {
        PlayerSkillData data = PlayerSkillData.starting();
        assertEquals(List.of(), data.learned());
        assertEquals(List.of("awaken"), data.nodes());
        assertTrue(data.isNodeUnlocked("awaken"));
        assertFalse(data.isLearned("echo_strike"));
        assertEquals(3, data.skillPoints());
        assertEquals(0, data.remainingCooldown("echo_strike", 0));
    }

    @Test
    @DisplayName("cooldown conta a partir do tick absoluto")
    void cooldownUsesAbsoluteTick() {
        PlayerSkillData data = PlayerSkillData.starting().withCooldown("echo_strike", 100);
        assertEquals(100, data.remainingCooldown("echo_strike", 0));
        assertEquals(50, data.remainingCooldown("echo_strike", 50));
        assertEquals(0, data.remainingCooldown("echo_strike", 100));
        assertEquals(0, data.remainingCooldown("echo_strike", 500));
    }

    @Test
    @DisplayName("toggle liga e desliga sem duplicar")
    void toggleIsIdempotent() {
        PlayerSkillData data = PlayerSkillData.starting();
        PlayerSkillData on = data.withToggle("stone_skin", true).withToggle("stone_skin", true);
        assertEquals(List.of("stone_skin"), on.toggles());
        assertTrue(on.isToggled("stone_skin"));

        PlayerSkillData off = on.withToggle("stone_skin", false);
        assertFalse(off.isToggled("stone_skin"));
        assertEquals(List.of(), off.toggles());
    }

    @Test
    @DisplayName("aprender a mesma skill duas vezes nao duplica")
    void learnIsIdempotent() {
        PlayerSkillData data = PlayerSkillData.starting().withLearned("echo_strike");
        assertEquals(1, data.learned().size());
        assertEquals(1, data.withLearned("echo_strike").learned().size());
    }

    @Test
    @DisplayName("codec preserva pontos, aprendidas, toggles, cooldowns e nos")
    void codecRoundTrip() {
        PlayerSkillData original = new PlayerSkillData(7, List.of("echo_strike", "charge"),
                List.of("stone_skin"), Map.of("charge", 1234L), List.of("awaken", "iron_edge"));

        JsonElement json = PlayerSkillData.CODEC.encodeStart(JsonOps.INSTANCE, original)
                .result().orElseThrow(() -> new AssertionError("falha ao encodar"));
        PlayerSkillData decoded = PlayerSkillData.CODEC.parse(JsonOps.INSTANCE, json)
                .result().orElseThrow(() -> new AssertionError("falha ao decodificar"));

        assertEquals(original, decoded);
    }

    @Test
    @DisplayName("json vazio vira estado padrao sem quebrar")
    void emptyJsonFallsBackToDefaults() {
        PlayerSkillData decoded = PlayerSkillData.CODEC.parse(JsonOps.INSTANCE, new JsonObject())
                .result().orElseThrow();
        assertEquals(3, decoded.skillPoints());
        assertEquals(List.of(), decoded.learned());
        assertEquals(List.of("awaken"), decoded.nodes());
        assertEquals(0, decoded.remainingCooldown("qualquer", 0));
    }
}
