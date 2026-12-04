package com.aetheria.quests;

import com.aetheria.character.CharacterCatalog;
import com.aetheria.util.AbilityMath;
import com.aetheria.util.ComboRules;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The six objective types added with the elemental classes: what counts, what does not, and what the data may say. */
class QuestProgressRulesTest {
    @AfterEach void restore() { Quests.replaceData(List.of()); }

    private static JsonObject quest(String type, String target, int count, String npc) {
        var json = JsonParser.parseString("{\"id\":\"t_new\",\"title\":\"T\",\"description\":\"D\",\"prerequisites\":[],\"steps\":[],\"rewards\":{\"experience\":1,\"points\":0,\"items\":[]},\"dialogue\":[\"a\"]}").getAsJsonObject();
        var step = new JsonObject();
        step.addProperty("type", type); step.addProperty("target", target); step.addProperty("count", count); step.addProperty("text", "passo");
        if (npc != null) step.addProperty("npc", npc);
        json.getAsJsonArray("steps").add(step);
        return json;
    }

    @Test void abilityTargetsNameAnyCastAnElementAClassOrOneAbility() {
        var rock = CharacterCatalog.ability("geomancer_initiate");
        assertEquals("earth", AbilityMath.element(rock.effect()));
        assertTrue(QuestProgressRules.abilityMatches("any", rock.owner(), rock.id(), rock.effect(), "earth"));
        assertTrue(QuestProgressRules.abilityMatches("element:earth", rock.owner(), rock.id(), rock.effect(), "earth"));
        assertFalse(QuestProgressRules.abilityMatches("element:fire", rock.owner(), rock.id(), rock.effect(), "earth"));
        assertTrue(QuestProgressRules.abilityMatches("class:geomancer", rock.owner(), rock.id(), rock.effect(), "earth"));
        assertFalse(QuestProgressRules.abilityMatches("class:mage", rock.owner(), rock.id(), rock.effect(), "earth"));
        assertTrue(QuestProgressRules.abilityMatches("ability:geomancer_initiate", rock.owner(), rock.id(), rock.effect(), "earth"));
        assertTrue(QuestProgressRules.abilityMatches("effect:" + rock.effect(), rock.owner(), rock.id(), rock.effect(), "earth"));
        assertFalse(QuestProgressRules.abilityMatches("effect:meteor", rock.owner(), rock.id(), rock.effect(), "earth"));
        // An old class has no element: only "any", its class or the ability itself.
        var bash = CharacterCatalog.ability("warrior_initiate");
        assertEquals("", AbilityMath.element(bash.effect()));
        for (String element : QuestProgressRules.ELEMENTS) assertFalse(QuestProgressRules.abilityMatches("element:" + element, bash.owner(), bash.id(), bash.effect(), ""));
        assertTrue(QuestProgressRules.abilityMatches("any", bash.owner(), bash.id(), bash.effect(), ""));
        // What the data may say.
        for (String ok : List.of("any", "element:earth", "element:void", "class:mage", "ability:mage_0_0", "effect:rockthrow")) assertTrue(QuestProgressRules.validAbilityTarget(ok), ok);
        for (String bad : List.of("", "all", "element:", "element:plasma", "class:Mage", "minecraft:stone", "ability:")) assertFalse(QuestProgressRules.validAbilityTarget(bad), bad);
        // Every elemental ability of the six new classes answers to its element, so "element:" objectives are reachable.
        var reachable = new HashSet<String>();
        for (var c : CharacterCatalog.classes()) for (var a : c.skills()) reachable.add(AbilityMath.element(a.effect()));
        assertTrue(reachable.containsAll(QuestProgressRules.ELEMENTS));
    }

    @Test void aReactionCountsByKindAndTeachesFasterOnOpenLessons() {
        for (var kind : ComboRules.Kind.values()) {
            String target = "kind:" + kind.name().toLowerCase();
            assertTrue(QuestProgressRules.validComboTarget(target), target);
            assertTrue(QuestProgressRules.reactionMatches(target, kind));
            assertTrue(QuestProgressRules.reactionMatches("any", kind));
            for (var other : ComboRules.Kind.values()) if (other != kind) assertFalse(QuestProgressRules.reactionMatches(target, other));
        }
        assertFalse(QuestProgressRules.validComboTarget("kind:fusion"));
        assertFalse(QuestProgressRules.validComboTarget("vaporize"));
        assertFalse(QuestProgressRules.reactionMatches("kind:vaporize", null));
        // A real reaction from the rule table: fire on a soaked target is Vaporização.
        var steam = ComboRules.react("firebolt", false, EnumSet.of(ComboRules.State.SOAKED));
        assertNotNull(steam);
        assertTrue(QuestProgressRules.reactionMatches("kind:vaporize", steam.kind()));
        // On an "any" ability lesson a reaction is worth three casts in all (the cast itself already counted one).
        assertEquals(3, QuestProgressRules.REACTION_CREDIT);
        assertEquals(2, QuestProgressRules.reactionBonus("any"));
        assertEquals(0, QuestProgressRules.reactionBonus("element:fire"));
        assertEquals(0, QuestProgressRules.reactionBonus("class:mage"));
    }

    @Test void journalPagesAreMatchedExactlyOrByFamily() {
        var journal = List.of("crystal_deer", "dragon_fire", "dragon_tide", "moss_troll", "dragonfly_fake");
        assertEquals(1, QuestProgressRules.observed("aetheria:crystal_deer", journal));
        assertEquals(0, QuestProgressRules.observed("aetheria:songbird", journal));
        assertEquals(2, QuestProgressRules.observed("#aetheria:dragon", journal), "a family is its prefix plus an underscore: dragonfly is no dragon");
        assertEquals(0, QuestProgressRules.observed("#aetheria:beast", journal));
        assertFalse(QuestProgressRules.creatureMatches("aetheria:dragon", "dragon_fire"), "an exact page is not a family");
        // Seen twice is still one page.
        assertEquals(1, QuestProgressRules.observed("#aetheria:dragon", List.of("dragon_fire", "dragon_fire")));
    }

    @Test void craftingCountsOnlyWhatWasMadeAfterTheStepOpened() {
        // Nothing stored yet: nothing counts, whatever the statistic says.
        assertEquals(0, QuestProgressRules.crafted(40, 0));
        int stored = QuestProgressRules.craftBaseline(40);
        assertTrue(stored > 0);
        assertEquals(0, QuestProgressRules.crafted(40, stored));
        assertEquals(1, QuestProgressRules.crafted(41, stored));
        assertEquals(5, QuestProgressRules.crafted(45, stored));
        // A player who never crafted the item still gets a baseline that is "stored".
        assertEquals(1, QuestProgressRules.craftBaseline(0));
        assertEquals(2, QuestProgressRules.crafted(2, QuestProgressRules.craftBaseline(0)));
        // The baseline lives with the quest and is cleared with it.
        var data = PlayerQuestData.empty().withActive("val_x").withCraftBaseline("val_x", 2, stored).withProgress("val_x", 2, 1);
        assertEquals(stored, data.craftBaseline("val_x", 2));
        var loaded = PlayerQuestData.CODEC.parse(JsonOps.INSTANCE, PlayerQuestData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow()).getOrThrow();
        assertEquals(stored, loaded.craftBaseline("val_x", 2));
        var reset = data.resetQuest("val_x");
        assertEquals(0, reset.craftBaseline("val_x", 2));
        assertEquals(0, reset.progress("val_x", 2));
    }

    @Test void aDefenceIsWonWaveByWaveAndLostByLeavingOrStalling() {
        assertEquals(3, QuestProgressRules.waveSize(0)); assertEquals(4, QuestProgressRules.waveSize(1)); assertEquals(6, QuestProgressRules.waveSize(3)); assertEquals(6, QuestProgressRules.waveSize(40));
        assertEquals(3, QuestProgressRules.waveSize(-2));
        assertEquals(QuestProgressRules.Defence.HOLD, QuestProgressRules.defence(2, 0, 2, true, 100));
        assertEquals(QuestProgressRules.Defence.NEXT_WAVE, QuestProgressRules.defence(0, 0, 2, true, 100));
        assertEquals(QuestProgressRules.Defence.WON, QuestProgressRules.defence(0, 1, 2, true, 100));
        assertEquals(QuestProgressRules.Defence.WON, QuestProgressRules.defence(0, 0, 1, true, 0));
        // Walking away, dying or letting a wave drag on ends the attempt, even with the last guardian down.
        assertEquals(QuestProgressRules.Defence.LOST, QuestProgressRules.defence(1, 0, 2, false, 100));
        assertEquals(QuestProgressRules.Defence.LOST, QuestProgressRules.defence(0, 1, 2, false, 100));
        assertEquals(QuestProgressRules.Defence.LOST, QuestProgressRules.defence(1, 0, 2, true, QuestProgressRules.WAVE_TICKS + 1));
        assertEquals(QuestProgressRules.Defence.HOLD, QuestProgressRules.defence(1, 0, 2, true, QuestProgressRules.WAVE_TICKS));
        assertTrue(QuestProgressRules.RETRY_TICKS >= 200, "a lost defence cannot be restarted at once (no mob farm)");
        // The rite's circle: flat distance, with headroom.
        assertTrue(QuestProgressRules.inCircle(3, 2, 4, 10)); assertFalse(QuestProgressRules.inCircle(8, 0, 8, 10)); assertFalse(QuestProgressRules.inCircle(0, 30, 0, 10));
        assertTrue(QuestProgressRules.RITE_TICKS >= 40 && QuestProgressRules.RITE_TICKS <= 100);
    }

    @Test void theDataContractAcceptsTheNewTypesAndRejectsMalformedOnes() {
        assertEquals(QuestObjectiveType.USE_ABILITY, QuestJson.parse(quest("USE_ABILITY", "element:water", 5, null)).objectives().getFirst().type());
        assertEquals(QuestObjectiveType.TRIGGER_COMBO, QuestJson.parse(quest("TRIGGER_COMBO", "kind:swirl", 2, null)).objectives().getFirst().type());
        assertEquals(QuestObjectiveType.INTERACT_RITUAL, QuestJson.parse(quest("INTERACT_RITUAL", "aetheria:seal_1;0;1;0;10", 1, null)).objectives().getFirst().type());
        assertEquals(QuestObjectiveType.OBSERVE_CREATURE, QuestJson.parse(quest("OBSERVE_CREATURE", "#aetheria:dragon", 2, null)).objectives().getFirst().type());
        assertEquals(QuestObjectiveType.CRAFT_ITEM, QuestJson.parse(quest("CRAFT_ITEM", "aetheria:seed_lantern", 3, null)).objectives().getFirst().type());
        var defend = QuestJson.parse(quest("DEFEND_POINT", "aetheria:atlantis;0;2;0;18", 3, "minecraft:drowned")).objectives().getFirst();
        assertEquals("minecraft:drowned", defend.npc()); assertEquals(3, defend.count());
        assertThrows(IllegalArgumentException.class, () -> QuestJson.parse(quest("USE_ABILITY", "element:plasma", 5, null)));
        assertThrows(IllegalArgumentException.class, () -> QuestJson.parse(quest("TRIGGER_COMBO", "Vaporização", 1, null)));
        assertThrows(IllegalArgumentException.class, () -> QuestJson.parse(quest("INTERACT_RITUAL", "aetheria:seal_1", 1, null)));
        assertThrows(IllegalArgumentException.class, () -> QuestJson.parse(quest("DEFEND_POINT", "aetheria:seal_1;0;1;0;14", 2, null)), "a defence names its guardian");
        assertThrows(IllegalArgumentException.class, () -> QuestJson.parse(quest("DEFEND_POINT", "aetheria:seal_1;0;1;0;14", 9, "minecraft:husk")), "at most five waves");
        assertThrows(IllegalArgumentException.class, () -> QuestJson.parse(quest("OBSERVE_CREATURE", "aetheria:crystal_deer", 2, null)), "one exact page counts once");
        assertThrows(IllegalArgumentException.class, () -> QuestJson.parse(quest("CRAFT_ITEM", "not an item", 1, null)));
        // The catalogue the client receives carries the new steps unchanged, guardian included.
        var all = List.of(QuestJson.parse(quest("DEFEND_POINT", "aetheria:atlantis;0;2;0;18", 3, "minecraft:drowned")));
        assertEquals(all, QuestJson.decode(QuestJson.encode(all)));
        // Every type has a readable fallback description.
        for (var type : QuestObjectiveType.values()) assertFalse(new QuestObjective(type, "aetheria:x", 1).describe().isBlank(), type.name());
    }

    /**
     * One unknown item or creature makes the server reject the whole catalogue when it loads. The registries are not
     * available here, so the test checks the next best thing: every mod item a quest names has its item model, and
     * every mod creature has its name.
     */
    @Test void everyModItemAndCreatureAQuestNamesHasItsAssets() throws Exception {
        var lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/aetheria/lang/pt_br.json"))).getAsJsonObject();
        int checked = 0;
        try (var files = Files.list(Path.of("src/main/resources/data/aetheria/quests"))) {
            for (var file : files.sorted().toList()) {
                var q = QuestJson.parse(JsonParser.parseString(Files.readString(file)).getAsJsonObject());
                var items = new java.util.ArrayList<String>();
                for (var reward : q.items()) items.add(reward.item());
                var creatures = new java.util.ArrayList<String>();
                for (var step : q.objectives()) {
                    switch (step.type()) {
                        case COLLECT_ITEM, DELIVER_ITEM, CRAFT_ITEM -> items.add(step.target());
                        case KILL_MOB, DEFEAT_BOSS -> creatures.add(step.target());
                        case DEFEND_POINT -> creatures.add(step.npc());
                        default -> { }
                    }
                }
                for (String item : items) if (item.startsWith("aetheria:")) {
                    assertTrue(Files.exists(Path.of("src/main/resources/assets/aetheria/models/item/" + item.substring(9) + ".json")), q.id() + " names an item with no model: " + item);
                    checked++;
                }
                for (String creature : creatures) if (creature.startsWith("aetheria:")) {
                    assertTrue(lang.has("entity.aetheria." + creature.substring(9)), q.id() + " names a creature with no name: " + creature);
                    checked++;
                }
            }
        }
        assertTrue(checked >= 40, "the check must actually look at the catalogue (looked at " + checked + ")");
    }

    /** Why the four trials ask for ability use and not for a reaction: these classes cannot set one off by themselves. */
    @Test void someClassesCannotReactAloneSoOnlyTheCapstoneAsksForAReaction() {
        var alone = new java.util.TreeSet<String>();
        for (var c : CharacterCatalog.classes()) {
            boolean reacts = false;
            for (var first : c.skills()) {
                var state = ComboRules.applies(first.effect());
                if (state == null) continue;
                for (var second : c.skills()) {
                    var style = com.aetheria.util.CastMotion.style(second.effect());
                    boolean melee = style == com.aetheria.util.CastMotion.Style.SLASH || style == com.aetheria.util.CastMotion.Style.HEAVY || style == com.aetheria.util.CastMotion.Style.MARTIAL;
                    if (ComboRules.react(second.effect(), melee, EnumSet.of(state)) != null) reacts = true;
                }
            }
            if (!reacts) alone.add(c.id());
        }
        // If this list changes, docs/HISTORIA.md (the trials section) and the text of elem_05_convergencia change with it.
        assertEquals(Set.of("aeromancer", "assassin", "chronomancer", "monk", "necromancer", "pyromancer", "ranger", "warrior"), alone);
    }

    @Test void everyNewObjectiveTypeIsUsedByARealQuestAndTheNewArcsAreWhole() throws Exception {
        var all = new java.util.ArrayList<QuestDefinition>();
        try (var files = Files.list(Path.of("src/main/resources/data/aetheria/quests"))) {
            for (var file : files.sorted().toList()) all.add(QuestJson.parse(JsonParser.parseString(Files.readString(file)).getAsJsonObject()));
        }
        Quests.replaceData(all);
        var used = new HashSet<QuestObjectiveType>();
        for (var q : all) for (var step : q.objectives()) used.add(step.type());
        for (var type : List.of(QuestObjectiveType.USE_ABILITY, QuestObjectiveType.TRIGGER_COMBO, QuestObjectiveType.INTERACT_RITUAL, QuestObjectiveType.OBSERVE_CREATURE, QuestObjectiveType.CRAFT_ITEM, QuestObjectiveType.DEFEND_POINT))
            assertTrue(used.contains(type), type + " exists in the engine but no quest asks for it");
        var fresh = List.of("elem_01_terra", "elem_02_fogo", "elem_03_agua", "elem_04_ar", "elem_05_convergencia", "atl_01_luzes_sob_a_mare", "atl_02_mare_dos_afogados", "val_01_portoes_de_valcoroa", "drg_01_pacto_draconico");
        for (String id : fresh) {
            var q = Quests.byId(id).orElseThrow(() -> new AssertionError("missing " + id));
            assertEquals(4, q.dialogue().size(), id); assertFalse(q.npc().isEmpty(), id); assertTrue(q.sequential(), id);
            assertTrue(q.rewardXp() > 0 && !q.items().isEmpty(), id);
            for (var step : q.objectives()) assertFalse(step.label().isBlank(), id + " has a step without a text");
            // Locked until its gate is claimed, then a full life cycle, exactly once.
            assertEquals(QuestRules.State.LOCKED, QuestRules.state(q, PlayerQuestData.empty()), id);
            var data = PlayerQuestData.empty();
            for (String gate : q.prerequisites()) data = data.withClaimed(gate);
            assertEquals(QuestRules.StartResult.OK, QuestRules.checkStart(q, data), id);
            data = data.withActive(id);
            for (int i = 0; i < q.objectives().size(); i++) {
                assertTrue(QuestRules.stepOpen(q, data, i), id + " step " + i);
                if (i + 1 < q.objectives().size()) assertFalse(QuestRules.stepOpen(q, data, i + 1), id + " lets step " + (i + 1) + " run early");
                data = data.withProgress(id, i, q.objectives().get(i).count());
            }
            assertEquals(QuestRules.ClaimResult.OK, QuestRules.checkClaim(q, data), id);
            data = data.withClaimed(id).withoutActive(id);
            assertEquals(QuestRules.StartResult.ALREADY_CLAIMED, QuestRules.checkStart(q, data), id);
        }
        // The elemental trials never demand a reaction (eight classes cannot set one off alone): only the capstone does.
        for (String id : fresh.subList(0, 4)) {
            var q = Quests.byId(id).orElseThrow();
            assertTrue(q.objectives().stream().noneMatch(s -> s.type() == QuestObjectiveType.TRIGGER_COMBO), id);
            assertTrue(q.objectives().stream().anyMatch(s -> s.type() == QuestObjectiveType.USE_ABILITY && s.target().equals("any")), id);
            assertTrue(q.objectives().stream().anyMatch(s -> s.type() == QuestObjectiveType.INTERACT_RITUAL), id);
            assertTrue(q.objectives().stream().anyMatch(s -> s.type() == QuestObjectiveType.DEFEND_POINT), id);
            assertTrue(Quests.CAMPAIGN_GATES.containsAll(q.prerequisites()), id + " opens with its seal chapter");
        }
        assertEquals(Set.copyOf(fresh.subList(0, 4)), Set.copyOf(Quests.byId("elem_05_convergencia").orElseThrow().prerequisites()));
        assertEquals(QuestService.ATLANTIS_QUEST, fresh.get(5));
        // No old quest depends on a new one: an old save keeps exactly the progression it had.
        for (var q : all) if (fresh.stream().noneMatch(q.id()::equals)) assertTrue(q.prerequisites().stream().noneMatch(fresh::contains), q.id());
    }
}
