package com.aetheria;

import com.aetheria.dialogue.DialogueService;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Tests read a line the server sends (a language key with its arguments, see DialogueService) the way a player's
 * client would: through the language files. A key missing from the file fails the test instead of showing up raw.
 */
public final class LangLines {
    private static JsonObject pt, en;
    private static JsonObject load(String lang) {
        try { return JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/aetheria/lang/" + lang + ".json"), StandardCharsets.UTF_8)).getAsJsonObject(); }
        catch (IOException e) { throw new UncheckedIOException(e); }
    }
    public static String pt(String line) { if (pt == null) pt = load("pt_br"); return resolve(pt, line); }
    public static String en(String line) { if (en == null) en = load("en_us"); return resolve(en, line); }

    private static boolean isKey(String s) { return s.matches("[a-z0-9_]+(\\.[a-z0-9_-]+)+"); }
    private static String resolve(JsonObject lang, String line) {
        String seq = String.valueOf(DialogueService.SEQ);
        if (line.contains(seq)) return Arrays.stream(line.split(seq)).map(p -> resolve(lang, p)).collect(Collectors.joining(" "));
        String argSep = String.valueOf(DialogueService.ARG);
        int cut = line.indexOf(DialogueService.ARG);
        String head = cut < 0 ? line : line.substring(0, cut);
        int or = head.indexOf(DialogueService.OR);
        String key = or < 0 ? head : head.substring(0, or);
        if (!isKey(key)) return or < 0 ? line : head.substring(or + 1);
        if (!lang.has(key)) throw new AssertionError("language file lacks " + key);
        Object[] args = cut < 0 ? new Object[0] : Arrays.stream(line.substring(cut + 1).split(argSep, -1))
                .map(a -> isKey(a) && lang.has(a) ? resolve(lang, a) : a.indexOf(DialogueService.OR) >= 0 ? resolve(lang, a) : a).toArray();
        return String.format(Locale.ROOT, lang.get(key).getAsString(), args);
    }
    private LangLines() {}
}
