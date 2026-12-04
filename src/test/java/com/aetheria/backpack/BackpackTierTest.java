package com.aetheria.backpack;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class BackpackTierTest {
    @Test void capacitiesAreTheAgreedOnes(){
        int[] want={9,18,27,36,45,54,72};var tiers=BackpackTier.values();assertEquals(want.length,tiers.length);
        for(int i=0;i<tiers.length;i++)assertEquals(want[i],tiers[i].slots(),tiers[i].key());
    }
    @Test void eachTierHoldsStrictlyMoreThanThePrevious(){
        for(var t:BackpackTier.values())if(t.previous()!=null)assertTrue(t.slots()>t.previous().slots(),t.key());
    }
    @Test void rowsAreWholeRowsOfNineAndFitTheScreen(){
        for(var t:BackpackTier.values()){assertEquals(0,t.slots()%9);assertTrue(t.rows()>=1&&t.rows()<=BackpackTier.MAX_ROWS);assertEquals(t.rows(),BackpackTier.rowsFor(t.slots()));}
        // 8 linhas precisam caber numa GUI de 400 pixels de altura (1280x800 com escala de GUI 2).
        assertTrue(BackpackTier.screenHeight(BackpackTier.MAX_ROWS)<=400);
        assertEquals(222,BackpackTier.screenHeight(6)); // o painel de baú de seis linhas do vanilla
    }
    @Test void rowsForIsClamped(){
        assertEquals(1,BackpackTier.rowsFor(0));assertEquals(1,BackpackTier.rowsFor(9));assertEquals(2,BackpackTier.rowsFor(10));assertEquals(8,BackpackTier.rowsFor(500));
    }
    @Test void upgradeChainAndMaterials(){
        assertNull(BackpackTier.LEATHER.previous());assertNull(BackpackTier.LEATHER.material());
        for(var t:BackpackTier.values())if(t!=BackpackTier.LEATHER){assertNotNull(t.material());assertTrue(t.material().startsWith("minecraft:"));assertEquals(t.ordinal()-1,t.previous().ordinal());}
        assertEquals("obsidian_backpack",BackpackTier.OBSIDIAN.id());
    }
    @Test void lookupByKeyOrId(){
        assertEquals(BackpackTier.GOLD,BackpackTier.byKey("gold"));assertEquals(BackpackTier.GOLD,BackpackTier.byKey("gold_backpack"));assertNull(BackpackTier.byKey("netherite"));
    }
    @Test void onlyHandsCanBeLocked(){
        assertTrue(BackpackTier.handSlot(0));assertTrue(BackpackTier.handSlot(8));assertTrue(BackpackTier.handSlot(40));
        assertFalse(BackpackTier.handSlot(-1));assertFalse(BackpackTier.handSlot(9));assertFalse(BackpackTier.handSlot(39));
    }
}
