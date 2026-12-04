package com.aetheria.util;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a player reads comes from the two language files, not from sentences typed into the code: a sentence written
 * in Java shows in one language only, whatever the player chose, and nobody notices until someone plays in the other.
 */
class HardcodedTextTest {
    private static final Path SOURCES = Path.of("src/main/java/com/aetheria");
    private static final Path LANG = Path.of("src/main/resources/assets/aetheria/lang");
    /** A literal text that opens with a string holding a word of four letters or more (accented letters included). */
    private static final Pattern SENTENCE = Pattern.compile("Text\\.literal\\(\\s*\"[^\"]*[A-Za-z\\u00C0-\\u00FA]{4,}");
    /** A key written whole as the first argument of a translation call. */
    private static final Pattern KEY = Pattern.compile("(?:translatable|translatableWithFallback|tr)\\(\\s*\"([a-zA-Z_]+\\.aetheria[\\w.]*)\"\\s*[,)]");

    /**
     * The lines that still hold a literal sentence, and why each may stay. Anything else must use a key added with
     * tools/lang_merge.py; a file may shrink below its number, never grow past it.
     */
    private static final Map<String, Integer> KNOWN = Map.of(
            "atlantis/Atlantis.java", 1,          // operator status line of the builder (key=value dump)
            "expansion/ForestLife.java", 1,       // operator "[goto]" echo
            "expansion/RealmBossEntity.java", 2,  // "Herobrine: " before a line of his speech (story text, like the quest files)
            "skills/SkillCommand.java", 3,        // skilltest self-check report
            "social/Clans.java", 2,               // the literal commands "/cla aceitar" and "/cla recusar" a player clicks
            "stats/StatsCommand.java", 6,         // selftest self-check report
            "underworld/AsphodelCitadel.java", 1, // operator status line
            "underworld/OlympusTemple.java", 1,   // operator status line
            "underworld/TartarusPit.java", 1);    // operator status line

    /** Test drivers and diagnostics talk to whoever runs them, not to players. */
    private static boolean diagnostic(String file) {
        return file.startsWith("client/debug/") || file.startsWith("audit/") || file.contains("QaCommands")
                || file.contains("MobBehaviourQa") || file.contains("TestCommands") || file.contains("MobQa");
    }

    private static List<Path> sources() throws Exception {
        try (var files = Files.walk(SOURCES)) {
            return files.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        }
    }

    private static String name(Path file) {
        return SOURCES.relativize(file).toString().replace('\\', '/');
    }

    @Test
    void sentencesShownToPlayersComeFromTheLanguageFiles() throws Exception {
        var offenders = new ArrayList<String>();
        for (Path file : sources()) {
            String name = name(file);
            if (diagnostic(name)) continue;
            int found = 0;
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) if (SENTENCE.matcher(line).find()) found++;
            int allowed = KNOWN.getOrDefault(name, 0);
            if (found > allowed) offenders.add(name + " has " + found + " literal sentence line(s), " + allowed + " allowed");
        }
        assertTrue(offenders.isEmpty(), "Text typed into the code instead of the language files (add a key with tools/lang_merge.py): " + offenders);
    }

    @Test
    void everyKeyNamedWholeInTheCodeExistsInBothLanguages() throws Exception {
        Set<String> pt = keys("pt_br"), en = keys("en_us");
        var missing = new ArrayList<String>();
        int checked = 0;
        for (Path file : sources()) {
            var matcher = KEY.matcher(Files.readString(file, StandardCharsets.UTF_8));
            while (matcher.find()) {
                checked++;
                String key = matcher.group(1);
                if (!pt.contains(key) || !en.contains(key)) missing.add(name(file) + ": " + key);
            }
        }
        assertTrue(checked > 300, "the scan found only " + checked + " keys: the pattern no longer matches the code");
        assertTrue(missing.isEmpty(), "Keys the code names that a language file does not have (the player would read the raw key): " + missing);
    }

    /** Names the code builds from an enum constant or an index: a new constant without a name would show its raw key. */
    @Test
    void namesBuiltFromConstantsExistInBothLanguages() throws Exception {
        var wanted = new ArrayList<String>();
        for (var kind : ComboRules.Kind.values()) wanted.add("combo.aetheria.reaction." + kind.name().toLowerCase(java.util.Locale.ROOT));
        for (var state : ComboRules.State.values()) wanted.add("combo.aetheria.state." + state.name().toLowerCase(java.util.Locale.ROOT));
        for (var augment : AbilityMath.Augment.values()) wanted.add("ui.aetheria.augment." + augment.name().toLowerCase(java.util.Locale.ROOT));
        for (int i = 0; i < 8; i++) {
            wanted.add("message.aetheria.city.gate." + i);        // CityStreetLife.GATE_NAMES
            wanted.add("message.aetheria.atlantis.bearing." + i); // AtlantisSite.bearingText: eight winds
        }
        for (String seal : List.of("memory", "ash", "tide", "root", "void")) wanted.add("message.aetheria.seal.stabilised." + seal);
        // The board asks the language files first and falls back to the Portuguese in ContractBoard: without a key a contract never reads in English.
        for (var offer : com.aetheria.exploration.ContractBoard.ALL) {
            wanted.add("contract.aetheria." + offer.id() + ".title");
            wanted.add("contract.aetheria." + offer.id() + ".desc");
        }
        Set<String> pt = keys("pt_br"), en = keys("en_us");
        var missing = wanted.stream().filter(key -> !pt.contains(key) || !en.contains(key)).toList();
        assertTrue(missing.isEmpty(), "Names without a translation: " + missing);
    }

    private static Set<String> keys(String language) throws Exception {
        return JsonParser.parseString(Files.readString(LANG.resolve(language + ".json"), StandardCharsets.UTF_8)).getAsJsonObject().keySet();
    }
}
