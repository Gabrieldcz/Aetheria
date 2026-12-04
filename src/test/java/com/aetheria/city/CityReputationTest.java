package com.aetheria.city;

import com.aetheria.city.CityReputation.Rank;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CityReputationTest {
    @Test
    void rankThresholdsAndDiscountsMatchSpec() {
        assertEquals(Rank.OUTSIDER, Rank.of(0));
        assertEquals(Rank.OUTSIDER, Rank.of(24));
        assertEquals(Rank.FRIEND, Rank.of(25));
        assertEquals(Rank.PROTECTOR, Rank.of(75));
        assertEquals(Rank.CHAMPION, Rank.of(150));

        assertEquals(10, CityReputation.discountPrice(10, Rank.OUTSIDER));
        assertEquals(9, CityReputation.discountPrice(10, Rank.FRIEND));
        assertEquals(8, CityReputation.discountPrice(10, Rank.PROTECTOR));
        assertEquals(7, CityReputation.discountPrice(10, Rank.CHAMPION));
        // Sempre respeita o mínimo de 1 esmeralda
        assertEquals(1, CityReputation.discountPrice(1, Rank.CHAMPION));
        assertEquals(1, CityReputation.discountPrice(0, Rank.CHAMPION));
    }

    @Test
    void festivalBonusAddsFifteenPercent() {
        assertEquals(10, CityReputation.adjustedGain(10, false));
        assertEquals(12, CityReputation.adjustedGain(10, true));
        assertEquals(6, CityReputation.adjustedGain(5, true));
        assertEquals(-5, CityReputation.adjustedGain(-5, true));
    }
}
