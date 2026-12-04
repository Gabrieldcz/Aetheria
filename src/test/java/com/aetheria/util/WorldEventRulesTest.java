package com.aetheria.util;

import com.aetheria.util.WorldEventRules.Kind;
import com.aetheria.util.WorldEventRules.Phase;
import org.junit.jupiter.api.Test;
import java.util.EnumMap;

import static org.junit.jupiter.api.Assertions.*;

/** The clockwork of the world events and what a storm, a rift and a caravan are worth, pinned without a game. */
class WorldEventRulesTest {
    @Test void everyEventWarnsThenRunsThenEnds(){
        long start=10_000;
        for(var kind:Kind.values()){
            int active=WorldEventRules.active(kind);assertTrue(active>=1200,kind.id);
            assertEquals(Phase.WARNING,WorldEventRules.phase(start,start,active));
            assertEquals(Phase.WARNING,WorldEventRules.phase(start+WorldEventRules.WARNING_TICKS-1,start,active));
            assertEquals(Phase.ACTIVE,WorldEventRules.phase(start+WorldEventRules.WARNING_TICKS,start,active));
            assertEquals(Phase.ACTIVE,WorldEventRules.phase(start+WorldEventRules.WARNING_TICKS+active-1,start,active));
            assertEquals(Phase.OVER,WorldEventRules.phase(start+WorldEventRules.WARNING_TICKS+active,start,active));
        }
        // Twenty seconds of warning; a storm of three minutes; the bar empties once in each phase and never runs backwards.
        assertEquals(400,WorldEventRules.WARNING_TICKS);assertEquals(3600,WorldEventRules.STORM_TICKS);
        assertEquals(1F,WorldEventRules.remaining(start,start,3600),1e-6);assertEquals(.5F,WorldEventRules.remaining(start+200,start,3600),1e-6);
        assertEquals(1F,WorldEventRules.remaining(start+400,start,3600),1e-6);assertEquals(.5F,WorldEventRules.remaining(start+400+1800,start,3600),1e-6);
        assertEquals(0F,WorldEventRules.remaining(start+400+3600,start,3600),1e-6);assertEquals(0F,WorldEventRules.remaining(start+99_999,start,3600),1e-6);
        float last=2;for(long t=start+400;t<=start+4000;t+=40){float left=WorldEventRules.remaining(t,start,3600);assertTrue(left<=last);last=left;}
    }
    @Test void aStormOnlyStrengthensItsOwnElementAndItsKin(){
        assertEquals(1.20,WorldEventRules.power("fire","fire"),1e-9);assertEquals(1.20,WorldEventRules.power("earth","earth"),1e-9);
        assertEquals(1.20,WorldEventRules.power("water","water"),1e-9);assertEquals(1.20,WorldEventRules.power("air","air"),1e-9);
        // Ice is carried by a tide storm at half strength; nothing else is carried by anything, and nothing is weakened.
        assertEquals(1.10,WorldEventRules.power("water","ice"),1e-9);assertEquals(1,WorldEventRules.power("fire","ice"),1e-9);
        for(String storm:new String[]{"fire","water","air","earth"})for(String ability:new String[]{"earth","fire","water","air","ice","void",""}){
            double m=WorldEventRules.power(storm,ability);assertTrue(m>=1&&m<=WorldEventRules.STORM_POWER,storm+"/"+ability);
            if(!storm.equals(ability)&&!(storm.equals("water")&&ability.equals("ice")))assertEquals(1,m,1e-9,storm+"/"+ability);
        }
        assertEquals(1,WorldEventRules.power("","fire"),1e-9);assertEquals(1,WorldEventRules.power(null,"fire"),1e-9);assertEquals(1,WorldEventRules.power("fire",null),1e-9);
        // Each storm kind names one of the four elements; the rift and the caravan name none.
        assertEquals("fire",Kind.STORM_FIRE.element);assertEquals("water",Kind.STORM_WATER.element);assertEquals("air",Kind.STORM_AIR.element);assertEquals("earth",Kind.STORM_EARTH.element);
        assertFalse(Kind.RIFT.storm());assertFalse(Kind.CARAVAN.storm());assertTrue(Kind.STORM_AIR.storm());
        for(var k:Kind.values())assertSame(k,Kind.of(k.id));assertNull(Kind.of("nothing"));
        // The region is a circle on the ground.
        assertTrue(WorldEventRules.inside(96,0,WorldEventRules.STORM_RADIUS));assertFalse(WorldEventRules.inside(96.1,0,WorldEventRules.STORM_RADIUS));assertTrue(WorldEventRules.inside(60,60,WorldEventRules.STORM_RADIUS));assertFalse(WorldEventRules.inside(70,70,WorldEventRules.STORM_RADIUS));
    }
    @Test void eventsAreRareAndEveryKindCanHappen(){
        var seen=new EnumMap<Kind,Integer>(Kind.class);int n=10_000;
        for(int i=0;i<n;i++)seen.merge(WorldEventRules.pick(i/(double)n),1,Integer::sum);
        for(var k:Kind.values())assertTrue(seen.getOrDefault(k,0)>0,k.id);
        // Six in ten are storms, the four elements alike; a rift is rarer and the caravan rarest.
        for(var k:Kind.values())if(k.storm())assertEquals(.15,seen.get(k)/(double)n,.002,k.id);
        assertEquals(.25,seen.get(Kind.RIFT)/(double)n,.002);assertEquals(.15,seen.get(Kind.CARAVAN)/(double)n,.002);
        assertNotNull(WorldEventRules.pick(-3));assertNotNull(WorldEventRules.pick(1));assertNotNull(WorldEventRules.pick(7));
        // At least eighteen minutes of quiet between events, thirty at most, ten before the first.
        assertEquals(WorldEventRules.MIN_GAP,WorldEventRules.gap(0));assertEquals(WorldEventRules.MAX_GAP,WorldEventRules.gap(1));assertEquals(WorldEventRules.MAX_GAP,WorldEventRules.gap(9));
        assertTrue(WorldEventRules.MIN_GAP>=18*60*20&&WorldEventRules.MAX_GAP<=30*60*20&&WorldEventRules.FIRST_DELAY>=10*60*20);
        // A storm wakes its champion after it has broken and well before it ends.
        long start=5000,at=WorldEventRules.championAt(start);
        assertEquals(Phase.ACTIVE,WorldEventRules.phase(at,start,WorldEventRules.STORM_TICKS));assertTrue(at>start+WorldEventRules.WARNING_TICKS+600&&at<start+WorldEventRules.WARNING_TICKS+WorldEventRules.STORM_TICKS-1200);
        assertTrue(WorldEventRules.CHAMPION_CHANCE>0&&WorldEventRules.CHAMPION_CHANCE<1);
    }
    @Test void aRiftGrowsWithItsWavesAndACaravanPaysForWhatWasSaved(){
        assertEquals(3,WorldEventRules.RIFT_WAVES);
        for(int players=1;players<=4;players++){
            int last=0;for(int wave=1;wave<=WorldEventRules.RIFT_WAVES;wave++){int size=WorldEventRules.waveSize(wave,players);assertTrue(size>last||size==8);assertTrue(size>=3&&size<=8);last=size;}
        }
        assertEquals(3,WorldEventRules.waveSize(1,1));assertEquals(5,WorldEventRules.waveSize(3,1));assertEquals(8,WorldEventRules.waveSize(3,12));assertEquals(3,WorldEventRules.waveSize(0,0));
        assertEquals(2,WorldEventRules.riftEssences(0));assertEquals(2,WorldEventRules.riftEssences(.6));assertEquals(3,WorldEventRules.riftEssences(.7));assertEquals(3,WorldEventRules.riftEssences(.999));
        // Raiders: four against one defender, more against a party, never more than seven.
        assertEquals(4,WorldEventRules.raiders(1));assertEquals(4,WorldEventRules.raiders(0));assertEquals(6,WorldEventRules.raiders(3));assertEquals(7,WorldEventRules.raiders(20));
        // Each raider at the wagon carries off two parts in a hundred a second; nobody there, nothing lost.
        assertEquals(100,WorldEventRules.cargo(100,0));assertEquals(94,WorldEventRules.cargo(100,3));assertEquals(0,WorldEventRules.cargo(3,4));assertEquals(50,WorldEventRules.cargo(50,-2));
        // The pay follows the cargo: never nothing for a caravan that lived, never more than a full wagon's worth.
        assertEquals(12,WorldEventRules.caravanEmeralds(100));assertEquals(4,WorldEventRules.caravanEmeralds(0));assertEquals(8,WorldEventRules.caravanEmeralds(50));assertEquals(12,WorldEventRules.caravanEmeralds(500));
        int before=0;for(int cargo=0;cargo<=100;cargo+=5){int pay=WorldEventRules.caravanEmeralds(cargo);assertTrue(pay>=before);before=pay;}
    }
    @Test void theCreaturesTheEventsBorrowExistInTheCatalogueAndFitTheirPart()throws Exception{
        com.google.gson.JsonArray rows;
        try(var in=WorldEventRulesTest.class.getResourceAsStream("/aetheria_creatures.json")){
            assertNotNull(in);rows=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonArray();
        }
        var byId=new java.util.HashMap<String,com.google.gson.JsonObject>();for(var row:rows)byId.put(row.getAsJsonObject().get("id").getAsString(),row.getAsJsonObject());
        // One champion an element, each with a body of its own in the catalogue (worldevents.ChampionBodiesTest holds the
        // bodies themselves): hostile, of the land or the air, never one that only swims.
        assertEquals(java.util.Set.of("earth","fire","water","air"),WorldEventRules.CHAMPION_SPECIES.keySet());
        assertEquals(4,java.util.Set.copyOf(WorldEventRules.CHAMPION_SPECIES.values()).size());
        for(var entry:WorldEventRules.CHAMPION_SPECIES.entrySet()){
            var spec=byId.get(entry.getValue());assertNotNull(spec,entry.getValue()+" is not in the catalogue");
            assertEquals("hostile",spec.get("role").getAsString(),entry.getValue());assertNotEquals("swim",spec.get("movement").getAsString(),entry.getValue());
        }
        assertEquals("fly",byId.get(WorldEventRules.CHAMPION_SPECIES.get("air")).get("movement").getAsString());
        // Echoes and raiders: hostile walkers that one player can face several of.
        for(var list:java.util.List.of(WorldEventRules.ECHOES,WorldEventRules.RAIDERS)){
            assertTrue(list.size()>=3);
            for(String id:list){
                var spec=byId.get(id);assertNotNull(spec,id+" is not in the catalogue");
                assertEquals("hostile",spec.get("role").getAsString(),id);assertEquals("ground",spec.get("movement").getAsString(),id);
                assertTrue(spec.get("health").getAsFloat()<=50,id+" is too tough to come in a pack");
            }
        }
    }
    @Test void eventsThatComeOnTheirOwnLeaveBeginnersAlone(){
        assertFalse(WorldEventRules.eventFor(1));assertFalse(WorldEventRules.eventFor(WorldEventRules.MIN_LEVEL-1));assertTrue(WorldEventRules.eventFor(WorldEventRules.MIN_LEVEL));assertTrue(WorldEventRules.eventFor(30));
        // A champion is an elite: it wakes on its own only for a seasoned character, and always when an operator calls it.
        assertFalse(WorldEventRules.championFor(WorldEventRules.MIN_LEVEL,false));assertFalse(WorldEventRules.championFor(WorldEventRules.CHAMPION_LEVEL-1,false));
        assertTrue(WorldEventRules.championFor(WorldEventRules.CHAMPION_LEVEL,false));assertTrue(WorldEventRules.championFor(1,true));
        assertTrue(WorldEventRules.CHAMPION_LEVEL>WorldEventRules.MIN_LEVEL);
    }
}
