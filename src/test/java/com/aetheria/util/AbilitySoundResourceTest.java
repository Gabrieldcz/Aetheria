package com.aetheria.util;
import com.aetheria.registry.ModSounds;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
class AbilitySoundResourceTest {
    // Todo efeito que o CastMotion coreografa: uma habilidade de classe nunca pode resolver para um som inexistente.
    private static final List<String> EFFECTS=List.of("strike","sweep","smite","execute","smash","fury","rally","aspect","arrow","pierce","volley",
        "bolt","firebolt","frostbolt","poisonbolt","holybolt","drainbolt","thornbolt","sparkbolt","chain","mark","curse","drain",
        "meteor","nova","wave","holywave","runeburst","curseburst","harvest","roots","trap","runetrap","thorns","poisoncloud",
        "guard","counter","heal","secondwind","meditate","ward","aura","enchant","familiar","companion","procession","turret",
        "dash","lunge","leap","blink","palm","flurry",
        "rockthrow","earthwall","pillar","fissure","basaltskin","rockprison","earthquake",
        "emberlance","flametorrent","magmaeruption","firedash","ashmantle","chaincombust","supernova",
        "waterwhip","tidalwave","geyser","tidesurf","glacialprison","restoringtide","maelstrom",
        "windblade","gustdeflect","zephyrstep","tornado","vacuum","galebarrage","stormeye",
        "riftslash","voidstep","gravitywell","shadowecho","drainblade","silenceveil","voidrend",
        "iceshard","frostspikes","blizzard","icelance","crystalarmor","frozentomb","absolutezero");
    private static final List<String> CREATURE_ABILITIES=List.of("arcane","feathers","fire","frost","leap","charge","burrow","gaze","roots",
        "venom","sting","gust","quake","tide","mist","ram","glow","heal");

    @Test void everyAbilityResolvesToARegisteredEffect(){
        for(String e:EFFECTS){assertTrue(ModSounds.NAMES.contains(ModSounds.cast(e)),e);assertTrue(ModSounds.NAMES.contains(ModSounds.impact(e)),e);}
        for(String a:CREATURE_ABILITIES)assertTrue(ModSounds.NAMES.contains(ModSounds.creature(a)),a);
        for(int element=0;element<5;element++){assertTrue(ModSounds.NAMES.contains(ModSounds.bossCharge(element)));assertTrue(ModSounds.NAMES.contains(ModSounds.bossImpact(element)));}
    }

    @Test void everyOcarinaSongIsRegisteredAndEmbedded() throws Exception {
        String sounds;
        try(var a=getClass().getResourceAsStream("/assets/aetheria/sounds.json")){sounds=new String(a.readAllBytes(),StandardCharsets.UTF_8);}
        var json=JsonParser.parseString(sounds).getAsJsonObject();
        for(String name:ModSounds.SONGS){
            assertEquals("aetheria:music/song_"+name,json.getAsJsonObject("song."+name).getAsJsonArray("sounds").get(0).getAsJsonObject().get("name").getAsString());
            try(var ogg=getClass().getResourceAsStream("/assets/aetheria/sounds/music/song_"+name+".ogg")){assertNotNull(ogg,name);assertTrue(ogg.readAllBytes().length>40_000,name);}
        }
    }

    @Test void everyEffectHasThreeMonoVorbisVariantsAndASubtitle() throws Exception {
        String sounds,lang;
        try(var a=getClass().getResourceAsStream("/assets/aetheria/sounds.json");var b=getClass().getResourceAsStream("/assets/aetheria/lang/pt_br.json")){
            sounds=new String(a.readAllBytes(),StandardCharsets.UTF_8);lang=new String(b.readAllBytes(),StandardCharsets.UTF_8);
        }
        var json=JsonParser.parseString(sounds).getAsJsonObject();var subtitles=JsonParser.parseString(lang).getAsJsonObject();
        for(String name:ModSounds.NAMES){
            var event=json.getAsJsonObject("sfx."+name);assertNotNull(event,name);
            assertEquals(3,event.getAsJsonArray("sounds").size(),name);
            assertTrue(subtitles.has(event.get("subtitle").getAsString()),name);
            for(int v=0;v<3;v++)try(var ogg=getClass().getResourceAsStream("/assets/aetheria/sounds/sfx/"+name+"_"+v+".ogg")){
                assertNotNull(ogg,name+v);byte[] data=ogg.readAllBytes();assertTrue(data.length>2000,name);
                byte[] signature={1,'v','o','r','b','i','s'};int found=-1;
                outer:for(int i=0;i<Math.min(256,data.length-signature.length);i++){for(int j=0;j<signature.length;j++)if(data[i+j]!=signature[j])continue outer;found=i;break;}
                // Mono, ou o Minecraft não consegue posicionar o som no mundo.
                assertTrue(found>=0,name);assertEquals(1,data[found+11],name);assertEquals(44100,ByteBuffer.wrap(data,found+12,4).order(ByteOrder.LITTLE_ENDIAN).getInt());
            }
        }
    }
}
