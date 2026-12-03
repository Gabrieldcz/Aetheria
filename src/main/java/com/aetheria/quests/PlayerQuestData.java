package com.aetheria.quests;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Progresso de missoes do jogador.
 *
 * <p>O progresso e gravado por objetivo ({@code missao#indice}), nao por missao: uma
 * missao pode ter varios objetivos com contadores independentes.</p>
 */
public record PlayerQuestData(
        List<String> active,
        List<String> claimed,
        Map<String, Integer> progress) {

    private static final Codec<List<String>> STRING_LIST = Codec.STRING.listOf();
    private static final Codec<Map<String, Integer>> PROGRESS_MAP =
            Codec.unboundedMap(Codec.STRING, Codec.INT);

    public static final Codec<PlayerQuestData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("schema_version", 0).forGetter(value -> 1),
            STRING_LIST.optionalFieldOf("active", List.<String>of()).forGetter(PlayerQuestData::active),
            STRING_LIST.optionalFieldOf("claimed", List.<String>of()).forGetter(PlayerQuestData::claimed),
            PROGRESS_MAP.optionalFieldOf("progress", Map.<String, Integer>of()).forGetter(PlayerQuestData::progress)
    ).apply(instance, (version,active,claimed,progress) -> new PlayerQuestData(active,claimed,progress)));

    public PlayerQuestData {
        active = List.copyOf(active);
        claimed = List.copyOf(claimed);
        progress = Map.copyOf(progress);
    }

    public static PlayerQuestData empty() {
        return new PlayerQuestData(List.of(), List.of(), Map.of());
    }

    public static String key(String questId, int objectiveIndex) {
        return questId + "#" + objectiveIndex;
    }

    /** O marcador sobrevive à morte e a saves antigos, sem mudar o esquema do attachment. */
    public boolean materialDelivered(String id) { return progress("__material_" + id, 0) > 0; }
    public PlayerQuestData withMaterialDelivered(String id) { return withProgress("__material_" + id, 0, 1); }

    /**
     * Uma resposta que o jogador deu em conversa (0 = nunca perguntado ou nunca respondido). Guardada ao lado do progresso da quest,
     * então sobrevive à morte, e um save de antes de as escolhas existirem é lido simplesmente como "não respondido".
     */
    public int choice(String id) { return progress("__choice_" + id, 0); }
    public PlayerQuestData withChoice(String id, int value) { return withProgress("__choice_" + id, 0, Math.max(1, value)); }

    /** Onde a estatística de criação estava quando um passo CRAFT_ITEM abriu (guardada como valor + 1; 0 = não guardada). */
    public int craftBaseline(String questId, int objectiveIndex) { return progress("__craft_" + questId, objectiveIndex); }
    public PlayerQuestData withCraftBaseline(String questId, int objectiveIndex, int stored) { return withProgress("__craft_" + questId, objectiveIndex, stored); }

    /**
     * Marks of the quests that begin on their own (QuestTriggers), kept beside the progress like the ones above: a
     * save from before them simply reads as "no mark".
     */
    public boolean abandoned(String questId) { return progress("__abandoned_" + questId, 0) > 0; }
    public PlayerQuestData withAbandoned(String questId, boolean value) { return withMark("__abandoned_" + questId, value); }
    /** The giver has already told the player what this quest is about. */
    public boolean briefed(String questId) { return progress("__briefed_" + questId, 0) > 0; }
    public PlayerQuestData withBriefed(String questId) { return withMark("__briefed_" + questId, true); }
    /** One errand per visit: set when a villager's (or traveller's) errand is handed in, lifted when the player leaves. */
    public boolean resting(String giver) { return progress("__rest_" + giver, 0) > 0; }
    public PlayerQuestData withResting(String giver, boolean value) { return withMark("__rest_" + giver, value); }
    /** Which version of the automatic start this save has been walked through (0 = never). */
    public int autostart() { return progress("__autostart", 0); }
    public PlayerQuestData withAutostart(int version) { return withProgress("__autostart", 0, version); }
    private PlayerQuestData withMark(String name, boolean value) {
        if (value == (progress(name, 0) > 0)) return this;
        Map<String, Integer> updated = new LinkedHashMap<>(this.progress);
        if (value) updated.put(key(name, 0), 1); else updated.remove(key(name, 0));
        return new PlayerQuestData(this.active, this.claimed, updated);
    }
    /** Gives a quest up: off the list, its counters gone, and quiet until a new trigger (QuestTriggers). */
    public PlayerQuestData abandon(String questId) {
        if (!isActive(questId)) return this;
        var counters = new LinkedHashMap<>(progress);
        counters.keySet().removeIf(key -> key.startsWith(questId + "#") || key.startsWith("__craft_" + questId + "#"));
        counters.put(key("__abandoned_" + questId, 0), 1);
        return new PlayerQuestData(active.stream().filter(q -> !q.equals(questId)).toList(), claimed, counters);
    }

    public boolean isActive(String questId) {
        return this.active.contains(questId);
    }

    public boolean isClaimed(String questId) {
        return this.claimed.contains(questId);
    }

    public int progress(String questId, int objectiveIndex) {
        return this.progress.getOrDefault(key(questId, objectiveIndex), 0);
    }

    public PlayerQuestData withProgress(String questId, int objectiveIndex, int value) {
        Map<String, Integer> updated = new LinkedHashMap<>(this.progress);
        updated.put(key(questId, objectiveIndex), Math.max(0, value));
        return new PlayerQuestData(this.active, this.claimed, updated);
    }

    public PlayerQuestData withActive(String questId) {
        if (isActive(questId)) {
            return this;
        }
        List<String> updated = new ArrayList<>(this.active);
        updated.add(questId);
        return new PlayerQuestData(updated, this.claimed, this.progress);
    }

    public PlayerQuestData withoutActive(String questId) {
        List<String> updated = new ArrayList<>(this.active);
        updated.remove(questId);
        return new PlayerQuestData(updated, this.claimed, this.progress);
    }

    public PlayerQuestData withClaimed(String questId) {
        List<String> updated = new ArrayList<>(this.claimed);
        if (!updated.contains(questId)) {
            updated.add(questId);
        }
        return new PlayerQuestData(this.active, updated, this.progress);
    }

    public PlayerQuestData resetQuest(String id) {
        var counters = new LinkedHashMap<>(progress);
        counters.keySet().removeIf(key -> key.startsWith(id + "#") || key.startsWith("__craft_" + id + "#") || key.equals(key("__material_" + id, 0))
                || key.equals(key("__abandoned_" + id, 0)) || key.equals(key("__briefed_" + id, 0)));
        return new PlayerQuestData(active.stream().filter(q -> !q.equals(id)).toList(),
                claimed.stream().filter(q -> !q.equals(id)).toList(), counters);
    }
}
