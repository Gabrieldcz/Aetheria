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

/** Os seis tipos de objetivo adicionados com as classes elementais: o que conta, o que não conta e o que os dados podem dizer. */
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
        // Uma classe antiga não tem elemento: só "any", a sua classe ou a própria habilidade.
        var bash = CharacterCatalog.ability("warrior_initiate");
        assertEquals("", AbilityMath.element(bash.effect()));
        for (String element : QuestProgressRules.ELEMENTS) assertFalse(QuestProgressRules.abilityMatches("element:" + element, bash.owner(), bash.id(), bash.effect(), ""));
        assertTrue(QuestProgressRules.abilityMatches("any", bash.owner(), bash.id(), bash.effect(), ""));
        // O que os dados podem dizer.
        for (String ok : List.of("any", "element:earth", "element:void", "class:mage", "ability:mage_0_0", "effect:rockthrow")) assertTrue(QuestProgressRules.validAbilityTarget(ok), ok);
        for (String bad : List.of("", "all", "element:", "element:plasma", "class:Mage", "minecraft:stone", "ability:")) assertFalse(QuestProgressRules.validAbilityTarget(bad), bad);
        // Toda habilidade elemental das seis novas classes responde ao seu elemento, então objetivos "element:" são alcançáveis.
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
        // Uma reação real da tabela de regras: fogo num alvo encharcado é Vaporização.
        var steam = ComboRules.react("firebolt", false, EnumSet.of(ComboRules.State.SOAKED));
        assertNotNull(steam);
        assertTrue(QuestProgressRules.reactionMatches("kind:vaporize", steam.kind()));
        // Numa lição de habilidade "any", uma reação vale três conjurações no total (a própria conjuração já contou uma).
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
        // Vista duas vezes continua sendo uma página.
        assertEquals(1, QuestProgressRules.observed("#aetheria:dragon", List.of("dragon_fire", "dragon_fire")));
    }

    @Test void craftingCountsOnlyWhatWasMadeAfterTheStepOpened() {
        // Nada guardado ainda: nada conta, diga o que disser a estatística.
        assertEquals(0, QuestProgressRules.crafted(40, 0));
        int stored = QuestProgressRules.craftBaseline(40);
        assertTrue(stored > 0);
        assertEquals(0, QuestProgressRules.crafted(40, stored));
        assertEquals(1, QuestProgressRules.crafted(41, stored));
        assertEquals(5, QuestProgressRules.crafted(45, stored));
        // Um jogador que nunca fabricou o item ainda recebe uma linha de base que fica "guardada".
        assertEquals(1, QuestProgressRules.craftBaseline(0));
        assertEquals(2, QuestProgressRules.crafted(2, QuestProgressRules.craftBaseline(0)));
        // A linha de base fica com a missão e é apagada com ela.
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
        // Ir embora, morrer ou deixar uma onda se arrastar encerra a tentativa, mesmo com o último guardião derrubado.
        assertEquals(QuestProgressRules.Defence.LOST, QuestProgressRules.defence(1, 0, 2, false, 100));
        assertEquals(QuestProgressRules.Defence.LOST, QuestProgressRules.defence(0, 1, 2, false, 100));
        assertEquals(QuestProgressRules.Defence.LOST, QuestProgressRules.defence(1, 0, 2, true, QuestProgressRules.WAVE_TICKS + 1));
        assertEquals(QuestProgressRules.Defence.HOLD, QuestProgressRules.defence(1, 0, 2, true, QuestProgressRules.WAVE_TICKS));
        assertTrue(QuestProgressRules.RETRY_TICKS >= 200, "a lost defence cannot be restarted at once (no mob farm)");
        // O círculo do rito: distância no plano, com folga de altura.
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
        // O catálogo que o cliente recebe traz os novos passos sem mudança, guardião incluído.
        var all = List.of(QuestJson.parse(quest("DEFEND_POINT", "aetheria:atlantis;0;2;0;18", 3, "minecraft:drowned")));
        assertEquals(all, QuestJson.decode(QuestJson.encode(all)));
        // Todo tipo tem uma descrição de reserva legível.
        for (var type : QuestObjectiveType.values()) assertFalse(new QuestObjective(type, "aetheria:x", 1).describe().isBlank(), type.name());
    }

    /**
     * Um único item ou criatura desconhecido faz o servidor rejeitar o catálogo inteiro ao carregá-lo. Os registros não
     * estão disponíveis aqui, então o teste confere a melhor alternativa: todo item do mod que uma missão cita tem seu modelo de item, e
     * toda criatura do mod tem seu nome.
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

    /** Por que as quatro provações pedem uso de habilidade e não uma reação: essas classes não conseguem disparar uma sozinhas. */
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
        // Se esta lista mudar, docs/HISTORIA.md (a seção das provações) e o texto de elem_05_convergencia mudam junto.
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
            // Travada até seu portão ser resgatado, depois um ciclo de vida completo, exatamente uma vez.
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
        // As provações elementais nunca exigem uma reação (oito classes não conseguem disparar uma sozinhas): só a final exige.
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
        // Nenhuma missão antiga depende de uma nova: um save antigo mantém exatamente a progressão que tinha.
        for (var q : all) if (fresh.stream().noneMatch(q.id()::equals)) assertTrue(q.prerequisites().stream().noneMatch(fresh::contains), q.id());
    }
}
