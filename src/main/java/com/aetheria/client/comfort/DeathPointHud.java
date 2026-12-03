package com.aetheria.client.comfort;

import com.aetheria.client.config.ClientPreferences;
import com.aetheria.client.ui.UiKit;
import com.aetheria.comfort.ComfortRules;
import com.aetheria.comfort.DeathPoint;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;

/**
 * The death-point hint: a small dark plate with a bronze rim at the top centre, a turning arrow toward the spot and the
 * distância ("Ponto de morte · 42 m"); em outra dimensão, mostra o nome da dimensão no lugar. Aparece enquanto o servidor guarda
 * o ponto (cinco minutos, ou até chegar a 4 blocos), e some junto com o HUD.
 */
@Environment(EnvType.CLIENT)
public final class DeathPointHud {
    private static DeathPoint.HintPayload point;private static long endsAt;

    public static void receive(DeathPoint.HintPayload p){
        if(p.ticks()<=0||p.dimension().isEmpty()){point=null;return;}
        point=p;endsAt=System.currentTimeMillis()+p.ticks()*50L;
    }
    public static void reset(){point=null;}
    /** Verdadeiro enquanto a dica está ligada (QA). */
    public static boolean active(){return point!=null&&System.currentTimeMillis()<endsAt;}
    public static DeathPoint.HintPayload point(){return point;}

    public static void render(DrawContext d,RenderTickCounter ticks){
        var c=MinecraftClient.getInstance();
        if(!active()||c.player==null||c.world==null||c.options.hudHidden||!ClientPreferences.get().enabled)return;
        var p=point;var font=c.textRenderer;
        boolean here=c.world.getRegistryKey().getValue().toString().equals(p.dimension());
        double dx=p.x()+.5-c.player.getX(),dz=p.z()+.5-c.player.getZ();
        if(here&&ComfortRules.near(dx,c.player.getY()-p.y(),dz))return;
        Text label=here?Text.translatable("hud.aetheria.death_point",ComfortRules.metres(dx,dz))
            :Text.translatable("hud.aetheria.death_point_elsewhere",DeathPoint.dimensionName(p.dimension()));
        int tw=font.getWidth(label),w=tw+(here?24:12),h=14,x=(d.getScaledWindowWidth()-w)/2,bars=Math.min(4,((com.aetheria.mixin.BossBarHudAccessor)c.inGameHud.getBossBarHud()).aetheria$bossBars().size()),y=(bars>0?6:3)+19*bars;
        float alpha=Math.clamp(ClientPreferences.get().opacity,.4F,1);int tone=com.aetheria.client.hud.HudBatch.alpha(0xFFFFFFFF,alpha);
        var b=com.aetheria.client.hud.HudBatch.shared();b.begin(d);
        b.panel(PANEL,x-2,y-1,x+w+2,y+h+1,8,tone);
        int tx=x+6;
        if(here){
            float yaw=c.player.getYaw(ticks.getTickDelta(true));
            b.turned(ARROW,x+10,y+h/2F,.8F,ComfortRules.arrow(dx,dz,yaw),tone);tx=x+18;
        }
        b.text(font,label.asOrderedText(),tx,y+3,1,0,com.aetheria.client.hud.HudBatch.alpha(UiKit.TEXT,alpha),true);
        b.finish();
    }
    private static final com.aetheria.client.hud.HudAtlas.Sprite PANEL=com.aetheria.client.hud.HudAtlas.get("panel"),ARROW=com.aetheria.client.hud.HudAtlas.get("arrow");

    private DeathPointHud(){}
}
