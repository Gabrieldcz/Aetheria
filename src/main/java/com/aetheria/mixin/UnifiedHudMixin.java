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
    /** The hearts of a mount: the mod's HUD shows them as a measure of its own, in the place of hunger. */
    @Inject(method="renderMountHealth",at=@At("HEAD"),cancellable=true)
    private void aetheria$mountHealth(DrawContext context,CallbackInfo ci){if(com.aetheria.client.ResourceHud.active())ci.cancel();}
    /** The effects on the player: the mod's row of emblems, with the time each has left, in the place of the game's. */
    @Inject(method="renderStatusEffectOverlay",at=@At("HEAD"),cancellable=true)
    private void aetheria$effects(DrawContext context,net.minecraft.client.render.RenderTickCounter counter,CallbackInfo ci){if(com.aetheria.client.hud.EffectRow.render(context))ci.cancel();}
}
