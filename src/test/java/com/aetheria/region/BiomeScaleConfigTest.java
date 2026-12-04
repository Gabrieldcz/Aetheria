package com.aetheria.region;

import com.aetheria.AetheriaPreLaunch;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Protege a escala dos biomas. Uma amostragem offline do mapa de superfície (pontos de clima vanilla, a camada de regiões do TerraBlender e a
 * troca de reino) deu manchas de reino de ~165-280 blocos de largura (picos ~115) com clima vanilla e regiões em 2, contra ~355-740 com o
 * clima uma oitava mais largo e regiões em 4, quando os jogadores encontravam biomas que pareciam não acabar nunca.
 */
class BiomeScaleConfigTest {
    private static final Path NOISE = Path.of("src/main/resources/data/minecraft/worldgen/noise");
    /** Primeiras oitavas do vanilla 1.21.1; um valor menor dobra a largura de todo bioma a cada passo. */
    private static final Map<String, Integer> VANILLA = Map.of("temperature", -10, "vegetation", -8, "continentalness", -9, "erosion", -9);

    @Test void climateNoiseKeepsVanillaScale() throws Exception {
        for (var entry : VANILLA.entrySet()) {
            Path file = NOISE.resolve(entry.getKey() + ".json");
            if (!Files.exists(file)) continue;
            int octave = JsonParser.parseString(Files.readString(file)).getAsJsonObject().get("firstOctave").getAsInt();
            assertTrue(octave >= entry.getValue(), entry.getKey() + " firstOctave " + octave + " widens every biome past vanilla");
        }
    }

    @Test void terraBlenderRegionsStaySmall() {
        // 2 é o mínimo do TerraBlender; acima de 3 uma região de reino se estende por quilômetros e engole biomas vanilla inteiros.
        assertEquals(2, AetheriaPreLaunch.REGION_SIZE);
    }
}
