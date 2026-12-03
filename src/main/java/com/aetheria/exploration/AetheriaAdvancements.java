package com.aetheria.exploration;

import com.aetheria.Aetheria;
import com.aetheria.character.CombatFeed;
import com.aetheria.city.CityDiscovery;
import com.aetheria.util.ComboRules;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.util.*;

/**
 * Rastreador e concessor, no servidor, das conquistas da árvore "Ecos de Aetheria"
 * ({@code data/aetheria/advancement/aetheria/*.json}): cidades, reputação, domínio elemental,
 * exploração, dragões e clãs.
 */
public final class AetheriaAdvancements {
    public static final List<String> SURFACE_CITIES = List.of("limiar", "vidral", "forjaluto", "mare_vela", "valcoroa");
    public static final List<String> FOUR_CHAMPIONS = List.of("earth", "fire", "water", "air");
    public static final int REACTIONS_REQUIRED = 5;

    public record Progress(List<String> reactions, List<String> champions) {
        public static final Codec<Progress> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.listOf().optionalFieldOf("reactions", List.of()).forGetter(Progress::reactions),
                Codec.STRING.listOf().optionalFieldOf("champions", List.of()).forGetter(Progress::champions)
        ).apply(i, Progress::new));

        public Progress withReaction(String kind) {
            if (kind == null || kind.isEmpty() || reactions.contains(kind)) return this;
            var next = new ArrayList<>(reactions);
            next.add(kind);
            return new Progress(List.copyOf(next), champions);
        }

        public Progress withChampion(String element) {
            if (element == null || element.isEmpty() || champions.contains(element)) return this;
            var next = new ArrayList<>(champions);
            next.add(element);
            return new Progress(reactions, List.copyOf(next));
        }
    }

    private static final AttachmentType<Progress> PROGRESS = AttachmentRegistry.create(
            Identifier.of(Aetheria.MOD_ID, "advancement_progress"),
            b -> b.persistent(Progress.CODEC).copyOnDeath().initializer(() -> new Progress(List.of(), List.of()))
    );

    // ---------------------------------------------------------------- regras puras (com teste unitário)

    public static boolean hasAllSurfaceCities(Collection<String> discovered) {
        return discovered != null && discovered.containsAll(SURFACE_CITIES);
    }

    public static boolean hasEnoughDistinctReactions(Collection<String> reactions) {
        return reactions != null && new HashSet<>(reactions).size() >= REACTIONS_REQUIRED;
    }

    public static boolean hasAllFourChampions(Collection<String> defeated) {
        return defeated != null && defeated.containsAll(FOUR_CHAMPIONS);
    }

    // ---------------------------------------------------------------- auxiliares de concessão

    public static void init() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                server.execute(() -> {
                    if (!handler.player.isDisconnected()) grant(handler.player, "root");
                }));
        CombatFeed.onReaction(AetheriaAdvancements::onReaction);
    }

    /** The reactions caused and champions beaten so far (the diary of a journey under way starts from them). */
    public static Progress progress(ServerPlayerEntity player) {
        return player.getAttachedOrCreate(PROGRESS);
    }

    public static boolean grant(ServerPlayerEntity player, String id) {
        if (player == null || id == null || id.isEmpty() || player.getServer() == null) return false;
        AdvancementEntry entry = player.getServer().getAdvancementLoader()
                .get(Identifier.of(Aetheria.MOD_ID, "aetheria/" + id));
        if (entry == null) return false;
        var tracker = player.getAdvancementTracker();
        var prog = tracker.getProgress(entry);
        if (prog.isDone()) return false;
        boolean granted = false;
        for (String criterion : prog.getUnobtainedCriteria()) {
            granted |= tracker.grantCriterion(entry, criterion);
        }
        return granted;
    }

    public static void onCityDiscovered(ServerPlayerEntity player, String cityId) {
        if (player == null) return;
        grant(player, "root");
        if ("atlantida".equals(cityId)) grant(player, "reach_atlantis");
        if (hasAllSurfaceCities(CityDiscovery.discovered(player))) {
            grant(player, "all_cities");
        }
    }

    public static void onReaction(ServerPlayerEntity player, ComboRules.Reaction reaction) {
        if (player == null || reaction == null) return;
        Progress cur = player.getAttachedOrCreate(PROGRESS);
        Progress next = cur.withReaction(reaction.kind().name());
        if (next != cur) {
            player.setAttached(PROGRESS, next);
        }
        com.aetheria.journey.TravelerDiary.reaction(player, reaction.kind().name());
        if (hasEnoughDistinctReactions(next.reactions())) {
            grant(player, "five_reactions");
        }
    }

    public static void onChampionDefeated(ServerPlayerEntity player, String element) {
        if (player == null || element == null) return;
        Progress cur = player.getAttachedOrCreate(PROGRESS);
        Progress next = cur.withChampion(element);
        if (next != cur) {
            player.setAttached(PROGRESS, next);
        }
        com.aetheria.journey.TravelerDiary.championDefeated(player, element);
        if (hasAllFourChampions(next.champions())) {
            grant(player, "four_champions");
        }
    }

    private AetheriaAdvancements() {
    }
}
