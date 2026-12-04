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
 * Guards the biome scale. Offline sampling of the surface map (vanilla climate points, TerraBlender's region layer and the
 * realm swap) gave realm patches ~165-280 blocks across (peaks ~115) with vanilla climate and regions at 2, against ~355-740 with the
 * climate one octave wider and regions at 4, where players found biomes that seemed to never end.
 */
class BiomeScaleConfigTest {
    private static final Path NOISE = Path.of("src/main/resources/data/minecraft/worldgen/noise");
    /** Vanilla 1.21.1 first octaves; a lower value doubles every biome's width per step. */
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
        // 2 is TerraBlender's minimum; above 3 a realm region spans kilometres and swallows whole vanilla biomes.
        assertEquals(2, AetheriaPreLaunch.REGION_SIZE);
    }
}
