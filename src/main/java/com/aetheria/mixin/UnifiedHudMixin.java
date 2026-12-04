package com.aetheria.mixin;
import net.fabricmc.api.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Environment(EnvType.CLIENT)
@Mixin(InGameHud.class)
public abstract class UnifiedHudMixin {
    @Inject(method="renderStatusBars",at=@At("HEAD"),cancellable=true)
    private void aetheria$unifiedVitals(DrawContext context,CallbackInfo ci){if(com.aetheria.client.ResourceHud.active())ci.cancel();}
}
