package com.aetheria.skills;

import com.aetheria.resources.CostType;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Catalogo de habilidades do M2.
 *
 * <p>Os numeros vivem aqui por enquanto. No M3 eles migram para JSON
 * ({@code data/aetheria/aetheria/skills/*.json}) carregado por reload listener, sem
 * mudar o codigo que consome {@link SkillDefinition}.</p>
 */
public final class Skills {

    public static final SkillDefinition ECHO_STRIKE = new SkillDefinition(
            "echo_strike", SkillPath.IRON, SkillType.ACTIVE, CostType.VIGOR, 15.0, 80, 1);

    public static final SkillDefinition STONE_SKIN = new SkillDefinition(
            "stone_skin", SkillPath.IRON, SkillType.TOGGLE, CostType.VIGOR, 5.0, 0, 1);

    public static final SkillDefinition CHARGE = new SkillDefinition(
            "charge", SkillPath.IRON, SkillType.ACTIVE, CostType.VIGOR, 20.0, 160, 1);

    public static final SkillDefinition ARCANE_BOLT = new SkillDefinition(
            "arcane_bolt", SkillPath.ETHER, SkillType.ACTIVE, CostType.MANA, 10.0, 40, 1);

    public static final SkillDefinition MIST_VEIL = new SkillDefinition(
            "mist_veil", SkillPath.ETHER, SkillType.ACTIVE, CostType.MANA, 25.0, 400, 1);

    public static final SkillDefinition SHADOW_STEP = new SkillDefinition(
            "shadow_step", SkillPath.VEIL, SkillType.ACTIVE, CostType.VIGOR, 18.0, 120, 1);

    private static final Map<String, SkillDefinition> BY_ID = new LinkedHashMap<>();

    static {
        for (SkillDefinition definition : new SkillDefinition[]{
                ECHO_STRIKE, STONE_SKIN, CHARGE, ARCANE_BOLT, MIST_VEIL, SHADOW_STEP}) {
            BY_ID.put(definition.id(), definition);
        }
    }

    public static Optional<SkillDefinition> byId(String id) {
        return Optional.ofNullable(BY_ID.get(id));
    }

    public static Collection<SkillDefinition> all() {
        return BY_ID.values();
    }

    private Skills() {
    }
}
