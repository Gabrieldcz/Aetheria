package com.aetheria.client.journey;

import com.aetheria.journey.DiaryRules;
import com.aetheria.network.DiaryPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.registry.Registries;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.Locale;

/**
 * The words of the diary: each note as the traveler wrote it, in the first person (diary.aetheria.* in the language
 * files), and its short name. Rumors are put together here: what was heard, from whom, and which way, as much as the
 * hint level allows.
 */
@Environment(EnvType.CLIENT)
public final class DiaryText {
    private static final String P = "diary.aetheria.";

    /** The full line of a note. */
    public static MutableText line(DiaryPayload.Entry n) {
        String kind = DiaryRules.kind(n.id()), s = DiaryRules.subject(n.id());
        return switch (kind) {
            case DiaryRules.CITY -> own(P + "city." + s, P + "city", cityName(s));
            case DiaryRules.PLACE -> place(s);
            case DiaryRules.BIOME -> biome(s);
            case DiaryRules.CREATURE -> Text.translatable(P + "creature", creatureName(s));
            case DiaryRules.BEAT -> beat(s);
            case DiaryRules.REACTION -> Text.translatable(P + "reaction." + s.toLowerCase(Locale.ROOT));
            case DiaryRules.CRAFT -> Text.translatable(P + "craft", itemName(s));
            case DiaryRules.PERSON -> person(s, n.arg());
            case DiaryRules.RUMOR -> rumor(n);
            case DiaryRules.MOMENT -> Text.translatable(P + "moment." + s);
            default -> Text.literal(n.id());
        };
    }

    /** The short name of a note (the corner mark and the lists). */
    public static MutableText title(DiaryPayload.Entry n) {
        String kind = DiaryRules.kind(n.id()), s = DiaryRules.subject(n.id());
        return switch (kind) {
            case DiaryRules.CITY -> cityName(s);
            case DiaryRules.PLACE -> placeName(s);
            case DiaryRules.BIOME -> biomeName(s);
            case DiaryRules.CREATURE, DiaryRules.BEAT -> creatureName(s);
            case DiaryRules.REACTION -> Text.translatable("combo.aetheria.reaction." + s.toLowerCase(Locale.ROOT));
            case DiaryRules.CRAFT -> itemName(s);
            case DiaryRules.PERSON -> personName(s);
            case DiaryRules.RUMOR -> Text.translatable(P + "rumor." + s + ".name");
            case DiaryRules.MOMENT -> Text.translatable(P + "moment." + s + ".name");
            default -> Text.literal(n.id());
        };
    }

    /** First times, cities, rumors, victories and the dungeons: these get the sound of a page and a mark even when subtle. */
    public static boolean major(DiaryPayload.Entry n) {
        String kind = DiaryRules.kind(n.id()), s = DiaryRules.subject(n.id());
        return switch (kind) {
            case DiaryRules.MOMENT, DiaryRules.CITY, DiaryRules.RUMOR, DiaryRules.BEAT -> true;
            case DiaryRules.PLACE -> DiaryRules.SPECIAL_PLACES.contains(s) || DiaryRules.REALMS.contains(s);
            default -> false;
        };
    }

    // ------------------------------------------------------------------ the parts

    private static MutableText place(String s) {
        String[] regional = DiaryRules.regional(s);
        if (regional != null) return Text.translatable(P + "place.family." + regional[1], Text.translatable("region.aetheria." + regional[0]));
        if (s.startsWith("wreck_")) return Text.translatable(P + "place.wreck");
        return Text.translatable(P + "place." + s);
    }

    public static MutableText placeName(String s) {
        String[] regional = DiaryRules.regional(s);
        if (regional != null) return Text.translatable(P + "family." + regional[1], Text.translatable("region.aetheria." + regional[0]));
        if (s.startsWith("wreck_")) return Text.translatable(P + "place.wreck.name");
        return Text.translatable(P + "place." + s + ".name");
    }

    private static MutableText biome(String s) {
        Identifier id = Identifier.tryParse(s);
        if (id != null && I18n.hasTranslation(P + "biome." + id.getPath()) && id.getNamespace().equals("aetheria"))
            return Text.translatable(P + "biome." + id.getPath());
        return Text.translatable(P + "biome", biomeName(s));
    }

    public static MutableText biomeName(String s) {
        Identifier id = Identifier.tryParse(s);
        return id == null ? Text.literal(s) : Text.translatable("biome." + id.getNamespace() + "." + id.getPath());
    }

    private static MutableText beat(String s) {
        if (s.startsWith("champion_")) return Text.translatable(P + "beat.champion", creatureName(s));
        if (s.startsWith("dragon_")) return Text.translatable(P + "beat.dragon", creatureName(s));
        return Text.translatable(P + "beat", creatureName(s));
    }

    public static MutableText creatureName(String id) {
        return Text.translatable("entity.aetheria." + id);
    }

    private static MutableText itemName(String path) {
        var item = Registries.ITEM.get(Identifier.of("aetheria", path));
        return item.getName().copy();
    }

    public static MutableText cityName(String id) {
        return Text.translatable("city.aetheria." + id);
    }

    private static MutableText person(String s, String arg) {
        if (com.aetheria.quests.StoryNpcs.IDS.contains(s)) return Text.translatable(P + "person." + s);
        if (s.startsWith("traveler_")) return Text.translatable(P + "person.traveler", Text.translatable(P + "traveler." + s.substring(9)));
        if (s.startsWith("citizen_")) return Text.translatable(P + "person.citizen_of", cityName(s.substring(8)));
        return Text.translatable(P + "person." + s);
    }

    public static MutableText personName(String s) {
        if (com.aetheria.quests.StoryNpcs.IDS.contains(s)) return Text.translatable("entity.aetheria.npc_" + s);
        if (s.startsWith("traveler_")) return Text.translatable(P + "traveler." + s.substring(9) + ".name");
        if (s.startsWith("citizen_")) return Text.translatable(P + "person.citizen_of.name", cityName(s.substring(8)));
        return Text.translatable(P + "person." + s + ".name");
    }

    /**
     * A rumor: what was heard, who said it (and in which city), which way it lies (subtle: the point of the compass;
     * normal: and how far, said vaguely; off: nothing), and whether it turned out true.
     */
    private static MutableText rumor(DiaryPayload.Entry n) {
        String id = DiaryRules.subject(n.id());
        var args = DiaryRules.args(n.arg());
        MutableText out = Text.translatable(P + "rumor." + id);
        String src = args.getOrDefault("src", "");
        if (!src.isEmpty()) {
            String city = args.get("city");
            out.append(" ").append(city == null ? Text.translatable(P + "heard." + src) : Text.translatable(P + "heard." + src + ".city", cityName(city)));
        }
        String dir = args.getOrDefault("dir", "");
        if (!ClientDiary.hintsOff() && !dir.isEmpty() && !dir.equals("?")) {
            if (ClientDiary.hintsNormal() && args.containsKey("dist")) {
                int dist = parse(args.get("dist"));
                out.append(" ").append(Text.translatable(P + "way.far", Text.translatable(P + "point." + dir), Text.translatable(P + "band." + DiaryRules.band(dist))));
            } else out.append(" ").append(Text.translatable(P + "way", Text.translatable(P + "point." + dir)));
        }
        var rumor = DiaryRules.RUMORS.get(id);
        if (rumor != null && rumor.confirmed(ClientDiary.ids())) out.append(" ").append(Text.translatable(P + "rumor.true"));
        return out;
    }

    public static boolean rumorTrue(DiaryPayload.Entry n) {
        var rumor = DiaryRules.RUMORS.get(DiaryRules.subject(n.id()));
        return rumor != null && rumor.confirmed(ClientDiary.ids());
    }

    private static int parse(String v) {
        try {
            return Integer.parseInt(v);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** The key's own line when the language files have one, else the generic line with the name. */
    private static MutableText own(String key, String generic, Text name) {
        return I18n.hasTranslation(key) ? Text.translatable(key) : Text.translatable(generic, name);
    }

    private DiaryText() {
    }
}
