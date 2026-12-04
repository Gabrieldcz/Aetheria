package com.aetheria.accessory;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;
import java.util.List;

/** Um anel ou uma máscara: usado nos espaços de acessório (use para equipar), nunca na mão. */
public final class AccessoryItem extends Item {
    private final boolean mask;private final String power;
    AccessoryItem(boolean mask,String power,Settings s){super(s);this.mask=mask;this.power=power;}
    public boolean mask(){return mask;}
    public String power(){return power;}
    @Override public TypedActionResult<ItemStack> use(World w,PlayerEntity p,Hand hand){
        var held=p.getStackInHand(hand);
        if(w.isClient)return TypedActionResult.success(held);
        if(Accessories.equip((ServerPlayerEntity)p,held)){
            w.playSound(null,p.getBlockPos(),net.minecraft.sound.SoundEvents.ITEM_ARMOR_EQUIP_GOLD.value(),SoundCategory.PLAYERS,.8F,mask?.9F:1.4F);
            p.sendMessage(Text.translatable(mask?"accessory.aetheria.mask_on":"accessory.aetheria.ring_on",getName()).formatted(Formatting.GOLD),true);
            return TypedActionResult.consume(held);
        }
        p.sendMessage(Text.translatable(mask?"accessory.aetheria.mask_full":"accessory.aetheria.rings_full").formatted(Formatting.RED),true);
        return TypedActionResult.fail(held);
    }
    @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){
        t.add(Text.translatable("accessory.aetheria."+(mask?"mask":"ring")+"."+power).formatted(Formatting.DARK_AQUA));
        com.aetheria.gear.ElementalInfusion.appendTooltip(s,t);
        t.add(Text.translatable(mask?"accessory.aetheria.mask_hint":"accessory.aetheria.ring_hint").formatted(Formatting.DARK_GRAY));
    }
}
