package com.aetheria.gear;

import com.aetheria.util.ElementalGearRules;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Os arquivos de dados do equipamento elemental estão inteiros e têm o formato dos arquivos do próprio mod que se sabe carregarem.
 *
 * <p>Esta é uma checagem de estrutura, não uma decodificação com o codec do jogo: os testes unitários rodam sem o
 * transformador de classes do jogo, então os registros não podem ser iniciados aqui. O que ela evita é o deslize que mais custa, uma
 * inscrição malformada (que impede um mundo de carregar): toda inscrição precisa trazer exatamente os campos que as
 * já distribuídas trazem, e só usar os tipos de efeito e condição listados abaixo, cada um deles já usado por um arquivo do
 * jogo ou do mod. A prova de verdade continua sendo subir um servidor.</p>
 */
class ElementalDataResourceTest {
    private static final List<String> ELEMENTAL=List.of("tectonic_edge","ember_brand","undertow","zephyr_stride");
    private static final List<String> ITEMS=List.of("essence_earth","essence_fire","essence_water","essence_air","living_earth_ring","eternal_flame_ring","deep_tide_ring","gale_ring",
        "convergence_mask","tectonic_hammer","ember_catalyst","tide_trident","zephyr_blade");

    private static JsonObject json(String path)throws Exception{
        try(var in=ElementalDataResourceTest.class.getResourceAsStream(path)){
            assertNotNull(in,path+" is missing");
            return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
    private static void linear(JsonObject value,String where){
        assertEquals("minecraft:linear",value.get("type").getAsString(),where);
        assertTrue(value.get("base").getAsDouble()>0&&value.get("per_level_above_first").getAsDouble()>=0,where);
    }
    @Test void theElementalInscriptionsAreShapedLikeTheOnesThatAlreadyLoad()throws Exception{
        var shipped=json("/data/aetheria/enchantment/surefoot.json");
        assertEquals(Set.copyOf(ElementalGearRules.ENCHANT_ELEMENT.keySet()),Set.copyOf(ELEMENTAL));
        for(String id:ELEMENTAL){
            var e=json("/data/aetheria/enchantment/"+id+".json");
            assertEquals(shipped.keySet(),e.keySet(),id+" must carry exactly the fields of a shipped inscription");
            assertEquals("enchantment.aetheria."+id,e.getAsJsonObject("description").get("translate").getAsString());
            assertEquals(2,e.get("max_level").getAsInt(),id);assertTrue(e.get("weight").getAsInt()>=1&&e.get("anvil_cost").getAsInt()>=1,id);
            assertTrue(e.get("supported_items").getAsString().startsWith("#minecraft:enchantable/"),id);assertTrue(e.get("primary_items").getAsString().startsWith("#minecraft:enchantable/"),id);
            String slot=e.getAsJsonArray("slots").get(0).getAsString();assertTrue(slot.equals("mainhand")||slot.equals("feet"),id);
            for(String cost:List.of("min_cost","max_cost")){assertTrue(e.getAsJsonObject(cost).get("base").getAsInt()>0,id);assertTrue(e.getAsJsonObject(cost).has("per_level_above_first"),id);}
            var effects=e.getAsJsonObject("effects");assertFalse(effects.keySet().isEmpty(),id+" has no effect at all");
            for(String component:effects.keySet()){
                assertTrue(Set.of("minecraft:damage","minecraft:post_attack","minecraft:attributes").contains(component),id+" uses "+component);
                for(var entry:effects.getAsJsonArray(component)){
                    var o=entry.getAsJsonObject();String where=id+"/"+component;
                    switch(component){
                        case "minecraft:damage" -> {
                            assertEquals(Set.of("effect","requirements"),o.keySet(),where);
                            assertEquals("minecraft:add",o.getAsJsonObject("effect").get("type").getAsString(),where);linear(o.getAsJsonObject("effect").getAsJsonObject("value"),where);
                            var need=o.getAsJsonObject("requirements");
                            // A condição de smite e afins: um predicado sobre quem está sendo atingido.
                            assertEquals("minecraft:entity_properties",need.get("condition").getAsString(),where);assertEquals("this",need.get("entity").getAsString(),where);
                            var predicate=need.getAsJsonObject("predicate");assertEquals(1,predicate.size(),where);
                            if(predicate.has("flags")){var flags=predicate.getAsJsonObject("flags");assertEquals(1,flags.size(),where);
                                String flag=flags.keySet().iterator().next();assertTrue(Set.of("is_on_ground","is_on_fire").contains(flag),where+" flag "+flag);assertTrue(flags.get(flag).getAsBoolean(),where);}
                            else assertEquals("#minecraft:water",predicate.getAsJsonObject("location").getAsJsonObject("fluid").get("fluids").getAsString(),where);
                        }
                        case "minecraft:post_attack" -> {
                            // Campo por campo o rime_edge do próprio mod, com outro efeito e outra chance.
                            var model=json("/data/aetheria/enchantment/rime_edge.json").getAsJsonObject("effects").getAsJsonArray("minecraft:post_attack").get(0).getAsJsonObject();
                            assertEquals(model.keySet(),o.keySet(),where);assertEquals(model.getAsJsonObject("effect").keySet(),o.getAsJsonObject("effect").keySet(),where);
                            assertEquals("attacker",o.get("enchanted").getAsString(),where);assertEquals("victim",o.get("affected").getAsString(),where);
                            assertEquals("minecraft:weakness",o.getAsJsonObject("effect").getAsJsonArray("to_apply").get(0).getAsString(),where);
                            linear(o.getAsJsonObject("effect").getAsJsonObject("min_duration"),where);linear(o.getAsJsonObject("effect").getAsJsonObject("max_duration"),where);
                            assertEquals(model.getAsJsonObject("requirements").get("condition"),o.getAsJsonObject("requirements").get("condition"),where);
                            double chance=o.getAsJsonObject("requirements").getAsJsonArray("terms").get(0).getAsJsonObject().get("chance").getAsDouble();assertTrue(chance>0&&chance<=1,where);
                        }
                        default -> {
                            var model=shipped.getAsJsonObject("effects").getAsJsonArray("minecraft:attributes").get(0).getAsJsonObject();
                            assertEquals(model.keySet(),o.keySet(),where);
                            assertTrue(o.get("id").getAsString().startsWith("aetheria:enchantment."+id),where);
                            assertTrue(Set.of("minecraft:generic.movement_speed","minecraft:generic.safe_fall_distance").contains(o.get("attribute").getAsString()),where);
                            assertTrue(Set.of("add_value","add_multiplied_base").contains(o.get("operation").getAsString()),where);linear(o.getAsJsonObject("amount"),where);
                        }
                    }
                }
            }
        }
        // Dois modificadores de atributo da mesma inscrição nunca compartilham um id (o segundo substituiria o primeiro em silêncio).
        var stride=json("/data/aetheria/enchantment/zephyr_stride.json").getAsJsonObject("effects").getAsJsonArray("minecraft:attributes");
        assertEquals(2,stride.size());assertNotEquals(stride.get(0).getAsJsonObject().get("id"),stride.get(1).getAsJsonObject().get("id"));
        // As quatro inscrições são oferecidas onde estão as outras inscrições do mod, e todo nome nessas listas tem um arquivo.
        for(String tag:List.of("/data/aetheria/tags/enchantment/regional_inscriptions.json","/data/minecraft/tags/enchantment/in_enchanting_table.json","/data/minecraft/tags/enchantment/tradeable.json",
            "/data/minecraft/tags/enchantment/non_treasure.json","/data/minecraft/tags/enchantment/on_random_loot.json")){
            var values=json(tag).getAsJsonArray("values");var text=values.toString();
            for(String id:ELEMENTAL)assertTrue(text.contains("\"aetheria:"+id+"\""),tag+" lacks "+id);
            for(var value:values)if(value.getAsString().startsWith("aetheria:"))json("/data/aetheria/enchantment/"+value.getAsString().substring(9)+".json");
        }
    }
    @Test void everyRecipeModelAndTextureOfTheElementalGearExists()throws Exception{
        for(String item:ITEMS.subList(4,ITEMS.size())){
            var recipe=json("/data/aetheria/recipe/"+item+".json");
            assertEquals("minecraft:crafting_shaped",recipe.get("type").getAsString(),item);
            assertEquals("aetheria:"+item,recipe.getAsJsonObject("result").get("id").getAsString(),item);
            var pattern=recipe.getAsJsonArray("pattern");var key=recipe.getAsJsonObject("key");
            assertEquals(3,pattern.size(),item);
            var used=new java.util.HashSet<String>();
            for(var row:pattern){
                assertEquals(3,row.getAsString().length(),item);
                for(char c:row.getAsString().toCharArray())if(c!=' '){assertTrue(key.has(String.valueOf(c)),item+" uses '"+c+"' without a key");used.add(String.valueOf(c));}
            }
            assertEquals(used,key.keySet(),item+" declares a key its pattern never uses");
            boolean essence=false;
            for(var entry:key.entrySet()){
                String id=entry.getValue().getAsJsonObject().get("item").getAsString();
                if(id.startsWith("aetheria:essence_"))essence=true;
                // Um ingrediente do mod precisa ser uma das quatro essências (todo o resto é vanilla).
                if(id.startsWith("aetheria:"))assertTrue(ITEMS.subList(0,4).contains(id.substring(9)),item+" asks for "+id);
            }
            assertTrue(essence,item+" is not forged from an essence");
        }
        for(String item:ITEMS){
            var model=json("/assets/aetheria/models/item/"+item+".json");
            assertEquals("aetheria:item/"+item,model.getAsJsonObject("textures").get("layer0").getAsString());
            boolean weapon=List.of("tectonic_hammer","ember_catalyst","tide_trident","zephyr_blade").contains(item);
            assertEquals(weapon?"minecraft:item/handheld":"minecraft:item/generated",model.get("parent").getAsString(),item);
            try(var in=ElementalDataResourceTest.class.getResourceAsStream("/assets/aetheria/textures/item/"+item+".png")){assertNotNull(in,item+" has no texture");}
        }
        try(var in=ElementalDataResourceTest.class.getResourceAsStream("/assets/aetheria/textures/entity/mask/convergence.png")){assertNotNull(in,"the worn Mask of Convergence has no texture");}
        // Os anéis e a máscara levam o nome do poder do acessório, nunca "ring_*" ou "mask_*" (esses são os que as lojas vendem).
        for(var power:ElementalGearRules.RING_ELEMENT.keySet())assertTrue(ITEMS.contains(power+"_ring"),power);
        assertTrue(ITEMS.contains(ElementalGearRules.MASK+"_mask"));
        for(String item:ITEMS)assertFalse(item.startsWith("ring_")||item.startsWith("mask_"),item);
        // As três armas com lâmina são espadas para o jogo, então afiação e as três inscrições de arma servem nelas.
        var swords=json("/data/minecraft/tags/item/swords.json").getAsJsonArray("values").toString();
        for(String weapon:List.of("tectonic_hammer","tide_trident","zephyr_blade"))assertTrue(swords.contains("\"aetheria:"+weapon+"\""),weapon);
    }
    /** Os dois idiomas como o jogo vai tê-los: os arquivos de lang mais, até ser mesclada neles, a lista pendente desta fase. */
    private static java.util.Map<String,String[]> translations()throws Exception{
        var out=new java.util.HashMap<String,String[]>();
        var pt=json("/assets/aetheria/lang/pt_br.json");var en=json("/assets/aetheria/lang/en_us.json");
        for(var key:pt.keySet())out.put(key,new String[]{pt.get(key).getAsString(),en.has(key)?en.get(key).getAsString():""});
        var pending=java.nio.file.Path.of("tools","lang","madrugada-07-gear-events.json");
        if(java.nio.file.Files.exists(pending)){
            var more=JsonParser.parseString(java.nio.file.Files.readString(pending,StandardCharsets.UTF_8)).getAsJsonObject();
            for(var key:more.keySet()){var pair=more.getAsJsonArray(key);assertEquals(2,pair.size(),key);out.putIfAbsent(key,new String[]{pair.get(0).getAsString(),pair.get(1).getAsString()});}
        }
        return out;
    }
    @Test void everyTextThePlayerSeesHasBothLanguages()throws Exception{
        var keys=new java.util.ArrayList<String>();
        for(String item:ITEMS)keys.add("item.aetheria."+item);
        for(String element:ElementalGearRules.ELEMENTS){keys.add("item.aetheria.essence_"+element+".desc");keys.add("gear.aetheria.element."+element);keys.add("entity.aetheria.champion_"+element);}
        for(String weapon:List.of("tectonic_hammer","ember_catalyst","tide_trident","zephyr_blade")){keys.add("item.aetheria."+weapon+".passive");keys.add("item.aetheria."+weapon+".active");}
        for(String power:ElementalGearRules.RING_ELEMENT.keySet())keys.add("accessory.aetheria.ring."+power);
        keys.add("accessory.aetheria.mask."+ElementalGearRules.MASK);
        for(String id:ELEMENTAL){keys.add("enchantment.aetheria."+id);keys.add("enchantment.aetheria."+id+".desc");}
        keys.addAll(List.of("item.aetheria.essence.source","gear.aetheria.elemental.cost","gear.aetheria.elemental.attuned","message.aetheria.gear.no_vigor","message.aetheria.gear.no_mana",
            "ui.aetheria.enchantment_page","entity.aetheria.orun_caravaneer","event.aetheria.champion.wakes","event.aetheria.champion.falls","event.aetheria.where",
            "event.aetheria.rift.wave","event.aetheria.rift.bar","event.aetheria.rift.won","event.aetheria.rift.faded","event.aetheria.caravan.bar","event.aetheria.caravan.won","event.aetheria.caravan.lost",
            "event.aetheria.command.started","event.aetheria.command.stopped","event.aetheria.command.status","event.aetheria.command.unknown","event.aetheria.command.rule_off","event.aetheria.command.no_room",
            "gamerule.aetheriaWorldEvents","gamerule.aetheriaWorldEvents.description","direction.aetheria.north","direction.aetheria.south","direction.aetheria.east","direction.aetheria.west",
            "hud.aetheria.mana","hud.aetheria.vigor"));
        for(var kind:com.aetheria.util.WorldEventRules.Kind.values()){
            for(String part:List.of("warning","active","begins"))keys.add("event.aetheria."+kind.id+"."+part);
            if(kind.storm()){keys.add("event.aetheria."+kind.id+".breaks");keys.add("event.aetheria."+kind.id+".over");}
        }
        var have=translations();
        for(String key:keys){
            var pair=have.get(key);assertNotNull(pair,"no translation for "+key);
            assertFalse(pair[0].isBlank(),key+" has no pt-BR text");assertFalse(pair[1].isBlank(),key+" has no en-US text");
        }
        // O que um texto promete é o que as regras dão: os números são escritos uma vez nas regras e repetidos nos dois idiomas.
        assertTrue(have.get("accessory.aetheria.ring.gale")[0].contains("+"+Math.round(ElementalGearRules.RING*100)+"%"));assertTrue(have.get("accessory.aetheria.ring.gale")[1].contains("+"+Math.round(ElementalGearRules.RING*100)+"%"));
        assertTrue(have.get("accessory.aetheria.mask.convergence")[0].contains("+"+Math.round(ElementalGearRules.MASK_ALL*100)+"%"));assertTrue(have.get("accessory.aetheria.mask.convergence")[0].contains("+"+Math.round(ElementalGearRules.MASK_PER_RING*100)+"%"));
        for(String storm:List.of("storm_fire","storm_water","storm_air","storm_earth"))for(int lang=0;lang<2;lang++)
            assertTrue(have.get("event.aetheria."+storm+".active")[lang].contains("+"+Math.round((com.aetheria.util.WorldEventRules.STORM_POWER-1)*100)+"%"),storm);
        assertTrue(have.get("event.aetheria.storm_water.active")[0].contains("+"+Math.round((com.aetheria.util.WorldEventRules.KIN_POWER-1)*100)+"%"));
    }
}
