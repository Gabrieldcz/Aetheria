package com.aetheria.wildlife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class FieldNotesTest {
    @Test void observationsAndVictoriesAreIdempotent(){var data=FieldNotes.empty().observe("crow",false).observe("crow",false);assertEquals(1,data.discovered().size());assertTrue(data.defeated().isEmpty());assertEquals(1,data.observe("crow",true).observe("crow",true).defeated().size());}
    @Test void sampleCooldownCannotBeBypassedByClockRollback(){var data=FieldNotes.empty().sample("crow",50000);assertFalse(data.canSample("crow",1000));assertFalse(data.canSample("crow",73999));assertTrue(data.canSample("crow",74000));assertTrue(data.canSample("toucan",50001));}
    @Test void futureRewardsNeverReset(){assertEquals(4,FieldNotes.empty().reward(4).reward(2).rewards());}
    @Test void legacyMissingFieldsHaveSafeDefaults(){var data=FieldNotes.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,new com.google.gson.JsonObject()).getOrThrow();assertEquals(FieldNotes.empty(),data);}
    @Test void codecRoundTripPreservesSamplesDiscoveriesAndClaimedRewards(){var old=FieldNotes.empty().observe("crow",true).sample("crow",123456).reward(3);var encoded=FieldNotes.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE,old).getOrThrow();assertEquals(old,FieldNotes.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,encoded).getOrThrow());}
}
