package com.aetheria.quests;

import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class QuestJsonTest {
    private JsonObject example(String id) {
        try (var reader = new InputStreamReader(Objects.requireNonNull(getClass().getResourceAsStream("/data/aetheria/quests/"+id+".json")), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    @AfterEach void restoreCatalog() { Quests.replaceData(List.of()); }
    @Test void samplesHaveRealTypesAndNetworkRoundTrip() {
        var definitions=List.of("base_falar","base_matar","base_coletar").stream().map(id->QuestJson.parse(example(id))).toList();
        assertEquals(Set.of(QuestObjectiveType.TALK_NPC,QuestObjectiveType.KILL_MOB,QuestObjectiveType.COLLECT_ITEM),
                new HashSet<>(definitions.stream().map(q->q.objectives().getFirst().type()).toList()));
        assertEquals(definitions,QuestJson.decode(QuestJson.encode(definitions)));
    }
    @Test void sequentialStepsSurviveCodecAndBlockOutOfOrderProgress() {
        var json=example("base_falar");
        var step=example("base_matar").getAsJsonArray("steps").get(0).deepCopy();json.getAsJsonArray("steps").add(step);
        var q=QuestJson.parse(json);var data=PlayerQuestData.empty().withActive(q.id());
        assertFalse(QuestRules.stepOpen(q,data,1));
        data=data.withProgress(q.id(),0,1).withProgress(q.id(),1,1);
        var saved=PlayerQuestData.CODEC.encodeStart(JsonOps.INSTANCE,data).getOrThrow();
        var loaded=PlayerQuestData.CODEC.parse(JsonOps.INSTANCE,saved).getOrThrow();
        assertEquals(data,loaded);assertTrue(QuestRules.stepOpen(q,loaded,1));
        assertEquals(QuestRules.ClaimResult.NOT_COMPLETED,QuestRules.checkClaim(q,loaded));
        var done=loaded.withProgress(q.id(),1,2);
        assertEquals(QuestRules.ClaimResult.OK,QuestRules.checkClaim(q,done));
        assertEquals(QuestRules.ClaimResult.ALREADY_CLAIMED,QuestRules.checkClaim(q,done.withClaimed(q.id()).withoutActive(q.id())));
    }
    @Test void dependenciesCyclesAndDuplicatesAreRejectedAtomically() {
        var a=example("base_falar");var b=example("base_matar");
        Quests.replaceData(List.of(QuestJson.parse(a)));int previous=Quests.all().size();
        a.getAsJsonArray("prerequisites").add("base_matar");b.getAsJsonArray("prerequisites").add("base_falar");
        assertThrows(IllegalArgumentException.class,()->Quests.replaceData(List.of(QuestJson.parse(a),QuestJson.parse(b))));
        assertEquals(previous,Quests.all().size());
        assertThrows(IllegalArgumentException.class,()->Quests.replaceData(List.of(QuestJson.parse(a))));
        var duplicate=QuestJson.parse(example("base_falar"));
        assertThrows(IllegalArgumentException.class,()->Quests.replaceData(List.of(duplicate,duplicate)));
    }
    @Test void invalidObjectivesAndRewardsFailBeforeActivation() {
        var json=example("base_falar");json.getAsJsonArray("steps").get(0).getAsJsonObject().addProperty("count",0);
        assertThrows(IllegalArgumentException.class,()->QuestJson.parse(json));
        var reward=example("base_matar");reward.getAsJsonObject("rewards").addProperty("points",-1);
        assertThrows(IllegalArgumentException.class,()->QuestJson.parse(reward));
        var invalid=example("base_matar");invalid.getAsJsonArray("steps").get(0).getAsJsonObject().addProperty("target","not a resource");
        assertThrows(IllegalArgumentException.class,()->QuestJson.parse(invalid));
    }
    @Test void deliveryLocationAndBossAreRepresentable() {
        for(var type:List.of("DELIVER_ITEM","REACH_LOCATION","DEFEAT_BOSS")){
            var json=example("base_falar");var step=json.getAsJsonArray("steps").get(0).getAsJsonObject();step.addProperty("type",type);
            step.addProperty("target",switch(type){case "DELIVER_ITEM"->"minecraft:wheat";case "REACH_LOCATION"->"minecraft:overworld;0;64;0;8";default->"aetheria:astral_sentinel";});
            if(type.equals("DELIVER_ITEM"))step.addProperty("npc","iara");
            var q=QuestJson.parse(json);assertEquals(type,q.objectives().getFirst().type().name());
        }
        var json=example("base_falar");var step=json.getAsJsonArray("steps").get(0).getAsJsonObject();step.addProperty("type","REACH_LOCATION");step.addProperty("target","minecraft:overworld;NaN;0;0;8");
        assertThrows(IllegalArgumentException.class,()->QuestJson.parse(json));
    }
    @Test void resetOnePreservesOtherQuestsAndLegacyMaterialMarkers() {
        var data=PlayerQuestData.empty().withActive("base_matar").withProgress("base_matar",0,1)
                .withClaimed("base_falar").withMaterialDelivered("base_falar").withMaterialDelivered("base_matar");
        var reset=data.resetQuest("base_matar");assertFalse(reset.isActive("base_matar"));assertEquals(0,reset.progress("base_matar",0));
        assertTrue(reset.isClaimed("base_falar"));assertTrue(reset.materialDelivered("base_falar"));assertFalse(reset.materialDelivered("base_matar"));
    }
    @Test void sideQuestsKeepNarrativeGatesAndCannotRepeat() throws IOException {
        var definitions=new ArrayList<QuestDefinition>();
        try(var files=java.nio.file.Files.list(java.nio.file.Path.of("src/main/resources/data/aetheria/quests"))) {
            for(var file:files.sorted().toList())if(file.getFileName().toString().startsWith("side_"))definitions.add(QuestJson.parse(JsonParser.parseString(java.nio.file.Files.readString(file)).getAsJsonObject()));
        }
        // Doze missões secundárias da história mais as cinco caçadas a chefes errantes (Cavaleiro Sem Cabeça, Matriarca Aracnídea, Rei Escorpião, Wendigo, Bruxa do Pântano).
        assertEquals(18,definitions.size());
        Quests.replaceData(definitions);
        assertEquals(definitions,QuestJson.decode(QuestJson.encode(definitions)));
        assertEquals(8,new HashSet<>(definitions.stream().map(QuestDefinition::npc).toList()).size());
        for(var q:definitions){
            assertEquals(1,q.prerequisites().size());assertTrue(Quests.CAMPAIGN_GATES.containsAll(q.prerequisites()));
            assertEquals(QuestRules.State.LOCKED,QuestRules.state(q,PlayerQuestData.empty()));
            assertEquals(QuestObjectiveType.TALK_NPC,q.objectives().getLast().type());
            assertEquals(4,q.dialogue().size());assertTrue(q.rewardXp()<=200);assertTrue(q.rewardPoints()<=1);
            var data=PlayerQuestData.empty().withClaimed(q.prerequisites().getFirst());
            assertEquals(QuestRules.StartResult.OK,QuestRules.checkStart(q,data));data=data.withActive(q.id());
            for(int i=0;i<q.objectives().size();i++)data=data.withProgress(q.id(),i,q.objectives().get(i).count());
            assertEquals(QuestRules.ClaimResult.OK,QuestRules.checkClaim(q,data));
            data=data.withClaimed(q.id()).withoutActive(q.id());
            assertEquals(QuestRules.ClaimResult.ALREADY_CLAIMED,QuestRules.checkClaim(q,data));
            assertEquals(QuestRules.StartResult.ALREADY_CLAIMED,QuestRules.checkStart(q,data));
        }
        var farewell=definitions.stream().filter(q->q.id().equals("side_12_ultima_lanterna")).findFirst().orElseThrow();assertEquals("iara",farewell.npc());assertEquals("vespera",farewell.objectives().getLast().target());
        assertTrue(Quests.all().stream().filter(q->!q.id().startsWith("side_")).allMatch(q->q.prerequisites().stream().noneMatch(id->id.startsWith("side_"))));
    }
    @Test void campaignReferencesAreExplicitAndTyposStillRejectCatalog() {
        var json=example("base_falar");json.getAsJsonArray("prerequisites").add("hist_01_despertar");
        Quests.replaceData(List.of(QuestJson.parse(json)));
        json.getAsJsonArray("prerequisites").add("hist_typo");
        assertThrows(IllegalArgumentException.class,()->Quests.replaceData(List.of(QuestJson.parse(json))));
        json.addProperty("npc","unknown_resident");assertThrows(IllegalArgumentException.class,()->QuestJson.parse(json));
    }
}
