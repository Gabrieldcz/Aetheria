package com.aetheria.quests;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** How the journal files the quests, and which quest the tracker follows. */
class QuestGroupsTest {
    @AfterEach void restore() { Quests.replaceData(List.of()); }

    @Test void everyQuestIsFiledUnderTheGroupItsIdNames() throws Exception {
        var all = new ArrayList<QuestDefinition>();
        try (var files = Files.list(Path.of("src/main/resources/data/aetheria/quests"))) {
            for (var file : files.sorted().toList()) all.add(QuestJson.parse(JsonParser.parseString(Files.readString(file)).getAsJsonObject()));
        }
        Quests.replaceData(all);
        var count = new EnumMap<QuestGroups.Group, Integer>(QuestGroups.Group.class);
        for (var q : Quests.all()) count.merge(QuestGroups.of(q.id()), 1, Integer::sum);
        assertEquals(8, count.get(QuestGroups.Group.MAIN), "the eight chapters");
        assertEquals(10, count.get(QuestGroups.Group.ARCS), "five of the Underworld, Olympus, two of Atlantis, Valcoroa and the dragon pact");
        assertEquals(5, count.get(QuestGroups.Group.TRIALS), "the four elemental trials and their capstone");
        assertEquals(19, count.get(QuestGroups.Group.SIDE), "eighteen side stories and the night siege");
        assertEquals(16, count.get(QuestGroups.Group.ERRANDS), "ten village errands and six traveller errands");
        assertEquals(25, count.get(QuestGroups.Group.JOURNEY), "the survival journey that came before the campaign");
        assertEquals(Quests.all().size(), count.values().stream().mapToInt(Integer::intValue).sum());
        assertEquals(QuestGroups.Group.TRIALS, QuestGroups.of("elem_03_agua"));
        assertEquals(QuestGroups.Group.ARCS, QuestGroups.of("atl_01_luzes_sob_a_mare"));
        assertEquals(QuestGroups.Group.ARCS, QuestGroups.of("sky_01_trovao"));
        assertEquals(QuestGroups.Group.JOURNEY, QuestGroups.of("despertar"));
        // Each group has its own heading key and its own colour, so the list tells them apart at a glance.
        var keys = new HashSet<String>(); var colors = new HashSet<Integer>();
        for (var group : QuestGroups.Group.values()) { assertTrue(keys.add(group.key())); assertTrue(colors.add(group.color)); assertEquals(0xFF000000, group.color & 0xFF000000); }
    }

    @Test void theTrackerFollowsThePinnedQuestOnlyWhileItIsUnderWay() {
        var active = List.of("side_03_guarda_limiar", "hist_04_selo_cinza", "elem_02_fogo");
        // Nothing pinned: a chapter comes first, then the rest by id.
        assertEquals("hist_04_selo_cinza", QuestGroups.tracked(active, ""));
        assertEquals("hist_04_selo_cinza", QuestGroups.tracked(active, null));
        assertEquals("elem_02_fogo", QuestGroups.tracked(List.of("side_03_guarda_limiar", "elem_02_fogo"), ""));
        // Pinned and under way: it wins, even over a chapter.
        assertEquals("elem_02_fogo", QuestGroups.tracked(active, "elem_02_fogo"));
        // Pinned but finished (no longer under way): the tracker falls back instead of going blank.
        assertEquals("hist_04_selo_cinza", QuestGroups.tracked(active, "atl_02_mare_dos_afogados"));
        assertNull(QuestGroups.tracked(List.of(), "elem_02_fogo"));
    }
}
