package com.aetheria.skills;

import com.aetheria.resources.CostType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkillsTest {

    @Test
    @DisplayName("catalogo do M2 tem exatamente 6 habilidades")
    void catalogSize() {
        assertEquals(6, Skills.all().size());
    }

    @Test
    @DisplayName("ids sao unicos, minusculos e sem espaco")
    void idsAreUniqueAndSnakeCase() {
        Set<String> seen = new HashSet<>();
        for (SkillDefinition definition : Skills.all()) {
            assertTrue(definition.id().equals(definition.id().toLowerCase()),
                    "id com maiuscula: " + definition.id());
            assertFalse(definition.id().contains(" "), "id com espaco: " + definition.id());
            assertTrue(seen.add(definition.id()), "id duplicado: " + definition.id());
        }
    }

    @Test
    @DisplayName("toda skill ativa tem custo e cooldown positivos")
    void activeSkillsCostSomething() {
        for (SkillDefinition definition : Skills.all()) {
            if (definition.type() == SkillType.ACTIVE || definition.type() == SkillType.ULTIMATE) {
                assertTrue(definition.cost() > 0, "custo zero em " + definition.id());
                assertTrue(definition.cooldownTicks() > 0, "cooldown zero em " + definition.id());
                assertTrue(definition.costType() != CostType.NONE, "sem tipo de custo em " + definition.id());
            }
        }
    }

    @Test
    @DisplayName("busca por id inexistente devolve vazio")
    void unknownId() {
        assertTrue(Skills.byId("nao_existe").isEmpty());
        assertTrue(Skills.byId("ECHO_STRIKE").isEmpty());
        assertTrue(Skills.byId("echo_strike").isPresent());
    }

    @Test
    @DisplayName("os tres caminhos estao representados")
    void allPathsPresent() {
        Set<SkillPath> paths = new HashSet<>();
        Skills.all().forEach(definition -> paths.add(definition.path()));
        assertEquals(Set.of(SkillPath.IRON, SkillPath.ETHER, SkillPath.VEIL), paths);
    }
}
