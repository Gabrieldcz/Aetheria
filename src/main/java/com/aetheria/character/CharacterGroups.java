package com.aetheria.character;

import java.util.Locale;
import java.util.Set;

/**
 * How the creation screen files the classes and the lineages under its tabs. Pure data (ids only), so the unit tests
 * can prove that every class and every lineage of the catalogue sits in exactly one group.
 */
public final class CharacterGroups {
    public enum ClassGroup {
        ALL,
        ELEMENTAL("geomancer", "pyromancer", "hydromancer", "aeromancer", "cryomancer", "stormcaller"),
        MARTIAL("warrior", "ranger", "assassin", "berserker", "monk", "lancer", "voidblade"),
        ARCANE("mage", "necromancer", "artificer", "chronomancer", "alchemist"),
        SUPPORT("paladin", "druid", "bard");

        private final Set<String> ids;
        ClassGroup(String... ids) { this.ids = Set.of(ids); }
        public boolean holds(String id) { return this == ALL || ids.contains(id); }
        public Set<String> ids() { return ids; }
        public String key() { return "ui.aetheria.group." + name().toLowerCase(Locale.ROOT); }
    }

    public enum LineageGroup {
        ALL,
        /** The peoples of the living world. */
        WORLD("human", "sylvan", "stoneborn", "beastkin", "terran"),
        /** Blood marked by fire, sea and wind. */
        ELEMENTS("draconic", "abyssal", "cinderborn", "atlantean", "zephyr"),
        /** Those touched by what lies beyond the world. */
        BEYOND("astral", "umbral", "fey", "echoborn", "titanborn");

        private final Set<String> ids;
        LineageGroup(String... ids) { this.ids = Set.of(ids); }
        public boolean holds(String id) { return this == ALL || ids.contains(id); }
        public Set<String> ids() { return ids; }
        public String key() { return "ui.aetheria.group." + name().toLowerCase(Locale.ROOT); }
    }

    /** The one tab (other than "all") a class is filed under; ALL only for an id no tab knows. */
    public static ClassGroup ofClass(String id) {
        for (var group : ClassGroup.values()) if (group != ClassGroup.ALL && group.holds(id)) return group;
        return ClassGroup.ALL;
    }

    public static LineageGroup ofLineage(String id) {
        for (var group : LineageGroup.values()) if (group != LineageGroup.ALL && group.holds(id)) return group;
        return LineageGroup.ALL;
    }

    private CharacterGroups() {}
}
