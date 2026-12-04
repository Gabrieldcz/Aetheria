package com.aetheria.skills;

import com.aetheria.resources.CostType;
import com.aetheria.resources.PlayerResources;
import com.aetheria.resources.ResourceService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Regras de decisao da conjuracao, sem servidor rodando.
 *
 * <p>O ponto central: a checagem de recarga vem antes da de recurso. Inverter a ordem
 * faz o jogador pagar mana por uma habilidade que nem vai disparar.</p>
 */
class SkillCastRulesTest {

    private final SkillDefinition bolt = Skills.ARCANE_BOLT;

    private PlayerSkillData learned() {
        return new PlayerSkillData(3, List.of(bolt.id()), List.of(), Map.of(), List.of("awaken"));
    }

    private PlayerSkillData notLearned() {
        return new PlayerSkillData(3, List.of("charge"), List.of(), Map.of(), List.of("awaken"));
    }

    @Test
    @DisplayName("skill nao aprendida e recusada mesmo com recurso cheio")
    void rejectsUnknownSkill() {
        assertEquals(SkillService.CastResult.NOT_LEARNED,
                SkillService.resolveCast(bolt, notLearned(), 0, true));
    }

    @Test
    @DisplayName("recarga ativa vence recurso disponivel")
    void cooldownWins() {
        assertEquals(SkillService.CastResult.ON_COOLDOWN,
                SkillService.resolveCast(bolt, learned(), 37, true));
    }

    @Test
    @DisplayName("sem recurso e recusado quando nao ha recarga")
    void noResource() {
        assertEquals(SkillService.CastResult.NOT_ENOUGH_RESOURCE,
                SkillService.resolveCast(bolt, learned(), 0, false));
    }

    @Test
    @DisplayName("recarga tem precedencia sobre falta de recurso")
    void cooldownBeforeResource() {
        assertEquals(SkillService.CastResult.ON_COOLDOWN,
                SkillService.resolveCast(bolt, learned(), 5, false));
    }

    @Test
    @DisplayName("tudo ok libera a conjuracao")
    void allGood() {
        assertEquals(SkillService.CastResult.OK,
                SkillService.resolveCast(bolt, learned(), 0, true));
    }

    @Test
    @DisplayName("saldo de recurso compara com o custo exato")
    void resourceBalance() {
        PlayerResources lowMana = new PlayerResources(100.0, 9.9, 0);
        PlayerResources enoughMana = new PlayerResources(100.0, 10.0, 0);

        assertEquals(false, ResourceService.canPay(lowMana, CostType.MANA, 10.0));
        assertEquals(true, ResourceService.canPay(enoughMana, CostType.MANA, 10.0));
        assertEquals(true, ResourceService.canPay(lowMana, CostType.VIGOR, 100.0));
        assertEquals(true, ResourceService.canPay(new PlayerResources(0, 0, 0), CostType.NONE, 50.0));
    }
}
