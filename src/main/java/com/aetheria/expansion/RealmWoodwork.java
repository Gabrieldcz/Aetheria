package com.aetheria.expansion;
import net.minecraft.block.*;
import net.fabricmc.fabric.api.registry.*;
import net.fabricmc.fabric.api.object.builder.v1.block.type.BlockSetTypeBuilder;
import net.fabricmc.fabric.api.object.builder.v1.block.type.WoodTypeBuilder;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.util.Identifier;
public final class RealmWoodwork {
    public static final java.util.Map<String,WoodType> WOOD_TYPES=new java.util.LinkedHashMap<>();
    static final class Stairs extends StairsBlock {Stairs(BlockState base){super(base,AbstractBlock.Settings.copy(Blocks.OAK_STAIRS));}}
    static final class Door extends DoorBlock {Door(BlockSetType set){super(set,AbstractBlock.Settings.copy(Blocks.OAK_DOOR));}}
    static final class Trapdoor extends TrapdoorBlock {Trapdoor(BlockSetType set){super(set,AbstractBlock.Settings.copy(Blocks.OAK_TRAPDOOR));}}
    static final class Button extends ButtonBlock {Button(BlockSetType set){super(set,30,AbstractBlock.Settings.copy(Blocks.OAK_BUTTON));}}
    static final class Plate extends PressurePlateBlock {Plate(BlockSetType set){super(set,AbstractBlock.Settings.copy(Blocks.OAK_PRESSURE_PLATE));}}
    private static Block signBlock(String id,Block block){Registry.register(Registries.BLOCK,Identifier.of("aetheria",id),block);RealmNature.BLOCKS.put(id,block);return block;}
    public static void init(){for(String w:java.util.List.of("prism","moon","cinder")){
        var id=Identifier.of("aetheria",w);
        var set=BlockSetTypeBuilder.copyOf(BlockSetType.OAK).register(id);
        var woodType=WoodTypeBuilder.copyOf(WoodType.OAK).register(id,set);WOOD_TYPES.put(w,woodType);
        var log=RealmNature.BLOCKS.get(w+"_log");var planks=RealmNature.BLOCKS.get(w+"_planks");
        var stripped=RealmNature.add(w+"_stripped_log",new PillarBlock(AbstractBlock.Settings.copy(Blocks.STRIPPED_OAK_LOG)));
        var bark=RealmNature.add(w+"_wood",new PillarBlock(AbstractBlock.Settings.copy(Blocks.OAK_WOOD)));
        var smooth=RealmNature.add(w+"_stripped_wood",new PillarBlock(AbstractBlock.Settings.copy(Blocks.STRIPPED_OAK_WOOD)));
        RealmNature.add(w+"_stairs",new Stairs(planks.getDefaultState()));RealmNature.add(w+"_slab",new SlabBlock(AbstractBlock.Settings.copy(Blocks.OAK_SLAB)));
        RealmNature.add(w+"_fence",new FenceBlock(AbstractBlock.Settings.copy(Blocks.OAK_FENCE)));RealmNature.add(w+"_fence_gate",new FenceGateBlock(woodType,AbstractBlock.Settings.copy(Blocks.OAK_FENCE_GATE)));
        RealmNature.add(w+"_door",new Door(set));RealmNature.add(w+"_trapdoor",new Trapdoor(set));
        RealmNature.add(w+"_button",new Button(set));RealmNature.add(w+"_pressure_plate",new Plate(set));
        var standing=signBlock(w+"_sign",new SignBlock(woodType,AbstractBlock.Settings.copy(Blocks.OAK_SIGN)));
        var wall=signBlock(w+"_wall_sign",new WallSignBlock(woodType,AbstractBlock.Settings.copy(Blocks.OAK_WALL_SIGN).dropsLike(standing)));
        var hanging=signBlock(w+"_hanging_sign",new HangingSignBlock(woodType,AbstractBlock.Settings.copy(Blocks.OAK_HANGING_SIGN)));
        var wallHanging=signBlock(w+"_wall_hanging_sign",new WallHangingSignBlock(woodType,AbstractBlock.Settings.copy(Blocks.OAK_WALL_HANGING_SIGN).dropsLike(hanging)));
        Registry.register(Registries.ITEM,Identifier.of("aetheria",w+"_sign"),new SignItem(new Item.Settings().maxCount(16),standing,wall));
        Registry.register(Registries.ITEM,Identifier.of("aetheria",w+"_hanging_sign"),new HangingSignItem(hanging,wallHanging,new Item.Settings().maxCount(16)));
        BlockEntityType.SIGN.addSupportedBlock(standing);BlockEntityType.SIGN.addSupportedBlock(wall);
        BlockEntityType.HANGING_SIGN.addSupportedBlock(hanging);BlockEntityType.HANGING_SIGN.addSupportedBlock(wallHanging);
        StrippableBlockRegistry.register(log,stripped);StrippableBlockRegistry.register(bark,smooth);
        for(var b:java.util.List.of(log,planks,stripped,bark,smooth,RealmNature.BLOCKS.get(w+"_stairs"),RealmNature.BLOCKS.get(w+"_slab"),RealmNature.BLOCKS.get(w+"_fence"),RealmNature.BLOCKS.get(w+"_fence_gate")))FlammableBlockRegistry.getDefaultInstance().add(b,5,20);
    }}
    private RealmWoodwork(){}
}
