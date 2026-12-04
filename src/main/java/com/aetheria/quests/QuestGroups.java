package com.aetheria.quests;

import java.util.Locale;

/**
 * Como o diário organiza as quests, lido a partir do prefixo de cada id: os oito capítulos, os arcos que se ramificam deles
 * (Underworld, Olympus, Atlantis, Valcoroa, os dragões), as provações elementais, as histórias paralelas, os recados de
 * aldeões e viajantes, e a jornada de sobrevivência que veio antes da campanha. Puro, então tem teste de unidade.
 */
public final class QuestGroups {
    public enum Group {
        MAIN(0xFFE8C46A, "hist_"),
        ARCS(0xFFB98AFF, "sub_", "sky_", "atl_", "val_", "drg_"),
        TRIALS(0xFF5CDECE, "elem_"),
        SIDE(0xFF80BDF2, "side_", "def_"),
        ERRANDS(0xFF9BD77B, "err_", "trv_"),
        JOURNEY(0xFFC9B98C);

        /** A cor do título do grupo e da faixa nas suas quests (ARGB). */
        public final int color;
        private final String[] prefixes;
        Group(int color, String... prefixes) { this.color = color; this.prefixes = prefixes; }
        public String key() { return "ui.aetheria.quest.group." + name().toLowerCase(Locale.ROOT); }
    }

    /** O grupo de uma quest; ids sem prefixo conhecido são da jornada de sobrevivência original. */
    public static Group of(String questId) {
        for (var group : Group.values()) for (String prefix : group.prefixes) if (questId.startsWith(prefix)) return group;
        return Group.JOURNEY;
    }

    /**
     * Qual das quests em andamento o rastreador acompanha: a que o jogador fixou enquanto estiver em andamento, senão o
     * primeiro capítulo em andamento, senão a primeira quest em andamento por id. Null quando nada está em andamento.
     */
    public static String tracked(java.util.List<String> active, String pinned) {
        if (pinned != null && !pinned.isEmpty() && active.contains(pinned)) return pinned;
        return active.stream().sorted(java.util.Comparator.comparing((String id) -> !id.startsWith("hist_")).thenComparing(id -> id)).findFirst().orElse(null);
    }

    private QuestGroups() {
    }
}
