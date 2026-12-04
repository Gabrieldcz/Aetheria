package com.aetheria.region;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Garante, sem rodar Minecraft, que os arquivos de tag cobrem todos os biomas vanilla.
 *
 * <p>A lista de biomas vem do jar do jogo (src/test/resources/vanilla_biomes_1_21_1.txt),
 * nao de memoria. Se uma versao futura adicionar bioma, este teste quebra antes do jogador
 * encontrar um pedaco de mundo sem conteudo.</p>
 */
class RegionTagsTest {

    private static final Path TAGS = Path.of("src/main/resources/data/aetheria/tags/worldgen/biome");
    private static final Path VANILLA = Path.of("src/test/resources/vanilla_biomes_1_21_1.txt");

    private static Map<Region, Set<String>> loadTags() throws IOException {
        Map<Region, Set<String>> tags = new EnumMap<>(Region.class);
        List<Path> files;
        try (var stream = Files.list(TAGS)) {
            files = stream.filter(path -> path.toString().endsWith(".json")).sorted().toList();
        }
        for (Path file : files) {
            String name = file.getFileName().toString()
                    .replaceFirst("^region_", "")
                    .replaceFirst("\\.json$", "");
            Region region = Region.byId(name);
            assertNotNull(region, "arquivo de tag sem regiao correspondente: " + name);

            JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            JsonArray values = json.getAsJsonArray("values");
            assertNotNull(values, "tag sem campo values: " + name);

            Set<String> biomes = new HashSet<>();
            values.forEach(element -> biomes.add(element.getAsString()));
            assertEquals(biomes.size(), values.size(), "tag com bioma repetido: " + name);
            tags.put(region, biomes);
        }
        return tags;
    }

    private static Set<String> loadVanillaBiomes() throws IOException {
        Set<String> biomes = new HashSet<>();
        for (String line : Files.readAllLines(VANILLA)) {
            if (!line.isBlank()) {
                biomes.add("minecraft:" + line.trim());
            }
        }
        return biomes;
    }

    @Test
    @DisplayName("existe um arquivo de tag para cada regiao, incluindo oceanos")
    void everyRegionHasTagFile() throws IOException {
        Map<Region, Set<String>> tags = loadTags();
        assertEquals(Region.values().length, tags.size(), "faltam arquivos de tag");
        for (Region region : Region.values()) {
            assertTrue(tags.containsKey(region), "regiao sem tag: " + region.id());
        }
    }

    @Test
    @DisplayName("todo bioma vanilla pertence a exatamente uma regiao")
    void everyBiomeMappedExactlyOnce() throws IOException {
        Map<Region, Set<String>> tags = loadTags();
        Set<String> known = loadVanillaBiomes();
        try(var files=Files.list(Path.of("src/main/resources/data/aetheria/worldgen/biome"))){
            files.filter(p->p.toString().endsWith(".json")).forEach(p->known.add("aetheria:"+p.getFileName().toString().replace(".json","")));
        }
        RegionCoverage.Report report = RegionCoverage.analyze(tags, known);

        assertTrue(report.unmapped().isEmpty(), "biomas sem regiao: " + report.unmapped());
        assertTrue(report.duplicates().isEmpty(), "biomas em duas regioes: " + report.duplicates());
        assertTrue(report.unknown().isEmpty(), "tags citam bioma inexistente: " + report.unknown());
        assertEquals(known.size(), report.totalTagged(),
                "associacoes (" + report.totalTagged() + ") diferente do total de biomas (" + known.size() + ")");
    }

    @Test
    @DisplayName("nenhuma regiao ficou vazia")
    void noRegionIsEmpty() throws IOException {
        Map<Region, Set<String>> tags = loadTags();
        for (Region region : Region.values()) {
            assertTrue(tags.get(region).size() >= 3,
                    "regiao " + region.id() + " tem menos de 3 biomas: " + tags.get(region));
        }
    }

    @Test
    @DisplayName("a lista de referencia tem os 64 biomas da 1.21.1")
    void referenceListMatchesVersion() throws IOException {
        assertEquals(64, loadVanillaBiomes().size());
    }
}
