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
        counters.keySet().removeIf(key -> key.startsWith(id + "#") || key.startsWith("__craft_" + id + "#") || key.equals(key("__material_" + id, 0)));
        return new PlayerQuestData(active.stream().filter(q -> !q.equals(id)).toList(),
                claimed.stream().filter(q -> !q.equals(id)).toList(), counters);
    }
}
