package com.aetheria.quests;

import java.util.Locale;

/**
 * How the journal files the quests, read from each id's prefix: the eight chapters, the arcs that branch off them
 * (Underworld, Olympus, Atlantis, Valcoroa, the dragons), the elemental trials, the side stories, the errands of
 * villagers and travellers, and the survival journey that came before the campaign. Pure, so it is unit-tested.
 */
public final class QuestGroups {
    public enum Group {
        MAIN(0xFFE8C46A, "hist_"),
        ARCS(0xFFB98AFF, "sub_", "sky_", "atl_", "val_", "drg_"),
        TRIALS(0xFF5CDECE, "elem_"),
        SIDE(0xFF80BDF2, "side_", "def_"),
        ERRANDS(0xFF9BD77B, "err_", "trv_"),
        JOURNEY(0xFFC9B98C);

        /** The colour of the group's heading and of the stripe on its quests (ARGB). */
        public final int color;
        private final String[] prefixes;
        Group(int color, String... prefixes) { this.color = color; this.prefixes = prefixes; }
        public String key() { return "ui.aetheria.quest.group." + name().toLowerCase(Locale.ROOT); }
    }

    /** The group of a quest; ids with no known prefix are the original survival journey. */
    public static Group of(String questId) {
        for (var group : Group.values()) for (String prefix : group.prefixes) if (questId.startsWith(prefix)) return group;
        return Group.JOURNEY;
    }

    /**
     * Which of the quests under way the tracker follows: the one the player pinned while it is under way, else the
     * first chapter in progress, else the first quest in progress by id. Null when nothing is under way.
     */
    public static String tracked(java.util.List<String> active, String pinned) {
        if (pinned != null && !pinned.isEmpty() && active.contains(pinned)) return pinned;
        return active.stream().sorted(java.util.Comparator.comparing((String id) -> !id.startsWith("hist_")).thenComparing(id -> id)).findFirst().orElse(null);
    }

    private QuestGroups() {
    }
}
