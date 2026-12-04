package com.aetheria.worldcontent;

import org.junit.jupiter.api.Test;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import static org.junit.jupiter.api.Assertions.*;

class RegionalDrySiteTest {
    @Test void catchesNaturalLakeIntersectingTheReportedBuriedVaultCorner() {
        var b=new BlockBox(79920,55,10381,79937,67,10400);
        assertTrue(RegionalDrySite.samplePoints(b).contains(new BlockPos(79937,0,10381)));
        assertFalse(RegionalDrySite.dryBetween(b.getMinY()-1,b.getMaxY()+2,y->y>=55&&y<=62));
        assertTrue(RegionalDrySite.dryBetween(b.getMinY()-1,b.getMaxY()+2,y->y<=50));
    }
    @Test void densityBudgetDoesNotGrowWithFootprintAndVillagesAreExcluded() {
        assertEquals(5,RegionalDrySite.samplePoints(new BlockBox(0,0,0,1000,100,1000)).size());
        assertTrue(RegionalDrySite.applies(Identifier.of("aetheria:regional/plains_vault")));
        for(String name:new String[]{"regional/ocean_vault","regional/caves_vault","regional/nether_vault",
                "regional/end_vault","enchanted_village/plaza_plains"})
            assertFalse(RegionalDrySite.applies(Identifier.of("aetheria",name)));
    }
}
