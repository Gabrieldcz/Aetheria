package com.aetheria.tree;

import com.aetheria.skills.SkillPath;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.aetheria.tree.NodeEffect.attribute;
import static com.aetheria.tree.NodeEffect.grantSkill;

/**
 * A arvore de habilidades: 1 no central + 6 por caminho = 19 nos.
 *
 * <p>Como no catalogo de skills, os numeros vivem aqui por enquanto e migram para JSON
 * quando a arvore estabilizar.</p>
 */
public final class SkillTree {

    public static final String ROOT_ID = "awaken";

    private static final List<TreeNode> NODES = List.of(
            new TreeNode("awaken", SkillPath.CORE, 0, 0, 1, List.of(), NodeEffect.NONE),

            // ---- Ferro ----
            new TreeNode("iron_edge", SkillPath.IRON, 1, 1, 1, List.of("awaken"), grantSkill("echo_strike")),
            new TreeNode("iron_hide", SkillPath.IRON, 1, 1, 1, List.of("awaken"), grantSkill("stone_skin")),
            new TreeNode("iron_rush", SkillPath.IRON, 2, 2, 1, List.of("iron_edge"), attribute(NodeEffectKind.ATTACK_DAMAGE, 2.0)),
            new TreeNode("iron_bulk", SkillPath.IRON, 2, 2, 1, List.of("iron_hide"), attribute(NodeEffectKind.MAX_HEALTH, 4.0)),
            new TreeNode("iron_wall_node", SkillPath.IRON, 3, 2, 1, List.of("iron_rush"), grantSkill("charge")),
            new TreeNode("iron_break", SkillPath.IRON, 3, 2, 1, List.of("iron_bulk"), attribute(NodeEffectKind.ATTACK_DAMAGE, 4.0)),

            // ---- Eter ----
            new TreeNode("ether_spark", SkillPath.ETHER, 1, 1, 1, List.of("awaken"), grantSkill("arcane_bolt")),
            new TreeNode("ether_flow", SkillPath.ETHER, 1, 1, 1, List.of("awaken"), attribute(NodeEffectKind.LUCK, 2.0)),
            new TreeNode("ether_veil", SkillPath.ETHER, 2, 2, 1, List.of("ether_flow"), grantSkill("mist_veil")),
            new TreeNode("ether_step_node", SkillPath.ETHER, 2, 2, 1, List.of("ether_spark"), attribute(NodeEffectKind.MOVEMENT_SPEED, 0.002)),
            new TreeNode("ether_focus", SkillPath.ETHER, 3, 2, 1, List.of("ether_step_node"), attribute(NodeEffectKind.LUCK, 2.0)),
            new TreeNode("ether_singularity", SkillPath.ETHER, 4, 3, 15, List.of("ether_focus"), attribute(NodeEffectKind.ATTACK_DAMAGE, 4.0)),

            // ---- Veus ----
            new TreeNode("veil_tread", SkillPath.VEIL, 1, 1, 1, List.of("awaken"), grantSkill("shadow_step")),
            new TreeNode("veil_mark", SkillPath.VEIL, 1, 1, 1, List.of("awaken"), attribute(NodeEffectKind.ATTACK_DAMAGE, 2.0)),
            new TreeNode("veil_toxin", SkillPath.VEIL, 2, 2, 1, List.of("veil_mark"), attribute(NodeEffectKind.LUCK, 2.0)),
            new TreeNode("veil_edge", SkillPath.VEIL, 2, 2, 1, List.of("veil_tread"), attribute(NodeEffectKind.MOVEMENT_SPEED, 0.002)),
            new TreeNode("veil_shroud", SkillPath.VEIL, 3, 2, 1, List.of("veil_toxin"), attribute(NodeEffectKind.MAX_HEALTH, 4.0)),
            new TreeNode("veil_eclipse", SkillPath.VEIL, 4, 3, 15, List.of("veil_edge"), attribute(NodeEffectKind.ATTACK_DAMAGE, 6.0))
    );

    private static final Map<String, TreeNode> BY_ID = new LinkedHashMap<>();

    static {
        for (TreeNode node : NODES) {
            if (BY_ID.put(node.id(), node) != null) {
                throw new IllegalStateException("id de no duplicado: " + node.id());
            }
        }
        for (TreeNode node : NODES) {
            for (String prerequisite : node.prerequisites()) {
                if (!BY_ID.containsKey(prerequisite)) {
                    throw new IllegalStateException(
                            "no " + node.id() + " aponta para pre-requisito inexistente: " + prerequisite);
                }
            }
        }
    }

    public static Optional<TreeNode> byId(String id) {
        return Optional.ofNullable(BY_ID.get(id));
    }

    public static Collection<TreeNode> all() {
        return NODES;
    }

    public static List<TreeNode> byPath(SkillPath path) {
        return NODES.stream().filter(node -> node.path() == path).toList();
    }

    public static int maxTier() {
        return NODES.stream().mapToInt(TreeNode::tier).max().orElse(0);
    }

    private SkillTree() {
    }
}
