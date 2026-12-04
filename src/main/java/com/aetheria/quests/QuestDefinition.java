package com.aetheria.quests;

import java.util.List;

/**
 * Definicao estatica de uma missao.
 *
 * @param id            identificador em snake_case
 * @param region        regiao do mundo (por enquanto "core")
 * @param tier          profundidade na arvore
 * @param prerequisites ids de missoes que precisam estar resgatadas
 * @param objectives    objetivos que precisam ser cumpridos
 * @param rewardXp      experiencia concedida ao resgatar
 * @param rewardItem    id do item concedido (pode ser nulo)
 * @param rewardCount   quantidade do item
 */
public record QuestDefinition(
        String id,
        String region,
        int tier,
        List<String> prerequisites,
        List<QuestObjective> objectives,
        int rewardXp,
        String rewardItem,
        int rewardCount,
        String title,
        String description,
        int rewardPoints,
        List<ItemReward> items,
        List<String> dialogue,
        boolean sequential,
        String npc) {

    public record ItemReward(String item, int count) {
        public ItemReward {
            if (item == null || !item.matches("[a-z0-9_.-]+:[a-z0-9_./-]+") || count < 1 || count > 64)
                throw new IllegalArgumentException("Recompensa de item inválida");
        }
    }

    /** Preserva todas as definições e identificadores de save existentes. */
    public QuestDefinition(String id, String region, int tier, List<String> prerequisites,
                           List<QuestObjective> objectives, int rewardXp, String rewardItem, int rewardCount) {
        this(id, region, tier, prerequisites, objectives, rewardXp, rewardItem, rewardCount,
                "", "", 0, rewardItem == null || rewardCount == 0 ? List.of() : List.of(new ItemReward(rewardItem, rewardCount)), List.of(), false, "");
    }

    public QuestDefinition {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id de missao vazio");
        }
        if (!id.equals(id.toLowerCase()) || id.contains(" ")) {
            throw new IllegalArgumentException("id de missao precisa ser snake_case: " + id);
        }
        if (tier < 0) {
            throw new IllegalArgumentException("tier negativo em " + id);
        }
        if (objectives.isEmpty()) {
            throw new IllegalArgumentException("missao sem objetivo: " + id);
        }
        prerequisites = List.copyOf(prerequisites);
        objectives = List.copyOf(objectives);
        items = List.copyOf(items);
        dialogue = List.copyOf(dialogue);
        if (rewardPoints < 0 || rewardPoints > 100 || title == null || description == null)
            throw new IllegalArgumentException("Metadados de missão inválidos");
        if (rewardXp < 0 || rewardCount < 0) {
            throw new IllegalArgumentException("recompensa negativa em " + id);
        }
    }

    public String titleKey() {
        return "quest.aetheria." + this.id;
    }
}
