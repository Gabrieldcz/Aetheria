package com.aetheria.mixin;

import com.aetheria.client.ResourceHud;
import com.aetheria.client.hud.HudLayout;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.network.message.ChatVisibility;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The game's two lines of text over the hotbar (the name of the item just selected, and the action-bar message of
 * boss warnings and combo names) and its chat are drawn above the mod's HUD instead of across it. The action-bar
 * message also stands above the chat lines on screen when they would run under it (a claimed quest writes to the chat
 * at the very moment the next one is announced there).
 */
@Mixin(InGameHud.class)
public abstract class OverlayMessageMixin {
    private boolean aetheria$lifted,aetheria$nameLifted,aetheria$chatLifted;
    @Shadow private Text overlayMessage;
    @Shadow private int ticks;
    /** How far the chat, while nobody is typing in it, rises to stand on top of the group instead of running across it. */
    private static float aetheria$chatLift(DrawContext c,ChatHud chat){
        if(!ResourceHud.active()||chat.isChatFocused())return 0;
        var plan=ResourceHud.plan();
        if(6+chat.getWidth()*chat.getChatScale()>plan.centre()-HudLayout.halfWidth(plan))return Math.max(0,c.getScaledWindowHeight()-40-(plan.stackTop()-2));
        return 0;
    }
    /**
     * How much higher the action-bar message (whose line would sit at {@code y}) must go to stand clear of the chat
     * lines on screen. Never above a little under the middle of the screen, where the crosshair is.
     */
    private float aetheria$clearOfChat(DrawContext c,float y){
        var mc=MinecraftClient.getInstance();var chat=mc.inGameHud.getChatHud();
        if(overlayMessage==null||chat.isChatFocused()||mc.options.getChatVisibility().getValue()==ChatVisibility.HIDDEN)return 0;
        var lines=((ChatHudAccessor)chat).aetheria$visibleMessages();
        int shown=0,most=Math.min(lines.size(),chat.getVisibleLineCount());
        while(shown<most&&ticks-lines.get(shown).addedTime()<200)shown++;   // the chat shows a line for 200 ticks
        if(shown==0)return 0;
        double scale=chat.getChatScale();
        double lineHeight=(int)(9.0*(mc.options.getChatLineSpacing().getValue()+1.0))*scale;
        double bottom=c.getScaledWindowHeight()-40-aetheria$chatLift(c,chat),top=bottom-shown*lineHeight;
        double right=chat.getWidth()+12*scale,left=c.getScaledWindowWidth()/2.0-mc.textRenderer.getWidth(overlayMessage)/2.0-4;
        double bandTop=y-6,bandBottom=y+7;
        if(left>=right||bandBottom<=top||bandTop>=bottom)return 0;
        double room=bandTop-(c.getScaledWindowHeight()/2.0+12);
        return (float)Math.max(0,Math.min(bandBottom-top+1,room));
    }
    @Inject(method="renderChat",at=@At("HEAD"))
    private void aetheria$liftChat(DrawContext c,RenderTickCounter counter,CallbackInfo ci){
        float lift=aetheria$chatLift(c,MinecraftClient.getInstance().inGameHud.getChatHud());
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
        lift+=aetheria$clearOfChat(c,c.getScaledWindowHeight()-68-lift);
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
