package com.aetheria.client;

import com.aetheria.client.ui.UiKit;
import com.aetheria.network.GuideDialoguePayload;
import net.fabricmc.api.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

@Environment(EnvType.CLIENT)
public final class GuideDialogueScreen extends Screen {
    private final GuideDialoguePayload data;
    private boolean advice;
    private float scale;
    private int x, y;
    public GuideDialogueScreen(GuideDialoguePayload data) { super(Text.translatable("entity.aetheria.echo_guide")); this.data = data; }
    public GuideDialoguePayload route() { return data; }
    @Override protected void init() { scale = Math.min(1.4F, Math.min((width-16F)/420, (height-16F)/248)); x = (int)((width-420*scale)/2); y = (int)((height-248*scale)/2); }
    @Override public void render(DrawContext c, int mx, int my, float delta) {
        renderBackground(c, mx, my, delta);
        var m = c.getMatrices(); m.push(); m.translate(x,y,0); m.scale(scale,scale,1);
        UiKit.panel(c,0,0,420,248);
        UiKit.banner(c,textRenderer,title,110,12,0xFFFFE9B0);
        UiKit.text(c,textRenderer,Text.translatable("guide.aetheria.subtitle").getString(),220,20,UiKit.TEXT_MUTED);
        UiKit.wrapped(c,textRenderer,Text.translatable(advice ? "guide.aetheria.advice" : "guide.aetheria.dialogue"),20,62,380,UiKit.TEXT);
        UiKit.card(c,18,133,384,52,UiKit.TEXT_GOLD);
        UiKit.text(c,textRenderer,Text.translatable("guide.aetheria.destination").getString(),30,144,UiKit.TEXT_GOLD);
        UiKit.text(c,textRenderer,"X: "+data.destination().getX()+"   Y: "+data.destination().getY()+"   Z: "+data.destination().getZ(),30,162,UiKit.TEXT);
        UiKit.text(c,textRenderer,Text.translatable("guide.aetheria.exploration_hint").getString(),20,194,UiKit.TEXT_MUTED);
        UiKit.button(c,18,216,122,22,Text.translatable("guide.aetheria.question"),UiKit.inside((mx-x)/scale,(my-y)/scale,18,216,122,22),true);
        UiKit.button(c,278,216,122,22,Text.translatable("guide.aetheria.follow"),UiKit.inside((mx-x)/scale,(my-y)/scale,278,216,122,22),true);
        UiKit.button(c,148,216,122,22,Text.translatable("guide.aetheria.contracts"),UiKit.inside((mx-x)/scale,(my-y)/scale,148,216,122,22),true);
        m.pop();
    }
    @Override public boolean mouseClicked(double mx,double my,int button) {
        double px=(mx-x)/scale,py=(my-y)/scale;
        if(button==0&&UiKit.inside(px,py,148,216,122,22)){client.setScreen(new GuildContractScreen());return true;}
        if(button==0 && UiKit.inside(px,py,18,216,122,22)){ advice=!advice; return true; }
        if(button==0 && UiKit.inside(px,py,278,216,122,22)){ close(); return true; }
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean shouldPause() { return false; }
}
