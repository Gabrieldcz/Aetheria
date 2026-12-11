package com.aetheria.city;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** F11 item 2: a terraced lot keeps a third of the old rise, at most three blocks and never more steps than its path holds. */
class LotLiftTest {
    @Test void flatOrLowGroundStaysOnTheTownFloor(){
        assertEquals(0,CityQuarters.lift(0,4));
        assertEquals(0,CityQuarters.lift(2,4));
        assertEquals(0,CityQuarters.lift(-9,4));
    }
    @Test void aThirdOfTheRiseUpToThree(){
        assertEquals(1,CityQuarters.lift(3,4));
        assertEquals(2,CityQuarters.lift(7,4));
        assertEquals(3,CityQuarters.lift(30,6));
    }
    @Test void neverMoreStepsThanThePathHasRoomFor(){
        assertEquals(1,CityQuarters.lift(30,0)); // a stoop on the verge
        assertEquals(1,CityQuarters.lift(30,1));
        assertEquals(2,CityQuarters.lift(30,2));
        for(int rise=-5;rise<40;rise++)for(int gap=0;gap<=6;gap++)assertTrue(CityQuarters.lift(rise,gap)<=Math.min(3,Math.max(1,gap)));
    }
}
