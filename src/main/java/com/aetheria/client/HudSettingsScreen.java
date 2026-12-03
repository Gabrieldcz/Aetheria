package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
import net.fabricmc.api.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.*;
import net.minecraft.text.Text;
import java.util.function.*;

/** Os widgets padrão do Minecraft cuidam de foco, navegação por teclado e narração. */
@Environment(EnvType.CLIENT)
public final class HudSettingsScreen extends Screen {
    public HudSettingsScreen() { super(Text.translatable("screen.aetheria.hud_settings")); }
    private void toggle(String key, int x, int y, BooleanSupplier read, Consumer<Boolean> write) {
        addDrawableChild(ButtonWidget.builder(label(key, read.getAsBoolean()), b -> {
            write.accept(!read.getAsBoolean()); b.setMessage(label(key, read.getAsBoolean()));
        }).dimensions(x, y, 154, 20).build());
    }
    private static Text label(String key, boolean enabled) {
        return Text.translatable(key).append(": ").append(Text.translatable(enabled ? "options.on" : "options.off"));
    }
    @Override protected void init() {
        // Nine rows of two: on a small window they close up cleanly so every toggle stays inside the panel.
        int x=width/2-158, y=top(), p=compact()?20:22, last=y+p*8+(compact()?22:26);
        toggle("options.aetheria.hud",x,y,()->ClientPreferences.get().enabled,v->ClientPreferences.get().enabled=v);
        toggle("options.aetheria.numbers",x+162,y,()->ClientPreferences.get().numbers,v->ClientPreferences.get().numbers=v);
        // the three layouts of client/hud/HudLayout, one after the other
        addDrawableChild(ButtonWidget.builder(layoutLabel(),b->{
            var prefs=ClientPreferences.get();prefs.hudLayout=com.aetheria.client.hud.HudLayout.NAMES[(com.aetheria.client.hud.HudLayout.preset(prefs.hudLayout)+1)%com.aetheria.client.hud.HudLayout.PRESETS];b.setMessage(layoutLabel());
        }).dimensions(x,y+p,154,20).build());
        toggle("options.aetheria.reduced_motion",x+162,y+p,()->ClientPreferences.get().reducedMotion,v->ClientPreferences.get().reducedMotion=v);
        addDrawableChild(new PreferenceSlider(x,y+p*2,"options.aetheria.scale",.65,1.25,()->ClientPreferences.get().hudScale,v->ClientPreferences.get().hudScale=v.floatValue()));
        addDrawableChild(new PreferenceSlider(x+162,y+p*2,"options.aetheria.opacity",.4,1,()->ClientPreferences.get().opacity,v->ClientPreferences.get().opacity=v.floatValue()));
        toggle("options.aetheria.skill_bar",x,y+p*3,()->ClientPreferences.get().skillBar,v->ClientPreferences.get().skillBar=v);
        toggle("options.aetheria.damage_numbers",x+162,y+p*3,()->ClientPreferences.get().damageNumbers,v->ClientPreferences.get().damageNumbers=v);
        toggle("options.aetheria.camera_shake",x,y+p*4,()->ClientPreferences.get().cameraShake,v->ClientPreferences.get().cameraShake=v);
        toggle("options.aetheria.lock_on_flick",x+162,y+p*4,()->ClientPreferences.get().lockOnFlick,v->ClientPreferences.get().lockOnFlick=v);
        toggle("options.aetheria.party_hud",x,y+p*5,()->ClientPreferences.get().partyHud,v->ClientPreferences.get().partyHud=v);
        toggle("options.aetheria.dragon_hud",x+162,y+p*5,()->ClientPreferences.get().dragonHud,v->ClientPreferences.get().dragonHud=v);
        addDrawableChild(new PreferenceSlider(x,y+p*6,"options.aetheria.ambience",0,1,()->ClientPreferences.get().ambience,v->ClientPreferences.get().ambience=v.floatValue()));
        toggle("options.aetheria.aim_assist",x+162,y+p*6,()->ClientPreferences.get().aimAssist,v->ClientPreferences.get().aimAssist=v);
        toggle("options.aetheria.hit_stop",x,y+p*7,()->ClientPreferences.get().hitStop,v->ClientPreferences.get().hitStop=v);
        toggle("options.aetheria.vignette",x+162,y+p*7,()->ClientPreferences.get().lowHealthVignette,v->ClientPreferences.get().lowHealthVignette=v);
        toggle("options.aetheria.quest_tracker",x,y+p*8,()->ClientPreferences.get().questTracker,v->ClientPreferences.get().questTracker=v);
        // how much the game helps (the Traveler's Diary: marks in the corner, directions in rumors, quest hints)
        addDrawableChild(ButtonWidget.builder(hintsLabel(),b->{com.aetheria.client.journey.TravelerDiaryScreen.cycleHints();b.setMessage(hintsLabel());}).dimensions(x+162,y+p*8,154,20).build());
        // last row: the controls (pages of the diary), defaults, done
        addDrawableChild(ButtonWidget.builder(Text.translatable("ui.aetheria.diary.section.controls"),b->{ClientPreferences.save();client.setScreen(new com.aetheria.client.journey.TravelerDiaryScreen(com.aetheria.journey.DiaryRules.Section.CONTROLS));}).dimensions(x,last,102,20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("options.aetheria.defaults"),b->{ClientPreferences.defaults();clearAndInit();}).dimensions(x+107,last,102,20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"),b->close()).dimensions(x+214,last,102,20).build());
    }
    private static Text hintsLabel(){return Text.translatable("options.aetheria.hints").append(": ").append(Text.translatable("options.aetheria.hints."+ClientPreferences.get().hints));}
    private static Text layoutLabel(){return Text.translatable("options.aetheria.layout").append(": ").append(Text.translatable("options.aetheria.layout."+ClientPreferences.get().hudLayout));}
    private boolean compact(){return height<288;}
    /** Topo da primeira linha: centralizado numa janela espaçosa, logo abaixo do banner numa pequena. */
    private int top(){return compact()?28:Math.max(54,height/2-107);}
    @Override public void render(DrawContext c,int x,int y,float delta) {
        int top=top();
        renderBackground(c,x,y,delta);
        if(compact()){com.aetheria.client.ui.UiKit.panel(c,width/2-180,2,360,Math.max(60,height-4));com.aetheria.client.ui.UiKit.banner(c,textRenderer,title,width/2,6,0xFFFFE9B0);}
        else{com.aetheria.client.ui.UiKit.panel(c,width/2-180,top-50,360,284);com.aetheria.client.ui.UiKit.banner(c,textRenderer,title,width/2,top-38,0xFFFFE9B0);}
        for(var child:children())if(child instanceof net.minecraft.client.gui.Drawable d)d.render(c,x,y,delta);
    }
    @Override public void close() { ClientPreferences.save(); super.close(); }
    @Override public boolean shouldPause() { return false; }
    private static final class PreferenceSlider extends SliderWidget {
        private final String key; private final double min,max; private final Consumer<Double> setter;
        PreferenceSlider(int x,int y,String key,double min,double max,DoubleSupplier getter,Consumer<Double> setter) {
            super(x,y,154,20,Text.empty(),(getter.getAsDouble()-min)/(max-min));
            this.key=key;this.min=min;this.max=max;this.setter=setter;updateMessage();
        }
        @Override protected void updateMessage() { setMessage(Text.translatable(key).append(": "+Math.round((min+value*(max-min))*100)+"%")); }
        @Override protected void applyValue() { setter.accept(min+value*(max-min)); }
    }
}
