package com.aetheria.city;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CityGroundRulesTest {
    @Test void aHouseOnTheSurfaceIsAlwaysReached(){
        assertTrue(CityGroundRules.reached(70,69,69)); // level with the town
        assertTrue(CityGroundRules.reached(95,94,69)); // on a hill the slope would cut
        assertTrue(CityGroundRules.reached(41,40,69)); // in a valley the slope would fill; "12 below the town" missed it
    }
    @Test void aCellarUnderTheHouseIsReached(){assertTrue(CityGroundRules.reached(65,69,69));}
    @Test void theCatacombsAndMinesAreNot(){
        assertFalse(CityGroundRules.reached(111,119,119)); // the floor of Forjaluto's catacombs in seed 20261207: nine under the town
        assertFalse(CityGroundRules.reached(20,69,69));
    }
}
