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
 * at the very moment the next one is announced there). The name of the item just selected does the same (F8 leftover,
 * 11/12).
 */
@Mixin(InGameHud.class)
public abstract class OverlayMessageMixin {
    private boolean aetheria$lifted,aetheria$nameLifted,aetheria$chatLifted;
    @Shadow private Text overlayMessage;
    @Shadow private int ticks;
    @Shadow private int heldItemTooltipFade;
    @Shadow private net.minecraft.item.ItemStack currentStack;
    /** How far the chat, while nobody is typing in it, rises to stand on top of the group instead of running across it. */
    private static float aetheria$chatLift(DrawContext c,ChatHud chat){
        if(!ResourceHud.active()||chat.isChatFocused())return 0;
        var plan=ResourceHud.plan();
        if(6+chat.getWidth()*chat.getChatScale()>plan.centre()-HudLayout.halfWidth(plan))return Math.max(0,c.getScaledWindowHeight()-40-(plan.stackTop()-2));
        return 0;
    }
    /**
     * How much higher a centred line {@code width} pixels wide (the action-bar message or the item name, at {@code y})
     * must go to stand clear of the chat lines on screen. Never above a little under the middle of the screen, where
     * the crosshair is. A negative width means nothing is drawn.
     */
    private float aetheria$clearOfChat(DrawContext c,float y,int width){
        var mc=MinecraftClient.getInstance();var chat=mc.inGameHud.getChatHud();
        if(width<0||chat.isChatFocused()||mc.options.getChatVisibility().getValue()==ChatVisibility.HIDDEN)return 0;
        var lines=((ChatHudAccessor)chat).aetheria$visibleMessages();
        int shown=0,most=Math.min(lines.size(),chat.getVisibleLineCount());
        while(shown<most&&ticks-lines.get(shown).addedTime()<200)shown++;   // the chat shows a line for 200 ticks
        if(shown==0)return 0;
        double scale=chat.getChatScale();
        double lineHeight=(int)(9.0*(mc.options.getChatLineSpacing().getValue()+1.0))*scale;
        double bottom=c.getScaledWindowHeight()-40-aetheria$chatLift(c,chat),top=bottom-shown*lineHeight;
        double right=chat.getWidth()+12*scale,left=c.getScaledWindowWidth()/2.0-width/2.0-4;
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
        lift+=aetheria$clearOfChat(c,c.getScaledWindowHeight()-68-lift,overlayMessage==null?-1:MinecraftClient.getInstance().textRenderer.getWidth(overlayMessage));
        // Always a line above the item name, wherever the name went (both rose to the same place over the chat, f8-itemname-2).
        float name=aetheria$nameScreenY(c);
        if(!Float.isNaN(name))lift=Math.max(lift,c.getScaledWindowHeight()-68-(name-11));
        aetheria$lifted=lift>0;
        if(aetheria$lifted){c.getMatrices().push();c.getMatrices().translate(0,-lift,0);}
    }
    @Inject(method="renderOverlayMessage",at=@At("RETURN"))
    private void aetheria$drop(DrawContext c,RenderTickCounter counter,CallbackInfo ci){
        if(aetheria$lifted){c.getMatrices().pop();aetheria$lifted=false;}
    }
    /** Where the game draws the item name: 14 lower when there are no status bars (creative). */
    private static int aetheria$nameY(DrawContext c){
        var im=MinecraftClient.getInstance().interactionManager;
        return c.getScaledWindowHeight()-59+(im!=null&&!im.hasStatusBars()?14:0);
    }
    /** How far the item name goes up: clear of the HUD group and of the chat lines on screen. */
    private float aetheria$nameLift(DrawContext c,boolean shown){
        int nameY=aetheria$nameY(c);
        float lift=ResourceHud.active()?HudLayout.lift(ResourceHud.plan(),nameY,0):0;
        // The name's text runs from about y+0 to y+9; the band test is centred on y+1.
        return lift+aetheria$clearOfChat(c,nameY+1-lift,shown?MinecraftClient.getInstance().textRenderer.getWidth(currentStack.getName()):-1);
    }
    private boolean aetheria$nameShown(){return heldItemTooltipFade>0&&currentStack!=null&&!currentStack.isEmpty();}
    /** The item name's line on screen, or NaN when no name is showing. */
    private float aetheria$nameScreenY(DrawContext c){return aetheria$nameShown()?aetheria$nameY(c)-aetheria$nameLift(c,true):Float.NaN;}
    @Inject(method="renderHeldItemTooltip",at=@At("HEAD"))
    private void aetheria$liftName(DrawContext c,CallbackInfo ci){
        // Lifting from where the name really is: from the survival height, the name landed on the level badge at the
        // top of the orb in creative (photo f8-itemname-1).
        float lift=aetheria$nameLift(c,aetheria$nameShown());
        aetheria$nameLifted=lift>0;
        if(aetheria$nameLifted){c.getMatrices().push();c.getMatrices().translate(0,-lift,0);}
    }
    @Inject(method="renderHeldItemTooltip",at=@At("RETURN"))
    private void aetheria$dropName(DrawContext c,CallbackInfo ci){
        if(aetheria$nameLifted){c.getMatrices().pop();aetheria$nameLifted=false;}
    }
}
