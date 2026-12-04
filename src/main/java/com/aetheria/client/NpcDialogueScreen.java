package com.aetheria.client;
import com.aetheria.network.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
public final class NpcDialogueScreen extends Screen {
    private final NpcDialoguePayload data;
    public NpcDialogueScreen(NpcDialoguePayload data){super(Text.literal(data.name()));this.data=data;}
    public NpcDialoguePayload dialogue(){return data;}
    public void action(String action){ClientPlayNetworking.send(new NpcActionPayload(data.entity(),data.page(),data.quest(),action));}
    @Override protected void init(){
        int x=width/2-180,y=height/2+55;
        var accept=addDrawableChild(ButtonWidget.builder(Text.translatable("ui.aetheria.dialogue.accept"),b->action("accept")).dimensions(x,y,110,22).build());accept.active=data.state().equals("AVAILABLE");
        addDrawableChild(ButtonWidget.builder(Text.translatable("ui.aetheria.dialogue.decline"),b->close()).dimensions(x+125,y,110,22).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("ui.aetheria.dialogue.continue"),b->action(data.state().equals("COMPLETED")?"claim":"next")).dimensions(x+250,y,110,22).build());
    }
    @Override public void render(DrawContext c,int mx,int my,float dt){
        renderBackground(c,mx,my,dt);int x=width/2-195,y=height/2-90;
        com.aetheria.client.ui.UiKit.panel(c,x,y,390,180);
        c.drawTextWithShadow(textRenderer,title,x+16,y+12,0xffe5bc77);
        var q=com.aetheria.quests.Quests.byId(data.quest()).orElse(null);
        c.drawTextWithShadow(textRenderer,q==null?Text.translatable("ui.aetheria.dialogue.listening").getString():q.title(),x+16,y+32,0xffb5c6d5);
        c.drawTextWrapped(textRenderer,Text.literal(data.text()),x+16,y+58,358,0xffeeeeee);
        for(var child:children())if(child instanceof net.minecraft.client.gui.Drawable drawable)drawable.render(c,mx,my,dt);
    }
    @Override public boolean shouldPause(){return false;}
}
