package com.aetheria.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.BossBarHud;
import net.minecraft.client.gui.hud.ClientBossBar;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.UUID;

/** The boss bars are drawn in the HUD's own art (client/hud/BossBars) while the mod's HUD is on. */
@Mixin(BossBarHud.class)
public abstract class BossBarHudMixin {
    @Shadow @Final Map<UUID,ClientBossBar> bossBars;
    @Inject(method="render",at=@At("HEAD"),cancellable=true)
    private void aetheria$ownBars(DrawContext context,CallbackInfo ci){
        if(com.aetheria.client.hud.BossBars.render(context,bossBars.values()))ci.cancel();
    }
}
