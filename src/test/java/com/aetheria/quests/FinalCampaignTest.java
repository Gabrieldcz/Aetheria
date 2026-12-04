package com.aetheria.quests;
import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
class FinalCampaignTest {
 @Test void finalVisualHeightMatchesCollisionHeight() throws Exception {var g=JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/aetheria/geometry/herobrine.json"))).getAsJsonObject();var b=g.getAsJsonArray("bounds");assertEquals(2.4,(b.get(4).getAsDouble()-b.get(1).getAsDouble())/16*g.get("unitHeightScale").getAsDouble()*2.4,.001);}
 @Test void finalChapterRequiresEveryClaimAndCanOnlyClaimOnce() throws Exception {
  var q=QuestJson.parse(JsonParser.parseString(Files.readString(Path.of("src/main/resources/data/aetheria/quests/hist_08_herobrine.json"))).getAsJsonObject());var d=PlayerQuestData.empty();
  assertEquals(7,q.prerequisites().size());for(var id:q.prerequisites()){assertEquals(QuestRules.State.LOCKED,QuestRules.state(q,d));d=d.withClaimed(id);}assertEquals(QuestRules.State.AVAILABLE,QuestRules.state(q,d));
  d=d.withActive(q.id());assertFalse(QuestRules.stepOpen(q,d,1));d=d.withProgress(q.id(),0,1);assertTrue(QuestRules.stepOpen(q,d,1));assertFalse(QuestRules.campaignArenaMatches(q.id(),""));assertTrue(QuestRules.campaignArenaMatches(q.id(),"final"));
  d=d.withProgress(FinalCampaign.MARKER,0,1).withProgress(q.id(),1,1);assertTrue(FinalCampaign.complete(d));assertEquals(QuestRules.ClaimResult.NOT_COMPLETED,QuestRules.checkClaim(q,d));d=d.withProgress(q.id(),2,1);assertEquals(QuestRules.ClaimResult.OK,QuestRules.checkClaim(q,d));d=d.withClaimed(q.id()).withoutActive(q.id());assertEquals(QuestRules.ClaimResult.ALREADY_CLAIMED,QuestRules.checkClaim(q,d));
  var encoded=PlayerQuestData.CODEC.encodeStart(JsonOps.INSTANCE,d).getOrThrow();var loaded=PlayerQuestData.CODEC.parse(JsonOps.INSTANCE,encoded).getOrThrow();assertEquals(d,loaded);assertTrue(FinalCampaign.complete(loaded));assertEquals(1000,q.rewardXp());assertEquals(3,q.rewardPoints());assertEquals("minecraft:enchanted_golden_apple",q.items().getFirst().item());assertEquals(8,FinalCampaign.EPILOGUE.size());
 }
}
