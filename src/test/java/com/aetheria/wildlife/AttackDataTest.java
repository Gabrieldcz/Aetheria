package com.aetheria.wildlife;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** The melee data tools/renascimento_attacks.py writes into aetheria_ecology.json, read as the game reads it. */
class AttackDataTest {
    private static final Set<String> KINDS=Set.of("bite","paw_l","paw_r","slash_l","slash_r","slam","sting","jab","ram","dive","whirl","engulf");
    private static com.google.gson.JsonElement json(String path){
        try(var in=new InputStreamReader(Objects.requireNonNull(AttackDataTest.class.getResourceAsStream(path),path),StandardCharsets.UTF_8)){return JsonParser.parseReader(in);}
        catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
    }
    private static Map<String,JsonObject> creatures(){
        var out=new LinkedHashMap<String,JsonObject>();for(var e:json("/aetheria_creatures.json").getAsJsonArray())out.put(e.getAsJsonObject().get("id").getAsString(),e.getAsJsonObject());return out;
    }
    private static JsonArray profiles(){return json("/aetheria_ecology.json").getAsJsonObject().getAsJsonArray("profiles");}

    @Test void everyCreatureHasItsBlowsItsTimingAndItsReach(){
        var creatures=creatures();int seen=0;
        for(var e:profiles()){
            var p=e.getAsJsonObject();String id=p.get("id").getAsString();var c=creatures.get(id);assertNotNull(c,id);seen++;
            int windup=p.get("windup").getAsInt(),swing=p.get("attackTicks").getAsInt();
            assertTrue(windup>=6&&windup<=18,id+" windup "+windup);assertTrue(swing>=windup+8,id+" has "+(swing-windup)+" ticks to hold the blow and recover");
            double reach=p.get("reach").getAsDouble(),lunge=p.get("lunge").getAsDouble(),width=c.get("width").getAsDouble();
            assertTrue(reach>=.83&&reach<=Math.min(2.6,1.2+.9*width)+1e-9,id+" reach "+reach);assertTrue(lunge>=.1&&lunge<=1.5,id+" lunge "+lunge);
            var attacks=p.getAsJsonArray("attacks");assertFalse(attacks.isEmpty(),id);
            String role=c.get("role").getAsString();
            if(role.equals("elite"))assertTrue(attacks.size()>=3,id+" is an elite with "+attacks.size()+" blows");
            else if(role.equals("hostile"))assertTrue(attacks.size()>=2,id+" is hostile with "+attacks.size()+" blow");
            JsonObject clips=null;
            for(var a:attacks){
                String blow=a.getAsString();
                if(!blow.startsWith("clip:")){assertTrue(KINDS.contains(blow),id+": "+blow);continue;}
                // An authored clip: it has to be on the rig, and its contact frame inside it.
                int at=blow.indexOf('@');assertTrue(at>5,id+": "+blow);
                if(clips==null)clips=json("/assets/aetheria/geometry/"+id+".json").getAsJsonObject().getAsJsonObject("animations");
                assertNotNull(clips,id+" has no clips");var clip=clips.getAsJsonObject(blow.substring(5,at));assertNotNull(clip,id+": "+blow);
                double contact=Double.parseDouble(blow.substring(at+1));assertTrue(contact>0&&contact<clip.get("ticks").getAsDouble(),id+": "+blow);
            }
        }
        assertEquals(creatures.size(),seen,"one profile for each creature");
    }
    @Test void theBiggerTheBodyTheLongerItsWarning(){
        var creatures=creatures();var byId=new HashMap<String,JsonObject>();for(var e:profiles())byId.put(e.getAsJsonObject().get("id").getAsString(),e.getAsJsonObject());
        // Small 6-8, medium 10-12, large 14-18 (the Renascimento plan).
        for(var e:byId.entrySet()){
            var c=creatures.get(e.getKey());double w=c.get("width").getAsDouble(),h=c.get("height").getAsDouble(),hp=c.get("health").getAsDouble();int windup=e.getValue().get("windup").getAsInt();
            if(w>=1.9||hp>=200)assertTrue(windup>=14,e.getKey()+" is huge and warns for "+windup);
            if(w<.85&&h<1.45&&!c.get("role").getAsString().equals("elite")&&hp<70)assertTrue(windup<=8,e.getKey()+" is small and warns for "+windup);
        }
        assertTrue(byId.get("ember_drake").get("windup").getAsInt()>byId.get("tiger").get("windup").getAsInt());
        assertTrue(byId.get("tiger").get("windup").getAsInt()>byId.get("crimson_mosquito").get("windup").getAsInt());
        // A long neck reaches where a short one does not.
        assertTrue(byId.get("ember_drake").get("reach").getAsDouble()>2);assertEquals(.83,byId.get("crypt_ghoul").get("reach").getAsDouble(),1e-9);
    }
}
