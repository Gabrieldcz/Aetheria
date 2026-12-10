package com.aetheria.expansion;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.*;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.util.Identifier;
import java.util.*;

public final class RealmNature {
    public static final Map<String,Block> BLOCKS=new LinkedHashMap<>();
    public static void init(){
        Registry.register(Registries.FEATURE,Identifier.of("aetheria","realm_landmark"),new RealmLandmarkFeature());
        for(String wood:List.of("prism","moon","cinder"))Registry.register(Registries.FEATURE,Identifier.of("aetheria",wood+"_canopy"),new CanopyTreeFeature(wood,false));
        Registry.register(Registries.FEATURE,Identifier.of("aetheria","native_canopy"),new CanopyTreeFeature("native",true));
        Registry.register(Registries.FEATURE,Identifier.of("aetheria","charco_cypress"),CypressFeature.INSTANCE);
        Registry.register(Registries.FEATURE,Identifier.of("aetheria","mother_tree"),MotherTreeFeature.INSTANCE);
        Registry.register(Registries.FEATURE,Identifier.of("aetheria","ember_vent"),EmberVentFeature.INSTANCE);
        Registry.register(Registries.FEATURE,Identifier.of("aetheria","wildwood"),new WildwoodTreeFeature());
        Registry.register(Registries.FEATURE,Identifier.of("aetheria","landscape_detail"),new LandscapeDetailFeature());
        // F12: one landmark seen from afar in every HorizonGrid cell, on any overworld land. Before the trees (their
        // crowns would count as ground) and before villages, which it keeps away from by their chunk references.
        Registry.register(Registries.FEATURE,Identifier.of("aetheria","horizon_mark"),new HorizonMarkFeature());
        // F14: the desert's own shapes (dunes, oases, fossils, cactus groves) in the vanilla desert and the Dunas de Ossos.
        for(var k:DesertFeature.Kind.values())Registry.register(Registries.FEATURE,Identifier.of("aetheria","desert_"+k.name().toLowerCase(java.util.Locale.ROOT)),new DesertFeature(k));
        var dunes=net.minecraft.registry.tag.TagKey.of(RegistryKeys.BIOME,Identifier.of("aetheria","land/dune_land"));
        // Dunes go down before the plants, so cacti and bushes grow on them.
        net.fabricmc.fabric.api.biome.v1.BiomeModifications.addFeature(c->c.hasTag(dunes),net.minecraft.world.gen.GenerationStep.Feature.LOCAL_MODIFICATIONS,RegistryKey.of(RegistryKeys.PLACED_FEATURE,Identifier.of("aetheria","desert_dune")));
        for(String f:java.util.List.of("desert_oasis","desert_fossil","desert_cacti"))
            net.fabricmc.fabric.api.biome.v1.BiomeModifications.addFeature(c->c.hasTag(dunes),net.minecraft.world.gen.GenerationStep.Feature.VEGETAL_DECORATION,RegistryKey.of(RegistryKeys.PLACED_FEATURE,Identifier.of("aetheria",f)));
        // The Dunas de Ossos live up to their name: bones far more often.
        net.fabricmc.fabric.api.biome.v1.BiomeModifications.addFeature(c->c.getBiomeKey().getValue().equals(Identifier.of("aetheria","dunas_de_ossos")),net.minecraft.world.gen.GenerationStep.Feature.VEGETAL_DECORATION,RegistryKey.of(RegistryKeys.PLACED_FEATURE,Identifier.of("aetheria","desert_bone_field")));
        net.fabricmc.fabric.api.biome.v1.BiomeModifications.addFeature(net.fabricmc.fabric.api.biome.v1.BiomeSelectors.foundInOverworld(),net.minecraft.world.gen.GenerationStep.Feature.LOCAL_MODIFICATIONS,RegistryKey.of(RegistryKeys.PLACED_FEATURE,Identifier.of("aetheria","horizon_mark")));
        for(String wood:List.of("prism","moon","cinder")){
            add(wood+"_log",new PillarBlock(AbstractBlock.Settings.copy(Blocks.OAK_LOG)));
            add(wood+"_planks",new Block(AbstractBlock.Settings.copy(Blocks.OAK_PLANKS)));
            add(wood+"_leaves",new LeavesBlock(AbstractBlock.Settings.copy(Blocks.AZALEA_LEAVES).luminance(s->wood.equals("prism")?2:wood.equals("moon")?3:0)));
            var feature=RegistryKey.<net.minecraft.world.gen.feature.ConfiguredFeature<?,?>>of(RegistryKeys.CONFIGURED_FEATURE,Identifier.of("aetheria",wood+"_tree"));
            add(wood+"_sapling",new SaplingBlock(new SaplingGenerator("aetheria:"+wood,Optional.empty(),Optional.of(feature),Optional.empty()),AbstractBlock.Settings.copy(Blocks.OAK_SAPLING)));
        }
        RealmWoodwork.init();
        ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP,Identifier.of("aetheria","general"))).register(e->BLOCKS.values().stream().map(Block::asItem).filter(i->i!=Items.AIR).distinct().forEach(e::add));
    }
    static Block add(String id,Block b){var key=Identifier.of("aetheria",id);Registry.register(Registries.BLOCK,key,b);Registry.register(Registries.ITEM,key,new BlockItem(b,new Item.Settings()));BLOCKS.put(id,b);return b;}
    private RealmNature(){}
}
