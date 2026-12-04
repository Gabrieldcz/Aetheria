package com.aetheria.arsenal;

import net.minecraft.entity.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.*;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.world.World;
import java.util.*;

public final class ArsenalItems {
    public static void tooltip(Arsenal.Spec s,List<Text> lines) {
        wrapped(lines,Text.translatable("item.aetheria."+s.id()+".desc"),Formatting.GRAY);
        if(s.kind().equals("sword")||s.kind().equals("staff")||s.kind().equals("bow")||s.kind().equals("relic")&&s.cost()>0) {
            if(s.kind().equals("bow"))wrapped(lines,Text.translatable("arsenal.aetheria.bow_metrics",number(s.cost()),number(s.cooldown()/20.0),number(s.range())),Formatting.DARK_AQUA);
            else wrapped(lines,Text.translatable("arsenal.aetheria.metrics",number(s.power()),number(s.cost()),Text.translatable(s.mana()?"hud.aetheria.mana":"hud.aetheria.vigor"),number(s.cooldown()/20.0),number(s.range())),Formatting.DARK_AQUA);
            if(s.scales())wrapped(lines,Text.translatable("arsenal.aetheria.affinity",Text.translatable("stat.aetheria."+(s.kind().equals("sword")?"strength":"arcane"))),Formatting.DARK_GRAY);
        }
        if(s.kind().equals("bow"))wrapped(lines,Text.translatable("arsenal.aetheria.charged_bow"),Formatting.DARK_GRAY);
    }
    private static void wrapped(List<Text> lines,Text text,Formatting style){StringBuilder line=new StringBuilder();for(String word:text.getString().split(" ")){if(line.length()>0&&line.length()+word.length()+1>48){lines.add(Text.literal(line.toString()).formatted(style));line.setLength(0);}if(line.length()>0)line.append(' ');line.append(word);}if(line.length()>0)lines.add(Text.literal(line.toString()).formatted(style));}
    private static String number(double n){return String.format(Locale.ROOT,"%.1f",n);}
    private static TypedActionResult<ItemStack> activate(Arsenal.Spec s,World w,PlayerEntity player,Hand hand) {
        var stack=player.getStackInHand(hand);
        if(w.isClient)return TypedActionResult.success(stack);
        return ArsenalCombat.cast((ServerPlayerEntity)player,s,hand)?TypedActionResult.consume(stack):TypedActionResult.fail(stack);
    }
    public static final class Blade extends SwordItem {
        private final Arsenal.Spec spec;
        Blade(Arsenal.Spec s){super(ToolMaterials.DIAMOND,new Settings().maxDamage(1200).attributeModifiers(SwordItem.createAttributeModifiers(ToolMaterials.DIAMOND,2,-2.4F)));spec=s;}
        @Override public TypedActionResult<ItemStack> use(World w,PlayerEntity p,Hand hand){return activate(spec,w,p,hand);}
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){super.appendTooltip(s,c,t,type);tooltip(spec,t);}
    }
    public static final class Focus extends Item {
        private final Arsenal.Spec spec;
        Focus(Arsenal.Spec s){super(new Settings().maxDamage(s.kind().equals("staff")?640:384));spec=s;}
        @Override public TypedActionResult<ItemStack> use(World w,PlayerEntity p,Hand hand){return activate(spec,w,p,hand);}
        @Override public int getEnchantability(){return 15;}
        @Override public boolean canRepair(ItemStack a,ItemStack b){return b.isOf(net.minecraft.registry.Registries.ITEM.get(Arsenal.id("aetherite_ingot")));}
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){tooltip(spec,t);}
    }
    public static final class Longbow extends BowItem {
        private final Arsenal.Spec spec;
        Longbow(Arsenal.Spec s){super(new Settings().maxDamage(480));spec=s;}
        @Override protected ProjectileEntity createArrowEntity(World w,LivingEntity shooter,ItemStack weapon,ItemStack ammunition,boolean critical) {
            var arrow=super.createArrowEntity(w,shooter,weapon,ammunition,critical);
            if(critical&&shooter instanceof ServerPlayerEntity p&&ArsenalCombat.pay(p,spec,false)){arrow.addCommandTag("aetheria_power_"+spec.action());BowPowerOrigin.capture(arrow);}
            return arrow;
        }
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){super.appendTooltip(s,c,t,type);tooltip(spec,t);}
    }
    public static final class Supply extends Item {
        private final Arsenal.Spec spec;
        Supply(Arsenal.Spec s){super(new Settings().maxCount(16));spec=s;}
        @Override public UseAction getUseAction(ItemStack s){return spec.action().equals("eat_ration")?UseAction.EAT:UseAction.DRINK;}
        @Override public int getMaxUseTime(ItemStack s,LivingEntity e){return 32;}
        @Override public TypedActionResult<ItemStack> use(World w,PlayerEntity p,Hand hand){if(p.getItemCooldownManager().isCoolingDown(this))return TypedActionResult.fail(p.getStackInHand(hand));p.setCurrentHand(hand);return TypedActionResult.consume(p.getStackInHand(hand));}
        @Override public ItemStack finishUsing(ItemStack stack,World w,LivingEntity e){
            if(e instanceof ServerPlayerEntity p&&ArsenalCombat.pay(p,spec,true)){
                ArsenalCombat.consume(p,spec);if(!p.isCreative()){
                    stack.decrement(1);
                    if(spec.ingredients().contains("minecraft:glass_bottle")){if(stack.isEmpty())return new ItemStack(Items.GLASS_BOTTLE);if(!p.giveItemStack(new ItemStack(Items.GLASS_BOTTLE)))p.dropItem(new ItemStack(Items.GLASS_BOTTLE),false);}
                }
                p.getWorld().playSound(null,p.getBlockPos(),net.minecraft.sound.SoundEvents.ENTITY_GENERIC_DRINK,net.minecraft.sound.SoundCategory.PLAYERS,.5F,1);
            }return stack;
        }
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){tooltip(spec,t);}
    }
    public static final class Garb extends ArmorItem {
        private final Arsenal.Spec spec;
        Garb(Arsenal.Spec s,RegistryEntry<ArmorMaterial> m,Type type,Settings settings){super(m,type,settings);spec=s;}
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){super.appendTooltip(s,c,t,type);tooltip(spec,t);}
    }
    public static final class Scope extends SpyglassItem {
        private final Arsenal.Spec spec;
        Scope(Arsenal.Spec s){super(new Settings().maxCount(1));spec=s;}
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){tooltip(spec,t);}
    }
    private ArsenalItems() { }
}
