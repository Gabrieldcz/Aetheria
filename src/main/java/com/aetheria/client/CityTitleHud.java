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
    private static final com.aetheria.client.hud.HudAtlas.Sprite HAZE=com.aetheria.client.hud.HudAtlas.get("haze"),FLOURISH=com.aetheria.client.hud.HudAtlas.get("flourish");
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
        var font=c.textRenderer;int nameWidth=font.getWidth(name);
        float scale=Math.min(2F,Math.max(1F,(w-20F)/Math.max(1,nameWidth)));
        var lines=font.wrapLines(net.minecraft.text.Text.translatableWithFallback("city.aetheria."+title.id()+".subtitle",title.subtitle()),Math.min(w-24,300));
        int widest=Math.round(nameWidth*scale);for(var line:lines)widest=Math.max(widest,font.getWidth(line));
        // The card: a soft haze so the words stand on any sky, the name, a flourish, the city's line.
        float bottom=y+9*scale+14+lines.size()*10;
        // Over a locked target's frame the card steps back to a shadow of itself, so the target's bar stays readable
        // for the 3 seconds the name is up (F6 leftover); the frame is also drawn after the card.
        float[] f=LockOn.frame();
        if(f!=null&&f[0]<w/2F+widest*.5F+12&&f[2]>w/2F-widest*.5F-12&&f[1]<bottom+6&&f[3]>y-6)alpha=(int)(alpha*.3F);
        if(alpha<5)return;
        var b=com.aetheria.client.hud.HudBatch.shared();b.begin(d);
        b.stretch(HAZE,w/2F-widest*.5F-46,y-16,w/2F+widest*.5F+46,bottom+12,alpha<<24|0xFFFFFF);
        b.text(font,name,w/2F,y,scale,1,(alpha<<24)|0xF0DCA4,true);
        b.draw(FLOURISH,w/2F,y+9*scale+5,Math.min(1.2F,Math.max(.7F,widest/120F)),alpha<<24|0xFFFFFF);
        float lineY=y+9*scale+13;for(var line:lines){b.text(font,line,w/2F,lineY,1,1,(alpha<<24)|0xD7DDE5,true);lineY+=10;}
        b.finish();
    }
}
