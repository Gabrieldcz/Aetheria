package com.aetheria.atlantis;

import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.world.World;
import java.util.List;

/**
 * Os bens próprios de Atlântida: a pérola-guia (encontrada em naufrágios e vendida no mercado; vira uma bússola que
 * aponta para a cidade), o amuleto de pérola (respira por quem o usa debaixo d'água) e a concha da maré (um gole do
 * poder do conduíte).
 */
public final class AtlantisItems {
 public static final Item PEROLA_GUIA=register("perola_guia",new Item(new Item.Settings().maxCount(16).rarity(Rarity.RARE)){
  @Override public TypedActionResult<ItemStack> use(World world,PlayerEntity user,Hand hand){
   var stack=user.getStackInHand(hand);
   if(world instanceof ServerWorld w){
    var compass=AtlantisSite.compass(w);
    if(compass.isEmpty()){user.sendMessage(Text.translatable("message.aetheria.atlantis.pearl_silent").formatted(Formatting.GRAY),true);return TypedActionResult.fail(stack);}
    stack.decrementUnlessCreative(1,user);
    if(!user.getInventory().insertStack(compass))user.dropItem(compass,false);
    var c=AtlantisSite.known(w.getServer());
    user.sendMessage(Text.translatable("message.aetheria.atlantis.pearl_compass",AtlantisSite.bearingText(user.getBlockPos(),c)).formatted(Formatting.AQUA),false);
    w.playSound(null,user.getBlockPos(),SoundEvents.BLOCK_CONDUIT_ACTIVATE,SoundCategory.PLAYERS,.8F,1.2F);
   }
   return TypedActionResult.success(stack,world.isClient);
  }
  @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){t.add(Text.translatable("item.aetheria.perola_guia.desc").formatted(Formatting.GRAY));}
 });
 public static final Item AMULETO_DE_PEROLAS=register("amuleto_de_perolas",new Item(new Item.Settings().maxCount(1).rarity(Rarity.EPIC)){
  @Override public void inventoryTick(ItemStack stack,World world,Entity entity,int slot,boolean selected){
   // Em qualquer lugar do inventário: debaixo d'água respira pelo dono e ilumina o escuro.
   if(world.isClient||!(entity instanceof PlayerEntity p)||world.getTime()%40!=0||!p.isSubmergedInWater())return;
   p.addStatusEffect(new StatusEffectInstance(StatusEffects.WATER_BREATHING,260,0,true,false,true));
   var vision=p.getStatusEffect(StatusEffects.NIGHT_VISION);if(vision==null||vision.getDuration()<240)p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION,420,0,true,false,true));
  }
  @Override public boolean hasGlint(ItemStack stack){return true;}
  @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){t.add(Text.translatable("item.aetheria.amuleto_de_perolas.desc").formatted(Formatting.GRAY));}
 });
 public static final Item CONCHA_DA_MARE=register("concha_da_mare",new Item(new Item.Settings().maxCount(16).rarity(Rarity.UNCOMMON)){
  @Override public TypedActionResult<ItemStack> use(World world,PlayerEntity user,Hand hand){
   var stack=user.getStackInHand(hand);
   if(!world.isClient){
    user.addStatusEffect(new StatusEffectInstance(StatusEffects.CONDUIT_POWER,6000,0));user.addStatusEffect(new StatusEffectInstance(StatusEffects.DOLPHINS_GRACE,1200,0));
    world.playSound(null,user.getBlockPos(),SoundEvents.ITEM_TRIDENT_RETURN,SoundCategory.PLAYERS,.8F,1.4F);
    world.playSound(null,user.getBlockPos(),SoundEvents.BLOCK_CONDUIT_AMBIENT_SHORT,SoundCategory.PLAYERS,1F,1F);
    user.getItemCooldownManager().set(this,60);stack.decrementUnlessCreative(1,user);
   }
   return TypedActionResult.success(stack,world.isClient);
  }
  @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){t.add(Text.translatable("item.aetheria.concha_da_mare.desc").formatted(Formatting.GRAY));}
 });
 private static Item register(String name,Item item){return Registry.register(Registries.ITEM,Identifier.of("aetheria",name),item);}
 static void init(){}
 private AtlantisItems(){}
}
