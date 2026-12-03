package com.aetheria.journey;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Traveler's Diary: its notes, rumors and directions, its saved data, and that every line it can write exists in both languages. */
class DiaryRulesTest {
    @Test
    void pointsOfTheCompassFollowTheWorld() {
        // north is -Z, east is +X
        assertEquals("n", DiaryRules.point(0, -100));
        assertEquals("e", DiaryRules.point(100, 0));
        assertEquals("s", DiaryRules.point(0, 100));
        assertEquals("w", DiaryRules.point(-100, 0));
        assertEquals("ne", DiaryRules.point(70, -70));
        assertEquals("sw", DiaryRules.point(-70, 70));
        assertEquals("nw", DiaryRules.point(-70, -70));
        assertEquals("se", DiaryRules.point(70, 70));
        assertEquals("", DiaryRules.point(0, 0));
    }

    @Test
    void distancesAreSaidVaguely() {
        assertEquals("near", DiaryRules.band(0));
        assertEquals("near", DiaryRules.band(399));
        assertEquals("walk", DiaryRules.band(400));
        assertEquals("far", DiaryRules.band(1200));
        assertEquals("very_far", DiaryRules.band(3000));
    }

    @Test
    void argumentsRoundTrip() {
        var map = new LinkedHashMap<String, String>();
        map.put("src", "traveler");
        map.put("city", "vidral");
        map.put("dir", "ne");
        map.put("dist", "812");
        String text = DiaryRules.args(map);
        assertEquals("src=traveler;city=vidral;dir=ne;dist=812", text);
        assertEquals(map, DiaryRules.args(text));
        assertTrue(DiaryRules.args("").isEmpty());
        assertTrue(DiaryRules.args((String) null).isEmpty());
    }

    @Test
    void notesHaveAKindASubjectAndASection() {
        assertEquals("city", DiaryRules.kind("city:vidral"));
        assertEquals("vidral", DiaryRules.subject("city:vidral"));
        assertEquals("minecraft:plains", DiaryRules.subject("biome:minecraft:plains"));
        assertEquals(DiaryRules.Section.PLACES, DiaryRules.section("biome:minecraft:plains"));
        assertEquals(DiaryRules.Section.CREATURES, DiaryRules.section("beat:hades"));
        assertEquals(DiaryRules.Section.ELEMENTS, DiaryRules.section("reaction:OVERLOAD"));
        assertEquals(DiaryRules.Section.RUMORS, DiaryRules.section("rumor:atlantis"));
        assertEquals(DiaryRules.Section.DAYS, DiaryRules.section("moment:first_city"));
        assertTrue(DiaryRules.onAtlas("city:vidral"));
        assertTrue(DiaryRules.onAtlas("place:forest_vault"));
        assertFalse(DiaryRules.onAtlas("place:nether"), "other worlds are not drawn on the map of the surface");
        assertFalse(DiaryRules.onAtlas("biome:minecraft:plains"));
    }

    @Test
    void regionalStructuresAreRecognised() {
        var r = DiaryRules.regional("desert_vault");
        assertNotNull(r);
        assertEquals("desert", r[0]);
        assertEquals("vault", r[1]);
        assertNull(DiaryRules.regional("raizfundia"));
        assertTrue(DiaryRules.notable("raizfundia"));
        assertTrue(DiaryRules.notable("ocean_lookout"));
        assertTrue(DiaryRules.notable("wreck_cog"));
        assertFalse(DiaryRules.notable("village_plains"));
    }

    @Test
    void aTellerNeverRepeatsARumorNorTellsOneAlreadyTrue() {
        Set<String> notes = new HashSet<>();
        var first = DiaryRules.nextRumor("guide", notes);
        assertNotNull(first);
        assertEquals(DiaryRules.TELLERS.get("guide").getFirst(), first.id());
        notes.add("rumor:" + first.id());
        var second = DiaryRules.nextRumor("guide", notes);
        assertNotNull(second);
        assertFalse(second.id().equals(first.id()));
        // the third on the list is already true: the player has been there, so it is skipped
        String third = DiaryRules.TELLERS.get("guide").get(2);
        notes.add("rumor:" + second.id());
        notes.addAll(DiaryRules.RUMORS.get(third).confirmedBy().stream().filter(c -> !c.endsWith("*")).limit(1).toList());
        var next = DiaryRules.nextRumor("guide", notes);
        assertNotNull(next);
        assertFalse(next.id().equals(third));
        // everything heard: nothing more
        for (String id : DiaryRules.TELLERS.get("guide")) notes.add("rumor:" + id);
        assertNull(DiaryRules.nextRumor("guide", notes));
        assertNull(DiaryRules.nextRumor("nobody", Set.of()));
    }

    @Test
    void rumorsComeTrueByNameOrByPrefix() {
        var dragons = DiaryRules.RUMORS.get("dragons");
        assertFalse(dragons.confirmed(Set.of("creature:wendigo")));
        assertTrue(dragons.confirmed(Set.of("creature:dragon_frost")));
        var atlantis = DiaryRules.RUMORS.get("atlantis");
        assertTrue(atlantis.confirmed(Set.of("city:atlantida")));
        assertEquals(List.of("atlantis"), DiaryRules.confirmedRumors(Set.of("rumor:atlantis", "city:atlantida", "rumor:olympus")));
    }

    @Test
    void everyRumorATellerKnowsExists() {
        for (var e : DiaryRules.TELLERS.entrySet())
            for (String id : e.getValue()) assertNotNull(DiaryRules.RUMORS.get(id), e.getKey() + " knows a rumor that does not exist: " + id);
    }

    @Test
    void savedDiaryKeepsOneNotePerNameAndReadsOldSaves() {
        var data = new TravelerDiary.Data(List.of(
                new TravelerDiary.Note("city:vidral", 3, 10, 20, "minecraft:overworld", ""),
                new TravelerDiary.Note("rumor:atlantis", 4, 0, 0, "minecraft:overworld", "src=guide"),
                new TravelerDiary.Note("city:vidral", 5, 11, 21, "minecraft:overworld", "")), 1);
        assertEquals(2, data.notes().size());
        assertEquals("city:vidral", data.notes().getFirst().id(), "a name keeps its place");
        assertEquals(5, data.find("city:vidral").day(), "and the last one written wins");
        var saved = TravelerDiary.Data.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
        assertEquals(data, TravelerDiary.Data.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
        // a diary saved with only names (or an empty one) still loads
        var old = TravelerDiary.Data.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"notes\":[{\"id\":\"moment:first_steps\"}]}")).getOrThrow();
        assertEquals(1, old.notes().getFirst().day());
        assertEquals(0, old.version());
        assertTrue(TravelerDiary.Data.CODEC.parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow().notes().isEmpty());
        var replaced = data.replaced(new TravelerDiary.Note("rumor:atlantis", 4, 0, 0, "minecraft:overworld", "src=guide;dir=n"));
        assertEquals("src=guide;dir=n", replaced.find("rumor:atlantis").arg());
        assertEquals(List.of("city:vidral", "rumor:atlantis"), replaced.notes().stream().map(TravelerDiary.Note::id).toList());
    }

    // ------------------------------------------------------------------ every line in both languages

    private static Set<String> keys(String lang) throws Exception {
        var json = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/aetheria/lang/" + lang + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
        return json.keySet();
    }

    /** The traveler kinds of entity/TravelerEntity.KINDS (not read from there: that class needs the game running). */
    private static final List<String> TRAVELERS = List.of("bard", "knight", "scholar", "ranger", "pilgrim", "peddler", "herbalist", "hermit");
    private static final List<String> STORY = List.of("iara", "nilo", "brasa", "salvia", "elian", "vespera", "mael", "orun", "persefone");
    private static final List<String> REACTIONS = List.of("overload", "thermal", "shatter", "finisher", "arc", "vaporize", "conduct", "deep_freeze", "magma", "mud", "swirl", "collapse");

    @Test
    void everyLineTheDiaryCanWriteExistsInBothLanguages() throws Exception {
        var wanted = new ArrayList<String>();
        String p = "diary.aetheria.";
        for (var s : DiaryRules.Section.values()) wanted.add("ui.aetheria.diary.section." + s.name().toLowerCase());
        for (String l : List.of("off", "subtle", "normal")) wanted.add("options.aetheria.hints." + l);
        for (String c : List.of("limiar", "vidral", "forjaluto", "mare_vela", "valcoroa", "atlantida")) wanted.add(p + "city." + c);
        for (String s : DiaryRules.SPECIAL_PLACES) { wanted.add(p + "place." + s); wanted.add(p + "place." + s + ".name"); }
        for (String s : DiaryRules.REALMS) { wanted.add(p + "place." + s); wanted.add(p + "place." + s + ".name"); }
        for (String f : DiaryRules.FAMILIES) { wanted.add(p + "place.family." + f); wanted.add(p + "family." + f); }
        try (var biomes = Files.list(Path.of("src/main/resources/data/aetheria/worldgen/biome"))) {
            for (var b : biomes.toList()) {
                String id = b.getFileName().toString().replace(".json", "");
                wanted.add(p + "biome." + id);
                wanted.add("biome.aetheria." + id);
            }
        }
        for (String r : REACTIONS) { wanted.add(p + "reaction." + r); wanted.add("combo.aetheria.reaction." + r); }
        for (String m : DiaryRules.MOMENTS) { wanted.add(p + "moment." + m); wanted.add(p + "moment." + m + ".name"); }
        for (String r : DiaryRules.RUMORS.keySet()) { wanted.add(p + "rumor." + r); wanted.add(p + "rumor." + r + ".name"); wanted.add("rumor.aetheria." + r + ".said"); }
        for (String t : DiaryRules.TELLERS.keySet()) { wanted.add(p + "heard." + t); wanted.add(p + "heard." + t + ".city"); }
        wanted.add(p + "heard.map");
        wanted.add(p + "heard.map.city");
        for (String pt : DiaryRules.POINTS) wanted.add(p + "point." + pt);
        for (String b : List.of("near", "walk", "far", "very_far")) wanted.add(p + "band." + b);
        for (String t : TRAVELERS) { wanted.add(p + "traveler." + t); wanted.add(p + "traveler." + t + ".name"); }
        for (String s : STORY) { wanted.add(p + "person." + s); wanted.add("entity.aetheria.npc_" + s); }
        for (String s : List.of("echo_guide", "citizen", "citizen_of", "atlantean", "villager")) { wanted.add(p + "person." + s); wanted.add(p + "person." + s + ".name"); }
        for (String b : DiaryRules.BOSSES) wanted.add("entity.aetheria." + b);
        Set<String> pt = keys("pt_br"), en = keys("en_us");
        var missing = new ArrayList<String>();
        for (String k : wanted) {
            if (!pt.contains(k)) missing.add("pt_br " + k);
            if (!en.contains(k)) missing.add("en_us " + k);
        }
        assertTrue(missing.isEmpty(), "diary lines missing: " + missing);
    }
}
