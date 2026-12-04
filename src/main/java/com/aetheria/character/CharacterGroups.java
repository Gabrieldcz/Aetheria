package com.aetheria.character;

import java.util.Locale;
import java.util.Set;

/**
 * Como a tela de criação distribui as classes e as linhagens em suas abas. Dados puros (só ids), para que os testes
 * unitários provem que cada classe e cada linhagem do catálogo está em exatamente um grupo.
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
        /** Os povos do mundo vivo. */
        WORLD("human", "sylvan", "stoneborn", "beastkin", "terran"),
        /** Sangue marcado pelo fogo, pelo mar e pelo vento. */
        ELEMENTS("draconic", "abyssal", "cinderborn", "atlantean", "zephyr"),
        /** Os tocados pelo que existe além do mundo. */
        BEYOND("astral", "umbral", "fey", "echoborn", "titanborn");

        private final Set<String> ids;
        LineageGroup(String... ids) { this.ids = Set.of(ids); }
        public boolean holds(String id) { return this == ALL || ids.contains(id); }
        public Set<String> ids() { return ids; }
        public String key() { return "ui.aetheria.group." + name().toLowerCase(Locale.ROOT); }
    }

    /** A única aba (além de "todas") em que uma classe é arquivada; ALL só para um id que nenhuma aba conhece. */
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
