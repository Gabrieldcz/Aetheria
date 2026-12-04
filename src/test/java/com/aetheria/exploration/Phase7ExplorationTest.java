package com.aetheria.exploration;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class Phase7ExplorationTest {
    private static final List<String> ADVANCEMENTS = List.of(
            "root", "all_cities", "city_champion", "raid_defender", "festival_night",
            "five_reactions", "forge_elemental", "infuse_max", "four_champions",
            "reach_atlantis", "ascend_olympus", "tame_dragon", "found_clan"
    );

    @Test
    void explorationMapCatalogCoversRegionalAndCapitalShops() {
        for (String shop : List.of("limiar_provisions", "vidral_scholar", "mare_vela_cartographer", "valcoroa")) {
            var ids = ExplorationMaps.mapIdsForShop(shop);
            assertFalse(ids.isEmpty(), "Shop must offer exploration maps: " + shop);
            for (String id : ids) {
                assertTrue(ExplorationMaps.CATALOG.containsKey(id), "Unknown map id " + id + " for shop " + shop);
            }
        }
        assertFalse(ExplorationMaps.CATACOMB_POOL.isEmpty());
        for (String id : ExplorationMaps.CATACOMB_POOL) {
            assertTrue(ExplorationMaps.CATALOG.containsKey(id), "Unknown catacomb pool map id: " + id);
        }
    }

    @Test
    void advancementRulesEvaluateCitiesReactionsAndChampions() {
        assertFalse(AetheriaAdvancements.hasAllSurfaceCities(List.of("limiar", "vidral")));
        assertTrue(AetheriaAdvancements.hasAllSurfaceCities(List.of("limiar", "vidral", "forjaluto", "mare_vela", "valcoroa")));
        assertFalse(AetheriaAdvancements.hasEnoughDistinctReactions(List.of("VAPORIZE", "VAPORIZE", "MAGMA")));
        assertTrue(AetheriaAdvancements.hasEnoughDistinctReactions(List.of("VAPORIZE", "MAGMA", "MUD", "SWIRL", "OVERLOAD")));
        assertFalse(AetheriaAdvancements.hasAllFourChampions(List.of("earth", "fire", "water")));
        assertTrue(AetheriaAdvancements.hasAllFourChampions(List.of("earth", "fire", "water", "air")));
    }

    @Test
    void allPhase7AdvancementJsonsExistAndHavePairedTranslations() throws Exception {
        var pt = JsonParser.parseString(new String(
                getClass().getResourceAsStream("/assets/aetheria/lang/pt_br.json").readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        var en = JsonParser.parseString(new String(
                getClass().getResourceAsStream("/assets/aetheria/lang/en_us.json").readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        for (String id : ADVANCEMENTS) {
            try (var in = getClass().getResourceAsStream("/data/aetheria/advancement/aetheria/" + id + ".json")) {
                assertNotNull(in, "Missing advancement JSON: " + id);
                var obj = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                var disp = obj.getAsJsonObject("display");
                String titleKey = disp.getAsJsonObject("title").get("translate").getAsString();
                String descKey = disp.getAsJsonObject("description").get("translate").getAsString();
                assertTrue(pt.has(titleKey) && en.has(titleKey), "Missing title lang key: " + titleKey);
                assertTrue(pt.has(descKey) && en.has(descKey), "Missing desc lang key: " + descKey);
            }
        }
    }
}
