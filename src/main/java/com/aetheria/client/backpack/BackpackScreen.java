package com.aetheria.client.backpack;

import com.aetheria.backpack.BackpackScreenHandler;
import com.aetheria.backpack.BackpackTier;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Uma tela de baú de uma a oito fileiras: o painel generic_54 do vanilla cortado no cabeçalho, uma fileira de slots repetida por fileira
 * da mochila, e o inventário do jogador. O slot da hotbar que guarda a mochila aberta fica sombreado (está travado). O pequeno
 * botão "Organizar" no cabeçalho organiza a mochila no servidor (BackpackSorting).
 */
public final class BackpackScreen extends HandledScreen<BackpackScreenHandler> {
    private static final Identifier TEXTURE=Identifier.ofVanilla("textures/gui/container/generic_54.png");
    private final int rows;
    public BackpackScreen(BackpackScreenHandler handler,PlayerInventory inv,Text title){
        super(handler,inv,title);rows=handler.rows;backgroundHeight=BackpackTier.screenHeight(rows);playerInventoryTitleY=backgroundHeight-94;
    }
    @Override protected void init(){
        super.init();
        var label=Text.translatable("backpack.aetheria.sort");int w=Math.max(44,textRenderer.getWidth(label)+10);
        addDrawableChild(ButtonWidget.builder(label,b->net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.backpack.BackpackSorting.SortPayload()))
            .dimensions(x+backgroundWidth-w-7,y+3,w,12).tooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.translatable("backpack.aetheria.sort.tooltip"))).build());
    }
    @Override public void render(DrawContext c,int mx,int my,float delta){super.render(c,mx,my,delta);drawMouseoverTooltip(c,mx,my);}
    @Override protected void drawBackground(DrawContext c,float delta,int mx,int my){
        c.drawTexture(TEXTURE,x,y,0,0,backgroundWidth,17);
        for(int r=0;r<rows;r++)c.drawTexture(TEXTURE,x,y+17+r*18,0,17,backgroundWidth,18);
        c.drawTexture(TEXTURE,x,y+17+rows*18,0,126,backgroundWidth,96);
    }
    @Override protected void drawForeground(DrawContext c,int mx,int my){
        super.drawForeground(c,mx,my);
        int i=handler.lockedSlotIndex();if(i<0)return;var s=handler.getSlot(i);
        c.getMatrices().push();c.getMatrices().translate(0,0,300);
        c.fill(s.x,s.y,s.x+16,s.y+16,0x90301808);c.drawBorder(s.x,s.y,16,16,0xFFD8A93A);
        c.getMatrices().pop();
    }
}
