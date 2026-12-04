package com.aetheria.quests;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Maquina de estados das missoes. */
class QuestRulesTest {

    private final QuestDefinition despertar = Quests.byId("despertar").orElseThrow();
    private final QuestDefinition cacador = Quests.byId("cacador").orElseThrow();
    private final QuestDefinition veterano = Quests.byId("veterano").orElseThrow();

    @Test
    @DisplayName("missao sem pre-requisito nasce disponivel; com pre-requisito nasce bloqueada")
    void initialStates() {
        PlayerQuestData empty = PlayerQuestData.empty();
        assertEquals(QuestRules.State.AVAILABLE, QuestRules.state(despertar, empty));
        assertEquals(QuestRules.State.LOCKED, QuestRules.state(cacador, empty));
    }

    @Test
    @DisplayName("ciclo completo: disponivel -> ativa -> completa -> resgatada")
    void fullLifecycle() {
        PlayerQuestData data = PlayerQuestData.empty();

        data = data.withActive("despertar");
        assertEquals(QuestRules.State.ACTIVE, QuestRules.state(despertar, data));

        data = data.withProgress("despertar", 0, 2);
        assertEquals(QuestRules.State.COMPLETED, QuestRules.state(despertar, data));

        data = data.withClaimed("despertar").withoutActive("despertar");
        assertEquals(QuestRules.State.CLAIMED, QuestRules.state(despertar, data));
    }

    @Test
    @DisplayName("resgatar uma missao libera a dependente")
    void claimingUnlocksChild() {
        PlayerQuestData data = PlayerQuestData.empty()
                .withProgress("despertar", 0, 2)
                .withClaimed("despertar");

        assertEquals(QuestRules.State.AVAILABLE, QuestRules.state(cacador, data));
        assertEquals(QuestRules.State.LOCKED, QuestRules.state(veterano, data));
    }

    @Test
    @DisplayName("progresso e limitado pela contagem do objetivo")
    void progressIsClamped() {
        PlayerQuestData data = PlayerQuestData.empty()
                .withActive("despertar")
                .withProgress("despertar", 0, 999);

        assertEquals(1, QuestRules.objectiveProgress(data, despertar, 0));
    }

    @Test
    @DisplayName("nao inicia missao bloqueada nem repetida")
    void startGuards() {
        PlayerQuestData empty = PlayerQuestData.empty();
        assertEquals(QuestRules.StartResult.NOT_AVAILABLE, QuestRules.checkStart(cacador, empty));
        assertEquals(QuestRules.StartResult.OK, QuestRules.checkStart(despertar, empty));

        PlayerQuestData active = empty.withActive("despertar");
        assertEquals(QuestRules.StartResult.ALREADY_ACTIVE, QuestRules.checkStart(despertar, active));

        PlayerQuestData claimed = empty.withClaimed("despertar");
        assertEquals(QuestRules.StartResult.ALREADY_CLAIMED, QuestRules.checkStart(despertar, claimed));
    }

    @Test
    @DisplayName("nao resgata missao incompleta ou inativa")
    void claimGuards() {
        PlayerQuestData empty = PlayerQuestData.empty();
        assertEquals(QuestRules.ClaimResult.NOT_ACTIVE, QuestRules.checkClaim(despertar, empty));

        PlayerQuestData active = empty.withActive("despertar");
        assertEquals(QuestRules.ClaimResult.NOT_COMPLETED, QuestRules.checkClaim(despertar, active));

        PlayerQuestData done = active.withProgress("despertar", 0, 2);
        assertEquals(QuestRules.ClaimResult.OK, QuestRules.checkClaim(despertar, done));

        assertEquals(QuestRules.ClaimResult.ALREADY_CLAIMED,
                QuestRules.checkClaim(despertar, done.withClaimed("despertar")));
    }

    @Test
    @DisplayName("pre-requisito composto exige todos resgatados")
    void multiplePrerequisites() {
        // veterano depende de guardiao E colecionador
        PlayerQuestData onlyOne = PlayerQuestData.empty().withClaimed("guardiao");
        assertEquals(QuestRules.State.LOCKED, QuestRules.state(veterano, onlyOne));

        PlayerQuestData both = onlyOne.withClaimed("colecionador");
        assertEquals(QuestRules.State.AVAILABLE, QuestRules.state(veterano, both));
    }
}
