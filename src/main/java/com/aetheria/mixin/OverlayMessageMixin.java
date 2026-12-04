package com.aetheria.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A mensagem da barra de ação (avisos de chefe, nomes de combo) é desenhada acima dos espaços de habilidade em vez de por cima deles. */
@Mixin(InGameHud.class)
public abstract class OverlayMessageMixin {
    private boolean aetheria$lifted;
    @Inject(method="renderOverlayMessage",at=@At("HEAD"))
    private void aetheria$lift(DrawContext c,RenderTickCounter counter,CallbackInfo ci){
        aetheria$lifted=com.aetheria.client.CharacterAnimations.skillBarShown(MinecraftClient.getInstance());
        if(aetheria$lifted){c.getMatrices().push();c.getMatrices().translate(0,-30,0);}
    }
    @Inject(method="renderOverlayMessage",at=@At("RETURN"))
    private void aetheria$drop(DrawContext c,RenderTickCounter counter,CallbackInfo ci){
        if(aetheria$lifted){c.getMatrices().pop();aetheria$lifted=false;}
    }
}
