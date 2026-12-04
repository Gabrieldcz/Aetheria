package com.aetheria.worldevents;

import com.aetheria.registry.ModSounds;
import com.aetheria.util.ChampionPoses;
import com.aetheria.util.WorldEventRules;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The four elemental champions have bodies, voices and bestiary pages of their own, and the catalogue knows them only
 * as things that are woken: everything here is read from the files the game itself loads.
 */
class ChampionBodiesTest {
    private static final List<String> ELEMENTS=List.of("earth","fire","water","air");
    private static final Map<String,Float> HEALTH=Map.of("earth",260F,"fire",240F,"water",240F,"air",200F);

    private static JsonElement json(String path)throws Exception{
        try(var in=ChampionBodiesTest.class.getResourceAsStream(path)){
            assertNotNull(in,path+" is missing");return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8));
        }
    }
    private static byte[] bytes(String path)throws Exception{try(var in=ChampionBodiesTest.class.getResourceAsStream(path)){assertNotNull(in,path+" is missing");return in.readAllBytes();}}
    private static String species(String element){return WorldEventRules.CHAMPION_SPECIES.get(element);}
    private static float f(JsonArray a,int i){return a.get(i).getAsFloat();}

    @Test void eachElementHasItsOwnBodyAndNoBorrowedOne(){
        assertEquals(Set.copyOf(ELEMENTS),WorldEventRules.CHAMPION_SPECIES.keySet());
        for(int i=0;i<ELEMENTS.size();i++)assertEquals(ChampionPoses.RIGS.get(i),species(ELEMENTS.get(i)));
        // None of the species they used to grow from is a champion's body any more.
        for(String old:List.of("moss_troll","straddler","crocodile","guster"))assertFalse(WorldEventRules.CHAMPION_SPECIES.containsValue(old));
        assertEquals(4,Set.copyOf(WorldEventRules.CHAMPION_SPECIES.values()).size());
    }

    /** Walks the node tree: names, finite numbers, boxes that fit the atlas. Returns the number of boxes. */
    private static int walk(String id,JsonArray nodes,Set<String> names,int width,int height){
        int boxes=0;
        for(var element:nodes){
            JsonObject n=element.getAsJsonObject();String name=n.get("name").getAsString();
            assertTrue(name.matches("[a-z][a-z0-9_]*"),id+": bone name "+name);assertTrue(names.add(name),id+": two bones named "+name);
            for(String key:List.of("pivot","rotation")){var a=n.getAsJsonArray(key);assertEquals(3,a.size());for(int i=0;i<3;i++)assertTrue(Float.isFinite(f(a,i)),id+"/"+name);}
            for(var b:n.getAsJsonArray("boxes")){
                JsonObject box=b.getAsJsonObject();var from=box.getAsJsonArray("from");var size=box.getAsJsonArray("size");var uv=box.getAsJsonArray("uv");
                int w=(int)Math.ceil(f(size,0)),h=(int)Math.ceil(f(size,1)),d=(int)Math.ceil(f(size,2));
                for(int i=0;i<3;i++){assertTrue(Float.isFinite(f(from,i)));assertTrue(f(size,i)>0,id+"/"+name+" has an empty box");}
                // The box-UV island (2(d+w) by d+h) lies wholly inside the texture.
                assertTrue(f(uv,0)>=0&&f(uv,1)>=0&&f(uv,0)+2*(d+w)<=width&&f(uv,1)+d+h<=height,id+"/"+name+" box leaves the atlas");
                boxes++;
            }
            boxes+=walk(id,n.getAsJsonArray("children"),names,width,height);
        }
        return boxes;
    }

    @Test void everyBodyIsAnOriginalValidBoxModelWithItsTextureAndItsLight()throws Exception{
        for(String element:ELEMENTS){
            String id=species(element);
            JsonObject geo=json("/assets/aetheria/geometry/"+id+".json").getAsJsonObject();
            // The mod's own work, under the mod's own licence, built by the generator and by nothing else.
            assertEquals("MIT",geo.get("license").getAsString());assertEquals("Aetheria",geo.get("source").getAsString());
            assertEquals("tools/generate_champion_models.py",geo.get("originalModel").getAsString());
            int width=geo.get("width").getAsInt(),height=geo.get("height").getAsInt();
            var names=new HashSet<String>();int boxes=walk(id,geo.getAsJsonArray("nodes"),names,width,height);
            assertTrue(boxes>=30,id+" is made of "+boxes+" boxes only");assertTrue(names.size()>=12,id+" has "+names.size()+" bones only");
            var bounds=geo.getAsJsonArray("bounds");float top=f(bounds,1),bottom=f(bounds,4);
            assertEquals(16/(24-top),geo.get("unitHeightScale").getAsFloat(),1e-4F);
            // The two walkers and the fire stand on the ground; the storm hangs just over it.
            if(element.equals("air"))assertTrue(bottom<24&&bottom>18,id+" floats at "+bottom);else assertEquals(24,bottom,.01F,id);
            assertTrue(24-top>=44,id+" is "+(24-top)+" px tall");

            var texture=ImageIO.read(new java.io.ByteArrayInputStream(bytes("/assets/aetheria/textures/entity/fantasy/"+id+".png")));
            var glow=ImageIO.read(new java.io.ByteArrayInputStream(bytes("/assets/aetheria/textures/entity/fantasy/"+id+"_glow.png")));
            assertEquals(width,texture.getWidth());assertEquals(height,texture.getHeight());assertEquals(width,glow.getWidth());assertEquals(height,glow.getHeight());
            int painted=0,lit=0;
            for(int y=0;y<height;y++)for(int x=0;x<width;x++){
                int t=texture.getRGB(x,y)>>>24,g=glow.getRGB(x,y)>>>24;
                if(t>0)painted++;
                if(g>0){lit++;assertTrue(t>0,id+" glows where nothing is painted at "+x+","+y);}
            }
            assertTrue(painted>4000,id+" has "+painted+" painted pixels");assertTrue(lit>=60,id+" has no light of its own");
            // A body of fire is lit all over; stone and shell are lit only in their seams, eyes and barnacles.
            if(element.equals("fire"))assertTrue(lit>painted*.6,id+" is mostly dark");
            if(element.equals("earth")||element.equals("water"))assertTrue(lit<painted*.25,id+" glows like a lamp: "+lit+" of "+painted);
        }
    }

    @Test void theCatalogueKnowsThemOnlyAsThingsThatAreWoken()throws Exception{
        var rows=new HashMap<String,JsonObject>();for(var e:json("/aetheria_creatures.json").getAsJsonArray())rows.put(e.getAsJsonObject().get("id").getAsString(),e.getAsJsonObject());
        JsonObject ecology=json("/aetheria_ecology.json").getAsJsonObject();
        var profiles=new HashMap<String,JsonObject>();for(var e:ecology.getAsJsonArray("profiles"))profiles.put(e.getAsJsonObject().get("id").getAsString(),e.getAsJsonObject());
        assertEquals(rows.keySet(),profiles.keySet());
        for(String element:ELEMENTS){
            String id=species(element);JsonObject row=rows.get(id),profile=profiles.get(id);
            assertNotNull(row,id+" is not in the catalogue");assertNotNull(profile,id+" has no ecology profile");
            // Hostile and not an elite: the champion's own boss bar is the only one it has.
            assertEquals("hostile",row.get("role").getAsString());assertEquals(element.equals("air")?"fly":"ground",row.get("movement").getAsString());
            assertEquals(HEALTH.get(element),row.get("health").getAsFloat(),1e-6F);
            assertEquals("MIT",row.get("license").getAsString());assertEquals("Aetheria",row.get("source").getAsString());
            // The body, top to bottom, is drawn as tall as the creature is (the rule every catalogue species keeps).
            var bounds=json("/assets/aetheria/geometry/"+id+".json").getAsJsonObject().getAsJsonArray("bounds");
            assertEquals(row.get("height").getAsFloat(),(f(bounds,4)-f(bounds,1))*row.get("scale").getAsFloat()/16,1e-3F,id);
            assertTrue(row.get("width").getAsFloat()<=2F&&row.get("height").getAsFloat()>=2.5F,id+" is the wrong size for a champion");
            // Never in a spawn plan, and nothing to sample, feed or craft: a champion is fought, and leaves its essence.
            for(var biome:ecology.getAsJsonArray("biomes"))for(var s:biome.getAsJsonObject().getAsJsonArray("species"))
                assertNotEquals(id,s.getAsString(),id+" is in the spawn plan of "+biome.getAsJsonObject().get("id").getAsString());
            for(String key:List.of("food","drop","utility","recipe","attackClip"))assertEquals("",profile.get(key).getAsString(),id+"."+key);
            assertEquals("any",profile.get("activity").getAsString());assertFalse(profile.get("amphibious").getAsBoolean());
            assertEquals(List.of("ecology."+id+".ambient","ecology."+id+".hurt","ecology."+id+".death"),
                List.of(profile.get("ambientSound").getAsString(),profile.get("hurtSound").getAsString(),profile.get("deathSound").getAsString()));
            JsonObject loot=json("/data/aetheria/loot_table/entities/"+id+".json").getAsJsonObject();
            assertEquals("minecraft:entity",loot.get("type").getAsString());assertEquals(0,loot.getAsJsonArray("pools").size(),id+" drops through its loot table");
            assertEquals("minecraft:item/template_spawn_egg",json("/assets/aetheria/models/item/"+id+"_spawn_egg.json").getAsJsonObject().get("parent").getAsString());
        }
        for(var m:json("/aetheria_ecology_materials.json").getAsJsonArray())assertFalse(WorldEventRules.CHAMPION_SPECIES.containsValue(m.getAsJsonObject().get("species").getAsString()));
        // The fire does not burn and the storm is thin air; the tide's warden fights with its body alone.
        assertTrue(profiles.get(species("fire")).get("fireImmune").getAsBoolean());assertTrue(profiles.get(species("air")).get("translucent").getAsBoolean());
        assertEquals("air",profiles.get(species("air")).get("medium").getAsString());assertTrue(profiles.get(species("water")).get("mundane").getAsBoolean());
    }

    private static void monoVorbis(String path)throws Exception{
        byte[] data=bytes(path);assertTrue(data.length>2000,path);
        byte[] signature={1,'v','o','r','b','i','s'};int found=-1;
        outer:for(int i=0;i<Math.min(256,data.length-signature.length);i++){for(int j=0;j<signature.length;j++)if(data[i+j]!=signature[j])continue outer;found=i;break;}
        // Mono, or the game cannot place the voice in the world.
        assertTrue(found>=0,path);assertEquals(1,data[found+11],path);assertEquals(44100,ByteBuffer.wrap(data,found+12,4).order(ByteOrder.LITTLE_ENDIAN).getInt(),path);
    }

    @Test void everyChampionHasAVoiceOfItsOwn()throws Exception{
        JsonObject sounds=json("/assets/aetheria/sounds.json").getAsJsonObject();
        JsonObject pt=json("/assets/aetheria/lang/pt_br.json").getAsJsonObject(),en=json("/assets/aetheria/lang/en_us.json").getAsJsonObject();
        var files=new HashSet<String>();
        for(String element:ELEMENTS){
            String id=species(element);
            for(String call:List.of("ambient","hurt","death")){
                JsonObject event=sounds.getAsJsonObject("ecology."+id+"."+call);assertNotNull(event,id+" has no "+call+" sound");
                String subtitle=event.get("subtitle").getAsString();assertEquals("subtitles.aetheria.ecology."+id+"."+call,subtitle);
                assertTrue(pt.has(subtitle)&&en.has(subtitle),subtitle);
                assertEquals(3,event.getAsJsonArray("sounds").size());
                for(var s:event.getAsJsonArray("sounds")){
                    String name=s.getAsJsonObject().get("name").getAsString();
                    // Its own takes, shared with no other creature.
                    assertTrue(name.startsWith("aetheria:creature/champion_"+element+"_"),name);assertTrue(files.add(name),name+" is used twice");
                    monoVorbis("/assets/aetheria/sounds/"+name.substring("aetheria:".length())+".ogg");
                }
            }
            // The call it gives when it wakes and before each signature blow.
            String call="champion_"+element;assertTrue(ModSounds.NAMES.contains(call),call+" is not registered");
            assertEquals(call,ModSounds.first(call,"boss_roar"));
            JsonObject event=sounds.getAsJsonObject("sfx."+call);assertNotNull(event);
            assertTrue(pt.has(event.get("subtitle").getAsString())&&en.has(event.get("subtitle").getAsString()));
            for(int v=0;v<3;v++)monoVorbis("/assets/aetheria/sounds/sfx/"+call+"_"+v+".ogg");
        }
        // No other event of the game plays a champion's takes.
        for(var entry:sounds.entrySet())for(var s:entry.getValue().getAsJsonObject().getAsJsonArray("sounds")){
            String name=s.isJsonObject()?s.getAsJsonObject().get("name").getAsString():s.getAsString();
            if(name.contains("/champion_"))assertTrue(entry.getKey().startsWith("ecology.")&&WorldEventRules.CHAMPION_SPECIES.containsValue(entry.getKey().split("\\.")[1])||entry.getKey().startsWith("sfx.champion_"),entry.getKey()+" borrows "+name);
        }
    }

    @Test void theBestiaryHasAPageForEachInBothLanguages()throws Exception{
        for(String lang:List.of("pt_br","en_us")){
            JsonObject text=json("/assets/aetheria/lang/"+lang+".json").getAsJsonObject();
            for(String key:List.of("bestiary.aetheria.champion_origin","bestiary.aetheria.champion_loot","bestiary.aetheria.health"))assertTrue(text.has(key),lang+" lacks "+key);
            assertTrue(text.get("bestiary.aetheria.champion_origin").getAsString().length()<=50,"the heading must fit one line of the page");
            var pages=new HashSet<String>();
            for(String element:ELEMENTS){
                String id=species(element);
                // One name for the body and for the champion crowned on it.
                assertEquals(text.get("entity.aetheria.champion_"+element).getAsString(),text.get("entity.aetheria."+id).getAsString(),lang);
                assertTrue(text.get("item.aetheria."+id+"_spawn_egg").getAsString().contains(text.get("entity.aetheria."+id).getAsString()),lang);
                String page=text.get("bestiary.aetheria.champion."+id).getAsString();
                // Long enough to say how both blows are read, short enough for the four lines the page gives it.
                assertTrue(page.length()>=120&&page.length()<=196,lang+" page of "+id+" has "+page.length()+" characters");
                assertTrue(pages.add(page));
                assertTrue(text.has("item.aetheria.essence_"+element),"the page shows the essence it leaves");
            }
        }
    }
}
