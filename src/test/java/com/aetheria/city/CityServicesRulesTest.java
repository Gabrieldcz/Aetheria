package com.aetheria.city;

import com.aetheria.city.CityReputation.Rank;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CityServicesRulesTest {
    @Test
    void innCostIsFreeForChampionAndCreative() {
        assertEquals(3, CityServices.innCost(Rank.OUTSIDER, false));
        assertEquals(3, CityServices.innCost(Rank.FRIEND, false));
        assertEquals(2, CityServices.innCost(Rank.PROTECTOR, false));
        assertEquals(0, CityServices.innCost(Rank.CHAMPION, false));
        assertEquals(0, CityServices.innCost(Rank.OUTSIDER, true));
    }

    @Test
    void repairCostScalesWithDamageRarityAndReputation() {
        assertEquals(0, CityServices.repairCost(0, 100, 2, Rank.OUTSIDER, false));
        assertEquals(0, CityServices.repairCost(50, 100, 3, Rank.OUTSIDER, true));
        int commonHalf = CityServices.repairCost(50, 100, 0, Rank.OUTSIDER, false);
        int epicFull = CityServices.repairCost(100, 100, 3, Rank.OUTSIDER, false);
        int epicChamp = CityServices.repairCost(100, 100, 3, Rank.CHAMPION, false);
        assertTrue(commonHalf >= 1);
        assertTrue(epicFull > commonHalf && epicFull <= 32);
        assertTrue(epicChamp < epicFull && epicChamp >= 1);
    }
}
