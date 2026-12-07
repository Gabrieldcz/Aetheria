package com.aetheria.quests;

import java.util.Set;

/**
 * Regras de estado das missoes. Java puro, testavel sem servidor.
 *
 * <p>Precedencia do estado: resgatada &gt; completa &gt; ativa &gt; disponivel &gt; bloqueada.
 * Um estado so existe se todos os anteriores forem falsos — e isso que impede uma missao
 * de aparecer como "disponivel" para quem ja a concluiu.</p>
 */
public final class QuestRules {
    public static boolean campaignArenaMatches(String quest,String arena){
        return switch(quest){case "hist_03_selo_memoria"->arena.equals("seal_1");case "hist_04_selo_cinza"->arena.equals("seal_2");case "hist_05_selo_mare"->arena.equals("seal_3");case "hist_06_selo_raiz"->arena.equals("seal_4");case "hist_07_selo_vazio"->arena.equals("seal_5");case "hist_08_herobrine"->arena.equals("final")||arena.equals("end");case "sub_02_cerbero","sub_03_caronte","sub_04_hades"->arena.equals("asphodel");default->true;};
    }


    public enum State {
        LOCKED,
        AVAILABLE,
        ACTIVE,
        COMPLETED,
        CLAIMED
    }

    public enum StartResult {
        OK,
        UNKNOWN,
        ALREADY_CLAIMED,
        ALREADY_ACTIVE,
        NOT_AVAILABLE,
        /** Too many side stories and errands under way (QuestTriggers.CONTEXT_LIMIT). */
        TOO_MANY
    }

    public enum AbandonResult {
        OK,
        UNKNOWN,
        NOT_ACTIVE
    }

    public enum ClaimResult {
        OK,
        UNKNOWN,
        NOT_ACTIVE,
        ALREADY_CLAIMED,
        NOT_COMPLETED,
        /** Everything is done, but who receives it is not at hand. */
        RECIPIENT_FAR
    }

    public static boolean prerequisitesMet(QuestDefinition definition, Set<String> claimed) {
        return claimed.containsAll(definition.prerequisites());
    }

    public static int objectiveProgress(PlayerQuestData data, QuestDefinition definition, int index) {
        return Math.min(data.progress(definition.id(), index), definition.objectives().get(index).count());
    }

    public static boolean isComplete(QuestDefinition definition, PlayerQuestData data) {
        for (int index = 0; index < definition.objectives().size(); index++) {
            if (objectiveProgress(data, definition, index) < definition.objectives().get(index).count()) {
                return false;
            }
        }
        return true;
    }

    public static boolean stepOpen(QuestDefinition definition, PlayerQuestData data, int index) {
        if (!definition.sequential()) return true;
        for (int i = 0; i < index; i++) {
            if (objectiveProgress(data, definition, i) < definition.objectives().get(i).count()) return false;
        }
        return true;
    }

    public static State state(QuestDefinition definition, PlayerQuestData data) {
        if (data.isClaimed(definition.id())) {
            return State.CLAIMED;
        }
        if (data.isActive(definition.id())) {
            return isComplete(definition, data) ? State.COMPLETED : State.ACTIVE;
        }
        if (prerequisitesMet(definition, Set.copyOf(data.claimed()))) {
            return State.AVAILABLE;
        }
        return State.LOCKED;
    }

    public static StartResult checkStart(QuestDefinition definition, PlayerQuestData data) {
        if (data.isClaimed(definition.id())) {
            return StartResult.ALREADY_CLAIMED;
        }
        if (data.isActive(definition.id())) {
            return StartResult.ALREADY_ACTIVE;
        }
        if (!prerequisitesMet(definition, Set.copyOf(data.claimed()))) {
            return StartResult.NOT_AVAILABLE;
        }
        return StartResult.OK;
    }

    public static ClaimResult checkClaim(QuestDefinition definition, PlayerQuestData data) {
        if (data.isClaimed(definition.id())) {
            return ClaimResult.ALREADY_CLAIMED;
        }
        if (!data.isActive(definition.id())) {
            return ClaimResult.NOT_ACTIVE;
        }
        if (!isComplete(definition, data)) {
            return ClaimResult.NOT_COMPLETED;
        }
        return ClaimResult.OK;
    }

    private QuestRules() {
    }
}
