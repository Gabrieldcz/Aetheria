package com.aetheria.mixin;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Whatever of the mod a player makes (crafting table, furnace, smithing table, the mod's stations) goes into the diary's crafts. */
@Mixin(ItemStack.class)
public abstract class CraftedItemDiaryMixin {
    @Inject(method = "onCraftByPlayer", at = @At("HEAD"))
    private void aetheria$noteCraft(World world, PlayerEntity player, int amount, CallbackInfo ci) {
        if (!world.isClient && player instanceof ServerPlayerEntity p)
            com.aetheria.journey.TravelerDiary.crafted(p, (ItemStack) (Object) this);
    }
}
