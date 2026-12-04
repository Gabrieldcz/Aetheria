package com.aetheria.worldcontent;

import net.minecraft.block.Block;
import net.minecraft.item.ToolMaterial;
import net.minecraft.recipe.Ingredient;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.TagKey;

public enum EchoToolMaterial implements ToolMaterial {
    AETHERITE(1850, 8.5F, 3.0F, 20), EMBERSTEEL(2150, 9.0F, 4.0F, 16);
    private final int durability, enchantability;
    private final float speed, damage;
    EchoToolMaterial(int durability, float speed, float damage, int enchantability) {
        this.durability = durability; this.speed = speed; this.damage = damage; this.enchantability = enchantability;
    }
    @Override public int getDurability() { return durability; }
    @Override public float getMiningSpeedMultiplier() { return speed; }
    @Override public float getAttackDamage() { return damage; }
    @Override public int getEnchantability() { return enchantability; }
    @Override public TagKey<Block> getInverseTag() { return BlockTags.INCORRECT_FOR_DIAMOND_TOOL; }
    @Override public Ingredient getRepairIngredient() {
        return Ingredient.ofItems(this == AETHERITE ? WorldContent.AETHERITE_INGOT : WorldContent.EMBERSTEEL_INGOT);
    }
}
