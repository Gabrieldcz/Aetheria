package com.aetheria.tree;

import com.aetheria.skills.SkillPath;

import java.util.List;

/**
 * Um no da arvore de habilidades.
 *
 * @param id            identificador em snake_case
 * @param path          caminho (Ferro/Eter/Veus)
 * @param tier          profundidade, 0 e o no central
 * @param cost          pontos de habilidade consumidos
 * @param requiredLevel nivel minimo de personagem
 * @param prerequisites ids de nos que precisam estar desbloqueados antes
 * @param effect        efeito concedido
 */
public record TreeNode(
        String id,
        SkillPath path,
        int tier,
        int cost,
        int requiredLevel,
        List<String> prerequisites,
        NodeEffect effect) {

    public TreeNode {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id de no vazio");
        }
        if (!id.equals(id.toLowerCase()) || id.contains(" ")) {
            throw new IllegalArgumentException("id de no precisa ser snake_case minusculo: " + id);
        }
        if (tier < 0 || cost < 0 || requiredLevel < 1) {
            throw new IllegalArgumentException("valores invalidos no no " + id);
        }
        prerequisites = List.copyOf(prerequisites);
        if (tier > 0 && prerequisites.isEmpty()) {
            throw new IllegalArgumentException("no de tier " + tier + " sem pre-requisito: " + id);
        }
    }

    public String nameKey() {
        return "tree.aetheria." + this.id;
    }
}
