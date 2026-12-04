package com.aetheria.expansion;
import net.minecraft.block.*;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.util.Identifier;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import java.util.*;

/** Materiais arquitetônicos discretos. As texturas originais são compartilhadas por lajes e escadas de verdade. */
public final class ArtisanBlocks {
    private static final Map<String,Block> BLOCKS=new LinkedHashMap<>();
    public static void init(){
        for(String material:List.of("carved_limestone","mossbound_bricks")){
            var base=add(material,new Block(AbstractBlock.Settings.copy(Blocks.STONE_BRICKS)));
            add(material+"_slab",new SlabBlock(AbstractBlock.Settings.copy(base)));
            add(material+"_stairs",new ArtisanStairs(base.getDefaultState(),AbstractBlock.Settings.copy(base)));
            add(material+"_pillar",new PillarBlock(AbstractBlock.Settings.copy(base)));
        }
        add("etched_timber",new PillarBlock(AbstractBlock.Settings.copy(Blocks.STRIPPED_OAK_LOG)));
        add("bronze_grille",new Block(AbstractBlock.Settings.copy(Blocks.COPPER_GRATE).nonOpaque()));
        add("amber_sconce",new Block(AbstractBlock.Settings.copy(Blocks.STONE_BRICKS).luminance(s->11).nonOpaque()));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.BUILDING_BLOCKS).register(e->BLOCKS.values().forEach(e::add));
    }
    private static class ArtisanStairs extends StairsBlock {ArtisanStairs(BlockState state,Settings settings){super(state,settings);}}
    private static Block add(String name,Block b){var id=Identifier.of("aetheria",name);Registry.register(Registries.BLOCK,id,b);Registry.register(Registries.ITEM,id,new BlockItem(b,new Item.Settings()));BLOCKS.put(name,b);return b;}
    private ArtisanBlocks(){}
}
