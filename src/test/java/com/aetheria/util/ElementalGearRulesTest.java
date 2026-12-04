package com.aetheria.util;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** What rings, the Mask of Convergence, elemental weapons and inscriptions add to an element, pinned without a game. */
class ElementalGearRulesTest {
    private static double power(String element,List<String> rings,boolean mask,String weapon,String enchant,int level){return ElementalGearRules.power(element,rings,mask,weapon,enchant,level);}

    @Test void nothingElementalWornChangesNothing(){
        for(String element:new String[]{"earth","fire","water","air","ice","void"}){
            assertEquals(1,power(element,List.of(),false,null,null,0),1e-9);assertEquals(1,power(element,null,false,null,null,0),1e-9);
            // Ordinary rings are not elemental rings.
            assertEquals(1,power(element,List.of("strength","ember","tide","bulwark"),false,null,null,0),1e-9);
        }
        // An ability of no element is never scaled, whatever is worn.
        assertEquals(1,power("",List.of("living_earth","eternal_flame","deep_tide","gale"),true,"fire","fire",2),1e-9);
        assertEquals(1,power(null,List.of("gale"),true,"air","air",2),1e-9);
    }
    @Test void eachRingServesItsElementAndTheTideRingAlsoServesIce(){
        assertEquals(Set.of("earth","fire","water","air"),Set.copyOf(ElementalGearRules.RING_ELEMENT.values()));assertEquals(4,ElementalGearRules.RING_ELEMENT.size());
        assertEquals(1.12,power("earth",List.of("living_earth"),false,null,null,0),1e-9);assertEquals(1.12,power("fire",List.of("eternal_flame"),false,null,null,0),1e-9);
        assertEquals(1.12,power("water",List.of("deep_tide"),false,null,null,0),1e-9);assertEquals(1.12,power("air",List.of("gale"),false,null,null,0),1e-9);
        assertEquals(1.06,power("ice",List.of("deep_tide"),false,null,null,0),1e-9);
        // A ring does nothing for another element, and two of the same kind count once (as every ring of the mod does).
        assertEquals(1,power("fire",List.of("living_earth","deep_tide","gale"),false,null,null,0),1e-9);assertEquals(1,power("void",List.of("living_earth","eternal_flame","deep_tide","gale"),false,null,null,0),1e-9);
        assertEquals(1.12,power("earth",List.of("living_earth","living_earth"),false,null,null,0),1e-9);
    }
    @Test void theMaskServesEveryElementAndGrowsWithTheRingsBesideIt(){
        for(String element:new String[]{"earth","fire","water","air","ice","void"})assertEquals(1.05,power(element,List.of(),true,null,null,0),1e-9,element);
        assertEquals(1.07,power("void",List.of("gale"),true,null,null,0),1e-9);
        assertEquals(1.13,power("void",List.of("living_earth","eternal_flame","deep_tide","gale"),true,null,null,0),1e-9);
        // With the four rings and the mask: the ring's own 12%, the mask's 5% and 2% a ring.
        assertEquals(1.25,power("fire",List.of("living_earth","eternal_flame","deep_tide","gale"),true,null,null,0),1e-9);
        // Ordinary rings do not feed the mask.
        assertEquals(1.05,power("fire",List.of("strength","swiftness","guard"),true,null,null,0),1e-9);
    }
    @Test void weaponsAndInscriptionsAddUpToACap(){
        assertEquals(1.10,power("earth",null,false,"earth",null,0),1e-9);assertEquals(1,power("fire",null,false,"earth",null,0),1e-9);
        assertEquals(1.05,power("ice",null,false,"water",null,0),1e-9);
        assertEquals(1.04,power("air",null,false,null,"air",1),1e-9);assertEquals(1.08,power("air",null,false,null,"air",2),1e-9);assertEquals(1.08,power("air",null,false,null,"air",9),1e-9);
        assertEquals(1,power("air",null,false,null,"fire",2),1e-9);assertEquals(1,power("air",null,false,null,"air",0),1e-9);
        // Everything at once for one element: 12 + 5 + 8 + 10 + 8 = 43%, held at the cap of 40%.
        assertEquals(1.40,power("fire",List.of("living_earth","eternal_flame","deep_tide","gale"),true,"fire","fire",2),1e-9);
        assertEquals(1+ElementalGearRules.CAP,power("water",List.of("living_earth","eternal_flame","deep_tide","gale"),true,"water","water",2),1e-9);
        // The four inscriptions are one per element.
        assertEquals(Set.of("earth","fire","water","air"),Set.copyOf(ElementalGearRules.ENCHANT_ELEMENT.values()));assertEquals(4,ElementalGearRules.ENCHANT_ELEMENT.size());
        assertEquals(ElementalGearRules.ELEMENTS.size(),Set.copyOf(ElementalGearRules.ELEMENTS).size());
    }
    @Test void theWeaponsAreFourDifferentTools(){
        // The hammer hits hardest and waits longest; the staff is the quick, ranged one; all four cost something.
        assertTrue(ElementalGearRules.HAMMER_SLAM>ElementalGearRules.STAFF_BOLT&&ElementalGearRules.STAFF_BOLT>ElementalGearRules.TRIDENT_THRUST&&ElementalGearRules.TRIDENT_THRUST>ElementalGearRules.BLADE_GUST);
        assertTrue(ElementalGearRules.HAMMER_COOLDOWN>ElementalGearRules.TRIDENT_COOLDOWN&&ElementalGearRules.TRIDENT_COOLDOWN>ElementalGearRules.BLADE_COOLDOWN&&ElementalGearRules.BLADE_COOLDOWN>ElementalGearRules.STAFF_COOLDOWN);
        for(double cost:new double[]{ElementalGearRules.HAMMER_COST,ElementalGearRules.STAFF_COST,ElementalGearRules.TRIDENT_COST,ElementalGearRules.BLADE_COST})assertTrue(cost>=8&&cost<=20);
        assertTrue(ElementalGearRules.STAFF_RANGE>ElementalGearRules.TRIDENT_REACH&&ElementalGearRules.TRIDENT_REACH>ElementalGearRules.HAMMER_RADIUS);
        // A champion always leaves essence: two, sometimes three (a weapon needs two, a ring one).
        assertEquals(2,ElementalGearRules.championEssences(0));assertEquals(2,ElementalGearRules.championEssences(.49));assertEquals(3,ElementalGearRules.championEssences(.5));assertEquals(3,ElementalGearRules.championEssences(.99));
    }
    @Test void lanesAreMeasuredFromTheSegmentNotTheLine(){
        assertEquals(0,ElementalGearRules.toSegment(5,0,0,0,10,0),1e-9);assertEquals(2,ElementalGearRules.toSegment(5,2,0,0,10,0),1e-9);assertEquals(2,ElementalGearRules.toSegment(5,-2,0,0,10,0),1e-9);
        // Past either end the distance is to the end itself: nobody behind the thrower is caught.
        assertEquals(3,ElementalGearRules.toSegment(-3,0,0,0,10,0),1e-9);assertEquals(5,ElementalGearRules.toSegment(13,4,0,0,10,0),1e-9);
        assertEquals(5,ElementalGearRules.toSegment(3,4,0,0,0,0),1e-9);
    }
}
