package com.aetheria.skills;

import com.aetheria.tree.SkillTree;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Progresso de habilidades do jogador: pontos, skills liberadas, toggles, recargas e nos
 * da arvore ja desbloqueados.
 *
 * <p>Cooldowns sao gravados como tick absoluto do servidor. Se fossem "ticks restantes",
 * um relog congelaria a recarga; com tick absoluto, o tempo real sempre vence.</p>
 */
public record PlayerSkillData(
        int skillPoints,
        List<String> learned,
        List<String> toggles,
        Map<String, Long> cooldowns,
        List<String> nodes) {

    private static final Codec<List<String>> STRING_LIST = Codec.STRING.listOf();
    private static final Codec<Map<String, Long>> COOLDOWN_MAP = Codec.unboundedMap(Codec.STRING, Codec.LONG);

    public static final Codec<PlayerSkillData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("schema_version", 0).forGetter(value -> 1),
            Codec.INT.optionalFieldOf("skill_points", 3).forGetter(PlayerSkillData::skillPoints),
            STRING_LIST.optionalFieldOf("learned", List.<String>of()).forGetter(PlayerSkillData::learned),
            STRING_LIST.optionalFieldOf("toggles", List.<String>of()).forGetter(PlayerSkillData::toggles),
            COOLDOWN_MAP.optionalFieldOf("cooldowns", Map.<String, Long>of()).forGetter(PlayerSkillData::cooldowns),
            STRING_LIST.optionalFieldOf("nodes", List.of(SkillTree.ROOT_ID)).forGetter(PlayerSkillData::nodes)
    ).apply(instance, (version,points,learned,toggles,cooldowns,nodes) -> new PlayerSkillData(points,learned,toggles,cooldowns,nodes)));

    public PlayerSkillData {
        learned = List.copyOf(learned);
        toggles = List.copyOf(toggles);
        cooldowns = Map.copyOf(cooldowns);
        nodes = List.copyOf(nodes);
    }

    /**
     * Estado inicial: 3 pontos, nenhuma skill liberada, apenas o no central.
     *
     * <p>No M2 todas as skills comecavam liberadas para facilitar o teste. A partir do M3
     * elas vem dos nos da arvore, que e o que da sentido a progressao.</p>
     */
    public static PlayerSkillData starting() {
        return new PlayerSkillData(3, List.of(), List.of(), Map.of(), List.of(SkillTree.ROOT_ID));
    }

    public boolean isLearned(String skillId) {
        return this.learned.contains(skillId);
    }

    public boolean isToggled(String skillId) {
        return this.toggles.contains(skillId);
    }

    public boolean isNodeUnlocked(String nodeId) {
        return this.nodes.contains(nodeId);
    }

    public long cooldownEnd(String skillId) {
        return this.cooldowns.getOrDefault(skillId, 0L);
    }

    /** Ticks restantes de recarga para o tick atual informado. */
    public int remainingCooldown(String skillId, long now) {
        long remaining = cooldownEnd(skillId) - now;
        return remaining <= 0 ? 0 : (int) Math.min(Integer.MAX_VALUE, remaining);
    }

    public PlayerSkillData withCooldown(String skillId, long endTick) {
        Map<String, Long> updated = new LinkedHashMap<>(this.cooldowns);
        updated.put(skillId, endTick);
        return new PlayerSkillData(this.skillPoints, this.learned, this.toggles, updated, this.nodes);
    }

    public PlayerSkillData withToggle(String skillId, boolean active) {
        List<String> updated = new ArrayList<>(this.toggles);
        updated.remove(skillId);
        if (active) {
            updated.add(skillId);
        }
        return new PlayerSkillData(this.skillPoints, this.learned, updated, this.cooldowns, this.nodes);
    }

    public PlayerSkillData withLearned(String skillId) {
        if (isLearned(skillId)) {
            return this;
        }
        List<String> updated = new ArrayList<>(this.learned);
        updated.add(skillId);
        return new PlayerSkillData(this.skillPoints, updated, this.toggles, this.cooldowns, this.nodes);
    }

    /** Estado com aprendizado e nos substituidos de uma vez (usado no respec). */
    public PlayerSkillData withProgress(int skillPoints, List<String> learned, List<String> nodes) {
        return new PlayerSkillData(skillPoints, learned, this.toggles, this.cooldowns, nodes);
    }

    public PlayerSkillData withNode(String nodeId) {
        if (isNodeUnlocked(nodeId)) {
            return this;
        }
        List<String> updated = new ArrayList<>(this.nodes);
        updated.add(nodeId);
        return new PlayerSkillData(this.skillPoints, this.learned, this.toggles, this.cooldowns, updated);
    }

    public PlayerSkillData withSkillPoints(int points) {
        return new PlayerSkillData(points, this.learned, this.toggles, this.cooldowns, this.nodes);
    }
}
