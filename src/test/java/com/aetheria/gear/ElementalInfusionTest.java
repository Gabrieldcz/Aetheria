package com.aetheria.gear;

import com.aetheria.city.CityReputation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ElementalInfusionTest {
    @Test
    void bonusesScaleMonotonicallyAndStayWithinCaps() {
        assertEquals(0, ElementalInfusion.clampLevel(-2));
        assertEquals(ElementalInfusion.MAX_LEVEL, ElementalInfusion.clampLevel(9));
        assertEquals(1.0F, ElementalInfusion.weaponDamageMultiplier(0), 1e-6);
        assertEquals(1.06F, ElementalInfusion.weaponDamageMultiplier(1), 1e-6);
        assertEquals(1.12F, ElementalInfusion.weaponDamageMultiplier(2), 1e-6);
        assertEquals(1.18F, ElementalInfusion.weaponDamageMultiplier(3), 1e-6);
        assertEquals(0.0, ElementalInfusion.weaponAbilityBonus(0), 1e-6);
        assertEquals(0.06, ElementalInfusion.weaponAbilityBonus(3), 1e-6);
        assertEquals(0.045, ElementalInfusion.accessoryAbilityBonus(3), 1e-6);
        assertEquals("", ElementalInfusion.stars(0));
        assertEquals("★★★", ElementalInfusion.stars(3));
    }

    @Test
    void upgradeCostsScaleByTierAndHonorReputationDiscounts() {
        var c1 = ElementalInfusion.costFor("fire", 0, CityReputation.Rank.OUTSIDER, false);
        var c2 = ElementalInfusion.costFor("fire", 1, CityReputation.Rank.OUTSIDER, false);
        var c3 = ElementalInfusion.costFor("fire", 2, CityReputation.Rank.OUTSIDER, false);
        assertNotNull(c1);
        assertNotNull(c2);
        assertNotNull(c3);
        assertNull(ElementalInfusion.costFor("fire", 3, CityReputation.Rank.OUTSIDER, false));
        assertEquals(2, c1.essences());
        assertEquals(0, c1.echoShards());
        assertEquals("ruby", c1.gemId());
        assertEquals(4, c2.essences());
        assertEquals(1, c2.echoShards());
        assertEquals(6, c3.essences());
        assertEquals(2, c3.echoShards());

        var discounted = ElementalInfusion.costFor("water", 2, CityReputation.Rank.CHAMPION, false);
        assertNotNull(discounted);
        assertEquals("sapphire", discounted.gemId());
        assertTrue(discounted.emeralds() < c3.emeralds(), "Champion rank must discount blacksmith infusion fee");

        var creative = ElementalInfusion.costFor("earth", 2, CityReputation.Rank.OUTSIDER, true);
        assertNotNull(creative);
        assertEquals(0, creative.emeralds());
        assertEquals("topaz", creative.gemId());
    }
}
