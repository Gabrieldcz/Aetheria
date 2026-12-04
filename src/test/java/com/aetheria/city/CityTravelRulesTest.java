package com.aetheria.city;

import com.aetheria.city.CityReputation.Rank;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CityTravelRulesTest {
    @Test
    void fareScalesWithDistanceDiscountsWithReputationAndIsFreeInCreative() {
        assertEquals(0, CityTravel.fare(1200, Rank.OUTSIDER, true));
        assertEquals(0, CityTravel.fare(0, Rank.OUTSIDER, false));
        int near = CityTravel.fare(250, Rank.OUTSIDER, false);
        int far = CityTravel.fare(2400, Rank.OUTSIDER, false);
        assertTrue(near >= 2 && far > near && far <= 12);
        int champFar = CityTravel.fare(2400, Rank.CHAMPION, false);
        assertTrue(champFar < far && champFar >= 1);
    }

    @Test
    void regionalShopCatalogCoversAllFourCitiesWithThreeMerchantsEach() {
        for (String city : java.util.List.of("limiar", "vidral", "forjaluto", "mare_vela")) {
            var kinds = RegionalShops.Kind.forCity(city);
            assertEquals(3, kinds.size(), city);
            for (int i = 0; i < 6; i++) assertNotNull(RegionalShops.Kind.pickForCity(city, i));
        }
    }
}
