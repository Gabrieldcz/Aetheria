package com.aetheria.ocean;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.block.*;
import net.minecraft.entity.*;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.world.gen.GenerationStep;
import java.util.*;

/** Mares vivos: naufrágios, detalhes do fundo do mar, criaturas marinhas e o diretor que as mantém dentro de um orçamento. */
public final class OceanLife {
    public static final Block GLOW_ALGAE=block("glow_algae",new SeaPlantBlock(AbstractBlock.Settings.copy(Blocks.SEAGRASS).luminance(s->10).sounds(BlockSoundGroup.WET_GRASS)));
    public static final Block SEA_ANEMONE=block("sea_anemone",new SeaPlantBlock(AbstractBlock.Settings.copy(Blocks.SEAGRASS).luminance(s->5).sounds(BlockSoundGroup.CORAL)));
    public static final Block GIANT_CLAM=block("giant_clam",new GiantClamBlock(AbstractBlock.Settings.create().mapColor(MapColor.PURPLE).strength(1.2F).sounds(BlockSoundGroup.STONE).nonOpaque().ticksRandomly()));
    public static final Item PEARL=Registry.register(Registries.ITEM,OceanContent.id("sea_pearl"),new Item(new Item.Settings().rarity(net.minecraft.util.Rarity.UNCOMMON)));
    public static final StructurePieceType WRECK_PIECE=Registry.register(Registries.STRUCTURE_PIECE,OceanContent.id("shipwreck"),(StructurePieceType.Simple)ShipwreckPiece::new);
    public static final Map<SeaCreatureEntity.Kind,EntityType<SeaCreatureEntity>> TYPES=new EnumMap<>(SeaCreatureEntity.Kind.class);
    private static final Map<EntityType<?>,SeaCreatureEntity.Kind> KINDS=new IdentityHashMap<>();
    public static final TagKey<net.minecraft.world.biome.Biome> OCEANS=TagKey.of(RegistryKeys.BIOME,OceanContent.id("region_ocean"));
    static {
        for(var k:SeaCreatureEntity.Kind.values()){
            var type=Registry.register(Registries.ENTITY_TYPE,OceanContent.id(k.id),EntityType.Builder.<SeaCreatureEntity>create(SeaCreatureEntity::new,SpawnGroup.MISC)
                .dimensions(k.width,k.height).eyeHeight(k.height*.6F).maxTrackingRange(k==SeaCreatureEntity.Kind.WHALE?10:6).build());
            TYPES.put(k,type);KINDS.put(type,k);
        }
    }
    public static SeaCreatureEntity.Kind kind(EntityType<?> type){return KINDS.get(type);}
    private static Block block(String s,Block b){Registry.register(Registries.BLOCK,OceanContent.id(s),b);Registry.register(Registries.ITEM,OceanContent.id(s),new BlockItem(b,new Item.Settings()));return b;}
    public static void init(){
        Registry.register(Registries.STRUCTURE_TYPE,OceanContent.id("shipwreck"),ShipwreckStructure.TYPE);
        Registry.register(Registries.FEATURE,OceanContent.id("seafloor_detail"),SeafloorDetailFeature.INSTANCE);
        Registry.register(Registries.FEATURE,OceanContent.id("sea_flotsam"),new FlotsamFeature());
        for(var e:TYPES.entrySet()){
            var k=e.getKey();
            FabricDefaultAttributeRegistry.register(e.getValue(),MobEntity.createMobAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH,k.health).add(EntityAttributes.GENERIC_MOVEMENT_SPEED,.2));
            var egg=Registry.register(Registries.ITEM,OceanContent.id(k.id+"_spawn_egg"),new SpawnEggItem(e.getValue(),k.egg,k.eggSpots,new Item.Settings()));
            ItemGroupEvents.modifyEntriesEvent(ItemGroups.SPAWN_EGGS).register(entries->entries.add(egg));
        }
        // Etapa vegetal, junto com o kelp e as ervas marinhas vanilla: o detalhe cresce no fundo do mar que essas features deixaram.
        BiomeModifications.addFeature(BiomeSelectors.tag(OCEANS),GenerationStep.Feature.VEGETAL_DECORATION,RegistryKey.of(RegistryKeys.PLACED_FEATURE,OceanContent.id("seafloor_detail")));
        BiomeModifications.addFeature(BiomeSelectors.tag(OCEANS),GenerationStep.Feature.TOP_LAYER_MODIFICATION,RegistryKey.of(RegistryKeys.PLACED_FEATURE,OceanContent.id("sea_flotsam")));
        // F13: whale falls on the open floor, seagrass meadows in temperate seas, thicker kelp forests in cool ones.
        Registry.register(Registries.FEATURE,OceanContent.id("whale_fall"),WhaleFallFeature.INSTANCE);
        BiomeModifications.addFeature(BiomeSelectors.tag(net.minecraft.registry.tag.BiomeTags.IS_OCEAN),GenerationStep.Feature.VEGETAL_DECORATION,RegistryKey.of(RegistryKeys.PLACED_FEATURE,OceanContent.id("whale_fall")));
        // F13 stage 2: coral reefs in the warm seas, trenches in the deep ones. The trench is cut before the floor is dressed.
        Registry.register(Registries.FEATURE,OceanContent.id("reef"),ReefFeature.INSTANCE);
        Registry.register(Registries.FEATURE,OceanContent.id("trench"),TrenchFeature.INSTANCE);
        BiomeModifications.addFeature(BiomeSelectors.includeByKey(net.minecraft.world.biome.BiomeKeys.WARM_OCEAN,net.minecraft.world.biome.BiomeKeys.LUKEWARM_OCEAN,net.minecraft.world.biome.BiomeKeys.DEEP_LUKEWARM_OCEAN),
            GenerationStep.Feature.VEGETAL_DECORATION,RegistryKey.of(RegistryKeys.PLACED_FEATURE,OceanContent.id("reef")));
        BiomeModifications.addFeature(BiomeSelectors.tag(net.minecraft.registry.tag.BiomeTags.IS_DEEP_OCEAN),GenerationStep.Feature.LOCAL_MODIFICATIONS,RegistryKey.of(RegistryKeys.PLACED_FEATURE,OceanContent.id("trench")));
        BiomeModifications.addFeature(BiomeSelectors.includeByKey(net.minecraft.world.biome.BiomeKeys.OCEAN,net.minecraft.world.biome.BiomeKeys.LUKEWARM_OCEAN,net.minecraft.world.biome.BiomeKeys.DEEP_LUKEWARM_OCEAN),GenerationStep.Feature.VEGETAL_DECORATION,RegistryKey.of(RegistryKeys.PLACED_FEATURE,OceanContent.id("sea_meadow")));
        BiomeModifications.addFeature(BiomeSelectors.includeByKey(net.minecraft.world.biome.BiomeKeys.COLD_OCEAN,net.minecraft.world.biome.BiomeKeys.DEEP_COLD_OCEAN,net.minecraft.world.biome.BiomeKeys.OCEAN,net.minecraft.world.biome.BiomeKeys.DEEP_OCEAN),GenerationStep.Feature.VEGETAL_DECORATION,RegistryKey.of(RegistryKeys.PLACED_FEATURE,OceanContent.id("kelp_forest")));
        ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP,OceanContent.id("general"))).register(e->{e.add(GLOW_ALGAE);e.add(SEA_ANEMONE);e.add(GIANT_CLAM);e.add(PEARL);});
        SeaLifeDirector.init();
        DolphinPlay.init();
        TurtleNesting.init();
        // Atlântida escolhe o local em tempo de execução; os naufrágios ficam a ~200 blocos dela quando ela é conhecida. Buscado
        // por reflexão para que os dois pacotes continuem independentes.
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s->{if(s.getTicks()%200==3&&ShipwreckStructure.reserved==null)ShipwreckStructure.reserved=atlantis(s);});
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s->ShipwreckStructure.reserved=null);
    }
    private static java.lang.reflect.Method known;private static boolean missing;
    private static net.minecraft.util.math.BlockPos atlantis(net.minecraft.server.MinecraftServer s){
        if(missing)return null;
        try{if(known==null)known=Class.forName("com.aetheria.atlantis.AtlantisSite").getMethod("known",net.minecraft.server.MinecraftServer.class);return (net.minecraft.util.math.BlockPos)known.invoke(null,s);}
        catch(ReflectiveOperationException|LinkageError e){missing=true;return null;}
    }
    private OceanLife(){}
}
