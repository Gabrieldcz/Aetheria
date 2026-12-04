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
 * Before the vanilla pickup: when the main inventory has no room for this item, as much as fits goes into the worn
 * backpack (BackpackSorting.storePickup), with the normal pickup animation and stat. Whatever is left is then offered
 * to vanilla as usual, which finds no room and leaves it on the ground.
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
