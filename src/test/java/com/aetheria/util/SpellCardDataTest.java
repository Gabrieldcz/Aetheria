package com.aetheria.util;

import com.aetheria.registry.ModSounds;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.LinkedHashSet;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The numbers behind the spell cards of front F2 (docs/renascimento/MAGIAS.md, written by tools/renascimento_f2_cards.py):
 * for each of the 147 abilities, read from the same rules the game runs, its cast pose and windup, its weight and
 * hit-stop, where its blow is heard, how it is aimed, its element, the state it leaves and every reaction it can set
 * off. Written to build/f2/spell-data.json; the test fails if an ability has no pose, no sound or an unknown aim.
 */
class SpellCardDataTest {
    @Test void everyAbilityHasWhatItsCardShows() throws Exception {
        var catalog=JsonParser.parseString(Files.readString(Path.of("src/main/resources/aetheria_classes.json"),StandardCharsets.UTF_8)).getAsJsonObject();
        var out=new JsonArray();int count=0;
        for(var c:catalog.getAsJsonArray("classes")){
            var vocation=c.getAsJsonObject();
            for(var s:vocation.getAsJsonArray("skills")){
                var skill=s.getAsJsonObject();String effect=skill.get("effect").getAsString();count++;
                var style=CastMotion.style(effect);
                boolean melee=style==CastMotion.Style.SLASH||style==CastMotion.Style.HEAVY||style==CastMotion.Style.MARTIAL;
                var o=new JsonObject();
                o.addProperty("id",skill.get("id").getAsString());
                o.addProperty("owner",vocation.get("id").getAsString());
                o.addProperty("effect",effect);
                o.addProperty("style",style.name());
                o.addProperty("gesture",CastMotion.gesture(effect).name());
                o.addProperty("windup",AbilityMath.windupTicks(effect));
                var follow=new JsonArray();AbilityMath.followUpTicks(effect).forEach(follow::add);o.add("followUps",follow);
                o.addProperty("melee",melee);
                int weight=skill.get("weight").getAsInt();
                o.addProperty("weight",weight==AbilityMath.HEAVY?"heavy":weight==AbilityMath.MEDIUM?"medium":"light");
                o.addProperty("hitStop",AbilityMath.hitStopTicks(weight));
                o.addProperty("shake",AbilityMath.shake(effect));
                o.addProperty("soundsAtCaster",AbilityMath.soundsAtCaster(effect));
                o.addProperty("aimed",AbilityMath.aimed(effect));
                o.addProperty("aim",!AbilityMath.aimed(effect)?"none":AbilityMath.isProjectile(effect)||effect.equals("rockthrow")||effect.equals("balllightning")?"shot"
                    :AbilityMath.isFlask(effect)?"lob":AbilityMath.GROUNDED.contains(effect)?"ground":AbilityMath.SINGLE.contains(effect)?"single":"?");
                assertNotEquals("?",o.get("aim").getAsString(),effect);
                o.addProperty("element",AbilityMath.element(effect));
                o.addProperty("classElement",AbilityMath.CLASS_ELEMENT.getOrDefault(vocation.get("id").getAsString(),""));
                o.addProperty("castSound",ModSounds.cast(effect));
                o.addProperty("impactSound",ModSounds.blow(effect));
                assertTrue(ModSounds.NAMES.contains(ModSounds.cast(effect))&&ModSounds.NAMES.contains(ModSounds.blow(effect)),effect);
                var own=ComboRules.applies(effect);o.addProperty("applies",own==null?"":own.name());
                var reactions=new JsonArray();var seen=new LinkedHashSet<String>();
                for(var state:ComboRules.State.values()){
                    var r=ComboRules.react(effect,melee,EnumSet.of(state));
                    if(r==null||!seen.add(state.name()+r.kind()))continue;
                    var x=new JsonObject();x.addProperty("on",state.name());x.addProperty("kind",r.kind().name());x.addProperty("multiplier",r.multiplier());
                    x.addProperty("splash",r.splash());var used=new JsonArray();r.consumed().forEach(u->used.add(u.name()));x.add("consumes",used);
                    x.addProperty("sound",ComboRules.sound(r.kind()));x.addProperty("color",String.format("#%06X",ComboRules.numberColor(r.kind())));
                    reactions.add(x);
                }
                o.add("reactions",reactions);
                out.add(o);
            }
        }
        assertEquals(147,count,"the cards cover the 147 abilities");
        Path file=Path.of("build/f2/spell-data.json");Files.createDirectories(file.getParent());
        Files.writeString(file,new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(out),StandardCharsets.UTF_8);
    }
}
