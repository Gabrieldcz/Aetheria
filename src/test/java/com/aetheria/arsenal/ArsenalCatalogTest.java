package com.aetheria.arsenal;

import com.google.gson.*;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.imageio.ImageIO;
import static org.junit.jupiter.api.Assertions.*;

/** Valida o conteúdo realmente entregue, não um segundo catálogo escrito à mão. */
final class ArsenalCatalogTest {
    private static final Path RES=Path.of("src/main/resources");
    private static List<Arsenal.Spec> specs()throws Exception {try(var r=Files.newBufferedReader(RES.resolve("aetheria_arsenal.json"),StandardCharsets.UTF_8)){return List.of(new Gson().fromJson(r,Arsenal.Spec[].class));}}
    @Test void fiftyUsefulItemsHaveCompleteDiscoveryAndAffordableBoundedPowers()throws Exception {
        var values=specs();assertTrue(values.size()>=50);var names=new HashSet<String>();
        for(var s:values){
            assertTrue(names.add(s.id()),s.id());assertTrue(Set.of("armor","sword","staff","bow","relic","consumable").contains(s.kind()));
            assertFalse(s.ingredients().isEmpty(),s.id());assertTrue(s.ingredients().size()<=9,s.id());
            assertTrue(Files.exists(RES.resolve("data/aetheria/recipe/"+s.id()+".json")),s.id());
            assertTrue(Files.exists(RES.resolve("data/aetheria/advancement/recipes/arsenal/"+s.id()+".json")),s.id());
            if(Set.of("sword","staff","bow").contains(s.kind())){assertTrue(s.cost()>0&&s.cost()<=30,s.id());assertTrue(s.cooldown()>=60,s.id());}
        }
    }
    @Test void RecipeMaterialsMatchJournalAndDoNotCollide()throws Exception {
        var normalized=new HashSet<String>();
        for(var s:specs()){
            var recipe=JsonParser.parseString(Files.readString(RES.resolve("data/aetheria/recipe/"+s.id()+".json"))).getAsJsonObject();
            var materials=new TreeMap<String,Integer>();
            if(recipe.has("pattern"))for(var row:recipe.getAsJsonArray("pattern"))for(char c:row.getAsString().toCharArray()){if(c!=' ')materials.merge(recipe.getAsJsonObject("key").getAsJsonObject(String.valueOf(c)).get("item").getAsString(),1,Integer::sum);}
            else for(var ingredient:recipe.getAsJsonArray("ingredients"))materials.merge(ingredient.getAsJsonObject().get("item").getAsString(),1,Integer::sum);
            var journal=new TreeMap<String,Integer>();s.ingredients().forEach(id->journal.merge(id,1,Integer::sum));assertEquals(materials,journal,s.id());
            String shape=recipe.has("pattern")?recipe.getAsJsonArray("pattern").toString():"";
            assertTrue(normalized.add(recipe.get("type").getAsString()+materials+shape),"Conflicting recipe: "+s.id());
        }
    }
    @Test void AllIconsAndWornLayersHaveCorrectDimensionsAndBinaryTransparency()throws Exception {
        for(var s:specs()){
            var image=ImageIO.read(RES.resolve("assets/aetheria/textures/item/"+s.id()+".png").toFile());assertNotNull(image,s.id());assertEquals(16,image.getWidth());assertEquals(16,image.getHeight());
            int opaque=0;for(int y=0;y<16;y++)for(int x=0;x<16;x++){int alpha=image.getRGB(x,y)>>>24;assertTrue(alpha==0||alpha==255,s.id());if(alpha==255)opaque++;}assertTrue(opaque>12&&opaque<245,s.id());
        }
        for(String family:List.of("wayfarer","sentinel","weaver"))for(int layer=1;layer<=2;layer++){var image=ImageIO.read(RES.resolve("assets/aetheria/textures/models/armor/"+family+"_layer_"+layer+".png").toFile());assertEquals(64,image.getWidth());assertEquals(32,image.getHeight());}
    }
    @Test void ChargedBowsHaveDifferentVisibleDrawFrames()throws Exception {
        for(var s:specs())if(s.kind().equals("bow")){
            var frames=new HashSet<String>();
            for(int i=0;i<3;i++){var bytes=Files.readAllBytes(RES.resolve("assets/aetheria/textures/item/"+s.id()+"_pulling_"+i+".png"));frames.add(Base64.getEncoder().encodeToString(bytes));}
            assertEquals(3,frames.size(),s.id()+" has frozen bow stages");
        }
    }
}
