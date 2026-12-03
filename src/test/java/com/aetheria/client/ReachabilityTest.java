package com.aetheria.client;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * No screen without a way in and no packet without a sender (front F7). The sources are read as text: a screen of the
 * client (outside client/debug, which only the QA runs use) must be built by the game's own code, and a packet the
 * server registers must be sent by the server, one the client registers by the client. Two of these had been left
 * behind: the old free skill tree, which nothing opened since the class tree took the skills tab, and the old NPC
 * dialogue, whose packet the server never sent once the story people moved to the conversation screen. Both are gone;
 * this keeps the next one from staying.
 */
class ReachabilityTest {
    private static final Path MAIN = Path.of("src/main/java");

    private static Map<Path, String> sources() throws IOException {
        var out = new LinkedHashMap<Path, String>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList())
                out.put(p, Files.readString(p, StandardCharsets.UTF_8));
        }
        return out;
    }

    private static boolean debug(Path p) {
        for (Path part : p) if (part.toString().equals("debug")) return true;
        return false;
    }

    private static boolean client(Path p) {
        for (Path part : p) if (part.toString().equals("client")) return true;
        return false;
    }

    private static Pattern built(String name) {
        return Pattern.compile("new\\s+(?:[\\w.]+\\.)?" + name + "\\s*\\(|\\b" + name + "::new\\b");
    }

    @Test
    void everyScreenIsOpenedByTheGame() throws IOException {
        var src = sources();
        var declaration = Pattern.compile("(?:public\\s+)?(abstract\\s+)?(?:final\\s+)?class\\s+(\\w+)\\s+extends\\s+(Screen|AetheriaScreen|HandledScreen)\\b");
        List<String> orphans = new ArrayList<>();
        int screens = 0;
        for (var e : src.entrySet()) {
            if (!client(e.getKey()) || debug(e.getKey())) continue;
            var m = declaration.matcher(e.getValue());
            if (!m.find() || m.group(1) != null) continue;
            screens++;
            String name = m.group(2);
            var make = built(name);
            var mention = Pattern.compile("\\b" + name + "\\b");
            boolean builtByTheGame = false, reachedFromOutside = false;
            for (var o : src.entrySet()) {
                if (debug(o.getKey())) continue;
                if (make.matcher(o.getValue()).find()) builtByTheGame = true;
                if (!o.getKey().equals(e.getKey()) && mention.matcher(o.getValue()).find()) reachedFromOutside = true;
            }
            if (!builtByTheGame || !reachedFromOutside) orphans.add(name + " (" + e.getKey() + ")");
        }
        assertTrue(screens >= 15, "the scan found the screens: " + screens);
        assertEquals(List.of(), orphans, "screens nothing in the game opens");
    }

    @Test
    void everyPacketHasASender() throws IOException {
        var src = sources();
        var registration = Pattern.compile("PayloadTypeRegistry\\.play(S2C|C2S)\\(\\)\\.register\\(\\s*(?:[\\w.]+\\.)?(\\w+)\\.ID");
        List<String> orphans = new ArrayList<>();
        int packets = 0;
        for (var e : src.entrySet()) {
            var m = registration.matcher(e.getValue());
            while (m.find()) {
                packets++;
                boolean toClient = m.group(1).equals("S2C");
                String name = m.group(2);
                var send = Pattern.compile("new\\s+(?:[\\w.]+\\.)?" + name + "\\s*\\(|\\b" + name + "\\s*\\.\\s*[a-z]\\w*\\s*\\(");
                boolean sent = false;
                for (var o : src.entrySet()) {
                    Path p = o.getKey();
                    if (debug(p) || p.getFileName().toString().equals(name + ".java")) continue;
                    // a packet for the client is sent by the server's code, one for the server by the client's
                    if (client(p) == toClient) continue;
                    if (send.matcher(o.getValue()).find()) { sent = true; break; }
                }
                if (!sent) orphans.add(m.group(1) + " " + name);
            }
        }
        assertTrue(packets >= 30, "the scan found the packets: " + packets);
        assertEquals(List.of(), orphans, "packets registered that nothing sends");
    }
}
