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

/** Conversations that know the player's class and lineage, and questions whose answers are kept. */
class StoryLinesTest {
    @AfterEach void restore() { Quests.replaceData(List.of()); }

    private static List<QuestDefinition> catalog() throws Exception {
        var all = new ArrayList<QuestDefinition>();
        try (var files = Files.list(Path.of("src/main/resources/data/aetheria/quests"))) {
            for (var file : files.sorted().toList()) all.add(QuestJson.parse(JsonParser.parseString(Files.readString(file)).getAsJsonObject()));
        }
        return all;
    }
    /** The quests a character would list for this player, as StoryTalk gathers them. */
    private static List<QuestDefinition> between(List<QuestDefinition> all, String npc, PlayerQuestData data) {
        return all.stream().filter(q -> StoryNpcs.giver(q).equals(npc) || data.isActive(q.id()) && StoryNpcs.recipient(q).equals(npc))
            .filter(q -> QuestRules.state(q, data) != QuestRules.State.LOCKED).toList();
    }

    @Test void everyCharacterHasSomethingToSayAboutEveryClassAndTheNamedPairsAreDedicated() {
        for (String npc : StoryNpcs.IDS) {
            var lore = StoryLines.lore(npc);
            assertNotNull(lore, npc);
            String fallback = lore.get("path_default").getAsString();
            assertFalse(fallback.isBlank(), npc);
            for (var c : CharacterCatalog.classes()) {
                String line = StoryLines.classLine(npc, c.id());
                assertFalse(line.isBlank(), npc + " is silent about " + c.id());
                assertNotEquals(fallback, line, npc + " has only the general line for " + c.id() + " (a class or its group must have one)");
                assertTrue(line.length() <= 300, npc + "/" + c.id());
            }
            for (var l : CharacterCatalog.lineages()) assertFalse(StoryLines.lineageLine(npc, l.id()).isBlank(), npc + " is silent about the lineage " + l.id());
            // No profile yet: the general line, and nothing about blood.
            assertEquals(fallback, StoryLines.classLine(npc, "unknown_class"));
            assertEquals("", StoryLines.lineageLine(npc, ""));
        }
        // The recognitions the campaign brief names, each with its own words (not the group's).
        for (var pair : List.of(new String[]{"mael", "hydromancer", "atlantean"}, new String[]{"brasa", "pyromancer", "cinderborn"}, new String[]{"salvia", "geomancer", "terran"},
                new String[]{"salvia", "druid", "terran"}, new String[]{"elian", "geomancer", "terran"}, new String[]{"elian", "druid", "terran"},
                new String[]{"nilo", "aeromancer", "zephyr"}, new String[]{"iara", "voidblade", "echoborn"})) {
            var lore = StoryLines.lore(pair[0]);
            assertTrue(lore.getAsJsonObject("classes").has(pair[1]), pair[0] + " has no line of its own for " + pair[1]);
            assertTrue(lore.getAsJsonObject("lineages").has(pair[2]), pair[0] + " has no line of its own for " + pair[2]);
        }
        assertTrue(StoryLines.classLine("nilo", "aeromancer").contains("Olimpo"));
    }

    @Test void noPageEverOffersMoreAnswersThanThePacketCarries() throws Exception {
        var all = catalog(); Quests.replaceData(all);
        // A veteran: everything claimed except a few quests left in each state, so every character has a long list.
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
                for (var choice : page.getValue().choices()) {
                    assertTrue(choice.text().length() <= 120, npc + ": " + choice.text());
                    assertTrue(choice.next().equals("end") || tree.nodes().containsKey(choice.next()), npc + " page " + page.getKey() + " leads to a missing page " + choice.next());
                }
            }
            // Every quest keeps its own page, where the automated clients and the old pager expect it.
            for (int i = 0; i < quests.size(); i++) assertTrue(tree.nodes().containsKey("q" + i), npc + " lost the page of " + quests.get(i).id());
            assertEquals(vocation.isEmpty(), !tree.nodes().containsKey("path"), "the class topic exists exactly when a class was chosen");
        }
        assertTrue(longest >= 5, "the veteran case should stress a character with many quests (had " + longest + ")");
    }

    @Test void aDecisionIsAskedOnceAfterItsMomentKeptForGoodAndHeardByOthers() throws Exception {
        var all = catalog(); Quests.replaceData(all);
        assertEquals(new HashSet<>(StoryLines.decisions()).size(), StoryLines.decisions().size());
        assertTrue(StoryLines.decisions().containsAll(List.of("iara_voz", "brasa_ferro", "mael_retorno", "persefone_semente")));
        // Before the first chapter is claimed Iara does not ask.
        var before = PlayerQuestData.empty();
        var early = StoryLines.build("iara", before, between(all, "iara", before), "mage", "astral", 3, 0, 0);
        assertTrue(early.nodes().keySet().stream().noneMatch(k -> k.startsWith("ask")));
        // After it, she asks; every answer stores the choice and leads to her reply.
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
        // Answered: never asked again, remembered by her, and heard by the others who care about that answer.
        var kept = after.withChoice("iara_voz", 1);
        assertEquals(1, kept.choice("iara_voz")); assertEquals(0, kept.choice("brasa_ferro"));
        var later = StoryLines.build("iara", kept, between(all, "iara", kept), "mage", "astral", 9, 0, 0);
        assertTrue(later.nodes().keySet().stream().noneMatch(k -> k.startsWith("ask")));
        assertTrue(later.nodes().get("memory").text().contains("prometeu guardar"));
        var vespera = StoryLines.build("vespera", kept, between(all, "vespera", kept), "mage", "astral", 9, 0, 0);
        assertTrue(vespera.nodes().get("memory").text().contains("Iara me contou"));
        var other = after.withChoice("iara_voz", 3);
        assertFalse(StoryLines.build("vespera", other, between(all, "vespera", other), "mage", "astral", 9, 0, 0).nodes().containsKey("memory"));
        assertTrue(StoryLines.build("nilo", other, between(all, "nilo", other), "mage", "astral", 9, 0, 0).nodes().get("memory").text().contains("não quis prometer"));
        // A choice never changes what a quest needs: the story cannot be locked by an answer.
        for (var q : all) assertEquals(QuestRules.state(q, after), QuestRules.state(q, kept), q.id());
        // The answer survives a save; a save from before the choices existed reads as "not answered".
        var loaded = PlayerQuestData.CODEC.parse(JsonOps.INSTANCE, PlayerQuestData.CODEC.encodeStart(JsonOps.INSTANCE, kept).getOrThrow()).getOrThrow();
        assertEquals(1, loaded.choice("iara_voz"));
        var old = new PlayerQuestData(List.of("cacador"), List.of("despertar"), Map.of("cacador#0", 3));
        assertEquals(0, old.choice("iara_voz"));
        // The first answer stands: answering again does not overwrite through the data API misuse either (value floor).
        assertEquals(1, kept.withChoice("x", 0).choice("x"));
    }
}
