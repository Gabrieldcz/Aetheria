package com.aetheria.quests;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Quests begin on their own: the triggers, the limit, giving up and the errands dealt one per visit. */
class QuestTriggersTest {
    /** The real catalogue: the 25 quests of the journey and every quest file the mod ships. */
    private static final List<QuestDefinition> CATALOGUE = load();

    private static List<QuestDefinition> load() {
        var all = new ArrayList<QuestDefinition>();
        for (var quest : Quests.all()) if (QuestGroups.of(quest.id()) == QuestGroups.Group.JOURNEY && !quest.id().startsWith("base_") && quest.npc().isEmpty()) all.add(quest);
        try (var files = Files.list(Path.of("src/main/resources/data/aetheria/quests"))) {
            for (var file : files.sorted().toList()) all.add(QuestJson.parse(JsonParser.parseString(Files.readString(file)).getAsJsonObject()));
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        return List.copyOf(all);
    }

    /** A player standing somewhere: what is near, what was left behind, what is in hand and underfoot. */
    private static final class World implements QuestTriggers.Facts {
        final Set<String> near = new HashSet<>(), items = new HashSet<>(), biomes = new HashSet<>(), structures = new HashSet<>(), creatures = new HashSet<>();
        /** Givers the player is neither near nor away from (between the two distances). */
        final Set<String> lingering = new HashSet<>();
        int taste;
        @Override public boolean near(String giver) { return near.contains(giver); }
        @Override public boolean away(String giver) { return !near.contains(giver) && !lingering.contains(giver); }
        @Override public boolean holds(String item) { return items.contains(item); }
        @Override public boolean inBiome(String biome) { return biomes.contains(biome); }
        @Override public boolean inStructure(String structure) { return structures.contains(structure); }
        @Override public boolean met(String creature) { return creatures.contains(creature); }
        @Override public int taste(String giver) { return taste; }
    }

    private static QuestDefinition quest(String id) { return CATALOGUE.stream().filter(q -> q.id().equals(id)).findFirst().orElseThrow(); }

    /** Runs a pass and takes up what it decided, the way the server does. */
    private static PlayerQuestData pass(PlayerQuestData data, World world, List<String> begun) {
        var decision = QuestTriggers.evaluate(CATALOGUE, data, world, 3);
        data = decision.data();
        for (String id : decision.begin()) data = data.withActive(id);
        if (begun != null) begun.addAll(decision.begin());
        return data;
    }
    private static PlayerQuestData claim(PlayerQuestData data, String id) { return data.withoutActive(id).withClaimed(id); }

    @Test void theCatalogueIsTheOneTheDiagnosisCounted() {
        assertEquals(83, CATALOGUE.size(), "25 of the journey and 58 files");
        assertEquals(25, CATALOGUE.stream().filter(q -> QuestGroups.of(q.id()) == QuestGroups.Group.JOURNEY).count());
    }

    @Test void theFirstChapterBeginsAloneAndNothingElseDoesInAnEmptyField() {
        var begun = new ArrayList<String>();
        pass(PlayerQuestData.empty(), new World(), begun);
        assertEquals(List.of("hist_01_despertar"), begun, "a new player far from everything gets the first chapter and only that");
    }

    @Test void claimingAChapterBeginsTheNextAtOnce() {
        var world = new World();
        var data = pass(PlayerQuestData.empty(), world, null);
        var begun = new ArrayList<String>();
        data = pass(claim(data, "hist_01_despertar"), world, begun);
        assertTrue(begun.contains("hist_02_mapa_partido"), "the second chapter follows the first: " + begun);
        assertFalse(begun.stream().anyMatch(id -> QuestGroups.of(id) == QuestGroups.Group.SIDE), "side stories wait for their place: " + begun);
        begun.clear();
        data = pass(claim(data, "hist_02_mapa_partido"), world, begun);
        assertTrue(begun.containsAll(List.of("hist_03_selo_memoria", "val_01_portoes_de_valcoroa")), "chapters and arcs chain: " + begun);
    }

    @Test void everyChainQuestBeginsOnceItsPrerequisitesAreClaimed() {
        var data = PlayerQuestData.empty();
        var world = new World();
        // Claim whatever begins, pass after pass: chapters, arcs and trials must all come without any place or item.
        var seen = new HashSet<String>();
        for (int round = 0; round < 40; round++) {
            var begun = new ArrayList<String>();
            data = pass(data, world, begun);
            if (begun.isEmpty()) break;
            seen.addAll(begun);
            for (String id : begun) data = claim(data, id);
        }
        for (var quest : CATALOGUE) {
            var group = QuestGroups.of(quest.id());
            if (group == QuestGroups.Group.MAIN || group == QuestGroups.Group.ARCS || group == QuestGroups.Group.TRIALS)
                assertTrue(seen.contains(quest.id()), quest.id() + " never began");
            if (group == QuestGroups.Group.SIDE || group == QuestGroups.Group.ERRANDS)
                assertFalse(seen.contains(quest.id()), quest.id() + " began with nobody near and nothing found");
        }
    }

    @Test void aSideStoryBeginsWhenThePlayerComesNearWhoGivesIt() {
        var world = new World();
        var data = claim(pass(PlayerQuestData.empty(), world, null), "hist_01_despertar");
        var begun = new ArrayList<String>();
        data = pass(data, world, begun);
        assertFalse(begun.contains("side_01_pao_vigilia"));
        world.near.add("iara");
        begun.clear();
        data = pass(data, world, begun);
        assertTrue(begun.contains("side_01_pao_vigilia"), "Iara's side story begins beside her: " + begun);
        assertFalse(begun.contains("side_03_guarda_limiar"), "Véspera's does not");
    }

    @Test void aSideStoryAlsoBeginsOnFindingItsBiomeOrItsCreature() {
        var world = new World();
        var data = PlayerQuestData.empty().withClaimed("hist_01_despertar").withClaimed("hist_02_mapa_partido").withClaimed("hist_03_selo_memoria");
        var begun = new ArrayList<String>();
        world.biomes.add("aetheria:prism_forest");
        data = pass(data, world, begun);
        assertTrue(begun.contains("side_05_caderno_vidro"), "walking into the prism forest opens Elian's notebook: " + begun);
        begun.clear();
        world.creatures.add("aetheria:wendigo");
        data = pass(data, world, begun);
        assertTrue(begun.contains("side_16_wendigo"), "meeting the wendigo opens its hunt: " + begun);
        // A common zombie is nobody's discovery: Véspera's watch needs Véspera.
        assertEquals("minecraft:zombie", quest("side_03_guarda_limiar").objectives().getFirst().target());
        world.creatures.add("minecraft:zombie");
        begun.clear();
        pass(data, world, begun);
        assertFalse(begun.contains("side_03_guarda_limiar"));
    }

    @Test void neverMoreThanThreeSideStoriesAndErrandsAtOnce() {
        var world = new World();
        var data = PlayerQuestData.empty();
        for (var quest : CATALOGUE) if (QuestGroups.of(quest.id()) == QuestGroups.Group.MAIN) data = data.withClaimed(quest.id());
        // Everybody is near and everything is found: the worst flood there can be.
        world.near.addAll(StoryNpcs.IDS); world.near.add("minecraft:villager"); world.near.add("aetheria:traveler");
        for (var quest : CATALOGUE) { var first = quest.objectives().getFirst(); world.biomes.add(first.target()); world.structures.add(first.target()); world.creatures.add(first.target()); }
        for (int round = 0; round < 5; round++) {
            data = pass(data, world, null);
            assertTrue(QuestTriggers.contextLoad(data.active()) <= QuestTriggers.CONTEXT_LIMIT, "round " + round + ": " + data.active());
        }
        assertEquals(QuestTriggers.CONTEXT_LIMIT, QuestTriggers.contextLoad(data.active()), "the three places are taken");
        // Handing one in frees one place, and exactly one more comes.
        String done = data.active().stream().filter(id -> QuestGroups.of(id) == QuestGroups.Group.SIDE).findFirst().orElseThrow();
        data = pass(claim(data, done), world, null);
        assertEquals(QuestTriggers.CONTEXT_LIMIT, QuestTriggers.contextLoad(data.active()));
    }

    @Test void aVillageGivesOneErrandPerVisit() {
        var world = new World();
        world.near.add("minecraft:villager"); world.taste = 4;
        var begun = new ArrayList<String>();
        var data = pass(PlayerQuestData.empty(), world, begun);
        var errands = begun.stream().filter(id -> id.startsWith("err_")).toList();
        assertEquals(1, errands.size(), "walking into a village begins one errand, not ten: " + begun);
        // Standing there, nothing more comes.
        begun.clear();
        data = pass(data, world, begun);
        assertTrue(begun.isEmpty(), begun.toString());
        // Handed in (the server marks the giver as resting): still nothing, until the player leaves and comes back.
        data = claim(data, errands.getFirst()).withResting("minecraft:villager", true);
        data = pass(data, world, begun);
        assertTrue(begun.isEmpty(), "no second errand on the heels of the first: " + begun);
        world.near.remove("minecraft:villager"); world.lingering.add("minecraft:villager");
        data = pass(data, world, begun);
        assertTrue(data.resting("minecraft:villager"), "a few steps away is not gone");
        world.lingering.clear();
        data = pass(data, world, begun);
        assertFalse(data.resting("minecraft:villager"));
        world.near.add("minecraft:villager");
        data = pass(data, world, begun);
        assertEquals(1, begun.size(), "a new visit, a new errand: " + begun);
        assertNotEquals(errands.getFirst(), begun.getFirst());
    }

    @Test void aQuestGivenUpStaysQuietUntilANewTrigger() {
        var world = new World();
        world.near.add("iara");
        var data = pass(PlayerQuestData.empty().withClaimed("hist_01_despertar"), world, null);
        assertTrue(data.isActive("side_01_pao_vigilia"));
        data = data.withProgress("side_01_pao_vigilia", 0, 7).abandon("side_01_pao_vigilia");
        assertFalse(data.isActive("side_01_pao_vigilia"));
        assertEquals(0, data.progress("side_01_pao_vigilia", 0), "what was done is given up with it");
        assertEquals(QuestRules.State.AVAILABLE, QuestRules.state(quest("side_01_pao_vigilia"), data));
        var begun = new ArrayList<String>();
        data = pass(data, world, begun);
        assertFalse(begun.contains("side_01_pao_vigilia"), "still beside Iara: it does not jump back");
        world.near.clear();
        data = pass(data, world, begun);
        assertFalse(data.abandoned("side_01_pao_vigilia"), "gone away: the mark lifts");
        assertFalse(begun.contains("side_01_pao_vigilia"));
        world.near.add("iara");
        data = pass(data, world, begun);
        assertTrue(begun.contains("side_01_pao_vigilia"), "coming back is the new trigger");
    }

    @Test void aChapterGivenUpDoesNotComeBackByItself() {
        var world = new World();
        var data = pass(PlayerQuestData.empty(), world, null).abandon("hist_01_despertar");
        var begun = new ArrayList<String>();
        world.lingering.add("iara");
        data = pass(data, world, begun);
        assertTrue(begun.isEmpty(), "given up near Iara: quiet");
        world.lingering.clear();
        data = pass(data, world, begun);
        // Away from Iara the mark lifts, and a chapter needs no place: it is under way again.
        assertEquals(List.of("hist_01_despertar"), begun);
    }

    @Test void theJourneyComesAsMilestonesNeverAllAtOnce() {
        var world = new World();
        var begun = new ArrayList<String>();
        var data = pass(PlayerQuestData.empty(), world, begun);
        assertFalse(begun.contains("despertar"), "nothing of the journey before the first workbench");
        world.items.add("minecraft:crafting_table");
        begun.clear();
        data = pass(data, world, begun);
        assertEquals(List.of("despertar"), begun);
        // With the first step claimed, twelve quests are open: none begins until its own moment.
        data = claim(data, "despertar");
        begun.clear();
        data = pass(data, world, begun);
        assertTrue(begun.isEmpty(), "twelve doors open, none walked through: " + begun);
        world.biomes.add("minecraft:desert");
        data = pass(data, world, begun);
        assertEquals(List.of("areias_antigas"), begun);
        begun.clear();
        world.creatures.add("aetheria:moss_troll");
        data = pass(data, world, begun);
        assertEquals(List.of("caca_musgosa"), begun);
    }

    @Test void theGoalsOfLevelAndTrialOfTheJourneyChain() {
        assertEquals(QuestTriggers.Kind.CHAIN, QuestTriggers.kind(quest("veterano")));
        assertEquals(QuestTriggers.Kind.CHAIN, QuestTriggers.kind(quest("senhor_mares")));
        assertEquals(QuestTriggers.Kind.DISCOVERY, QuestTriggers.kind(quest("cacador")));
        assertEquals(QuestTriggers.Kind.CONTEXT, QuestTriggers.kind(quest("err_pao_quente")));
        assertEquals(QuestTriggers.Kind.CHAIN, QuestTriggers.kind(quest("elem_05_convergencia")));
    }

    @Test void theMarksSurviveSavingAndAnOldSaveHasNone() {
        var data = PlayerQuestData.empty().withActive("side_01_pao_vigilia").abandon("side_01_pao_vigilia").withBriefed("hist_01_despertar").withResting("minecraft:villager", true).withAutostart(QuestTriggers.VERSION);
        var saved = PlayerQuestData.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, data).getOrThrow();
        var loaded = PlayerQuestData.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, saved).getOrThrow();
        assertTrue(loaded.abandoned("side_01_pao_vigilia"));
        assertTrue(loaded.briefed("hist_01_despertar"));
        assertTrue(loaded.resting("minecraft:villager"));
        assertEquals(QuestTriggers.VERSION, loaded.autostart());
        var old = PlayerQuestData.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, JsonParser.parseString("{\"active\":[\"cacador\"],\"claimed\":[\"despertar\"],\"progress\":{\"cacador#0\":2}}")).getOrThrow();
        assertEquals(0, old.autostart());
        assertFalse(old.abandoned("cacador"));
        assertEquals(2, old.progress("cacador", 0), "an old save keeps what it had");
    }

    @Test void anOldSaveWithOpenQuestsGetsItsChaptersWithoutAFlood() {
        // A veteran who had claimed four chapters under the old rules and never "accepted" anything else.
        var data = PlayerQuestData.empty();
        for (String id : List.of("hist_01_despertar", "hist_02_mapa_partido", "hist_03_selo_memoria", "hist_04_selo_cinza")) data = data.withClaimed(id);
        var begun = new ArrayList<String>();
        data = pass(data, new World(), begun);
        assertTrue(begun.contains("hist_05_selo_mare"));
        assertTrue(begun.stream().noneMatch(id -> { var g = QuestGroups.of(id); return g == QuestGroups.Group.SIDE || g == QuestGroups.Group.ERRANDS || g == QuestGroups.Group.JOURNEY; }), "only what chains: " + begun);
    }

    @Test void anErrandGivenUpClosesTheVisitAndIsNotDealtAgainOnTheSpot() {
        var world = new World();
        world.near.add("minecraft:villager"); world.taste = 2;
        var begun = new ArrayList<String>();
        var data = pass(PlayerQuestData.empty(), world, begun);
        String first = begun.stream().filter(id -> id.startsWith("err_")).findFirst().orElseThrow();
        data = QuestTriggers.abandon(quest(first), data);
        assertTrue(data.abandoned(first));
        assertTrue(data.resting("minecraft:villager"), "the village has nothing else for someone who has just walked off a job");
        begun.clear();
        data = pass(data, world, begun);
        assertTrue(begun.stream().noneMatch(id -> id.startsWith("err_")), "neither the same errand nor the next one: " + begun);
        // Gone and back: the same villager asks for the same thing again.
        world.near.clear();
        data = pass(data, world, begun);
        world.near.add("minecraft:villager");
        data = pass(data, world, begun);
        assertEquals(List.of(first), begun.stream().filter(id -> id.startsWith("err_")).toList());
    }

    @Test void askingForAQuestByHandLiftsTheMarkButNotTheLimit() {
        var data = PlayerQuestData.empty().withClaimed("hist_01_despertar").withClaimed("hist_02_mapa_partido");
        var bread = quest("side_01_pao_vigilia");
        // Given up: the journal (or asking Iara) may take it up again.
        var gaveUp = QuestTriggers.abandon(bread, data.withActive(bread.id()));
        assertEquals(QuestRules.StartResult.OK, QuestTriggers.checkResume(bread, gaveUp));
        // Three under way: no fourth, by hand or otherwise.
        var full = gaveUp.withActive("side_03_guarda_limiar").withActive("def_01_cerco_noturno").withActive("err_pao_quente");
        assertEquals(QuestRules.StartResult.TOO_MANY, QuestTriggers.checkResume(bread, full));
        // A chapter is never held back by side stories.
        assertEquals(QuestRules.StartResult.OK, QuestTriggers.checkResume(quest("hist_03_selo_memoria"), full));
        // And the old answers still stand: closed, under way, done.
        assertEquals(QuestRules.StartResult.NOT_AVAILABLE, QuestTriggers.checkResume(quest("side_05_caderno_vidro"), full));
        assertEquals(QuestRules.StartResult.ALREADY_ACTIVE, QuestTriggers.checkResume(quest("err_pao_quente"), full));
        assertEquals(QuestRules.StartResult.ALREADY_CLAIMED, QuestTriggers.checkResume(quest("hist_01_despertar"), full));
    }

    @Test void whenOnePlaceIsLeftTheNamedCharacterGetsItBeforeTheVillage() {
        var world = new World();
        world.near.add("iara"); world.near.add("minecraft:villager");
        var data = PlayerQuestData.empty().withClaimed("hist_01_despertar").withActive("side_03_guarda_limiar").withActive("def_01_cerco_noturno");
        var begun = new ArrayList<String>();
        pass(data, world, begun);
        assertTrue(begun.contains("side_01_pao_vigilia"), begun.toString());
        assertTrue(begun.stream().noneMatch(id -> id.startsWith("err_")), begun.toString());
    }

    @Test void everySideStoryAndErrandHasAWayToBegin() {
        // Each of them has a giver the player can walk up to; none depends on a button.
        for (var q : CATALOGUE) if (QuestTriggers.kind(q) == QuestTriggers.Kind.CONTEXT) {
            assertFalse(q.npc().isEmpty(), q.id() + " has nobody to give it");
            assertTrue(QuestTriggers.pooled(q) ? List.of("minecraft:villager", "aetheria:traveler").contains(q.npc()) : StoryNpcs.IDS.contains(q.npc()), q.id() + " is given by " + q.npc());
        }
        // And each milestone of the journey names something the world can show: an item, a creature, a place.
        for (var q : CATALOGUE) if (QuestTriggers.kind(q) == QuestTriggers.Kind.DISCOVERY) assertFalse(q.objectives().getFirst().target().isBlank(), q.id());
    }
}
