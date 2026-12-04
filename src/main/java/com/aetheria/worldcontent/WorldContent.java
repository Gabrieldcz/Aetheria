package com.aetheria.worldcontent;

import com.aetheria.dungeon.DungeonCoreBlock;
import com.aetheria.dungeon.DungeonCoreBlockEntity;
import com.aetheria.dungeon.RuneBlock;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.*;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.*;
import net.minecraft.recipe.Ingredient;
import net.minecraft.registry.*;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.feature.PlacedFeature;
import java.util.List;
import java.util.Map;

public final class WorldContent {
    public static final Item RAW_AETHERITE = item("raw_aetherite", new Item(new Item.Settings()));
    public static final Item AETHERITE_INGOT = item("aetherite_ingot", new Item(new Item.Settings()));
    public static final Item RAW_EMBERSTEEL = item("raw_embersteel", new Item(new Item.Settings()));
    public static final Item EMBERSTEEL_INGOT = item("embersteel_ingot", new Item(new Item.Settings().fireproof()));
    public static final Item ANCIENT_HEART = item("ancient_heart", new Item(new Item.Settings().rarity(net.minecraft.util.Rarity.RARE)));
    public static final Block AETHERITE_ORE = block("aetherite_ore", new ExperienceDroppingBlock(
            net.minecraft.util.math.intprovider.UniformIntProvider.create(2, 5), AbstractBlock.Settings.copy(Blocks.DIAMOND_ORE).luminance(s -> 3)));
    public static final Block DEEPSLATE_AETHERITE_ORE = block("deepslate_aetherite_ore", new ExperienceDroppingBlock(
            net.minecraft.util.math.intprovider.UniformIntProvider.create(2, 5), AbstractBlock.Settings.copy(Blocks.DEEPSLATE_DIAMOND_ORE).luminance(s -> 3)));
    public static final Block EMBERSTEEL_ORE = block("embersteel_ore", new ExperienceDroppingBlock(
            net.minecraft.util.math.intprovider.UniformIntProvider.create(3, 6), AbstractBlock.Settings.copy(Blocks.NETHER_GOLD_ORE).requiresTool().luminance(s -> 5)));
    public static final Block ECHO_ALTAR = block("echo_altar", new DungeonCoreBlock(AbstractBlock.Settings.copy(Blocks.REINFORCED_DEEPSLATE).luminance(s -> 8)));
    public static final Block RUNE_SUN = block("rune_sun", new RuneBlock(0, AbstractBlock.Settings.copy(Blocks.REINFORCED_DEEPSLATE).luminance(s -> 7)));
    public static final Block RUNE_MOON = block("rune_moon", new RuneBlock(1, AbstractBlock.Settings.copy(Blocks.REINFORCED_DEEPSLATE).luminance(s -> 7)));
    public static final Block RUNE_LEAF = block("rune_leaf", new RuneBlock(2, AbstractBlock.Settings.copy(Blocks.REINFORCED_DEEPSLATE).luminance(s -> 7)));
    public static final Block RUNE_STAR = block("rune_star", new RuneBlock(3, AbstractBlock.Settings.copy(Blocks.REINFORCED_DEEPSLATE).luminance(s -> 7)));
    public static final Block TRIAL_OBELISK = block("trial_obelisk", new RuneBlock(4, AbstractBlock.Settings.copy(Blocks.REINFORCED_DEEPSLATE).luminance(s -> 6)));
    public static final Block ROOT_ANCHOR = block("root_anchor", new RuneBlock(5, AbstractBlock.Settings.copy(Blocks.REINFORCED_DEEPSLATE).luminance(s -> 10)));
    public static final Block EXIT_SIGIL = block("exit_sigil", new RuneBlock(6, AbstractBlock.Settings.copy(Blocks.REINFORCED_DEEPSLATE).luminance(s -> 10)));
    public static final BlockEntityType<DungeonCoreBlockEntity> CORE_TYPE = Registry.register(Registries.BLOCK_ENTITY_TYPE,
            id("echo_altar"), BlockEntityType.Builder.create(DungeonCoreBlockEntity::new, ECHO_ALTAR).build(null));
    public static final RegistryEntry<ArmorMaterial> AETHERITE_ARMOR = armor("aetherite", false);
    public static final RegistryEntry<ArmorMaterial> EMBERSTEEL_ARMOR = armor("embersteel", true);
    public static final Item AETHERITE_SWORD = item("aetherite_sword", new SwordItem(EchoToolMaterial.AETHERITE,
            new Item.Settings().attributeModifiers(SwordItem.createAttributeModifiers(EchoToolMaterial.AETHERITE, 3, -2.4F))));
    public static final Item EMBERSTEEL_SWORD = item("embersteel_sword", new SwordItem(EchoToolMaterial.EMBERSTEEL,
            new Item.Settings().fireproof().attributeModifiers(SwordItem.createAttributeModifiers(EchoToolMaterial.EMBERSTEEL, 3, -2.5F))));
    public static final Item AETHERITE_PICKAXE = item("aetherite_pickaxe", new PickaxeItem(EchoToolMaterial.AETHERITE,
            new Item.Settings().attributeModifiers(PickaxeItem.createAttributeModifiers(EchoToolMaterial.AETHERITE, 1, -2.8F))));
    public static final Item EMBERSTEEL_PICKAXE = item("embersteel_pickaxe", new PickaxeItem(EchoToolMaterial.EMBERSTEEL,
            new Item.Settings().fireproof().attributeModifiers(PickaxeItem.createAttributeModifiers(EchoToolMaterial.EMBERSTEEL, 1, -2.8F))));
    public static final Item AETHERITE_HELMET = equipment("aetherite_helmet", AETHERITE_ARMOR, ArmorItem.Type.HELMET, false);
    public static final Item AETHERITE_CHESTPLATE = equipment("aetherite_chestplate", AETHERITE_ARMOR, ArmorItem.Type.CHESTPLATE, false);
    public static final Item AETHERITE_LEGGINGS = equipment("aetherite_leggings", AETHERITE_ARMOR, ArmorItem.Type.LEGGINGS, false);
    public static final Item AETHERITE_BOOTS = equipment("aetherite_boots", AETHERITE_ARMOR, ArmorItem.Type.BOOTS, false);
    public static final Item EMBERSTEEL_HELMET = equipment("embersteel_helmet", EMBERSTEEL_ARMOR, ArmorItem.Type.HELMET, true);
    public static final Item EMBERSTEEL_CHESTPLATE = equipment("embersteel_chestplate", EMBERSTEEL_ARMOR, ArmorItem.Type.CHESTPLATE, true);
    public static final Item EMBERSTEEL_LEGGINGS = equipment("embersteel_leggings", EMBERSTEEL_ARMOR, ArmorItem.Type.LEGGINGS, true);
    public static final Item EMBERSTEEL_BOOTS = equipment("embersteel_boots", EMBERSTEEL_ARMOR, ArmorItem.Type.BOOTS, true);
    private static RegistryEntry<ArmorMaterial> armor(String name, boolean heavy) {
        return Registry.registerReference(Registries.ARMOR_MATERIAL, id(name), new ArmorMaterial(
                Map.of(ArmorItem.Type.HELMET, 3, ArmorItem.Type.CHESTPLATE, 8, ArmorItem.Type.LEGGINGS, 6,
                        ArmorItem.Type.BOOTS, 3, ArmorItem.Type.BODY, 8), heavy ? 16 : 20,
                SoundEvents.ITEM_ARMOR_EQUIP_DIAMOND, () -> Ingredient.ofItems(heavy ? EMBERSTEEL_INGOT : AETHERITE_INGOT),
                List.of(new ArmorMaterial.Layer(id(name))), heavy ? 3.0F : 2.0F, heavy ? 0.1F : 0.0F));
    }
    private static Item equipment(String name, RegistryEntry<ArmorMaterial> material, ArmorItem.Type type, boolean fireproof) {
        Item.Settings settings = new Item.Settings().maxDamage(type.getMaxDamage(fireproof ? 38 : 34));
        if (fireproof) settings.fireproof();
        return item(name, new ArmorItem(material, type, settings));
    }
    private static Item item(String name, Item item) { return Registry.register(Registries.ITEM, id(name), item); }
    private static Block block(String name, Block block) {
        Registry.register(Registries.BLOCK, id(name), block);
        item(name, new BlockItem(block, new Item.Settings()));
        return block;
    }
    public static Identifier id(String name) { return Identifier.of("aetheria", name); }
    public static void init() {
        ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP, id("general"))).register(entries -> {
            for (Item value : List.of(RAW_AETHERITE, AETHERITE_INGOT, RAW_EMBERSTEEL, EMBERSTEEL_INGOT, ANCIENT_HEART,
                    AETHERITE_SWORD, EMBERSTEEL_SWORD, AETHERITE_PICKAXE, EMBERSTEEL_PICKAXE, AETHERITE_HELMET,
                    AETHERITE_CHESTPLATE, AETHERITE_LEGGINGS, AETHERITE_BOOTS, EMBERSTEEL_HELMET,
                    EMBERSTEEL_CHESTPLATE, EMBERSTEEL_LEGGINGS, EMBERSTEEL_BOOTS)) entries.add(value);
            for (Block value : List.of(AETHERITE_ORE, DEEPSLATE_AETHERITE_ORE, EMBERSTEEL_ORE, ECHO_ALTAR,
                    RUNE_SUN, RUNE_MOON, RUNE_LEAF, RUNE_STAR, TRIAL_OBELISK, ROOT_ANCHOR, EXIT_SIGIL)) entries.add(value);
        });
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Feature.UNDERGROUND_ORES,
                RegistryKey.of(RegistryKeys.PLACED_FEATURE, id("aetherite_ore")));
        BiomeModifications.addFeature(BiomeSelectors.foundInTheNether(), GenerationStep.Feature.UNDERGROUND_ORES,
                RegistryKey.of(RegistryKeys.PLACED_FEATURE, id("embersteel_ore")));
    }
    private WorldContent() { }
}
