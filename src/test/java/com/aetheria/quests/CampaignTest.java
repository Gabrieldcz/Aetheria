package com.aetheria.quests;
import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.*;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CampaignTest {
    private List<QuestDefinition> catalog() throws Exception {
        try(var files=Files.list(Path.of("src/main/resources/data/aetheria/quests"))){
            return files.sorted().map(p->{try{return QuestJson.parse(JsonParser.parseString(Files.readString(p)).getAsJsonObject());}catch(Exception e){throw new RuntimeException(e);}}).toList();
        }
    }
    @AfterEach void restore(){Quests.replaceData(List.of());}
    @Test void sevenChaptersUnlockExactlyTheirSideQuestsAndSurviveCodec() throws Exception {
        var all=catalog();assertEquals(58,all.size());Quests.replaceData(all);
        // 8 capítulos + 18 missões secundárias da história + 10 tarefas de vila + 6 tarefas de viajante + 5 capítulos do Submundo + o Templo do Trovão + a da invasão
        // + as cinco provações elementais (elem_01..05), as duas missões de Atlântida, Valcoroa e o pacto do dragão; as tarefas ficam abertas desde o início.
        assertEquals(5,all.stream().filter(q->q.id().startsWith("elem_")).count());assertEquals(2,all.stream().filter(q->q.id().startsWith("atl_")).count());
        assertEquals(1,all.stream().filter(q->q.id().startsWith("val_")).count());assertEquals(1,all.stream().filter(q->q.id().startsWith("drg_")).count());
        // As 49 missões que já existiam mantêm seus ids.
        var ids=new java.util.HashSet<String>();for(var q:all)ids.add(q.id());
        for(String old:List.of("hist_01_despertar","hist_08_herobrine","side_01_pao_vigilia","side_18_medusa","sub_01_brasas","sub_05_cronos","sky_01_trovao","def_01_cerco_noturno","err_pao_quente","err_zumbis_cerca","trv_ametista","trv_esqueletos"))assertTrue(ids.contains(old),old);
        assertEquals(49,all.stream().filter(q->q.id().matches("(hist|side|sub|sky|def|err|trv)_.*")).count());
        assertEquals(10,all.stream().filter(q->q.id().startsWith("err_")&&q.npc().equals("minecraft:villager")&&q.prerequisites().isEmpty()).count());
        assertEquals(6,all.stream().filter(q->q.id().startsWith("trv_")&&q.npc().equals("aetheria:traveler")&&q.prerequisites().isEmpty()).count());
        var chapters=all.stream().filter(q->q.id().startsWith("hist_")).toList();assertEquals(8,chapters.size());assertTrue(Quests.byId("hist_08_herobrine").isPresent());
        var data=PlayerQuestData.empty();int[] available={0,2,9,10,12,15,17,18};
        for(int n=0;n<7;n++){
            var chapter=chapters.get(n);assertEquals(QuestRules.State.AVAILABLE,QuestRules.state(chapter,data));
            for(int future=n+1;future<7;future++)assertEquals(QuestRules.State.LOCKED,QuestRules.state(chapters.get(future),data));
            final var before=data;assertEquals(available[n],all.stream().filter(q->q.id().startsWith("side_")&&QuestRules.state(q,before)==QuestRules.State.AVAILABLE).count());
            data=data.withActive(chapter.id());
            for(int i=0;i<chapter.objectives().size();i++){assertTrue(QuestRules.stepOpen(chapter,data,i));data=data.withProgress(chapter.id(),i,chapter.objectives().get(i).count());}
            assertEquals(QuestRules.ClaimResult.OK,QuestRules.checkClaim(chapter,data));
            // Só cumprir objetivos nunca abre o próximo capítulo nem uma nova missão secundária.
            final var complete=data;assertEquals(available[n],all.stream().filter(q->q.id().startsWith("side_")&&QuestRules.state(q,complete)==QuestRules.State.AVAILABLE).count());
            data=data.withClaimed(chapter.id()).withoutActive(chapter.id()).withMaterialDelivered(chapter.id());
            var encoded=PlayerQuestData.CODEC.encodeStart(JsonOps.INSTANCE,data).getOrThrow();data=PlayerQuestData.CODEC.parse(JsonOps.INSTANCE,encoded).getOrThrow();assertTrue(data.isClaimed(chapter.id()));
            assertEquals(QuestRules.ClaimResult.ALREADY_CLAIMED,QuestRules.checkClaim(chapter,data));
            final var after=data;assertEquals(available[n+1],all.stream().filter(q->q.id().startsWith("side_")&&QuestRules.state(q,after)==QuestRules.State.AVAILABLE).count());
        }
        assertTrue(chapters.stream().allMatch(q->q.prerequisites().stream().noneMatch(id->id.startsWith("side_"))));
        assertEquals(all,QuestJson.decode(QuestJson.encode(all)));
    }
    @Test void naturalOrWrongArenaBossDoesNotCountForTheCampaign(){
        // F5: the chapters of Asphodel count only in the hall.
        for(String q:List.of("sub_02_cerbero","sub_03_caronte","sub_04_hades")){assertTrue(QuestRules.campaignArenaMatches(q,"asphodel"));assertFalse(QuestRules.campaignArenaMatches(q,""));}
        assertTrue(QuestRules.campaignArenaMatches("sub_05_cronos",""));
        assertFalse(QuestRules.campaignArenaMatches("hist_03_selo_memoria",""));assertFalse(QuestRules.campaignArenaMatches("hist_03_selo_memoria","seal_2"));assertTrue(QuestRules.campaignArenaMatches("hist_03_selo_memoria","seal_1"));
        for(int n=3;n<=5;n++){String q=List.of("hist_05_selo_mare","hist_06_selo_raiz","hist_07_selo_vazio").get(n-3);assertTrue(QuestRules.campaignArenaMatches(q,"seal_"+n));assertFalse(QuestRules.campaignArenaMatches(q,""));assertFalse(QuestRules.campaignArenaMatches(q,"seal_"+(n-1)));}
        assertFalse(QuestRules.campaignArenaMatches("hist_04_selo_cinza","seal_1"));assertTrue(QuestRules.campaignArenaMatches("hist_04_selo_cinza","seal_2"));assertTrue(QuestRules.campaignArenaMatches("qa_boss",""));
    }
    @Test void namedLocationsResolveNonzeroSpawnAndDirectionWithoutAnySearch(){
        var anchors=Map.of("aetheria:seal_1",new StoryLocations.Anchor("minecraft:overworld",1324,88,-1624));
        var point=StoryLocations.resolve("aetheria:seal_1;0;1;0;24",anchors);assertEquals(1324,point.x());assertEquals(89,point.y());assertEquals(-1624,point.z());
        assertTrue(StoryLocations.navigation(point,"minecraft:overworld",1300,-1600).startsWith("NL"));
        assertEquals("Destino: Overworld",StoryLocations.navigation(point,"minecraft:the_end",1300,-1600));
        assertNull(StoryLocations.resolve("aetheria:seal_2;0;1;0;24",anchors));
    }
    @Test void fiveFixedSitesAreSeparatedFromAllCityCandidates() throws Exception {
        var blueprint=JsonParser.parseString(Files.readString(Path.of("src/main/resources/data/aetheria/cities/seals.json"))).getAsJsonObject();
        var sites=blueprint.getAsJsonArray("sites");assertEquals(6,sites.size());assertEquals(22,blueprint.get("radius").getAsInt());
        var points=new ArrayList<int[]>();
        for(var el:sites){var site=el.getAsJsonObject();points.add(new int[]{site.get("offsetX").getAsInt(),site.get("offsetZ").getAsInt()});}
        for(int i=0;i<points.size();i++)for(int j=i+1;j<points.size();j++)assertTrue(Math.hypot(points.get(i)[0]-points.get(j)[0],points.get(i)[1]-points.get(j)[1])-44>500);
        for(String id:List.of("limiar","vidral","forjaluto","mare_vela")){
            var city=JsonParser.parseString(Files.readString(Path.of("src/main/resources/data/aetheria/cities/"+id+".json"))).getAsJsonObject();
            int x=city.get("offsetX").getAsInt(),z=city.get("offsetZ").getAsInt(),step=city.get("waterStep").getAsInt();
            for(int k=0;k<4;k++)for(var p:points)assertTrue(Math.hypot(p[0]-x-Integer.signum(x)*step*k,p[1]-z-Integer.signum(z)*step*k)-86>500);
        }
    }
}
