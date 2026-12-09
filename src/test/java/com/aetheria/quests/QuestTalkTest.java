package com.aetheria.quests;

import com.aetheria.dialogue.DialogueService;
import com.aetheria.dialogue.StoryLines;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Nobody accepts a quest in a conversation any more: the giver tells it, and asking is at most a way to begin it. */
class QuestTalkTest {
    @AfterEach void restore() { Quests.replaceData(List.of()); }

    private static List<QuestDefinition> catalog() throws Exception {
        var all = new ArrayList<QuestDefinition>();
        try (var files = Files.list(Path.of("src/main/resources/data/aetheria/quests"))) {
            for (var file : files.sorted().toList()) all.add(QuestJson.parse(JsonParser.parseString(Files.readString(file)).getAsJsonObject()));
        }
        return all;
    }
    private static List<QuestDefinition> between(List<QuestDefinition> all, String npc, PlayerQuestData data) {
        return all.stream().filter(q -> StoryNpcs.giver(q).equals(npc) || data.isActive(q.id()) && StoryNpcs.recipient(q).equals(npc))
            .filter(q -> QuestRules.state(q, data) != QuestRules.State.LOCKED).toList();
    }
    private static DialogueService.Tree iara(List<QuestDefinition> all, PlayerQuestData data) { return StoryLines.build("iara", data, between(all, "iara", data), "", "", 3, 0, 0); }
    private static List<String> actions(DialogueService.Node node) { return node.choices().stream().map(DialogueService.Choice::action).toList(); }

    @Test void aQuestUnderWayIsToldOnceAndListeningPromisesNothing() throws Exception {
        var all = catalog(); Quests.replaceData(all);
        var first = all.stream().filter(q -> q.id().equals("hist_01_despertar")).findFirst().orElseThrow();
        // It began on its own; Iara has not explained it yet.
        var data = PlayerQuestData.empty().withActive(first.id());
        var tree = iara(all, data);
        var page = tree.nodes().get("q0");
        assertEquals(QuestText.dialogueLine(first, 0), page.text(), "the telling is the line she used to offer the quest with (as a language key with the file's words behind it)");
        assertTrue(actions(page).contains("quest_brief:" + first.id()));
        assertTrue(actions(page).stream().noneMatch(a -> a.startsWith("quest_start")), "nothing is accepted: the quest is already under way");
        assertTrue(page.choices().stream().anyMatch(c -> c.action().isEmpty()), "one answer simply leaves it for later");
        assertEquals("ACTIVE", tree.state());
        // Told: from now on she only reminds.
        var told = iara(all, data.withBriefed(first.id())).nodes().get("q0");
        assertEquals(QuestText.dialogueLine(first, 1), told.text());
        assertTrue(actions(told).stream().allMatch(String::isEmpty));
    }

    @Test void noConversationOfAnyCharacterCarriesAnAcceptAnswer() throws Exception {
        var all = catalog(); Quests.replaceData(all);
        var veteran = PlayerQuestData.empty();
        for (var q : all) if (q.id().startsWith("hist_")) veteran = veteran.withClaimed(q.id());
        var busy = veteran;
        for (var q : all) if (!busy.isClaimed(q.id()) && QuestRules.prerequisitesMet(q, java.util.Set.copyOf(busy.claimed()))) busy = busy.withActive(q.id());
        for (var data : List.of(PlayerQuestData.empty(), PlayerQuestData.empty().withActive("hist_01_despertar"), veteran, busy)) for (String npc : StoryNpcs.IDS) {
            var tree = StoryLines.build(npc, data, between(all, npc, data), "", "", 5, 1, 0);
            for (var page : tree.nodes().entrySet()) for (var choice : page.getValue().choices()) {
                assertFalse(choice.text().contains("contar comigo"), npc + "/" + page.getKey() + " still offers to accept");
                // A quest that has not begun begins by being asked about: the question itself, never an answer to an offer.
                if (choice.action().startsWith("quest_start")) assertTrue(page.getKey().equals("root") || page.getKey().equals("tasks"), npc + "/" + page.getKey() + " starts a quest from inside its own page");
            }
        }
    }

    @Test void aQuestThatHasNotBegunBeginsByBeingAskedAbout() throws Exception {
        var all = catalog(); Quests.replaceData(all);
        // The bread for the vigil was given up: it waits, and asking Iara about it is the way back.
        var data = PlayerQuestData.empty().withClaimed("hist_01_despertar").withActive("side_01_pao_vigilia").abandon("side_01_pao_vigilia");
        var tree = iara(all, data);
        var asks = new ArrayList<String>();
        for (var page : tree.nodes().values()) for (var choice : page.choices()) if (!choice.action().isEmpty()) asks.add(choice.action());
        assertTrue(asks.contains("quest_start:side_01_pao_vigilia"), asks.toString());
        assertEquals("dialogue.aetheria.story.too_many", tree.nodes().get("fail").text(), "the only refusal left is the limit, and it says so");
    }

    @Test void theLinesThatTellAQuestNeverAskForAYes() throws Exception {
        // The first line of every quest is now a telling, heard when the quest is already under way: it may not wait for an answer.
        for (var q : catalog()) {
            String line = q.dialogue().isEmpty() ? "" : q.dialogue().get(0).toLowerCase(java.util.Locale.ROOT);
            for (String asking : List.of("aceita", "topa", "você faria", "pode me ajudar?", "posso contar com você?", "o que me diz"))
                assertFalse(line.contains(asking), q.id() + " still asks to be accepted: " + q.dialogue().get(0));
        }
    }
}
