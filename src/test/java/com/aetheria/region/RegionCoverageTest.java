package com.aetheria.region;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Regras de analise de cobertura, isoladas de Minecraft. */
class RegionCoverageTest {

    private static Map<Region, Set<String>> tags() {
        Map<Region, Set<String>> tags = new EnumMap<>(Region.class);
        for (Region region : Region.values()) {
            tags.put(region, Set.of());
        }
        return tags;
    }

    @Test
    @DisplayName("cobertura perfeita e saudavel")
    void healthyCoverage() {
        Map<Region, Set<String>> tags = tags();
        tags.put(Region.FOREST, Set.of("a", "b"));
        tags.put(Region.DESERT, Set.of("c"));

        RegionCoverage.Report report = RegionCoverage.analyze(tags, Set.of("a", "b", "c"));
        assertTrue(report.isHealthy());
        assertEquals(3, report.totalTagged());
        assertEquals(2, report.counts().get(Region.FOREST));
    }

    @Test
    @DisplayName("bioma fora de qualquer tag aparece como sem regiao")
    void unmappedDetected() {
        Map<Region, Set<String>> tags = tags();
        tags.put(Region.FOREST, Set.of("a"));

        RegionCoverage.Report report = RegionCoverage.analyze(tags, Set.of("a", "b"));
        assertEquals(Set.of("b"), Set.copyOf(report.unmapped()));
        assertFalse(report.isHealthy());
    }

    @Test
    @DisplayName("bioma em duas regioes aparece como duplicado")
    void duplicatesDetected() {
        Map<Region, Set<String>> tags = tags();
        tags.put(Region.FOREST, Set.of("a"));
        tags.put(Region.DESERT, Set.of("a"));

        RegionCoverage.Report report = RegionCoverage.analyze(tags, Set.of("a"));
        assertTrue(report.duplicates().containsKey("a"));
        assertEquals(Set.of(Region.FOREST, Region.DESERT), Set.copyOf(report.duplicates().get("a")));
        assertEquals(2, report.totalTagged());
    }

    @Test
    @DisplayName("id citado na tag mas inexistente no registro e reportado")
    void unknownDetected() {
        Map<Region, Set<String>> tags = tags();
        tags.put(Region.FOREST, Set.of("a", "inexistente"));

        RegionCoverage.Report report = RegionCoverage.analyze(tags, Set.of("a"));
        assertEquals(Set.of("inexistente"), Set.copyOf(report.unknown()));
        assertFalse(report.isHealthy());
    }

    @Test
    @DisplayName("indice de cobertura conta 1 para bioma unico e 2 para conflito")
    void coverageIndex() {
        Map<Region, Set<String>> tags = tags();
        tags.put(Region.FOREST, Set.of("a", "b"));
        tags.put(Region.DESERT, Set.of("b"));

        Map<String, Integer> index = RegionCoverage.coverageIndex(tags);
        assertEquals(1, index.get("a"));
        assertEquals(2, index.get("b"));
    }

    @Test
    @DisplayName("regioes de um bioma sao retornadas em ordem de enum")
    void regionsOfBiome() {
        Map<Region, Set<String>> tags = tags();
        tags.put(Region.FOREST, Set.of("a"));
        tags.put(Region.SWAMP, Set.of("a"));
        assertEquals(Set.of(Region.FOREST, Region.SWAMP), RegionCoverage.regionsOf(tags, "a"));
    }

    @Test
    @DisplayName("enum tem 11 regioes com ids unicos e tags distintas")
    void regionEnumIntegrity() {
        assertEquals(11, Region.values().length);
        Set<String> ids = new java.util.HashSet<>();
        Set<String> tags = new java.util.HashSet<>();
        for (Region region : Region.values()) {
            assertTrue(ids.add(region.id()), "id duplicado: " + region.id());
            assertTrue(tags.add(region.tagPath()), "tag duplicada: " + region.tagPath());
            assertNotNull(region.dimension());
            assertNotNull(region.dungeonId());
        }
    }

    @Test
    @DisplayName("busca por id funciona e devolve nulo para desconhecido")
    void byId() {
        assertEquals(Region.FOREST, Region.byId("forest"));
        assertNull(Region.byId("inexistente"));
    }
}
