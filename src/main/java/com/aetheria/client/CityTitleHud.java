package com.aetheria.client;
import com.aetheria.client.config.ClientPreferences;
import com.aetheria.network.CityTitlePayload;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Util;
/** Tipografia estática no alto e ao centro; envelope só de opacidade, nunca movimento de câmera. */
public final class CityTitleHud {
    private static CityTitlePayload title;
    private static long started;
    public static void reset(){title=null;}
    /** O título na tela agora, ou null (QA). */
    public static String current(){return title==null?null:title.name();}
    public static void receive(CityTitlePayload p){
        title=p;started=Util.getMeasuringTimeMs();
        var c=MinecraftClient.getInstance();if(c.player!=null&&ClientPreferences.get().enabled)c.player.playSound(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,.18F*ClientPreferences.get().opacity,.7F);
    }
    public static void render(DrawContext d,RenderTickCounter ticks){
        var c=MinecraftClient.getInstance();var pref=ClientPreferences.get();
        if(title==null||c.player==null||c.options.hudHidden||!pref.enabled)return;
        float age=(Util.getMeasuringTimeMs()-started)/1000F;if(age>=3){title=null;return;}
        float envelope=pref.reducedMotion?1:Math.min(1,Math.min(age/.5F,(3-age)/.8F));
        int alpha=(int)(255*pref.opacity*Math.clamp(envelope,0,1));if(alpha<5)return;
        int w=d.getScaledWindowWidth(),y=Math.max(45,d.getScaledWindowHeight()/4);
        // O servidor manda as palavras da própria cidade; um arquivo de idioma que conhece a cidade pelo id fala por ela no lugar.
        String name=net.minecraft.text.Text.translatableWithFallback("city.aetheria."+title.id()+".name",title.name()).getString();
        float scale=Math.min(2F,Math.max(1F,(w-20F)/Math.max(1,c.textRenderer.getWidth(name))));
        d.getMatrices().push();d.getMatrices().translate(w/2F,y,0);d.getMatrices().scale(scale,scale,1);
        d.drawCenteredTextWithShadow(c.textRenderer,name,0,0,(alpha<<24)|0xE9D7A5);d.getMatrices().pop();
        int lineY=y+24;for(var line:c.textRenderer.wrapLines(net.minecraft.text.Text.translatableWithFallback("city.aetheria."+title.id()+".subtitle",title.subtitle()),w-24)){d.drawText(c.textRenderer,line,(w-c.textRenderer.getWidth(line))/2,lineY,(alpha<<24)|0xD7DDE5,true);lineY+=10;}
    }
}
