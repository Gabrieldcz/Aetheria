package com.aetheria.client.hud;

import com.aetheria.client.config.ClientPreferences;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ClientBossBar;
import net.minecraft.entity.boss.BossBar;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The boss bars at the top of the screen, in the HUD's own art: a heavy bronze track with a fang at each end, the
 * filling in the bar's colour, a pale ghost where the last blows landed, and a gold mark at each threshold where the
 * boss changes phase. The server tells the phases through the bar's style: six notches mean thirds (two marks),
 * twenty mean quarters (three marks); ten or twelve are plain ticks, as before.
 */
@Environment(EnvType.CLIENT)
public final class BossBars {
    private static final HudAtlas.Sprite TRACK=HudAtlas.get("boss_track"),FILL=HudAtlas.get("boss_fill"),NOTCH=HudAtlas.get("boss_notch");
    /** The filling runs from -INNER to +INNER units about the middle of the track. */
    private static final float INNER=98.45F;
    private static final Map<UUID,Meter> METERS=new HashMap<>();
    private static long previous;

    /** The fractions at which a bar of that style changes phase (none for a plain or finely notched bar). */
    public static float[] phases(BossBar.Style style){
        return switch(style){case NOTCHED_6->THIRDS;case NOTCHED_20->QUARTERS;default->NONE;};
    }
    private static final float[] THIRDS={1/3F,2/3F},QUARTERS={.25F,.5F,.75F},NONE={};
    private static int ticks(BossBar.Style style){return switch(style){case NOTCHED_10->10;case NOTCHED_12->12;default->0;};}
    private static int colour(BossBar.Color c){
        return switch(c){case PINK->0xFFEC5FA8;case BLUE->0xFF4AA8F0;case RED->0xFFE8483C;case GREEN->0xFF5CC86A;case YELLOW->0xFFE8C84A;case PURPLE->0xFFA868E8;default->0xFFE8E8EE;};
    }

    /** Draws the bars in place of the game's; false when the mod's HUD is off (the game then draws its own). */
    public static boolean render(DrawContext c,Collection<ClientBossBar> bars){
        var prefs=ClientPreferences.get();
        if(!prefs.enabled)return false;
        if(bars.isEmpty()){if(!METERS.isEmpty())METERS.clear();return true;}
        var mc=MinecraftClient.getInstance();var font=mc.textRenderer;
        long now=System.nanoTime();float dt=previous==0?.016F:Math.min(.1F,(now-previous)/1e9F);previous=now;
        int w=c.getScaledWindowWidth(),h=c.getScaledWindowHeight();float cx=w/2F,s=Math.min(1,(w-16)/226F),alpha=Math.clamp(prefs.opacity,.4F,1);
        int tone=HudBatch.alpha(0xFFFFFFFF,alpha),y=14;
        if(METERS.size()>bars.size())METERS.keySet().removeIf(id->bars.stream().noneMatch(bar->bar.getUuid().equals(id)));
        var b=HudBatch.shared();b.begin(c);
        for(var bar:bars){
            var meter=METERS.computeIfAbsent(bar.getUuid(),id->new Meter());
            meter.update(bar.getPercent(),1,dt,!prefs.reducedMotion);
            float my=y+2.5F;int tint=HudBatch.alpha(colour(bar.getColor()),alpha);
            b.draw(TRACK,cx,my,s,tone);
            if(meter.ghost>meter.shown)b.window(FILL,cx,my,s,-INNER+2*INNER*meter.shown,-11,-INNER+2*INNER*meter.ghost,11,HudBatch.alpha(0xFFFFF0D8,alpha*(.95F-.3F*meter.cooled())),false);
            if(meter.shown>0)b.window(FILL,cx,my,s,-116,-11,-INNER+2*INNER*meter.shown,11,tint,false);
            int ticks=ticks(bar.getStyle());
            for(int i=1;i<ticks;i++){float tx=cx+(-INNER+2*INNER*i/ticks)*s;b.fill(tx-.5F,my-2*s,tx+.5F,my+2*s,HudBatch.alpha(0xFF000000,alpha*.4F));}
            // a phase already passed (the life is under its mark) goes dim
            for(float mark:phases(bar.getStyle()))b.draw(NOTCH,cx+(-INNER+2*INNER*mark)*s,my,s,HudBatch.alpha(meter.target<=mark?0xFF8A8A8A:0xFFFFFFFF,alpha));
            b.text(font,bar.getName().asOrderedText(),cx,y-11,1,1,HudBatch.alpha(0xFFFFFFFF,alpha),true);
            y+=19;
            if(y>=h/3)break;
        }
        b.finish();
        return true;
    }
    private BossBars(){}
}
