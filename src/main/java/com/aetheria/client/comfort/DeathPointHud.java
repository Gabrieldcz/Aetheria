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
import net.minecraft.util.math.RotationAxis;

/**
 * A dica do ponto de morte: uma pequena pílula escura com borda dourada no alto e ao centro, uma seta que gira em direção ao local e a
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
        int tw=font.getWidth(label),w=tw+(here?24:12),h=14,x=(d.getScaledWindowWidth()-w)/2,y=3+19*Math.min(4,((com.aetheria.mixin.BossBarHudAccessor)c.inGameHud.getBossBarHud()).aetheria$bossBars().size());
        d.fill(x+1,y+2,x+w+1,y+h+2,UiKit.PANEL_SHADOW);
        d.fillGradient(x,y,x+w,y+h,UiKit.PANEL_TOP,UiKit.PANEL_BOTTOM);
        d.drawBorder(x,y,w,h,UiKit.BORDER);
        int tx=x+6;
        if(here){
            float yaw=c.player.getYaw(ticks.getTickDelta(true));
            arrow(d,x+10,y+h/2F,ComfortRules.arrow(dx,dz,yaw));tx=x+18;
        }
        d.drawText(font,label,tx,y+3,UiKit.TEXT,true);
    }

    /** Uma seta de 7 pixels centrada em (cx, cy), apontando para cima quando {@code degrees} é 0, girando no sentido horário. */
    private static void arrow(DrawContext d,float cx,float cy,float degrees){
        var m=d.getMatrices();m.push();m.translate(cx,cy,0);m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(degrees));
        int gold=UiKit.TEXT_GOLD;
        for(int row=0;row<4;row++)d.fill(-row,-4+row,row+1,-3+row,gold);
        d.fill(-1,0,2,4,gold);
        m.pop();
    }
    private DeathPointHud(){}
}
