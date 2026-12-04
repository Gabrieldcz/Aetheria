package com.aetheria.mixin;

import com.aetheria.backpack.BackpackSorting;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.stat.Stats;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/**
 * Antes da coleta vanilla: quando o inventário principal não tem espaço para este item, o quanto couber vai para a
 * mochila equipada (BackpackSorting.storePickup), com a animação e a estatística normais de coleta. O que sobrar é então oferecido
 * ao vanilla como de costume, que não acha espaço e deixa no chão.
 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityBackpackMixin {
    @Shadow private int pickupDelay;
    @Shadow private UUID owner;
    @Shadow public abstract ItemStack getStack();
    @Shadow public abstract void setStack(ItemStack stack);

    @Inject(method="onPlayerCollision",at=@At("HEAD"))
    private void aetheria$intoWornBackpack(PlayerEntity player,CallbackInfo ci){
        var self=(ItemEntity)(Object)this;
        if(self.getWorld().isClient||self.isRemoved()||pickupDelay!=0||owner!=null&&!owner.equals(player.getUuid())||!(player instanceof ServerPlayerEntity p))return;
        var stack=getStack();if(stack.isEmpty())return;
        var item=stack.getItem();var left=stack.copy();
        int moved=BackpackSorting.storePickup(p,left);
        if(moved<=0)return;
        p.sendPickup(self,moved);p.increaseStat(Stats.PICKED_UP.getOrCreateStat(item),moved);
        if(left.isEmpty()){setStack(ItemStack.EMPTY);self.discard();}else setStack(left);
    }
}
