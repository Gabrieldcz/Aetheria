package com.aetheria.worldcontent;
import net.minecraft.block.*;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.util.Identifier;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
public final class FantasyDecor {
    public static void init(){
        for(String name:new String[]{"runic_marble","moonstone_bricks","astral_tiles","luminous_rune","crystal_lamp"}){
            boolean lit=name.equals("luminous_rune")||name.equals("crystal_lamp");
            var id=Identifier.of("aetheria",name);
            var settings=AbstractBlock.Settings.copy(Blocks.STONE_BRICKS).luminance(s->lit?name.equals("crystal_lamp")?9:1:0);
            var block=Registry.register(Registries.BLOCK,id,new Block(settings));
            var item=Registry.register(Registries.ITEM,id,new BlockItem(block,new Item.Settings()));
            ItemGroupEvents.modifyEntriesEvent(ItemGroups.BUILDING_BLOCKS).register(e->e.add(item));
        }
    }
    private FantasyDecor(){}
}
