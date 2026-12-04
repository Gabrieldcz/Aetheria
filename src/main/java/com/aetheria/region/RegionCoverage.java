package com.aetheria.region;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Analise de cobertura bioma -&gt; regiao. Java puro, testavel.
 *
 * <p>Regra do mod: cada bioma pertence a exatamente uma regiao. Bioma em duas regioes
 * colocaria duas dungeons no mesmo lugar; bioma em nenhuma deixaria parte do mundo sem
 * conteudo.</p>
 */
public final class RegionCoverage {

    /**
     * @param unmapped   biomas conhecidos que nao estao em nenhuma regiao
     * @param duplicates biomas que aparecem em mais de uma regiao
     * @param unknown    ids citados nas tags que nao existem no registro
     * @param counts     quantidade de biomas por regiao
     * @param totalTagged total de associacoes bioma-regiao contadas
     */
    public record Report(
            List<String> unmapped,
            Map<String, List<Region>> duplicates,
            List<String> unknown,
            Map<Region, Integer> counts,
            int totalTagged) {

        public boolean isHealthy() {
            return unmapped.isEmpty() && duplicates.isEmpty() && unknown.isEmpty();
        }
    }

    public static Report analyze(Map<Region, Set<String>> tagsByRegion, Set<String> knownBiomes) {
        Map<String, List<Region>> appearances = new LinkedHashMap<>();
        Map<Region, Integer> counts = new EnumMap<>(Region.class);
        List<String> unknown = new ArrayList<>();
        int totalTagged = 0;

        for (Region region : Region.values()) {
            Set<String> biomes = tagsByRegion.getOrDefault(region, Set.of());
            counts.put(region, biomes.size());
            for (String biome : biomes) {
                totalTagged++;
                appearances.computeIfAbsent(biome, key -> new ArrayList<>()).add(region);
                if (!knownBiomes.contains(biome)) {
                    unknown.add(biome);
                }
            }
        }

        List<String> unmapped = new ArrayList<>();
        for (String biome : knownBiomes) {
            if (!appearances.containsKey(biome)) {
                unmapped.add(biome);
            }
        }

        Map<String, List<Region>> duplicates = new LinkedHashMap<>();
        for (Map.Entry<String, List<Region>> entry : appearances.entrySet()) {
            if (entry.getValue().size() > 1) {
                duplicates.put(entry.getKey(), entry.getValue());
            }
        }

        unmapped.sort(String::compareTo);
        unknown.sort(String::compareTo);
        return new Report(unmapped, duplicates, unknown, counts, totalTagged);
    }

    /** Bioma associado a quantas regioes (0 = orfao, 2+ = conflito). */
    public static Map<String, Integer> coverageIndex(Map<Region, Set<String>> tagsByRegion) {
        Map<String, Integer> index = new LinkedHashMap<>();
        for (Set<String> biomes : tagsByRegion.values()) {
            for (String biome : biomes) {
                index.merge(biome, 1, Integer::sum);
            }
        }
        return index;
    }

    public static Set<Region> regionsOf(Map<Region, Set<String>> tagsByRegion, String biome) {
        Set<Region> regions = new HashSet<>();
        for (Map.Entry<Region, Set<String>> entry : tagsByRegion.entrySet()) {
            if (entry.getValue().contains(biome)) {
                regions.add(entry.getKey());
            }
        }
        return regions;
    }

    private RegionCoverage() {
    }
}
