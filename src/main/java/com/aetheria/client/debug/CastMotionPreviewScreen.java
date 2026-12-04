package com.aetheria.client.debug;

import com.aetheria.character.CharacterCatalog;
import net.fabricmc.api.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.text.Text;

/** Sonda de renderização de cliente descartável, nunca aberta a partir de um menu do jogo. */
@Environment(EnvType.CLIENT)
final class CastMotionPreviewScreen extends Screen {
    private final CharacterCatalog.Ability ability;
    CastMotionPreviewScreen(CharacterCatalog.Ability ability) { super(Text.literal("QA — movimentos de conjuração"));this.ability=ability; }
    @Override public void render(DrawContext c,int mouseX,int mouseY,float delta) {
        c.fill(0,0,width,height,0xff151e2b);
        c.drawCenteredTextWithShadow(textRenderer,ability.name()+" · "+com.aetheria.util.CastMotion.style(ability.effect()),width/2,20,0xffe4c78f);
        c.drawCenteredTextWithShadow(textRenderer,"Prévia do modelo — não comprova acerto nem sincronização de rede",width/2,36,0xffaab9cb);
        if(client!=null&&client.player!=null){
            var held=client.player.getMainHandStack();
            try{
                if(com.aetheria.util.CastMotion.style(ability.effect())==com.aetheria.util.CastMotion.Style.BOW)client.player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND,new net.minecraft.item.ItemStack(net.minecraft.item.Items.BOW));
                InventoryScreen.drawEntity(c,width/2-120,55,width/2+120,height-20,Math.round(height*.31F),0,width/2F-30,height*.5F,client.player);
            }finally{client.player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND,held);}
        }
    }
    @Override public boolean shouldPause() { return false; }
}
