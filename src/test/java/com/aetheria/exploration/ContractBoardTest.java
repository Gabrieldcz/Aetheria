package com.aetheria.exploration;

import com.aetheria.exploration.ContractBoard.*;
import com.google.gson.*;
import org.junit.jupiter.api.Test;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ContractBoardTest {
    private static final UUID ALICE=UUID.fromString("6f1c2a3e-1111-4a2b-9c3d-000000000001"),BOB=UUID.fromString("6f1c2a3e-2222-4a2b-9c3d-000000000002");
    private static JsonElement json(String path){
        try(var in=ContractBoardTest.class.getResourceAsStream(path)){if(in==null)return null;return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8));}catch(IOException e){throw new UncheckedIOException(e);}
    }
    @Test void boardIsStableWithinADayAndPerPlayer(){
        for(var b:Board.values())for(long day=0;day<20;day++){
            assertEquals(ContractBoard.daily(b,42L,day,ALICE),ContractBoard.daily(b,42L,day,ALICE));
            assertEquals(ContractBoard.SIZE,ContractBoard.daily(b,42L,day,ALICE).size());
        }
        int differentPlayers=0;for(long day=0;day<20;day++)if(!ContractBoard.daily(Board.VILLAGE,42L,day,ALICE).equals(ContractBoard.daily(Board.VILLAGE,42L,day,BOB)))differentPlayers++;
        assertTrue(differentPlayers>=10,"players should usually see different boards: "+differentPlayers);
    }
    @Test void boardChangesAcrossDays(){
        for(var b:Board.values()){var seen=new HashSet<List<String>>();for(long day=0;day<14;day++)seen.add(ContractBoard.ids(ContractBoard.daily(b,7L,day,ALICE)));assertTrue(seen.size()>=8,b+" boards repeat too often: "+seen.size());
            var used=new HashSet<String>();for(long day=0;day<200;day++)used.addAll(ContractBoard.ids(ContractBoard.daily(b,7L,day,ALICE)));assertEquals(ContractBoard.pool(b).size(),used.size(),"every "+b+" offer should come up");}
    }
    @Test void boardsHaveNoDuplicatesAndMixKinds(){
        for(var b:Board.values())for(long day=0;day<100;day++){var offers=ContractBoard.daily(b,day*31,day,day%2==0?ALICE:BOB);
            assertEquals(offers.size(),new HashSet<>(offers).size());
            assertTrue(offers.stream().anyMatch(Offer::kill)&&offers.stream().anyMatch(o->!o.kill()),"needs a kill and a delivery: "+offers);
            assertTrue(offers.stream().allMatch(o->o.board()==b));}
    }
    @Test void capitalOffersAreDistinctAndHarder(){
        var village=new HashSet<>(ContractBoard.ids(ContractBoard.VILLAGE));
        for(var o:ContractBoard.CAPITAL)assertFalse(village.contains(o.id()),o.id());
        int bestVillage=ContractBoard.VILLAGE.stream().mapToInt(Offer::xp).max().orElseThrow();
        for(var o:ContractBoard.CAPITAL)assertTrue(o.xp()>bestVillage,o.id()+" should pay more XP than any village contract");
        assertEquals(ContractBoard.ALL.size(),new HashSet<>(ContractBoard.ids(ContractBoard.ALL)).size());
        assertTrue(ContractBoard.VILLAGE.size()>=18);
    }
    @Test void legacyQaOffersKeepTheirBehaviour(){
        var supplies=ContractBoard.offer("supplies");assertEquals("minecraft:wheat",supplies.target());assertEquals(24,supplies.count());assertEquals("minecraft:emerald",supplies.reward());assertEquals(4,supplies.rewardCount());
        var watch=ContractBoard.offer("watch");assertEquals(Kind.HUNT,watch.kind());assertEquals(5,watch.count());
        assertEquals(Kind.DELIVER,ContractBoard.offer("coast").kind());
    }
    @Test void killCreditMatchesOnlyTheQuarry(){
        var watch=ContractBoard.offer("watch");assertTrue(ContractBoard.credits(watch,"minecraft:zombie","",true));assertFalse(ContractBoard.credits(watch,"minecraft:cow","",false));
        var ghouls=ContractBoard.offer("crypt_ghouls");assertTrue(ContractBoard.credits(ghouls,"aetheria:crypt_ghoul","hostile",true));assertFalse(ContractBoard.credits(ghouls,"minecraft:zombie","",true));
        var royal=ContractBoard.offer("royal_hunt");assertTrue(ContractBoard.credits(royal,"aetheria:runic_cyclops","elite",true));assertFalse(ContractBoard.credits(royal,"aetheria:crypt_ghoul","hostile",true));
        assertFalse(ContractBoard.credits(ContractBoard.offer("supplies"),"minecraft:zombie","",true));
        assertTrue(ContractBoard.inside(100,100,100,100,112));assertTrue(ContractBoard.inside(220,100,100,100,112));assertFalse(ContractBoard.inside(300,100,100,100,112));
    }
    @Test void everyTemplateReferencesRealIdsAndCounts(){
        var creatures=new HashMap<String,String>();for(var e:json("/aetheria_creatures.json").getAsJsonArray())creatures.put(e.getAsJsonObject().get("id").getAsString(),e.getAsJsonObject().get("role").getAsString());
        var modLang=json("/assets/aetheria/lang/pt_br.json").getAsJsonObject();var enLang=json("/assets/aetheria/lang/en_us.json");
        var vanilla=json("/assets/minecraft/lang/en_us.json"); // vem no jar do Minecraft; conferido quando está presente no classpath de teste
        for(var o:ContractBoard.ALL){
            assertTrue(o.count()>0&&o.xp()>0&&o.rewardCount()>0&&o.rewardCount()<=64,o.id());
            assertFalse(o.title().isBlank()||o.description().isBlank(),o.id());
            assertTrue(o.id().length()<=32,o.id());
            var items=new ArrayList<>(List.of(o.reward(),o.icon()));
            switch(o.kind()){
                case DELIVER->{assertTrue(o.count()<=64*9,o.id());}
                case SLAY->{assertTrue(entity(o.target(),creatures,vanilla),o.id()+" -> "+o.target());if(o.target().startsWith("aetheria:"))assertTrue(Set.of("hostile","elite").contains(creatures.get(o.target().substring(9))),o.id()+" quarry should be hostile");}
                case ROLE->assertTrue(creatures.containsValue(o.target()),o.id()+" role "+o.target());
                case HUNT,RAID,DEFEND->assertEquals("",o.target());
            }
            for(String item:items){String[] id=item.split(":");assertEquals(2,id.length,item);
                if(id[0].equals("aetheria")){assertTrue(modLang.has("item.aetheria."+id[1]),o.id()+" -> "+item);if(enLang!=null)assertTrue(enLang.getAsJsonObject().has("item.aetheria."+id[1]),o.id()+" en_us -> "+item);}
                else{assertEquals("minecraft",id[0],item);if(vanilla!=null)assertTrue(vanilla.getAsJsonObject().has("item.minecraft."+id[1])||vanilla.getAsJsonObject().has("block.minecraft."+id[1]),o.id()+" -> "+item);}}
        }
    }
    @Test void defenceContractsCountRaidersAndVictories(){
        var archers=ContractBoard.offer("wall_archers");assertEquals(Kind.RAID,archers.kind());assertTrue(archers.defence()&&archers.kill());
        assertTrue(ContractBoard.credits(archers,"minecraft:zombie","",true,true));assertFalse(ContractBoard.credits(archers,"minecraft:zombie","",true,false));
        var gate=ContractBoard.offer("hold_the_gate");assertEquals(Kind.DEFEND,gate.kind());assertEquals(1,gate.count());assertFalse(ContractBoard.credits(gate,"minecraft:zombie","",true,true));
        assertTrue(ContractBoard.credits(ContractBoard.offer("watch"),"minecraft:zombie","",true,true),"a raider is still a hostile for an open hunt");
        assertEquals(Board.CAPITAL,ContractBoard.offer("crown_walls").board());assertEquals(Board.CAPITAL,ContractBoard.offer("royal_archers").board());
        assertEquals("minecraft:bell",gate.icon());assertEquals("minecraft:bow",archers.icon());
        var lang=json("/assets/aetheria/lang/pt_br.json").getAsJsonObject();var en=json("/assets/aetheria/lang/en_us.json").getAsJsonObject();
        for(var o:ContractBoard.ALL)if(o.defence())for(String k:new String[]{".title",".desc"}){assertTrue(lang.has("contract.aetheria."+o.id()+k),o.id()+k);assertTrue(en.has("contract.aetheria."+o.id()+k),o.id()+k+" en_us");}
    }
    private static boolean entity(String id,Map<String,String> creatures,JsonElement vanilla){
        String[] s=id.split(":");if(s.length!=2)return false;
        if(s[0].equals("aetheria"))return creatures.containsKey(s[1]);
        return s[0].equals("minecraft")&&(vanilla==null||vanilla.getAsJsonObject().has("entity.minecraft."+s[1]));
    }
}
