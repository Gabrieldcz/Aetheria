package com.aetheria.client;

import com.aetheria.client.ui.UiKit;
import com.aetheria.network.GuideDialoguePayload;
import net.fabricmc.api.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/**
 * The Echo Guide: a rumor it heard (also written in the Traveler's Diary) and the way to the nearest dungeon of the
 * Echoes, marked on a compass. Never coordinates: at the Normal hint level it says roughly how far.
 */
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
        // the line beside the banner ends at the frame: right-aligned, and a touch smaller when a language makes it long
        String subtitle=Text.translatable("guide.aetheria.subtitle").getString();int sw=textRenderer.getWidth(subtitle);float ss=Math.min(1F,210F/Math.max(1,sw));
        c.getMatrices().push();c.getMatrices().translate(408-sw*ss,20,0);c.getMatrices().scale(ss,ss,1);UiKit.text(c,textRenderer,subtitle,0,0,UiKit.TEXT_MUTED);c.getMatrices().pop();
        UiKit.wrapped(c,textRenderer,Text.translatable(advice ? "guide.aetheria.advice" : opening()),20,58,380,UiKit.TEXT);
        // what it heard on the road: the same words the diary keeps
        UiKit.card(c,18,118,384,70,UiKit.TEXT_GOLD);
        UiKit.text(c,textRenderer,Text.translatable("guide.aetheria.rumor_title").getString(),30,127,UiKit.TEXT_GOLD);
        Text heard=data.rumor().isEmpty()?Text.translatable("guide.aetheria.no_rumor"):Text.translatable("rumor.aetheria."+data.rumor()+".said");
        var lines=textRenderer.wrapLines(heard,360);
        for(int i=0;i<Math.min(4,lines.size());i++)c.drawText(textRenderer,lines.get(i),30,141+i*10,UiKit.TEXT,false);
        UiKit.text(c,textRenderer,hint().getString(),20,196,UiKit.TEXT_MUTED);
        UiKit.button(c,18,216,122,22,Text.translatable("guide.aetheria.question"),UiKit.inside((mx-x)/scale,(my-y)/scale,18,216,122,22),true);
        UiKit.button(c,278,216,122,22,Text.translatable("guide.aetheria.follow"),UiKit.inside((mx-x)/scale,(my-y)/scale,278,216,122,22),true);
        UiKit.button(c,148,216,122,22,Text.translatable("guide.aetheria.contracts"),UiKit.inside((mx-x)/scale,(my-y)/scale,148,216,122,22),true);
        m.pop();
    }
    /** What it says first: the compass is marked, the way is still being sensed, or nothing is within reach. */
    private String opening(){
        return switch(data.route()){
            case GuideDialoguePayload.SEARCHING->"guide.aetheria.dialogue.searching";
            case GuideDialoguePayload.NONE->"guide.aetheria.dialogue.none";
            default->"guide.aetheria.dialogue";
        };
    }
    /** The line under the rumor: how far, said vaguely (Normal only), or the old advice to follow the compass. */
    private Text hint(){
        if(data.route()!=GuideDialoguePayload.ROUTED)return Text.translatable("guide.aetheria.diary_hint");
        if(com.aetheria.client.journey.ClientDiary.hintsNormal()&&data.distance()>=0)
            return Text.translatable("guide.aetheria.distance_band",Text.translatable("diary.aetheria.band."+com.aetheria.journey.DiaryRules.band(data.distance())));
        return Text.translatable("guide.aetheria.exploration_hint");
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
