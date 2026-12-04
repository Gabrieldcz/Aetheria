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
 * O que o jogador lê vem dos dois arquivos de idioma, não de frases digitadas no código: uma frase escrita
 * em Java aparece em um idioma só, seja qual for a escolha do jogador, e ninguém percebe até alguém jogar no outro.
 */
class HardcodedTextTest {
    private static final Path SOURCES = Path.of("src/main/java/com/aetheria");
    private static final Path LANG = Path.of("src/main/resources/assets/aetheria/lang");
    /** Um texto literal que começa com uma string contendo uma palavra de quatro letras ou mais (letras acentuadas incluídas). */
    private static final Pattern SENTENCE = Pattern.compile("Text\\.literal\\(\\s*\"[^\"]*[A-Za-z\\u00C0-\\u00FA]{4,}");
    /** Uma chave escrita inteira como primeiro argumento de uma chamada de tradução. */
    private static final Pattern KEY = Pattern.compile("(?:translatable|translatableWithFallback|tr)\\(\\s*\"([a-zA-Z_]+\\.aetheria[\\w.]*)\"\\s*[,)]");

    /**
     * As linhas que ainda contêm uma frase literal, e por que cada uma pode ficar. Todo o resto precisa usar uma chave adicionada com
     * tools/lang_merge.py; um arquivo pode ficar abaixo do seu número, nunca passar dele.
     */
    private static final Map<String, Integer> KNOWN = Map.of(
            "atlantis/Atlantis.java", 1,          // linha de status do builder para o operador (despejo chave=valor)
            "expansion/ForestLife.java", 1,       // eco "[goto]" para o operador
            "expansion/RealmBossEntity.java", 2,  // "Herobrine: " antes de uma linha da fala dele (texto de história, como os arquivos de missão)
            "skills/SkillCommand.java", 3,        // relatório de autoverificação do skilltest
            "social/Clans.java", 2,               // os comandos literais "/cla aceitar" e "/cla recusar" em que o jogador clica
            "stats/StatsCommand.java", 6,         // relatório de autoverificação do selftest
            "underworld/AsphodelCitadel.java", 1, // linha de status para o operador
            "underworld/OlympusTemple.java", 1,   // linha de status para o operador
            "underworld/TartarusPit.java", 1);    // linha de status para o operador

    /** Drivers de teste e diagnósticos falam com quem os executa, não com jogadores. */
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

    /** Nomes que o código monta a partir de uma constante de enum ou de um índice: uma constante nova sem nome mostraria a chave crua. */
    @Test
    void namesBuiltFromConstantsExistInBothLanguages() throws Exception {
        var wanted = new ArrayList<String>();
        for (var kind : ComboRules.Kind.values()) wanted.add("combo.aetheria.reaction." + kind.name().toLowerCase(java.util.Locale.ROOT));
        for (var state : ComboRules.State.values()) wanted.add("combo.aetheria.state." + state.name().toLowerCase(java.util.Locale.ROOT));
        for (var augment : AbilityMath.Augment.values()) wanted.add("ui.aetheria.augment." + augment.name().toLowerCase(java.util.Locale.ROOT));
        for (int i = 0; i < 8; i++) {
            wanted.add("message.aetheria.city.gate." + i);        // CityStreetLife.GATE_NAMES
            wanted.add("message.aetheria.atlantis.bearing." + i); // AtlantisSite.bearingText: oito ventos
        }
        for (String seal : List.of("memory", "ash", "tide", "root", "void")) wanted.add("message.aetheria.seal.stabilised." + seal);
        // O quadro consulta primeiro os arquivos de idioma e recorre ao português do ContractBoard: sem uma chave, um contrato nunca aparece em inglês.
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
