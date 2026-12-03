package com.aetheria.client.hud;

import com.aetheria.client.ComboStateMarkers;
import com.aetheria.client.ResourceHud;
import com.aetheria.client.config.ClientPreferences;
import com.aetheria.client.ui.StateGlyphs;
import com.aetheria.util.ComboStateMask;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.AbstractInventoryScreen;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What is on the player right now, in the top right corner: the elemental states first, then the good effects, then the
 * bad ones. Each is an emblem ringed by the time it has left, with that time written under it, the same language as the
 * states over a locked target. It takes the place of the game's bare rows of icons while the mod's HUD is on.
 */
@Environment(EnvType.CLIENT)
public final class EffectRow {
    private EffectRow(){}
    private static final HudAtlas.Sprite BACK=HudAtlas.get("state_back");
    private static final float SCALE=2.3F,INNER=4.5F,OUTER=6.2F;
    private static final int GOOD=0xFFE8C46A,BAD=0xFFE2504A,NEUTRAL=0xFFB9C4D8;
    /** The longest each effect has been seen to last: what its ring is a share of. */
    private static final Map<RegistryEntry<StatusEffect>,Integer> LONGEST=new HashMap<>();
    private static final List<StatusEffectInstance> SHOWN=new ArrayList<>();
    private static final Comparator<StatusEffectInstance> ORDER=Comparator
        .comparingInt((StatusEffectInstance e)->group(e.getEffectType().value().getCategory()))
        .thenComparing(e->e.getEffectType().getIdAsString());

    private static int group(StatusEffectCategory c){return c==StatusEffectCategory.BENEFICIAL?0:c==StatusEffectCategory.NEUTRAL?1:2;}
    private static int tint(StatusEffectCategory c){return c==StatusEffectCategory.BENEFICIAL?GOOD:c==StatusEffectCategory.NEUTRAL?NEUTRAL:BAD;}
    public static void reset(){LONGEST.clear();}

    /** How far down the row reaches now (0 with nothing on the player): what sits under it starts there. */
    public static int bottom(){
        var mc=MinecraftClient.getInstance();if(mc.player==null||mc.world==null)return 0;
        int count=ComboStateMarkers.active(mc.player.getId(),mc.world.getTime()).size();
        for(var e:mc.player.getStatusEffects())if(e.shouldShowIcon())count++;
        return HudLayout.effectBottom(count,mc.getWindow().getScaledWidth());
    }

    /** Draws the row in place of the game's; false when the mod's HUD is off (the game then draws its own). */
    public static boolean render(DrawContext c){
        if(!ResourceHud.active())return false;
        var mc=MinecraftClient.getInstance();var player=mc.player;
        if(mc.currentScreen instanceof AbstractInventoryScreen<?> inventory&&inventory.hideStatusEffectHud())return true;
        var states=ComboStateMarkers.active(player.getId(),mc.world.getTime());
        SHOWN.clear();for(var e:player.getStatusEffects())if(e.shouldShowIcon())SHOWN.add(e);
        if(SHOWN.isEmpty()){if(!LONGEST.isEmpty())LONGEST.clear();if(states.isEmpty())return true;}
        else{SHOWN.sort(ORDER);if(LONGEST.size()>SHOWN.size())LONGEST.keySet().removeIf(type->!player.hasStatusEffect(type));}
        var prefs=ClientPreferences.get();float alpha=MathHelper.clamp(prefs.opacity,.4F,1);
        int width=c.getScaledWindowWidth(),columns=HudLayout.effectColumns(width),tone=HudBatch.alpha(0xFFFFFFFF,alpha);
        var font=mc.textRenderer;var b=HudBatch.shared();b.begin(c);
        float beat=prefs.reducedMotion?1:.55F+.45F*MathHelper.cos((System.nanoTime()/1_000_000L%800L)/800F*MathHelper.TAU);
        int cell=0;
        for(ComboStateMask.Active state:states){
            float x=HudLayout.effectX(cell,width,columns),y=HudLayout.effectY(cell,columns);cell++;
            float fade=state.ticksLeft()<=40?alpha*beat:alpha;
            b.draw(BACK,x,y,SCALE,HudBatch.alpha(0xFF707070,fade));
            b.sweep(BACK,x,y,SCALE,0,360*MathHelper.clamp(state.ticksLeft()/100F,0,1),INNER,OUTER,HudBatch.alpha(0xFF000000|state.state().color,fade),false);
            b.draw(StateGlyphs.sprite(state.state()),x,y,1.6F,HudBatch.alpha(0xFFFFFFFF,fade));
            b.text(font,clock((int)state.ticksLeft()),x,y+15,.75F,1,HudBatch.alpha(0xFFE8E2D4,alpha),true);
        }
        int first=cell;
        for(var e:SHOWN){
            float x=HudLayout.effectX(cell,width,columns),y=HudLayout.effectY(cell,columns);cell++;
            var category=e.getEffectType().value().getCategory();
            boolean endless=e.isInfinite(),ambient=e.isAmbient();
            float share=1;
            if(!endless){int longest=Math.max(e.getDuration(),LONGEST.getOrDefault(e.getEffectType(),1));LONGEST.put(e.getEffectType(),longest);share=e.getDuration()/(float)longest;}
            b.draw(BACK,x,y,SCALE,HudBatch.alpha(ambient?0xFF505050:0xFF707070,alpha));
            b.sweep(BACK,x,y,SCALE,0,360*MathHelper.clamp(share,0,1),INNER,OUTER,HudBatch.alpha(tint(category),alpha*(ambient?.55F:1)),false);
            if(!endless&&!ambient)b.text(font,clock(e.getDuration()),x,y+15,.75F,1,HudBatch.alpha(e.getDuration()<=200?0xFFFFB4A8:0xFFE8E2D4,alpha),true);
            if(e.getAmplifier()>0&&e.getAmplifier()<10)b.text(font,Text.translatable("enchantment.level."+(e.getAmplifier()+1)).getString(),x+12,y+4,.65F,2,HudBatch.alpha(0xFFFFE9A8,alpha),true);
        }
        b.flush();
        // the game's own pictures of the effects, each in its emblem
        if(!SHOWN.isEmpty()){
            var sprites=mc.getStatusEffectSpriteManager();RenderSystem.enableBlend();cell=first;
            for(var e:SHOWN){
                int x=Math.round(HudLayout.effectX(cell,width,columns)),y=Math.round(HudLayout.effectY(cell,columns));cell++;
                float fade=e.isAmbient()?alpha*.7F:e.getDuration()<=200&&!e.isInfinite()?alpha*beat:alpha;
                c.setShaderColor(1,1,1,fade);c.drawSprite(x-9,y-9,0,18,18,sprites.getSprite(e.getEffectType()));
            }
            c.setShaderColor(1,1,1,1);
        }
        b.finish();
        return true;
    }

    /** Time left as the player reads it: seconds alone under a minute, minutes and seconds after. */
    static String clock(int ticks){
        int seconds=Math.max(0,(ticks+19)/20);
        if(seconds<60)return Integer.toString(seconds);
        int minutes=seconds/60;
        return minutes>=100?Integer.toString(minutes):minutes+":"+(seconds%60<10?"0":"")+seconds%60;
    }
}
