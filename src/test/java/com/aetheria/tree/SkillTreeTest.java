package com.aetheria.tree;

import com.aetheria.skills.SkillPath;
import com.aetheria.skills.Skills;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Integridade estrutural da arvore: sem id duplicado, sem pre-requisito orfao. */
class SkillTreeTest {

    @Test
    @DisplayName("a arvore tem 19 nos")
    void size() {
        assertEquals(19, SkillTree.all().size());
    }

    @Test
    @DisplayName("ids unicos e em snake_case")
    void idsAreUnique() {
        Set<String> seen = new HashSet<>();
        for (TreeNode node : SkillTree.all()) {
            assertTrue(seen.add(node.id()), "id duplicado: " + node.id());
            assertEquals(node.id().toLowerCase(), node.id(), "id com maiuscula: " + node.id());
        }
    }

    @Test
    @DisplayName("todo pre-requisito existe e aponta para tier menor")
    void prerequisitesExistAndPointUpward() {
        for (TreeNode node : SkillTree.all()) {
            for (String prerequisite : node.prerequisites()) {
                TreeNode parent = SkillTree.byId(prerequisite).orElseThrow(
                        () -> new AssertionError("pre-requisito orfao: " + prerequisite));
                assertTrue(parent.tier() < node.tier(),
                        "pre-requisito de tier igual ou maior em " + node.id());
            }
        }
    }

    @Test
    @DisplayName("so a raiz nao tem pre-requisito e nao custa pontos")
    void rootIsSpecial() {
        for (TreeNode node : SkillTree.all()) {
            if (node.id().equals(SkillTree.ROOT_ID)) {
                assertTrue(node.prerequisites().isEmpty());
                assertEquals(0, node.cost());
            } else {
                assertFalse(node.prerequisites().isEmpty(), "no sem pre-requisito: " + node.id());
                assertTrue(node.cost() > 0, "no gratuito fora da raiz: " + node.id());
            }
        }
    }

    @Test
    @DisplayName("cada caminho tem 6 nos e os tres caminhos existem")
    void pathsAreBalanced() {
        Map<SkillPath, Integer> counts = new EnumMap<>(SkillPath.class);
        for (TreeNode node : SkillTree.all()) {
            counts.merge(node.path(), 1, Integer::sum);
        }
        assertEquals(6, counts.get(SkillPath.IRON));
        assertEquals(6, counts.get(SkillPath.ETHER));
        assertEquals(6, counts.get(SkillPath.VEIL));
        assertEquals(1, counts.get(SkillPath.CORE));
    }

    @Test
    @DisplayName("toda skill concedida por no existe no catalogo")
    void grantedSkillsExist() {
        for (TreeNode node : SkillTree.all()) {
            if (node.effect().grantsSkill()) {
                assertTrue(Skills.byId(node.effect().skillId()).isPresent(),
                        "no " + node.id() + " concede skill inexistente: " + node.effect().skillId());
            }
        }
    }

    @Test
    @DisplayName("todos os efeitos de atributo tem valor diferente de zero")
    void attributeEffectsHaveValue() {
        for (TreeNode node : SkillTree.all()) {
            if (node.effect().modifiesAttribute()) {
                assertTrue(node.effect().value() != 0.0, "efeito zerado em " + node.id());
            }
        }
    }

    @Test
    @DisplayName("existe no de tier 4 com exigencia de nivel")
    void tierFourRequiresLevel() {
        long tierFour = SkillTree.all().stream().filter(node -> node.tier() == 4).count();
        assertTrue(tierFour >= 2, "esperava pelo menos 2 nos de tier 4");
        for (TreeNode node : SkillTree.all()) {
            if (node.tier() == 4) {
                assertTrue(node.requiredLevel() > 1, "tier 4 sem exigencia de nivel: " + node.id());
            }
        }
    }
}
