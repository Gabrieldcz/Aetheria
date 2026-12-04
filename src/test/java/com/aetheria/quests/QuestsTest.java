package com.aetheria.quests;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Integridade do catalogo de missoes. */
class QuestsTest {

    @Test
    @DisplayName("catalogo tem 25 missoes")
    void size() {
        assertEquals(25, Quests.all().size());
    }

    @Test
    @DisplayName("ids unicos e em snake_case")
    void idsAreValid() {
        Set<String> seen = new HashSet<>();
        for (QuestDefinition definition : Quests.all()) {
            assertTrue(seen.add(definition.id()), "id duplicado: " + definition.id());
            assertEquals(definition.id().toLowerCase(), definition.id());
            assertFalse(definition.id().contains(" "));
        }
    }

    @Test
    @DisplayName("todo pre-requisito existe e aponta para tier menor")
    void prerequisitesAreConsistent() {
        for (QuestDefinition definition : Quests.all()) {
            for (String prerequisite : definition.prerequisites()) {
                QuestDefinition parent = Quests.byId(prerequisite)
                        .orElseThrow(() -> new AssertionError("pre-requisito orfao: " + prerequisite));
                assertTrue(parent.tier() < definition.tier(),
                        "pre-requisito de tier invalido em " + definition.id());
            }
        }
    }

    @Test
    @DisplayName("existe exatamente uma missao inicial sem pre-requisito")
    void singleRoot() {
        long roots = Quests.all().stream().filter(definition -> definition.prerequisites().isEmpty()).count();
        assertEquals(1, roots);
    }

    @Test
    @DisplayName("toda missao tem objetivo e recompensa de XP")
    void objectivesAndRewards() {
        for (QuestDefinition definition : Quests.all()) {
            assertFalse(definition.objectives().isEmpty(), "sem objetivo: " + definition.id());
            assertTrue(definition.rewardItem() != null && definition.rewardCount() > 0);
            assertTrue(definition.objectives().stream().noneMatch(o -> o.target().contains("debug")));
            assertTrue(definition.rewardXp() > 0, "sem XP de recompensa: " + definition.id());
        }
    }

    @Test
    @DisplayName("toda missao e alcancavel a partir da raiz")
    void allReachable() {
        Set<String> reachable = new HashSet<>();
        boolean changed = true;
        while (changed) {
            changed = false;
            for (QuestDefinition definition : Quests.all()) {
                if (reachable.contains(definition.id())) {
                    continue;
                }
                if (reachable.containsAll(definition.prerequisites())) {
                    reachable.add(definition.id());
                    changed = true;
                }
            }
        }
        assertEquals(Quests.all().size(), reachable.size(), "existe missao inalcancavel");
    }

    @Test
    @DisplayName("os quatro tipos de objetivo estao representados")
    void objectiveTypesCovered() {
        Set<QuestObjectiveType> types = new HashSet<>();
        Quests.all().forEach(definition ->
                definition.objectives().forEach(objective -> types.add(objective.type())));
        assertEquals(Set.of(QuestObjectiveType.KILL_MOB, QuestObjectiveType.COLLECT_ITEM,
                QuestObjectiveType.REACH_LEVEL, QuestObjectiveType.CLEAR_TRIAL, QuestObjectiveType.VISIT_BIOME, QuestObjectiveType.VISIT_STRUCTURE), types);
    }

    @Test
    @DisplayName("a missao da provacao aponta para uma provacao existente")
    void trialQuestReferencesExistingTrial() {
        QuestDefinition definition = Quests.byId("provacao_da_mata").orElseThrow();
        QuestObjective objective = definition.objectives().get(0);
        assertEquals(QuestObjectiveType.CLEAR_TRIAL, objective.type());
        assertTrue(com.aetheria.trial.Trials.byId(objective.target()).isPresent(),
                "provacao inexistente: " + objective.target());
    }
}
