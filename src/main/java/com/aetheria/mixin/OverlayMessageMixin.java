package com.aetheria.mixin;

import com.aetheria.client.ResourceHud;
import com.aetheria.client.hud.HudLayout;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The game's two lines of text over the hotbar (the name of the item just selected, and the action-bar message of
 * boss warnings and combo names) and its chat are drawn above the mod's HUD instead of across it.
 */
@Mixin(InGameHud.class)
public abstract class OverlayMessageMixin {
    private boolean aetheria$lifted,aetheria$nameLifted,aetheria$chatLifted;
    /** The chat, while nobody is typing in it, stands on top of the group instead of running across it. */
    @Inject(method="renderChat",at=@At("HEAD"))
    private void aetheria$liftChat(DrawContext c,RenderTickCounter counter,CallbackInfo ci){
        var mc=net.minecraft.client.MinecraftClient.getInstance();var chat=mc.inGameHud.getChatHud();float lift=0;
        if(ResourceHud.active()&&!chat.isChatFocused()){
            var plan=ResourceHud.plan();
            if(6+chat.getWidth()*chat.getChatScale()>plan.centre()-HudLayout.halfWidth(plan))lift=Math.max(0,c.getScaledWindowHeight()-40-(plan.stackTop()-2));
        }
        aetheria$chatLifted=lift>0;
        if(aetheria$chatLifted){c.getMatrices().push();c.getMatrices().translate(0,-lift,0);}
    }
    @Inject(method="renderChat",at=@At("RETURN"))
    private void aetheria$dropChat(DrawContext c,RenderTickCounter counter,CallbackInfo ci){
        if(aetheria$chatLifted){c.getMatrices().pop();aetheria$chatLifted=false;}
    }
    @Inject(method="renderOverlayMessage",at=@At("HEAD"))
    private void aetheria$lift(DrawContext c,RenderTickCounter counter,CallbackInfo ci){
        float lift=ResourceHud.active()?HudLayout.lift(ResourceHud.plan(),c.getScaledWindowHeight()-68,1):0;
        aetheria$lifted=lift>0;
        if(aetheria$lifted){c.getMatrices().push();c.getMatrices().translate(0,-lift,0);}
    }
    @Inject(method="renderOverlayMessage",at=@At("RETURN"))
    private void aetheria$drop(DrawContext c,RenderTickCounter counter,CallbackInfo ci){
        if(aetheria$lifted){c.getMatrices().pop();aetheria$lifted=false;}
    }
    @Inject(method="renderHeldItemTooltip",at=@At("HEAD"))
    private void aetheria$liftName(DrawContext c,CallbackInfo ci){
        float lift=ResourceHud.active()?HudLayout.lift(ResourceHud.plan(),c.getScaledWindowHeight()-59,0):0;
        aetheria$nameLifted=lift>0;
        if(aetheria$nameLifted){c.getMatrices().push();c.getMatrices().translate(0,-lift,0);}
    }
    @Inject(method="renderHeldItemTooltip",at=@At("RETURN"))
    private void aetheria$dropName(DrawContext c,CallbackInfo ci){
        if(aetheria$nameLifted){c.getMatrices().pop();aetheria$nameLifted=false;}
    }
}
