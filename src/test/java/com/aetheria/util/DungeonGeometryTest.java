package com.aetheria.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DungeonGeometryTest {
    @Test void playerPushedAgainstEntranceStillReceivesVictoryCredit() { assertTrue(DungeonGeometry.arena(11.02,-.5,32.8)); }
    @Test void aPlayerAtEitherArenaWallStillCounts() { assertTrue(DungeonGeometry.arena(-15.2,-.5,45)); assertTrue(DungeonGeometry.arena(15.2,-.5,45)); }
    @Test void hallwayAndOutsideCeilingDoNotCount() { assertFalse(DungeonGeometry.arena(0,-.5,31)); assertFalse(DungeonGeometry.arena(0,16,44)); }
    @Test void trialGateInteriorIsPartOfTheSealedRoom() { assertTrue(DungeonGeometry.waves(14.8,-.5,1)); assertFalse(DungeonGeometry.waves(13,-.5,1)); }
}
