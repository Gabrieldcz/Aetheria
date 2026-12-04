package com.aetheria.tree;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Regras de desbloqueio da arvore.
 *
 * <p>A ordem de precedencia importa: ja desbloqueado vence nivel, que vence pre-requisito,
 * que vence pontos. Inverter isso entrega mensagens erradas ao jogador.</p>
 */
class TreeRulesTest {

    private final TreeNode ironEdge = SkillTree.byId("iron_edge").orElseThrow();
    private final TreeNode ironRush = SkillTree.byId("iron_rush").orElseThrow();
    private final TreeNode eclipse = SkillTree.byId("veil_eclipse").orElseThrow();

    @Test
    @DisplayName("no ja desbloqueado e recusado primeiro")
    void alreadyUnlocked() {
        assertEquals(TreeRules.Result.ALREADY_UNLOCKED,
                TreeRules.check(ironEdge, Set.of("awaken", "iron_edge"), 0, 1));
    }

    @Test
    @DisplayName("nivel insuficiente vem antes de pre-requisito")
    void levelBeforePrerequisite() {
        assertEquals(TreeRules.Result.LEVEL_TOO_LOW,
                TreeRules.check(eclipse, Set.of(), 99, 1));
    }

    @Test
    @DisplayName("pre-requisito ausente bloqueia mesmo com pontos")
    void missingPrerequisite() {
        assertEquals(TreeRules.Result.MISSING_PREREQUISITE,
                TreeRules.check(ironRush, Set.of("awaken"), 99, 20));
    }

    @Test
    @DisplayName("pontos insuficientes e o ultimo filtro")
    void notEnoughPoints() {
        assertEquals(TreeRules.Result.NOT_ENOUGH_POINTS,
                TreeRules.check(ironEdge, Set.of("awaken"), 0, 1));
    }

    @Test
    @DisplayName("com pre-requisito, nivel e pontos, libera")
    void ok() {
        assertEquals(TreeRules.Result.OK,
                TreeRules.check(ironEdge, Set.of("awaken"), 1, 1));
    }

    @Test
    @DisplayName("custo exato de pontos libera; um a menos nao")
    void exactCostBoundary() {
        assertEquals(TreeRules.Result.NOT_ENOUGH_POINTS,
                TreeRules.check(ironEdge, Set.of("awaken"), 0, 1));
        assertEquals(TreeRules.Result.OK,
                TreeRules.check(ironEdge, Set.of("awaken"), 1, 1));
    }

    @Test
    @DisplayName("estado visual distingue desbloqueado, disponivel e bloqueado")
    void visualStates() {
        Set<String> unlocked = Set.of("awaken");
        assertEquals(TreeRules.VisualState.UNLOCKED,
                TreeRules.visualState(ironEdge, Set.of("awaken", "iron_edge"), 0, 1));
        assertEquals(TreeRules.VisualState.AVAILABLE,
                TreeRules.visualState(ironEdge, unlocked, 1, 1));
        assertEquals(TreeRules.VisualState.LOCKED,
                TreeRules.visualState(ironRush, unlocked, 99, 20));
    }

    @Test
    @DisplayName("pre-requisito composto exige todos os nos")
    void allPrerequisitesRequired() {
        TreeNode synthetic = new TreeNode("teste", com.aetheria.skills.SkillPath.IRON, 2, 1, 1,
                List.of("iron_edge", "iron_hide"), NodeEffect.NONE);
        assertEquals(TreeRules.Result.MISSING_PREREQUISITE,
                TreeRules.check(synthetic, Set.of("awaken", "iron_edge"), 5, 5));
        assertEquals(TreeRules.Result.OK,
                TreeRules.check(synthetic, Set.of("awaken", "iron_edge", "iron_hide"), 5, 5));
    }
}
