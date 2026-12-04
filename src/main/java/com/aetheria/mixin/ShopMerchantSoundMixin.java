package com.aetheria.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.screen.MerchantScreenHandler;
import net.minecraft.village.Merchant;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla assumes every server-side merchant is an entity when it plays the "yes" sound after a
 * shift-click trade. The capital's shop counters are not: skip that cast (their own chime still plays).
 */
@Mixin(MerchantScreenHandler.class)
public abstract class ShopMerchantSoundMixin {
    @Shadow @Final private Merchant merchant;
    @Inject(method = "playYesSound", at = @At("HEAD"), cancellable = true)
    private void aetheria$shopCounter(CallbackInfo ci) {
        if (!(merchant instanceof Entity)) ci.cancel();
    }
}
