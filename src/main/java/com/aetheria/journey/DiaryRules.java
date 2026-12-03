package com.aetheria.journey;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The rules of the Traveler's Diary that need no server: how a note is named, what section it belongs to, which
 * rumor each kind of teller knows next, and how a direction is put into words.
 *
 * <p>A note is named {@code kind:subject}, for example {@code city:limiar}, {@code creature:wendigo},
 * {@code rumor:atlantis}. The diary never gives an order: it only writes down what happened and what was heard.
 */
public final class DiaryRules {
    /** The kinds of note, as the part of the name before the colon. */
    public static final String CITY = "city", PLACE = "place", BIOME = "biome", CREATURE = "creature", BEAT = "beat",
            REACTION = "reaction", CRAFT = "craft", PERSON = "person", RUMOR = "rumor", MOMENT = "moment";
    public static final List<String> KINDS = List.of(CITY, PLACE, BIOME, CREATURE, BEAT, REACTION, CRAFT, PERSON, RUMOR, MOMENT);

    /** The diary's sections, in the order of its ribbons. */
    public enum Section { COVER, DAYS, PLACES, ATLAS, CREATURES, ELEMENTS, CRAFTS, PEOPLE, RUMORS, CONTROLS }

    /** First times that are worth a mark in the corner of the screen. */
    public static final List<String> MOMENTS = List.of("first_steps", "late_start", "first_city", "first_dungeon", "first_reaction",
            "first_dragon", "first_boss", "first_rumor", "first_craft", "first_death", "first_realm", "first_tame");

    /** Creatures whose defeat is written down on its own line (the bestiary ids of the bosses). */
    public static final Set<String> BOSSES = Set.of("astral_sentinel", "cinder_archon", "tide_warden", "root_herald", "void_echo",
            "abyssal_leviathan", "root_warden", "hades", "cerberus", "charon", "zeus", "brood_mother", "headless_knight",
            "scorpion_king", "wendigo", "swamp_hag", "cronos", "medusa");

    /** The six kinds of small regional structure, each found in every region ({@code forest_lookout}, {@code desert_vault}...). */
    public static final List<String> FAMILIES = List.of("lookout", "ruin", "sanctuary", "vault", "waystation", "workshop");
    private static final Pattern REGIONAL = Pattern.compile("([a-z]+)_(lookout|ruin|sanctuary|vault|waystation|workshop)");

    /** The structures with a line of their own in the diary (the rest are regional or wrecks). */
    public static final List<String> SPECIAL_PLACES = List.of("raizfundia", "dungeon_forest", "labirinto_naja", "arena_minotauro",
            "cripta_esquecida", "catacumba_cidade", "santuario_abissal", "tidal_sanctum", "cinder_citadel", "astral_sanctum", "moon_archive");
    /** Places that are not structures: the other worlds and the halls built in them. */
    public static final List<String> REALMS = List.of("nether", "end", "olympus", "asphodel");

    /**
     * One rumor: what it speaks of, where that is when the server can tell (a city, a structure, a built place), and which
     * notes make it come true.
     *
     * @param target {@code city:<id>}, {@code structure:<namespace:path>}, {@code atlantis}, {@code olympus} or "" when there is no place to point at
     * @param confirmedBy note names, or prefixes ending in {@code *}, any of which makes the rumor true
     */
    public record Rumor(String id, String target, List<String> confirmedBy) {
        public boolean confirmed(Collection<String> notes) {
            for (String c : confirmedBy) {
                if (c.endsWith("*")) {
                    String prefix = c.substring(0, c.length() - 1);
                    for (String n : notes) if (n.startsWith(prefix)) return true;
                } else if (notes.contains(c)) return true;
            }
            return false;
        }
    }

    public static final Map<String, Rumor> RUMORS = rumors();

    private static Map<String, Rumor> rumors() {
        var m = new LinkedHashMap<String, Rumor>();
        for (String city : List.of("vidral", "forjaluto", "mare_vela", "valcoroa"))
            add(m, "city_" + city, "city:" + city, "city:" + city);
        add(m, "atlantis", "atlantis", "city:atlantida");
        add(m, "underworld", "", "place:asphodel", "beat:hades", "beat:cerberus", "beat:charon");
        add(m, "olympus", "olympus", "place:olympus", "beat:zeus");
        add(m, "dragons", "", "creature:dragon_*");
        add(m, "champions", "", "beat:champion_*");
        add(m, "raizfundia", "structure:aetheria:raizfundia", "place:raizfundia", "beat:root_warden");
        add(m, "vaults", "structure:aetheria:forest_vault", "place:*_vault");
        add(m, "naja", "structure:aetheria:labirinto_naja", "place:labirinto_naja", "creature:beast_naja");
        add(m, "minotaur", "structure:aetheria:arena_minotauro", "place:arena_minotauro", "creature:beast_minotaur");
        add(m, "crypt", "structure:aetheria:cripta_esquecida", "place:cripta_esquecida");
        add(m, "abyss", "structure:aetheria:santuario_abissal", "place:santuario_abissal", "creature:beast_abyss");
        add(m, "tides", "structure:aetheria:tidal_sanctum", "place:tidal_sanctum", "beat:tide_warden");
        add(m, "cinders", "structure:aetheria:cinder_citadel", "place:cinder_citadel", "beat:cinder_archon");
        add(m, "stars", "structure:aetheria:astral_sanctum", "place:astral_sanctum", "beat:astral_sentinel");
        add(m, "wrecks", "structure:aetheria:wreck_galleon", "place:wreck_*");
        add(m, "wendigo", "", "creature:wendigo");
        add(m, "swamp_hag", "", "creature:swamp_hag");
        add(m, "scorpion_king", "", "creature:scorpion_king");
        add(m, "headless_knight", "", "creature:headless_knight");
        return java.util.Collections.unmodifiableMap(m);
    }

    private static void add(Map<String, Rumor> m, String id, String target, String... confirmedBy) {
        m.put(id, new Rumor(id, target, List.of(confirmedBy)));
    }

    /** Who tells rumors, and the ones each of them knows, in the order they come up. */
    public static final Map<String, List<String>> TELLERS = Map.of(
            "guide", List.of("raizfundia", "vaults", "crypt", "naja", "minotaur", "abyss", "tides", "cinders", "stars", "wrecks", "champions"),
            "traveler", List.of("city_vidral", "city_forjaluto", "city_mare_vela", "city_valcoroa", "dragons", "wendigo", "swamp_hag",
                    "scorpion_king", "headless_knight", "olympus", "wrecks"),
            "villager", List.of("city_forjaluto", "city_mare_vela", "wrecks", "naja", "minotaur", "dragons", "city_vidral", "city_valcoroa", "atlantis"),
            "citizen", List.of("atlantis", "dragons", "champions", "underworld", "olympus", "city_vidral", "city_forjaluto", "city_mare_vela", "city_valcoroa"));

    /**
     * The rumor that teller tells next: the first of its list not yet heard and not already true. Null when it has
     * nothing new.
     */
    public static Rumor nextRumor(String teller, Collection<String> notes) {
        for (String id : TELLERS.getOrDefault(teller, List.of())) {
            var r = RUMORS.get(id);
            if (r == null || notes.contains(RUMOR + ":" + id) || r.confirmed(notes)) continue;
            return r;
        }
        return null;
    }

    /** Rumors heard that came true since, so the page can say so. */
    public static List<String> confirmedRumors(Collection<String> notes) {
        var out = new ArrayList<String>();
        for (var r : RUMORS.values()) if (notes.contains(RUMOR + ":" + r.id()) && r.confirmed(notes)) out.add(r.id());
        return out;
    }

    // ------------------------------------------------------------------ names

    public static String note(String kind, String subject) {
        return kind + ":" + subject;
    }

    public static String kind(String note) {
        int i = note.indexOf(':');
        return i < 0 ? "" : note.substring(0, i);
    }

    public static String subject(String note) {
        int i = note.indexOf(':');
        return i < 0 ? note : note.substring(i + 1);
    }

    /** The section a note belongs to (besides the days, where every note is). */
    public static Section section(String note) {
        return switch (kind(note)) {
            case CITY, PLACE, BIOME -> Section.PLACES;
            case CREATURE, BEAT -> Section.CREATURES;
            case REACTION -> Section.ELEMENTS;
            case CRAFT -> Section.CRAFTS;
            case PERSON -> Section.PEOPLE;
            case RUMOR -> Section.RUMORS;
            default -> Section.DAYS;
        };
    }

    /** Whether a note marks a place on the atlas (somewhere the traveler stood, in the world of the surface). */
    public static boolean onAtlas(String note) {
        String kind = kind(note);
        return kind.equals(CITY) || kind.equals(PLACE) && !REALMS.contains(subject(note));
    }

    /** {"forest", "lookout"} for a regional structure, or null. */
    public static String[] regional(String structurePath) {
        var m = REGIONAL.matcher(structurePath);
        return m.matches() ? new String[]{m.group(1), m.group(2)} : null;
    }

    /** Whether a structure of the mod gets a page note: a special place, a regional one or a wreck. */
    public static boolean notable(String structurePath) {
        return SPECIAL_PLACES.contains(structurePath) || regional(structurePath) != null || structurePath.startsWith("wreck_");
    }

    // ------------------------------------------------------------------ directions

    /** The eight points of the compass, from north clockwise (north is -Z and east +X in the world). */
    public static final List<String> POINTS = List.of("n", "ne", "e", "se", "s", "sw", "w", "nw");

    /** The point of the compass of a step (dx, dz), or "" for no step at all. */
    public static String point(double dx, double dz) {
        if (dx * dx + dz * dz < 1) return "";
        double angle = Math.toDegrees(Math.atan2(dx, -dz));
        return POINTS.get(Math.floorMod((int) Math.round(angle / 45.0), 8));
    }

    /** How far, said vaguely: near, walk, far or very_far. */
    public static String band(double distance) {
        if (distance < 400) return "near";
        if (distance < 1200) return "walk";
        if (distance < 3000) return "far";
        return "very_far";
    }

    // ------------------------------------------------------------------ the argument of a note

    /** Reads {@code a=1;b=2} into a map (the extra facts of a note: who told a rumor, its direction, its distance). */
    public static Map<String, String> args(String arg) {
        var out = new LinkedHashMap<String, String>();
        if (arg == null || arg.isEmpty()) return out;
        for (String part : arg.split(";")) {
            int i = part.indexOf('=');
            if (i > 0) out.put(part.substring(0, i), part.substring(i + 1));
        }
        return out;
    }

    public static String args(Map<String, String> args) {
        var b = new StringBuilder();
        for (var e : args.entrySet()) {
            if (!b.isEmpty()) b.append(';');
            b.append(e.getKey()).append('=').append(e.getValue());
        }
        return b.toString();
    }

    /** The day of the world (from 1) at that time of the overworld. */
    public static long day(long overworldTime) {
        return Math.max(0, overworldTime) / 24000L + 1;
    }

    private DiaryRules() {
    }
}
