package com.aetheria.client.accessory;

import com.aetheria.accessory.Accessories;
import com.aetheria.accessory.AccessoryItem;
import com.aetheria.accessory.AccessoryScreenHandler;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import java.util.ArrayList;
import java.util.LinkedHashSet;

/**
 * O segundo inventário: a figura do jogador, o slot da máscara, o slot da mochila (canto superior direito) e dez slots de anel numa bandeja de veludo de joalheiro, a bolsa
 * embaixo e, ao lado, os poderes em uso agora (cada tipo de anel uma vez, a máscara, um conjunto completo de armadura de gema).
 */
public final class AccessoryScreen extends HandledScreen<AccessoryScreenHandler> {
    private static final int PANEL=0xFFC6C6C6,LIGHT=0xFFFFFFFF,SHADE=0xFF555555,EDGE=0xFF000000;
    private static final int VELVET=0xFF4A1830,VELVET_LIGHT=0xFF6E2848,GOLD=0xFFD8A93A,GOLD_DARK=0xFF8A6418;
    static final int POWERS_W=170;
    private float mouseX,mouseY;

    public AccessoryScreen(AccessoryScreenHandler handler,PlayerInventory inv,Text title){
        super(handler,inv,title);backgroundWidth=PANEL_W+4+POWERS_W;backgroundHeight=190;playerInventoryTitleY=AccessoryScreenHandler.INV_Y-11;titleY=6;
    }
    /** Os limites da tela incluem também a lista de poderes, para que visualizadores de receitas (EMI) mantenham a grade de itens fora dela. */
    private static final int PANEL_W=176;
    @Override public void render(DrawContext c,int mx,int my,float delta){
        mouseX=mx;mouseY=my;super.render(c,mx,my,delta);drawMouseoverTooltip(c,mx,my);
        // O slot das costas vazio diz para que serve (os anéis e a máscara têm seus fantasmas e o rótulo da bandeja).
        if(focusedSlot!=null&&!focusedSlot.hasStack()&&focusedSlot.inventory!=client.player.getInventory()&&focusedSlot.getIndex()==Accessories.BACK&&handler.getCursorStack().isEmpty())
            c.drawTooltip(textRenderer,Text.translatable("screen.aetheria.accessories.back"),mx,my);
    }
    @Override protected void drawBackground(DrawContext c,float delta,int mx,int my){
        panel(c,x,y,PANEL_W,backgroundHeight);
        // A figura, numa janela escura.
        inset(c,x+7,y+17,46,82,0xFF1E1A22);
        InventoryScreen.drawEntity(c,x+8,y+18,x+52,y+98,33,.0625F,mouseX,mouseY,client.player);
        // Bandeja de veludo com borda dourada sob as joias.
        int tx=x+AccessoryScreenHandler.RING_X-6,ty=y+AccessoryScreenHandler.MASK_Y-6,tw=5*18+11,th=AccessoryScreenHandler.RING_Y+38+6-AccessoryScreenHandler.MASK_Y+6;
        c.fill(tx-1,ty-1,tx+tw+1,ty+th+1,GOLD_DARK);c.fill(tx,ty,tx+tw,ty+th,GOLD);c.fill(tx+1,ty+1,tx+tw-1,ty+th-1,VELVET);
        for(int i=0;i<tw-4;i+=2)c.fill(tx+2+i,ty+2,tx+3+i,ty+3,VELVET_LIGHT);
        int rule=y+AccessoryScreenHandler.RING_Y-6;c.fill(tx+3,rule,tx+tw-3,rule+1,GOLD_DARK);
        for(var s:handler.slots){
            if(s.inventory==client.player.getInventory()){slot(c,x+s.x-1,y+s.y-1);continue;}
            jewelSlot(c,x+s.x-1,y+s.y-1);
            if(!s.hasStack()){ // um fantasma fraco do que vai ali
                var ghost=s.getIndex()==Accessories.BACK?new ItemStack(com.aetheria.backpack.Backpacks.item(com.aetheria.backpack.BackpackTier.LEATHER))
                    :new ItemStack(Accessories.ITEMS.get(s.getIndex()==Accessories.MASK?"mask_owl":"ring_fortune"));
                c.drawItem(ghost,x+s.x,y+s.y);
                c.getMatrices().push();c.getMatrices().translate(0,0,200);c.fill(x+s.x,y+s.y,x+s.x+16,y+s.y+16,0xC82A0E1C);c.getMatrices().pop();
            }
        }
        powers(c,x+PANEL_W+4,y);
    }
    @Override protected void drawForeground(DrawContext c,int mx,int my){
        c.drawText(textRenderer,title,titleX,titleY,0x404040,false);
        c.drawText(textRenderer,playerInventoryTitle,playerInventoryTitleX,playerInventoryTitleY,0x404040,false);
        // Slot da máscara à esquerda da bandeja, com o nome ao lado; o rótulo dos anéis na ponta direita da fileira.
        c.drawText(textRenderer,Text.translatable("screen.aetheria.accessories.mask"),AccessoryScreenHandler.MASK_X+21,AccessoryScreenHandler.MASK_Y+5,0xF0D9A0,false);
    }
    private void powers(DrawContext c,int px,int py){
        record Line(Text text,int color){}
        var lines=new ArrayList<Line>();var seen=new LinkedHashSet<String>();int w=POWERS_W;
        for(int i=0;i<Accessories.SIZE;i++){var s=handler.getSlot(i).getStack();
            if(s.getItem() instanceof AccessoryItem a&&seen.add((a.mask()?"mask.":"ring.")+a.power()))
                lines.add(new Line(Text.literal("• ").append(Text.translatable("accessory.aetheria."+(a.mask()?"mask.":"ring.")+a.power())),a.mask()?0x7A2A8A:0x7A4A08));}
        var set=Accessories.fullSet(client.player);
        if(set!=null)lines.add(new Line(Text.literal("• ").append(Text.translatable("gear.aetheria.set."+set.id)),0x1A6A7A));
        int rows=lines.isEmpty()?textRenderer.wrapLines(Text.translatable("screen.aetheria.accessories.none"),w-12).size():0;for(var l:lines)rows+=textRenderer.wrapLines(l.text(),w-12).size();
        int h=Math.max(44,26+rows*9+lines.size());
        c.fill(px,py,px+w,py+h,0xFF3B2A1A);c.fill(px+1,py+1,px+w-1,py+h-1,0xFFE9DDBF);c.fill(px+1,py+h-3,px+w-1,py+h-1,0xFFCDBB92);
        c.drawText(textRenderer,Text.translatable("screen.aetheria.accessories.powers"),px+6,py+6,0x5A3A18,false);
        c.fill(px+6,py+16,px+w-6,py+17,0xFFB09A70);
        int ly=py+21;
        if(lines.isEmpty()){c.drawTextWrapped(textRenderer,Text.translatable("screen.aetheria.accessories.none"),px+6,ly,w-12,0x7A6A50);return;}
        for(var l:lines){for(var part:textRenderer.wrapLines(l.text(),w-12)){c.drawText(textRenderer,part,px+6,ly,l.color(),false);ly+=9;}ly+=1;}
    }
    // Painel e slots chanfrados no estilo vanilla, desenhados no lugar de uma textura.
    static void panel(DrawContext c,int x,int y,int w,int h){
        c.fill(x+1,y,x+w-1,y+h,EDGE);c.fill(x,y+1,x+w,y+h-1,EDGE);
        c.fill(x+1,y+1,x+w-1,y+h-1,PANEL);c.fill(x+1,y+1,x+w-3,y+3,LIGHT);c.fill(x+1,y+1,x+3,y+h-3,LIGHT);
        c.fill(x+3,y+h-3,x+w-1,y+h-1,SHADE);c.fill(x+w-3,y+3,x+w-1,y+h-1,SHADE);
    }
    static void slot(DrawContext c,int x,int y){c.fill(x,y,x+18,y+18,0xFF373737);c.fill(x+1,y+1,x+18,y+18,LIGHT);c.fill(x+1,y+1,x+17,y+17,0xFF8B8B8B);}
    private static void inset(DrawContext c,int x,int y,int w,int h,int fill){c.fill(x,y,x+w,y+h,0xFF373737);c.fill(x+1,y+1,x+w,y+h,LIGHT);c.fill(x+1,y+1,x+w-1,y+h-1,fill);}
    private static void jewelSlot(DrawContext c,int x,int y){c.fill(x,y,x+18,y+18,GOLD_DARK);c.fill(x+1,y+1,x+18,y+18,GOLD);c.fill(x+1,y+1,x+17,y+17,0xFF2A0E1C);c.fill(x+2,y+2,x+16,y+3,0xFF3A1428);}
}
