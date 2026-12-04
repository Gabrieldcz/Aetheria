package com.aetheria.wildlife;

import com.google.gson.Gson;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.*;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.*;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Os materiais coletados têm usos de crafting explícitos, e não entradas de enchimento na meta de itens. */
public final class EcologyContent {
    public record Material(String id,String species,String recipe,String result,int result_count){}
    public static final List<Material> MATERIALS=load();
    public static final Map<String,Item> ITEMS=new LinkedHashMap<>();
    public static final Map<String,Material> BY_SPECIES=new HashMap<>();
    private static List<Material> load(){try(var stream=Objects.requireNonNull(EcologyContent.class.getResourceAsStream("/aetheria_ecology_materials.json"));var reader=new InputStreamReader(stream,StandardCharsets.UTF_8)){return List.of(new Gson().fromJson(reader,Material[].class));}catch(IOException e){throw new UncheckedIOException(e);}}
    public static Identifier id(String name){return Identifier.of("aetheria",name);}
    public static void init(){
        for(var m:MATERIALS){
            var p=Objects.requireNonNull(EcologyCatalog.profile(m.species()));
            if(!m.id().equals(p.drop())||BY_SPECIES.putIfAbsent(m.species(),m)!=null)throw new IllegalStateException("Invalid ecological reagent "+m.id());
            Item.Settings settings=new Item.Settings();if(p.fireImmune())settings.fireproof();
            register(m.id(),new Reagent(m,settings));
        }
        for(String name:List.of("ecology_wayfarer_binding","ecology_sentinel_rivet","ecology_weaver_thread"))register(name,new Item(new Item.Settings()));
        var sounds=new HashSet<String>();for(var p:EcologyCatalog.PROFILES.values())sounds.addAll(List.of(p.ambientSound(),p.hurtSound(),p.deathSound()));sounds.remove("");
        for(String name:sounds){var id=id(name);Registry.register(Registries.SOUND_EVENT,id,SoundEvent.of(id));}
        Registry.register(Registries.ITEM_GROUP,id("field_alchemy"),FabricItemGroup.builder().displayName(Text.translatable("itemGroup.aetheria.field_alchemy")).icon(()->new ItemStack(ITEMS.get(MATERIALS.getFirst().id()))).entries((ctx,e)->ITEMS.values().forEach(e::add)).build());
    }
    private static void register(String id,Item item){
        var key=id(id);if(Registries.ITEM.containsId(key)||ITEMS.putIfAbsent(id,item)!=null)throw new IllegalStateException("Duplicate ecology item "+key);Registry.register(Registries.ITEM,key,item);
    }
    public static SoundEvent sound(String name){return name==null||name.isEmpty()?null:Registries.SOUND_EVENT.get(id(name));}
    private static final class Reagent extends Item {
        private final Material material;
        Reagent(Material material,Settings settings){super(settings);this.material=material;}
        @Override public void appendTooltip(ItemStack stack,TooltipContext context,List<Text> lines,TooltipType type){
            lines.add(Text.translatable("item.aetheria."+material.id()+".desc").formatted(Formatting.GRAY));
            lines.add(Text.translatable("ecology.aetheria.reagent_use",Registries.ITEM.get(id(material.result())).getName()).formatted(Formatting.DARK_GREEN));
        }
    }
    private EcologyContent(){}
}
