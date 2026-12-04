package com.aetheria.quests;

/**
 * Um objetivo de missao.
 *
 * @param type   tipo do objetivo
 * @param target alvo (id de entidade, id de item ou numero de nivel)
 * @param count  quantidade necessaria
 */
public record QuestObjective(QuestObjectiveType type, String target, int count, String npc, String label) {

    public QuestObjective(QuestObjectiveType type, String target, int count) {
        this(type, target, count, "", "");
    }

    public QuestObjective {
        if (type == null || npc == null || label == null || count <= 0 || count > 9999) {
            throw new IllegalArgumentException("contagem de objetivo precisa ser positiva");
        }
        if (target == null || target.isBlank()) {
            throw new IllegalArgumentException("alvo do objetivo vazio");
        }
    }

    public static QuestObjective killMob(String entityId, int count) {
        return new QuestObjective(QuestObjectiveType.KILL_MOB, entityId, count);
    }

    public static QuestObjective collectItem(String itemId, int count) {
        return new QuestObjective(QuestObjectiveType.COLLECT_ITEM, itemId, count);
    }

    public static QuestObjective reachLevel(int level) {
        return new QuestObjective(QuestObjectiveType.REACH_LEVEL, Integer.toString(level), level);
    }

    public static QuestObjective clearTrial(String trialId) {
        return new QuestObjective(QuestObjectiveType.CLEAR_TRIAL, trialId, 1);
    }
    public static QuestObjective visitBiome(String biome){return new QuestObjective(QuestObjectiveType.VISIT_BIOME,biome,1);}
    public static QuestObjective visitStructure(String tag){return new QuestObjective(QuestObjectiveType.VISIT_STRUCTURE,tag,1);}

    public String describe() {
        return switch (this.type) {
            case KILL_MOB -> "Matar " + this.count + "x " + this.target;
            case COLLECT_ITEM -> "Obter " + this.count + "x " + this.target;
            case REACH_LEVEL -> "Alcançar nível " + this.target;
            case CLEAR_TRIAL -> "Vencer a provação " + this.target;
            case VISIT_BIOME -> "Explorar " + this.target;
            case VISIT_STRUCTURE -> "Visitar " + this.target;
            case TALK_NPC -> "Falar com " + this.target;
            case DELIVER_ITEM -> "Entregar " + this.count + "x " + this.target + " a " + this.npc;
            case REACH_LOCATION -> "Chegar a " + this.target;
            case DEFEAT_BOSS -> "Derrotar " + this.target;
            case USE_ABILITY -> "Usar " + this.count + " habilidades (" + this.target + ")";
            case TRIGGER_COMBO -> "Disparar " + this.count + " reações elementais (" + this.target + ")";
            case INTERACT_RITUAL -> "Realizar o rito em " + this.target;
            case OBSERVE_CREATURE -> "Registrar no diário de campo: " + this.target;
            case CRAFT_ITEM -> "Fabricar " + this.count + "x " + this.target;
            case DEFEND_POINT -> "Defender " + this.target + " por " + this.count + " ondas";
        };
    }
}
