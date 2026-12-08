package com.aetheria.wildlife;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** F4: every catalog creature's rig walks with cycles of its own (upstream or tools/generate_fantasy_gaits.py). */
class GaitCyclesTest {
    /** These move by hand-written code (EcologyAnimations.fallback, SeaAnimations, ChampionAnimations), not by cycles. */
    private static final Set<String> OWN_MOTION=Set.of("basalt_colossus","living_flame","tide_guardian","gale_lord","comb_jelly","farseer","mimic_octopus","rattlesnake","mudskipper","flutter","tide_serpent");
    /** Any drive other than walk and fly runs on time (EcologyAnimations), as the upstream "idle" ones do. */
    private static final Set<String> KINDS=Set.of("walk","swing","flap","bob");

    private static JsonObject geometry(String id){
        var in=GaitCyclesTest.class.getResourceAsStream("/assets/aetheria/geometry/"+id+".json");
        if(in==null)return null;
        try(var r=new InputStreamReader(in,StandardCharsets.UTF_8)){return JsonParser.parseReader(r).getAsJsonObject();}
        catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
    }
    private static void names(com.google.gson.JsonArray nodes,Set<String> out){
        for(var n:nodes){var o=n.getAsJsonObject();out.add(o.get("name").getAsString().toLowerCase(Locale.ROOT));if(o.has("children"))names(o.getAsJsonArray("children"),out);}
    }

    @Test void everyCreatureRigHasAWalkOnBonesItOwns(){
        List<String> missing=new ArrayList<>();int rigs=0;
        try(var r=new InputStreamReader(Objects.requireNonNull(GaitCyclesTest.class.getResourceAsStream("/aetheria_creatures.json")),StandardCharsets.UTF_8)){
            for(var e:JsonParser.parseReader(r).getAsJsonArray()){
                String id=e.getAsJsonObject().get("id").getAsString();var geo=geometry(id);
                if(geo==null||OWN_MOTION.contains(id))continue;rigs++;
                if(!geo.has("cycles")||geo.getAsJsonArray("cycles").isEmpty()){missing.add(id);continue;}
                assertTrue(geo.has("animations"),id+" has no animations object (EcologyAnimations reads it)");
                var bones=new HashSet<String>();names(geo.getAsJsonArray("nodes"),bones);
                boolean moves=false;
                for(var c:geo.getAsJsonArray("cycles")){
                    var o=c.getAsJsonObject();String bone=o.get("bone").getAsString().toLowerCase(Locale.ROOT);
                    assertTrue(bones.contains(bone),id+" cycle on a bone it lacks: "+bone);
                    assertTrue(KINDS.contains(o.get("kind").getAsString()),id+" kind "+o.get("kind"));
                    // Rotations are radians; a bob is pixels.
                    assertTrue(Math.abs(o.get("degree").getAsDouble())<(o.get("kind").getAsString().equals("bob")?8:3),id+" "+bone+" swings "+o.get("degree"));
                    moves|=o.get("drive").getAsString().equals("walk")||o.get("drive").getAsString().equals("fly");
                }
                assertTrue(moves,id+" has nothing that moves when it walks or flies");
            }
        }catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
        assertTrue(missing.isEmpty(),"rigs without cycles: "+missing);
        assertTrue(rigs>=100,"only "+rigs+" rigs seen");
    }
}
