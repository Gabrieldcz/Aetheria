package com.aetheria.wildlife;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** F4: every catalog creature has a page of its own in the bestiary, in both languages, short enough for four lines. */
class BestiaryLoreTest {
    /** The champions' pages are bestiary.aetheria.champion.* (BestiaryScreen.renderEcology). */
    private static final Set<String> CHAMPIONS=Set.of("basalt_colossus","living_flame","tide_guardian","gale_lord");
    /** Four lines of 296 px hold about this many characters of the game font (tools/f4_lore_fit.py measures exactly). */
    private static final int MAX_CHARS=230;

    private static JsonObject lang(String name){
        try(var r=new InputStreamReader(Objects.requireNonNull(BestiaryLoreTest.class.getResourceAsStream("/assets/aetheria/lang/"+name+".json")),StandardCharsets.UTF_8)){
            return JsonParser.parseReader(r).getAsJsonObject();
        }catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
    }

    @Test void everyCreatureHasItsOwnPageInBothLanguages(){
        var pt=lang("pt_br");var en=lang("en_us");List<String> missing=new ArrayList<>();int seen=0;
        try(var r=new InputStreamReader(Objects.requireNonNull(BestiaryLoreTest.class.getResourceAsStream("/aetheria_creatures.json")),StandardCharsets.UTF_8)){
            for(var e:JsonParser.parseReader(r).getAsJsonArray()){
                String id=e.getAsJsonObject().get("id").getAsString();seen++;
                String key=CHAMPIONS.contains(id)?"bestiary.aetheria.champion."+id:"bestiary.aetheria.lore."+id;
                for(var l:List.of(pt,en)){
                    if(!l.has(key)){missing.add(key);continue;}
                    String text=l.get(key).getAsString();
                    assertFalse(text.isBlank(),key+" is empty");
                    if(!CHAMPIONS.contains(id))assertTrue(text.length()<=MAX_CHARS,key+" is too long for its page: "+text.length());
                }
            }
        }catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
        assertTrue(seen>=100,"only "+seen+" creatures read");
        assertTrue(missing.isEmpty(),"no page: "+missing);
    }
}
