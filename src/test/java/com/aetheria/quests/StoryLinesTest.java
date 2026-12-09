package com.aetheria.quests;

import com.aetheria.character.CharacterCatalog;
import com.aetheria.dialogue.DialogueService;
import com.aetheria.dialogue.StoryLines;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Conversas que conhecem a classe e a linhagem do jogador, e perguntas cujas respostas ficam guardadas. */
class StoryLinesTest {
    @AfterEach void restore() { Quests.replaceData(List.of()); }

    private static List<QuestDefinition> catalog() throws Exception {
        var all = new ArrayList<QuestDefinition>();
        try (var files = Files.list(Path.of("src/main/resources/data/aetheria/quests"))) {
            for (var file : files.sorted().toList()) all.add(QuestJson.parse(JsonParser.parseString(Files.readString(file)).getAsJsonObject()));
        }
        return all;
    }
    /** As missões que um personagem listaria para este jogador, do jeito que o StoryTalk as reúne. */
    private static List<QuestDefinition> between(List<QuestDefinition> all, String npc, PlayerQuestData data) {
        return all.stream().filter(q -> StoryNpcs.giver(q).equals(npc) || data.isActive(q.id()) && StoryNpcs.recipient(q).equals(npc))
            .filter(q -> QuestRules.state(q, data) != QuestRules.State.LOCKED).toList();
    }

    @Test void everyCharacterHasSomethingToSayAboutEveryClassAndTheNamedPairsAreDedicated() {
        for (String npc : StoryNpcs.IDS) {
            var lore = StoryLines.lore(npc);
            assertNotNull(lore, npc);
            assertFalse(lore.get("path_default").getAsString().isBlank(), npc);
            // the lines go out as language keys (F17): the general one is the character's path_default key
            String fallback = "story.aetheria." + npc + ".path_default";
            for (var c : CharacterCatalog.classes()) {
                String line = StoryLines.classLine(npc, c.id());
                assertFalse(line.isBlank(), npc + " is silent about " + c.id());
                assertNotEquals(fallback, line, npc + " has only the general line for " + c.id() + " (a class or its group must have one)");
                assertTrue(com.aetheria.LangLines.pt(line).length() <= 300, npc + "/" + c.id());
                assertTrue(com.aetheria.LangLines.en(line).length() <= 340, npc + "/" + c.id() + " in English");
            }
            for (var l : CharacterCatalog.lineages()) { String b = StoryLines.lineageLine(npc, l.id()); assertFalse(b.isBlank(), npc + " is silent about the lineage " + l.id()); assertFalse(com.aetheria.LangLines.en(b).isBlank()); }
            // Ainda sem perfil: a fala geral, e nada sobre sangue.
            assertEquals(fallback, StoryLines.classLine(npc, "unknown_class"));
            assertEquals("", StoryLines.lineageLine(npc, ""));
        }
        // Os reconhecimentos que o roteiro da campanha cita, cada um com as próprias palavras (não as do grupo).
        for (var pair : List.of(new String[]{"mael", "hydromancer", "atlantean"}, new String[]{"brasa", "pyromancer", "cinderborn"}, new String[]{"salvia", "geomancer", "terran"},
                new String[]{"salvia", "druid", "terran"}, new String[]{"elian", "geomancer", "terran"}, new String[]{"elian", "druid", "terran"},
                new String[]{"nilo", "aeromancer", "zephyr"}, new String[]{"iara", "voidblade", "echoborn"})) {
            var lore = StoryLines.lore(pair[0]);
            assertTrue(lore.getAsJsonObject("classes").has(pair[1]), pair[0] + " has no line of its own for " + pair[1]);
            assertTrue(lore.getAsJsonObject("lineages").has(pair[2]), pair[0] + " has no line of its own for " + pair[2]);
        }
        assertTrue(com.aetheria.LangLines.pt(StoryLines.classLine("nilo", "aeromancer")).contains("Olimpo"));
    }

    /** The conversation's own lines (answers, prompts) go out as keys: each must exist in both languages, with room for its arguments. */
    private static final java.util.Map<String, com.google.gson.JsonObject> LANGS = new java.util.HashMap<>();
    private static void translated(String npc, String line) {
        // the characters' own words (story.aetheria.*), alone or several in a row: read in both languages, a missing key fails
        if (line.startsWith("story.aetheria.") || line.indexOf(DialogueService.SEQ) >= 0) { assertFalse(com.aetheria.LangLines.pt(line).isBlank(), npc); assertFalse(com.aetheria.LangLines.en(line).isBlank(), npc); return; }
        if (!line.startsWith("dialogue.aetheria.")) return;
        String[] parts = line.split(String.valueOf(DialogueService.ARG), -1);
        for (String lang : List.of("pt_br", "en_us")) {
            var file = LANGS.computeIfAbsent(lang, l -> {
                try { return com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/assets/aetheria/lang/" + l + ".json"))).getAsJsonObject(); }
                catch (java.io.IOException e) { throw new IllegalStateException(e); }
            });
            assertTrue(file.has(parts[0]), npc + ": " + parts[0] + " is missing from " + lang);
            String text = file.get(parts[0]).getAsString();
            assertEquals(parts.length - 1, text.split("%s", -1).length - 1, npc + ": " + parts[0] + " in " + lang + " takes a different number of arguments");
        }
    }

    @Test void noPageEverOffersMoreAnswersThanThePacketCarries() throws Exception {
        var all = catalog(); Quests.replaceData(all);
        // Um veterano: tudo resgatado exceto algumas missões deixadas em cada estado, para todo personagem ter uma lista longa.
        var veteran = PlayerQuestData.empty();
        for (var q : all) veteran = veteran.withClaimed(q.id());
        var fresh = PlayerQuestData.empty().withClaimed("hist_01_despertar").withClaimed("hist_02_mapa_partido");
        int longest = 0;
        for (var data : List.of(PlayerQuestData.empty(), fresh, veteran)) for (String npc : StoryNpcs.IDS) for (String vocation : List.of("", "geomancer", "warrior")) {
            var quests = between(all, npc, data);
            longest = Math.max(longest, quests.size());
            var tree = StoryLines.build(npc, data, quests, vocation, vocation.isEmpty() ? "" : "terran", 7, 1, 0);
            assertEquals(StoryNpcs.NAMES.get(npc), tree.name());
            for (var page : tree.nodes().entrySet()) {
                assertTrue(page.getValue().choices().size() <= DialogueService.MAX_CHOICES, npc + " page " + page.getKey() + " has " + page.getValue().choices().size() + " answers");
                assertTrue(page.getValue().text().length() <= 600, npc + " page " + page.getKey() + " is too long for one page");
                translated(npc, page.getValue().text());
                for (var choice : page.getValue().choices()) {
                    translated(npc, choice.text());
                    assertTrue(choice.text().length() <= 120, npc + ": " + choice.text());
                    assertTrue(choice.next().equals("end") || tree.nodes().containsKey(choice.next()), npc + " page " + page.getKey() + " leads to a missing page " + choice.next());
                }
            }
            // Toda missão mantém a própria página, onde os clientes automatizados e o paginador antigo esperam encontrá-la.
            for (int i = 0; i < quests.size(); i++) assertTrue(tree.nodes().containsKey("q" + i), npc + " lost the page of " + quests.get(i).id());
            assertEquals(vocation.isEmpty(), !tree.nodes().containsKey("path"), "the class topic exists exactly when a class was chosen");
        }
        assertTrue(longest >= 5, "the veteran case should stress a character with many quests (had " + longest + ")");
    }

    @Test void aDecisionIsAskedOnceAfterItsMomentKeptForGoodAndHeardByOthers() throws Exception {
        var all = catalog(); Quests.replaceData(all);
        assertEquals(new HashSet<>(StoryLines.decisions()).size(), StoryLines.decisions().size());
        assertTrue(StoryLines.decisions().containsAll(List.of("iara_voz", "brasa_ferro", "mael_retorno", "persefone_semente")));
        // Antes de o primeiro capítulo ser resgatado, Iara não pergunta.
        var before = PlayerQuestData.empty();
        var early = StoryLines.build("iara", before, between(all, "iara", before), "mage", "astral", 3, 0, 0);
        assertTrue(early.nodes().keySet().stream().noneMatch(k -> k.startsWith("ask")));
        // Depois dele, ela pergunta; toda resposta guarda a escolha e leva à réplica dela.
        var after = before.withClaimed("hist_01_despertar");
        var asked = StoryLines.build("iara", after, between(all, "iara", after), "mage", "astral", 3, 0, 0);
        var ask = asked.nodes().entrySet().stream().filter(e -> e.getKey().startsWith("ask")).findFirst().orElseThrow().getValue();
        assertTrue(asked.nodes().get("root").choices().stream().anyMatch(c -> c.next().startsWith("ask")));
        assertEquals(3, ask.choices().size());
        for (int v = 1; v <= 3; v++) {
            var answer = ask.choices().get(v - 1);
            assertTrue(answer.action().startsWith("choice:iara_voz:" + v), answer.action());
            assertTrue(answer.action().length() <= 120);
            assertTrue(asked.nodes().get(answer.next()).choices().isEmpty(), "the reply closes the conversation");
        }
        // Respondida: nunca mais perguntada, lembrada por ela e ouvida pelos outros que se importam com essa resposta.
        var kept = after.withChoice("iara_voz", 1);
        assertEquals(1, kept.choice("iara_voz")); assertEquals(0, kept.choice("brasa_ferro"));
        var later = StoryLines.build("iara", kept, between(all, "iara", kept), "mage", "astral", 9, 0, 0);
        assertTrue(later.nodes().keySet().stream().noneMatch(k -> k.startsWith("ask")));
        assertTrue(com.aetheria.LangLines.pt(later.nodes().get("memory").text()).contains("prometeu guardar"));
        var vespera = StoryLines.build("vespera", kept, between(all, "vespera", kept), "mage", "astral", 9, 0, 0);
        assertTrue(com.aetheria.LangLines.pt(vespera.nodes().get("memory").text()).contains("Iara me contou"));
        var other = after.withChoice("iara_voz", 3);
        assertFalse(StoryLines.build("vespera", other, between(all, "vespera", other), "mage", "astral", 9, 0, 0).nodes().containsKey("memory"));
        assertTrue(com.aetheria.LangLines.pt(StoryLines.build("nilo", other, between(all, "nilo", other), "mage", "astral", 9, 0, 0).nodes().get("memory").text()).contains("não quis prometer"));
        // Uma escolha nunca muda o que uma missão exige: a história não pode ser travada por uma resposta.
        for (var q : all) assertEquals(QuestRules.state(q, after), QuestRules.state(q, kept), q.id());
        // A resposta sobrevive a um save; um save de antes de existirem as escolhas é lido como "não respondida".
        var loaded = PlayerQuestData.CODEC.parse(JsonOps.INSTANCE, PlayerQuestData.CODEC.encodeStart(JsonOps.INSTANCE, kept).getOrThrow()).getOrThrow();
        assertEquals(1, loaded.choice("iara_voz"));
        var old = new PlayerQuestData(List.of("cacador"), List.of("despertar"), Map.of("cacador#0", 3));
        assertEquals(0, old.choice("iara_voz"));
        // A primeira resposta vale: responder de novo também não sobrescreve por mau uso da API de dados (piso de valor).
        assertEquals(1, kept.withChoice("x", 0).choice("x"));
    }
}
