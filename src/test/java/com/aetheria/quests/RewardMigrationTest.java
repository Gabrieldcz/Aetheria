package com.aetheria.quests;
import org.junit.jupiter.api.Test;
import com.mojang.serialization.JsonOps;
import static org.junit.jupiter.api.Assertions.*;
class RewardMigrationTest {
    @Test void legacyCompletionReceivesMaterialExactlyOnceAcrossSave(){
        var old=PlayerQuestData.empty().withClaimed("cacador");
        assertFalse(old.materialDelivered("cacador"));
        var delivered=old.withMaterialDelivered("cacador");
        var encoded=PlayerQuestData.CODEC.encodeStart(JsonOps.INSTANCE,delivered).result().orElseThrow();
        var loaded=PlayerQuestData.CODEC.parse(JsonOps.INSTANCE,encoded).result().orElseThrow();
        assertTrue(loaded.materialDelivered("cacador"));
        assertEquals(loaded,loaded.withMaterialDelivered("cacador"));
        assertEquals(QuestRules.State.CLAIMED,QuestRules.state(Quests.byId("cacador").orElseThrow(),loaded));
        assertFalse(loaded.materialDelivered("guardiao"));
    }
    @Test void oceanQuestCannotSkipPreparationOrExploration(){
        var q=Quests.byId("senhor_mares").orElseThrow();
        assertEquals(QuestRules.StartResult.NOT_AVAILABLE,QuestRules.checkStart(q,PlayerQuestData.empty()));
        assertEquals(QuestRules.StartResult.OK,QuestRules.checkStart(q,PlayerQuestData.empty().withClaimed("santuario_abissal")));
        assertEquals(QuestRules.ClaimResult.NOT_COMPLETED,QuestRules.checkClaim(q,PlayerQuestData.empty().withClaimed("santuario_abissal").withActive(q.id())));
    }
}
