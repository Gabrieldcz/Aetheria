package com.aetheria.quests;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Jornada de sobrevivência, exploração, caçadas e a expedição oceânica. Ids de save estáveis. */
public final class Quests {
    private static final List<QuestDefinition> ALL = List.of(
            new QuestDefinition("despertar", "core", 0, List.of(), List.of(QuestObjective.collectItem("minecraft:crafting_table", 1)), 60, "minecraft:cooked_beef", 8),
            new QuestDefinition("primeiro_eco", "core", 1, List.of("despertar"), List.of(QuestObjective.collectItem("aetheria:fragmento_de_cristal", 1)), 80, "aetheria:aetherite_ingot", 2),
            new QuestDefinition("cacador", "core", 1, List.of("despertar"), List.of(QuestObjective.killMob("minecraft:zombie", 5)), 100, "minecraft:iron_ingot", 6),
            new QuestDefinition("guardiao", "core", 2, List.of("cacador"), List.of(QuestObjective.killMob("minecraft:skeleton", 3)), 140, "aetheria:aetherite_ingot", 4),
            new QuestDefinition("colecionador", "core", 2, List.of("primeiro_eco"), List.of(QuestObjective.collectItem("aetheria:aetherite_ingot", 6)), 180, "aetheria:aetherite_pickaxe", 1),
            new QuestDefinition("veterano", "core", 3, List.of("guardiao", "colecionador"), List.of(QuestObjective.reachLevel(5)), 300, "aetheria:aetherite_chestplate", 1),
            new QuestDefinition("provacao_da_mata", "forest", 4, List.of("veterano"), List.of(QuestObjective.clearTrial("forest_waves")), 450, "aetheria:ancient_heart", 1),
            new QuestDefinition("bosques_vivos", "exploration", 1, List.of("despertar"), List.of(QuestObjective.visitBiome("#minecraft:is_forest")), 90, "minecraft:glow_berries", 16),
            new QuestDefinition("areias_antigas", "exploration", 1, List.of("despertar"), List.of(QuestObjective.visitBiome("minecraft:desert")), 110, "minecraft:gold_ingot", 6),
            new QuestDefinition("altas_montanhas", "exploration", 1, List.of("despertar"), List.of(QuestObjective.visitBiome("#minecraft:is_mountain")), 120, "minecraft:emerald", 6),
            new QuestDefinition("terras_geladas", "exploration", 1, List.of("despertar"), List.of(QuestObjective.visitBiome("minecraft:snowy_plains")), 100, "minecraft:leather", 12),
            new QuestDefinition("bosque_prismatico", "exploration", 2, List.of("bosques_vivos"), List.of(QuestObjective.visitBiome("aetheria:prism_forest")), 160, "aetheria:prism_sapling", 6),
            new QuestDefinition("bosque_lunar", "exploration", 2, List.of("bosques_vivos"), List.of(QuestObjective.visitBiome("aetheria:moonlit_forest")), 160, "aetheria:moon_sapling", 6),
            new QuestDefinition("bosque_cinzas", "exploration", 2, List.of("bosques_vivos"), List.of(QuestObjective.visitBiome("aetheria:cinder_forest")), 180, "aetheria:cinder_sapling", 6),
            new QuestDefinition("ecos_infernais", "exploration", 2, List.of("despertar"), List.of(QuestObjective.visitBiome("#minecraft:is_nether")), 200, "aetheria:embersteel_ingot", 4),
            new QuestDefinition("ilhas_distantes", "exploration", 2, List.of("despertar"), List.of(QuestObjective.visitBiome("#minecraft:is_end")), 300, "minecraft:ender_pearl", 8),
            new QuestDefinition("caca_musgosa", "hunt", 1, List.of("despertar"), List.of(QuestObjective.killMob("aetheria:moss_troll", 2)), 180, "aetheria:aetherite_sword", 1),
            new QuestDefinition("caca_geada", "hunt", 1, List.of("despertar"), List.of(QuestObjective.killMob("aetheria:frost_beast", 3)), 180, "aetheria:aetherite_boots", 1),
            new QuestDefinition("caca_dunas", "hunt", 1, List.of("despertar"), List.of(QuestObjective.killMob("aetheria:dune_maw", 3)), 180, "aetheria:embersteel_ingot", 6),
            new QuestDefinition("sentinela_eclipse", "hunt", 3, List.of("bosque_prismatico"), List.of(QuestObjective.killMob("aetheria:astral_sentinel", 1)), 500, "minecraft:enchanted_golden_apple", 1),
            new QuestDefinition("arconte_cinzas", "hunt", 3, List.of("bosque_cinzas"), List.of(QuestObjective.killMob("aetheria:cinder_archon", 1)), 500, "aetheria:embersteel_chestplate", 1),
            new QuestDefinition("chamado_mar", "ocean", 1, List.of("despertar"), List.of(QuestObjective.collectItem("minecraft:kelp", 16)), 100, "aetheria:tide_amulet", 1),
            new QuestDefinition("aguas_profundas", "ocean", 2, List.of("chamado_mar"), List.of(QuestObjective.visitBiome("#minecraft:is_ocean")), 140, "minecraft:prismarine_shard", 16),
            new QuestDefinition("santuario_abissal", "ocean", 3, List.of("aguas_profundas"), List.of(QuestObjective.visitStructure("aetheria:tidal_sanctum")), 220, "minecraft:golden_carrot", 16),
            new QuestDefinition("senhor_mares", "ocean", 4, List.of("santuario_abissal"), List.of(QuestObjective.clearTrial("abyssal_leviathan")), 650, "aetheria:tide_spear", 1)
    );
    private static final Map<String, QuestDefinition> BY_ID = new LinkedHashMap<>();
    /** Apenas referências a marcos planejados da campanha; nenhuma definição de capítulo ou progressão é criada aqui. */
    public static final java.util.Set<String> CAMPAIGN_GATES=java.util.Set.of("hist_01_despertar","hist_02_mapa_partido","hist_03_selo_memoria","hist_04_selo_cinza","hist_05_selo_mare","hist_06_selo_raiz","hist_07_selo_vazio","hist_08_herobrine");
    private static volatile Map<String, QuestDefinition> data = Map.of();

    public static void replaceData(Collection<QuestDefinition> definitions) {
        if (definitions.size() > 128) throw new IllegalArgumentException("Máximo 128 missões JSON");
        var next = new LinkedHashMap<String, QuestDefinition>();
        for (var q : definitions) {
            if (BY_ID.containsKey(q.id()) || next.put(q.id(), q) != null) throw new IllegalArgumentException("ID duplicado: " + q.id());
        }
        for (var q : definitions) validateGraph(q.id(), next, new java.util.HashSet<>(), new java.util.HashSet<>());
        if (QuestJson.encode(next.values()).length() > 200000) throw new IllegalArgumentException("Catálogo extenso demais");
        data = java.util.Collections.unmodifiableMap(next);
    }
    private static void validateGraph(String id, Map<String, QuestDefinition> next, java.util.Set<String> visiting, java.util.Set<String> done) {
        if (BY_ID.containsKey(id) || done.contains(id) || CAMPAIGN_GATES.contains(id) && !next.containsKey(id)) return;
        if (!next.containsKey(id)) throw new IllegalArgumentException("Pré-requisito inexistente: " + id);
        if (!visiting.add(id)) throw new IllegalArgumentException("Ciclo de pré-requisitos: " + id);
        for (var parent : next.get(id).prerequisites()) validateGraph(parent, next, visiting, done);
        visiting.remove(id); done.add(id);
    }
    public static Collection<QuestDefinition> dataDefinitions() { return data.values(); }

    static {
        for (QuestDefinition definition : ALL) {
            if (BY_ID.put(definition.id(), definition) != null) {
                throw new IllegalStateException("id de missao duplicado: " + definition.id());
            }
        }
        for (QuestDefinition definition : ALL) {
            for (String prerequisite : definition.prerequisites()) {
                if (!BY_ID.containsKey(prerequisite)) {
                    throw new IllegalStateException(
                            "missao " + definition.id() + " aponta para pre-requisito inexistente: " + prerequisite);
                }
            }
        }
    }

    public static Optional<QuestDefinition> byId(String id) {
        return Optional.ofNullable(BY_ID.containsKey(id) ? BY_ID.get(id) : data.get(id));
    }

    private static Map<String, QuestDefinition> allFor;
    private static List<QuestDefinition> everything = List.of();

    /** The journey and then the quest files, in catalogue order (the same list until the files are reloaded). */
    public static Collection<QuestDefinition> all() {
        var current = data;
        if (current != allFor) {
            var result = new java.util.ArrayList<>(ALL);
            result.addAll(current.values());
            everything = List.copyOf(result);
            allFor = current;
        }
        return everything;
    }

    public static int maxTier() {
        return all().stream().mapToInt(QuestDefinition::tier).max().orElse(0);
    }

    private Quests() {
    }
}
