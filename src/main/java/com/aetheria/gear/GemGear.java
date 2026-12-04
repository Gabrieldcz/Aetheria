package com.aetheria.gear;

import com.aetheria.Aetheria;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.ExperienceDroppingBlock;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.*;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.recipe.Ingredient;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.intprovider.UniformIntProvider;
import net.minecraft.world.World;
import net.minecraft.world.gen.GenerationStep;
import java.util.*;

/**
 * Equipamento de gemas e minérios: sete materiais (cobre, ametista, esmeralda, topázio, safira, rubi, obsidiana), cada um com
 * armadura completa, espada, picareta, machado, pá e arco. Rubi, safira e topázio são gemas novas mineradas dos próprios minérios.
 * Uma armadura completa de um só material concede o bônus de conjunto dele (veja {@link Bonuses}).
 */
public final class GemGear {
    /** Nível da ferramenta, valores de armadura e força do arco de um material. */
    public enum Gem implements ToolMaterial {
        //       id          durab.     vel.  dano enc.  incorreto     tag                        arm.   c p p b  resis kb   durArm.   danoArc reparo
        COPPER  ("copper",     300, 5.5F,1.5F, 14, BlockTags.INCORRECT_FOR_IRON_TOOL,      new int[]{2,5,4,1}, 0F,  0F,   13, 1.05, "minecraft:copper_ingot"),
        AMETHYST("amethyst",   480, 6.5F,2.0F, 22, BlockTags.INCORRECT_FOR_IRON_TOOL,      new int[]{2,6,5,2}, 0F,  0F,   17, 1.10, "minecraft:amethyst_shard"),
        EMERALD ("emerald",   1250, 8.0F,3.0F, 18, BlockTags.INCORRECT_FOR_DIAMOND_TOOL,   new int[]{3,7,6,3}, 1.5F,0F,   28, 1.20, "minecraft:emerald"),
        TOPAZ   ("topaz",     1100, 9.5F,2.5F, 16, BlockTags.INCORRECT_FOR_DIAMOND_TOOL,   new int[]{3,7,5,3}, 1F,  0F,   26, 1.20, "aetheria:topaz"),
        SAPPHIRE("sapphire",  1500, 8.0F,3.0F, 15, BlockTags.INCORRECT_FOR_DIAMOND_TOOL,   new int[]{3,8,6,3}, 2F,  0F,   32, 1.25, "aetheria:sapphire"),
        RUBY    ("ruby",      1400, 8.5F,3.5F, 15, BlockTags.INCORRECT_FOR_DIAMOND_TOOL,   new int[]{3,8,6,3}, 2F,  0F,   31, 1.30, "aetheria:ruby"),
        OBSIDIAN("obsidian",  2400, 7.0F,4.0F, 10, BlockTags.INCORRECT_FOR_NETHERITE_TOOL, new int[]{3,8,6,3}, 3F,  .15F, 40, 1.35, "minecraft:obsidian");

        public final String id;final int durability,enchantability,armorDurability;final float speed,damage,toughness,knockback;
        final TagKey<Block> incorrect;final int[] armor;public final double bowDamage;final String repair;
        RegistryEntry<ArmorMaterial> armorMaterial;
        Gem(String id,int durability,float speed,float damage,int enchantability,TagKey<Block> incorrect,int[] armor,float toughness,float knockback,int armorDurability,double bowDamage,String repair){
            this.id=id;this.durability=durability;this.speed=speed;this.damage=damage;this.enchantability=enchantability;this.incorrect=incorrect;
            this.armor=armor;this.toughness=toughness;this.knockback=knockback;this.armorDurability=armorDurability;this.bowDamage=bowDamage;this.repair=repair;
        }
        @Override public int getDurability(){return durability;}
        @Override public float getMiningSpeedMultiplier(){return speed;}
        @Override public float getAttackDamage(){return damage;}
        @Override public TagKey<Block> getInverseTag(){return incorrect;}
        @Override public int getEnchantability(){return enchantability;}
        @Override public Ingredient getRepairIngredient(){return Ingredient.ofItems(Registries.ITEM.get(Identifier.of(repair)));}
        public static Gem of(String id){for(var g:values())if(g.id.equals(id))return g;return null;}
    }

    public static final Item RUBY=item("ruby",new Item(new Item.Settings()));
    public static final Item SAPPHIRE=item("sapphire",new Item(new Item.Settings()));
    public static final Item TOPAZ=item("topaz",new Item(new Item.Settings()));
    public static final List<Block> BLOCKS=new ArrayList<>();
    static{
        for(String gem:new String[]{"ruby","sapphire","topaz"}){
            block(gem+"_ore",new ExperienceDroppingBlock(UniformIntProvider.create(3,7),AbstractBlock.Settings.copy(Blocks.DIAMOND_ORE)));
            block("deepslate_"+gem+"_ore",new ExperienceDroppingBlock(UniformIntProvider.create(3,7),AbstractBlock.Settings.copy(Blocks.DEEPSLATE_DIAMOND_ORE)));
            block(gem+"_block",new Block(AbstractBlock.Settings.copy(Blocks.DIAMOND_BLOCK)));
        }
    }
    /** Todas as peças de todos os materiais, na ordem da aba do criativo. */
    public static final Map<String,Item> GEAR=new LinkedHashMap<>();
    public static final String[] PIECES={"helmet","chestplate","leggings","boots","sword","pickaxe","axe","shovel","bow"};
    private static final Map<Item,Gem> MATERIAL=new IdentityHashMap<>();

    public static void init(){
        for(var g:Gem.values()){
            g.armorMaterial=Registry.registerReference(Registries.ARMOR_MATERIAL,Identifier.of(Aetheria.MOD_ID,g.id),new ArmorMaterial(
                Map.of(ArmorItem.Type.HELMET,g.armor[0],ArmorItem.Type.CHESTPLATE,g.armor[1],ArmorItem.Type.LEGGINGS,g.armor[2],ArmorItem.Type.BOOTS,g.armor[3],ArmorItem.Type.BODY,g.armor[1]),
                g.enchantability,g==Gem.COPPER||g==Gem.OBSIDIAN?SoundEvents.ITEM_ARMOR_EQUIP_IRON:SoundEvents.ITEM_ARMOR_EQUIP_DIAMOND,g::getRepairIngredient,
                List.of(new ArmorMaterial.Layer(Identifier.of(Aetheria.MOD_ID,g.id))),g.toughness,g.knockback));
            boolean fire=g==Gem.OBSIDIAN;
            for(String piece:PIECES){
                Item.Settings s=new Item.Settings();if(fire)s.fireproof();
                Item item=switch(piece){
                    case "helmet"->new ArmorItem(g.armorMaterial,ArmorItem.Type.HELMET,s.maxDamage(ArmorItem.Type.HELMET.getMaxDamage(g.armorDurability)));
                    case "chestplate"->new ArmorItem(g.armorMaterial,ArmorItem.Type.CHESTPLATE,s.maxDamage(ArmorItem.Type.CHESTPLATE.getMaxDamage(g.armorDurability)));
                    case "leggings"->new ArmorItem(g.armorMaterial,ArmorItem.Type.LEGGINGS,s.maxDamage(ArmorItem.Type.LEGGINGS.getMaxDamage(g.armorDurability)));
                    case "boots"->new ArmorItem(g.armorMaterial,ArmorItem.Type.BOOTS,s.maxDamage(ArmorItem.Type.BOOTS.getMaxDamage(g.armorDurability)));
                    case "sword"->new SwordItem(g,s.attributeModifiers(SwordItem.createAttributeModifiers(g,3,-2.4F)));
                    case "pickaxe"->new PickaxeItem(g,s.attributeModifiers(PickaxeItem.createAttributeModifiers(g,1,-2.8F)));
                    case "axe"->new AxeItem(g,s.attributeModifiers(AxeItem.createAttributeModifiers(g,5.5F,-3.05F)));
                    case "shovel"->new ShovelItem(g,s.attributeModifiers(ShovelItem.createAttributeModifiers(g,1.5F,-3F)));
                    default->new GemBow(g,s.maxDamage(384+g.durability/5));
                };
                Registry.register(Registries.ITEM,Identifier.of(Aetheria.MOD_ID,g.id+"_"+piece),item);
                GEAR.put(g.id+"_"+piece,item);MATERIAL.put(item,g);
            }
        }
        Registry.register(Registries.ITEM_GROUP,Identifier.of(Aetheria.MOD_ID,"gems"),FabricItemGroup.builder()
            .icon(()->new ItemStack(GEAR.get("ruby_sword"))).displayName(Text.translatable("itemGroup.aetheria.gems"))
            .entries((c,e)->{e.add(RUBY);e.add(SAPPHIRE);e.add(TOPAZ);BLOCKS.forEach(e::add);GEAR.values().forEach(e::add);
                com.aetheria.accessory.Accessories.ITEMS.values().forEach(e::add);}).build());
        for(String gem:new String[]{"ruby","sapphire","topaz"})
            BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(),GenerationStep.Feature.UNDERGROUND_ORES,RegistryKey.of(RegistryKeys.PLACED_FEATURE,Identifier.of(Aetheria.MOD_ID,gem+"_ore")));
    }
    public static Gem material(Item item){return MATERIAL.get(item);}

    /** Um arco de gema ou metal: cada flecha acerta mais forte (Gem.bowDamage), e ele mostra o bônus de conjunto do material na dica. */
    public static final class GemBow extends BowItem {
        private final Gem gem;
        GemBow(Gem gem,Settings s){super(s);this.gem=gem;}
        @Override protected ProjectileEntity createArrowEntity(World w,LivingEntity shooter,ItemStack weapon,ItemStack ammo,boolean critical){
            var arrow=super.createArrowEntity(w,shooter,weapon,ammo,critical);
            if(arrow instanceof PersistentProjectileEntity p)p.setDamage(p.getDamage()*gem.bowDamage);
            return arrow;
        }
        @Override public int getEnchantability(){return gem.enchantability;}
        @Override public boolean canRepair(ItemStack stack,ItemStack ingredient){return gem.getRepairIngredient().test(ingredient);}
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){
            t.add(Text.translatable("gear.aetheria.bow_power",Math.round((gem.bowDamage-1)*100)).formatted(Formatting.DARK_AQUA));
        }
    }

    private static Item item(String name,Item item){return Registry.register(Registries.ITEM,Identifier.of(Aetheria.MOD_ID,name),item);}
    private static void block(String name,Block block){
        Registry.register(Registries.BLOCK,Identifier.of(Aetheria.MOD_ID,name),block);
        item(name,new BlockItem(block,new Item.Settings()));BLOCKS.add(block);
    }
    private GemGear(){}
}
