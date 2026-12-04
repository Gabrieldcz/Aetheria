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
 * O vanilla assume que todo mercador do lado do servidor é uma entidade ao tocar o som de "sim" depois de uma
 * troca com shift-clique. Os balcões das lojas da capital não são: pula esse cast (o sino próprio deles ainda toca).
 */
@Mixin(MerchantScreenHandler.class)
public abstract class ShopMerchantSoundMixin {
    @Shadow @Final private Merchant merchant;
    @Inject(method = "playYesSound", at = @At("HEAD"), cancellable = true)
    private void aetheria$shopCounter(CallbackInfo ci) {
        if (!(merchant instanceof Entity)) ci.cancel();
    }
}
