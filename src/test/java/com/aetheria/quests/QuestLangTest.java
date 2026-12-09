package com.aetheria.quests;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every word a quest file shows the player has a key in both language files (F17), and the Portuguese key says
 * exactly what the file says: the file stays the fallback, so the two must never drift apart.
 */
class QuestLangTest {
    private static final Path QUESTS = Path.of("src/main/resources/data/aetheria/quests");
    private static final Path LANG = Path.of("src/main/resources/assets/aetheria/lang");
    private static final String[] STATES = {"available", "active", "completed", "claimed"};

    private static JsonObject read(Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    /** key -> the file's words, for every quest file. */
    private static Map<String, String> words() throws IOException {
        var out = new LinkedHashMap<String, String>();
        try (var files = Files.list(QUESTS)) {
            for (var f : files.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                var q = read(f);
                String base = "quest.aetheria." + q.get("id").getAsString() + ".";
                for (String part : new String[]{"title", "description"})
                    if (q.has(part) && !q.get(part).getAsString().isEmpty()) out.put(base + part, q.get(part).getAsString());
                if (q.has("steps")) {
                    var steps = q.getAsJsonArray("steps");
                    for (int i = 0; i < steps.size(); i++) {
                        var s = steps.get(i).getAsJsonObject();
                        if (s.has("text") && !s.get("text").getAsString().isEmpty()) out.put(base + "step." + i, s.get("text").getAsString());
                    }
                }
                if (q.has("dialogue")) {
                    var d = q.get("dialogue");
                    List<String> lines = new ArrayList<>();
                    if (d.isJsonObject()) for (String st : STATES) lines.add(d.getAsJsonObject().has(st) ? d.getAsJsonObject().get(st).getAsString() : "");
                    else d.getAsJsonArray().forEach(e -> lines.add(e.getAsString()));
                    for (int i = 0; i < lines.size(); i++) if (!lines.get(i).isEmpty()) out.put(base + "dialogue." + i, lines.get(i));
                }
            }
        }
        return out;
    }

    @Test
    void everyQuestWordHasBothLanguagesAndPortugueseMatchesTheFile() throws IOException {
        var words = words();
        var pt = read(LANG.resolve("pt_br.json"));
        var en = read(LANG.resolve("en_us.json"));
        assertTrue(words.size() > 400, "the quest files were read (" + words.size() + " lines)");
        var problems = new ArrayList<String>();
        words.forEach((key, text) -> {
            if (!pt.has(key)) problems.add("pt_br lacks " + key);
            else if (!pt.get(key).getAsString().equals(text)) problems.add("pt_br differs from the file at " + key);
            if (!en.has(key)) problems.add("en_us lacks " + key);
            else if (en.get(key).getAsString().equals(text)) problems.add("en_us still has the Portuguese at " + key);
        });
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }
}
