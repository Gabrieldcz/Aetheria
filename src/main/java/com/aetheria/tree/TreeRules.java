package com.aetheria.tree;

import java.util.Set;

/**
 * Regras de desbloqueio da arvore. Java puro, sem tipos do Minecraft.
 *
 * <p>A ordem das checagens define a mensagem que o jogador recebe. Ela vai do erro mais
 * especifico para o mais generico: ja possui &gt; nivel &gt; pre-requisito &gt; pontos.</p>
 */
public final class TreeRules {

    public enum Result {
        OK,
        UNKNOWN_NODE,
        ALREADY_UNLOCKED,
        LEVEL_TOO_LOW,
        MISSING_PREREQUISITE,
        NOT_ENOUGH_POINTS
    }

    public static boolean prerequisitesMet(TreeNode node, Set<String> unlocked) {
        return unlocked.containsAll(node.prerequisites());
    }

    public static Result check(TreeNode node, Set<String> unlocked, int skillPoints, int level) {
        if (unlocked.contains(node.id())) {
            return Result.ALREADY_UNLOCKED;
        }
        if (level < node.requiredLevel()) {
            return Result.LEVEL_TOO_LOW;
        }
        if (!prerequisitesMet(node, unlocked)) {
            return Result.MISSING_PREREQUISITE;
        }
        if (skillPoints < node.cost()) {
            return Result.NOT_ENOUGH_POINTS;
        }
        return Result.OK;
    }

    /** Estado visual do no, usado pela tela. */
    public enum VisualState {
        UNLOCKED,
        AVAILABLE,
        LOCKED
    }

    public static VisualState visualState(TreeNode node, Set<String> unlocked, int skillPoints, int level) {
        if (unlocked.contains(node.id())) {
            return VisualState.UNLOCKED;
        }
        return check(node, unlocked, skillPoints, level) == Result.OK
                ? VisualState.AVAILABLE
                : VisualState.LOCKED;
    }

    private TreeRules() {
    }
}
