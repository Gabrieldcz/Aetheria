package com.aetheria.client;

import com.aetheria.client.ui.UiKit;
import net.fabricmc.api.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import java.util.*;

/** Todas as teclas do Aetheria como estão atribuídas agora, mais as ações que não têm tecla própria. */
@Environment(EnvType.CLIENT)
public final class KeyGuideScreen extends Screen {
    /** Ações de mouse e de modificador que o menu de controles não consegue mostrar. */
    static final String[] TIPS={"guide.aetheria.tip.backpack","guide.aetheria.tip.trees","guide.aetheria.tip.veins","guide.aetheria.tip.harvest","guide.aetheria.tip.accessories","guide.aetheria.tip.dodge","guide.aetheria.tip.lock_switch","guide.aetheria.tip.sets","guide.aetheria.tip.clan","guide.aetheria.tip.waystones","guide.aetheria.tip.services","guide.aetheria.tip.dummy","guide.aetheria.tip.horn","guide.aetheria.tip.remap"};
    private final Screen parent;private int scroll,contentHeight;
    public KeyGuideScreen(Screen parent){super(Text.translatable("screen.aetheria.key_guide"));this.parent=parent;}
    static List<KeyBinding> bindings(){
        var list=new ArrayList<KeyBinding>();
        for(var k:MinecraftClient.getInstance().options.allKeys)if("category.aetheria".equals(k.getCategory()))list.add(k);
        return list;
    }
    private int panelWidth(){return Math.min(width-16,460);}
    private int panelHeight(){return Math.min(height-16,300);}
    @Override public void render(DrawContext c,int mx,int my,float delta){
        renderBackground(c,mx,my,delta);
        int w=panelWidth(),h=panelHeight(),x=(width-w)/2,y=(height-h)/2;
        UiKit.panel(c,x,y,w,h);
        UiKit.banner(c,textRenderer,title,width/2,y+8,0xFFFFE9B0);
        int top=y+46,bottom=y+h-22;
        c.enableScissor(x+6,top,x+w-6,bottom);
        int col=(w-36)/2,row=13,cy=top+4-scroll;
        var keys=bindings();
        for(int i=0;i<keys.size();i++){
            var k=keys.get(i);int kx=x+14+(i%2)*(col+8),ky=cy+(i/2)*row;
            String cap=k.getBoundKeyLocalizedText().getString();if(k.isUnbound())cap="—";
            int capW=Math.min(54,Math.max(18,textRenderer.getWidth(cap)+8));
            c.fill(kx,ky,kx+capW,ky+11,0xFF0B1210);c.drawBorder(kx,ky,capW,11,k.isUnbound()?0xFF5A4A4A:UiKit.BORDER);
            c.drawText(textRenderer,textRenderer.trimToWidth(cap,capW-4),kx+(capW-Math.min(capW-4,textRenderer.getWidth(cap)))/2,ky+2,UiKit.TEXT_GOLD,false);
            String name=Text.translatable(k.getTranslationKey()).getString();
            int room=col-capW-6;if(textRenderer.getWidth(name)>room)name=textRenderer.trimToWidth(name,room-textRenderer.getWidth("…"))+"…";
            c.drawText(textRenderer,name,kx+capW+5,ky+2,UiKit.TEXT,false);
        }
        int ty=cy+((keys.size()+1)/2)*row+8;
        UiKit.divider(c,x+14,ty,w-28);ty+=6;
        c.drawText(textRenderer,Text.translatable("guide.aetheria.tips"),x+14,ty,UiKit.TEXT_GOLD,false);ty+=12;
        for(String tip:TIPS){
            var lines=textRenderer.wrapLines(Text.translatable(tip),w-40);
            UiKit.diamond(c,x+17,ty+3,2,UiKit.BORDER);
            for(var line:lines){c.drawText(textRenderer,line,x+24,ty,UiKit.TEXT_MUTED,false);ty+=10;}
            ty+=2;
        }
        contentHeight=ty+scroll-top;
        c.disableScissor();
        int maxScroll=Math.max(0,contentHeight-(bottom-top));
        if(maxScroll>0)UiKit.centered(c,textRenderer,Text.translatable("guide.aetheria.scroll").getString(),width/2,bottom+6,UiKit.TEXT_MUTED);
        else UiKit.centered(c,textRenderer,Text.translatable("guide.aetheria.close").getString(),width/2,bottom+6,UiKit.TEXT_MUTED);
    }
    @Override public boolean mouseScrolled(double mx,double my,double h,double v){
        scroll=Math.clamp(scroll-(int)(v*12),0,Math.max(0,contentHeight-(panelHeight()-68)));return true;
    }
    @Override public void close(){client.setScreen(parent);}
    @Override public boolean shouldPause(){return false;}
}
