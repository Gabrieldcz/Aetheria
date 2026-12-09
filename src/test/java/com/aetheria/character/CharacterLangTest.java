package com.aetheria.character;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.*;

/** Every class, lineage, ability and talent text of the catalog has its key in both languages (F17). */
class CharacterLangTest {
    private static JsonObject lang(String id) throws Exception {
        return JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/aetheria/lang/" + id + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
    }
    @Test void everyCatalogTextIsInBothLanguages() throws Exception {
        var pt = lang("pt_br"); var en = lang("en_us");
        BiConsumer<String, String> check = (key, text) -> {
            if (text == null || text.isBlank()) return;
            assertTrue(pt.has(key), "pt_br lacks " + key); assertTrue(en.has(key), "en_us lacks " + key);
            assertEquals(text, pt.get(key).getAsString(), key);
            assertFalse(en.get(key).getAsString().isBlank(), key);
        };
        for (var v : CharacterCatalog.classes()) {
            check.accept("class.aetheria." + v.id() + ".name", v.name());
            check.accept("class.aetheria." + v.id() + ".description", v.description());
            check.accept("class.aetheria." + v.id() + ".role", v.role());
            check.accept("class.aetheria." + v.id() + ".lore", v.lore());
            for (int i = 0; i < v.branches().size(); i++) check.accept("class.aetheria." + v.id() + ".branch." + i, v.branches().get(i));
            for (var a : v.skills()) { check.accept("ability.aetheria." + a.id() + ".name", a.name()); check.accept("ability.aetheria." + a.id() + ".description", a.description()); }
            for (var t : v.nodes()) { check.accept("talent.aetheria." + t.id() + ".name", t.name()); check.accept("talent.aetheria." + t.id() + ".description", t.description()); }
        }
        for (var l : CharacterCatalog.lineages()) {
            check.accept("lineage.aetheria." + l.id() + ".name", l.name());
            check.accept("lineage.aetheria." + l.id() + ".description", l.description());
            check.accept("lineage.aetheria." + l.id() + ".lore", l.lore());
        }
        var g = CharacterCatalog.generalBranches();
        for (int i = 0; i < g.size(); i++) check.accept("talent.aetheria.general.branch." + i, g.get(i));
        assertEquals("Warrior", en.get("class.aetheria.warrior.name").getAsString());
    }
}
