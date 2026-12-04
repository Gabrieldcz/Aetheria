package com.aetheria.skills;

import com.aetheria.resources.CostType;

/**
 * Definicao estatica de uma habilidade.
 *
 * @param id            identificador em snake_case, unico
 * @param path          caminho da arvore
 * @param type          comportamento
 * @param costType      recurso consumido
 * @param cost          quantidade consumida (para TOGGLE, custo por segundo)
 * @param cooldownTicks recarga em ticks
 * @param requiredLevel nivel minimo de personagem
 */
public record SkillDefinition(
        String id,
        SkillPath path,
        SkillType type,
        CostType costType,
        double cost,
        int cooldownTicks,
        int requiredLevel) {

    public SkillDefinition {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id da skill nao pode ser vazio");
        }
        if (!id.equals(id.toLowerCase()) || id.contains(" ")) {
            throw new IllegalArgumentException("id da skill precisa ser snake_case minusculo: " + id);
        }
        if (cooldownTicks < 0) {
            throw new IllegalArgumentException("cooldown negativo em " + id);
        }
        if (cost < 0) {
            throw new IllegalArgumentException("custo negativo em " + id);
        }
    }

    public String translationKey() {
        return "skill.aetheria." + this.id;
    }
}
