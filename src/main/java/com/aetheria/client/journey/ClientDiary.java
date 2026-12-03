package com.aetheria.client.journey;

import com.aetheria.client.config.ClientPreferences;
import com.aetheria.journey.DiaryRules;
import com.aetheria.network.DiaryPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** What the client knows of the Traveler's Diary: the notes in the order they were written. */
@Environment(EnvType.CLIENT)
public final class ClientDiary {
    private static final List<DiaryPayload.Entry> NOTES = new ArrayList<>();
    private static final Set<String> IDS = new HashSet<>();
    private static long revision;

    public static void accept(DiaryPayload payload) {
        if (payload.reset()) {
            NOTES.clear();
            IDS.clear();
        }
        var fresh = new ArrayList<DiaryPayload.Entry>();
        for (var n : payload.notes()) {
            if (IDS.add(n.id())) {
                NOTES.add(n);
                fresh.add(n);
            } else for (int i = 0; i < NOTES.size(); i++) if (NOTES.get(i).id().equals(n.id())) NOTES.set(i, n);
        }
        revision++;
        if (payload.announce() && !fresh.isEmpty()) DiaryToast.offer(fresh);
    }

    public static void reset() {
        NOTES.clear();
        IDS.clear();
        revision++;
    }

    public static List<DiaryPayload.Entry> notes() {
        return Collections.unmodifiableList(NOTES);
    }

    public static Set<String> ids() {
        return Collections.unmodifiableSet(IDS);
    }

    public static boolean has(String id) {
        return IDS.contains(id);
    }

    public static long revision() {
        return revision;
    }

    /** The notes of one section, oldest first (the days hold them all). */
    public static List<DiaryPayload.Entry> of(DiaryRules.Section section) {
        if (section == DiaryRules.Section.DAYS) return notes();
        var out = new ArrayList<DiaryPayload.Entry>();
        for (var n : NOTES) if (DiaryRules.section(n.id()) == section) out.add(n);
        return out;
    }

    public static int count(String kind) {
        int c = 0;
        for (var n : NOTES) if (DiaryRules.kind(n.id()).equals(kind)) c++;
        return c;
    }

    /** off, subtle or normal (ClientPreferences.hints). */
    public static String hints() {
        return ClientPreferences.get().hints;
    }

    public static boolean hintsOff() {
        return "off".equals(hints());
    }

    public static boolean hintsNormal() {
        return "normal".equals(hints());
    }

    private ClientDiary() {
    }
}
