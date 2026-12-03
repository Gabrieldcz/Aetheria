package com.aetheria.client.backpack;

import com.aetheria.backpack.BackpackScreenHandler;
import com.aetheria.backpack.BackpackTier;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * A chest screen of one to eight rows, in the mod's look: the night-stone frame of the dialogue boxes, a carved socket
 * under every slot, gold and grey titles over the pack and the bag. The hotbar slot holding the open pack is shaded (it is
 * locked). The small "Organizar" button in the header sorts the pack on the server (BackpackSorting).
 */
public final class BackpackScreen extends HandledScreen<BackpackScreenHandler> {
    private final int rows;
    public BackpackScreen(BackpackScreenHandler handler,PlayerInventory inv,Text title){
        super(handler,inv,title);rows=handler.rows;backgroundHeight=BackpackTier.screenHeight(rows);playerInventoryTitleY=backgroundHeight-94;
    }
    @Override protected void init(){
        super.init();
        var label=Text.translatable("backpack.aetheria.sort");int w=Math.max(44,textRenderer.getWidth(label)+10);
        var sort=new com.aetheria.client.ui.Controls.Button(x+backgroundWidth-w-7,y+3,w,12,label,b->net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.backpack.BackpackSorting.SortPayload()));
        sort.setTooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.translatable("backpack.aetheria.sort.tooltip")));
        addDrawableChild(sort);
    }
    @Override public void render(DrawContext c,int mx,int my,float delta){super.render(c,mx,my,delta);drawMouseoverTooltip(c,mx,my);}
    @Override protected void drawBackground(DrawContext c,float delta,int mx,int my){
        com.aetheria.client.ui.UiKit.framed(c,x-4,y-4,backgroundWidth+8,backgroundHeight+8);
        for(var s:handler.slots)com.aetheria.client.ui.UiKit.slot(c,x+s.x-1,y+s.y-1,18);
    }
    @Override protected void drawForeground(DrawContext c,int mx,int my){
        c.drawText(textRenderer,title,titleX,titleY,com.aetheria.client.ui.UiKit.TEXT_GOLD,false);
        c.drawText(textRenderer,playerInventoryTitle,playerInventoryTitleX,playerInventoryTitleY,com.aetheria.client.ui.UiKit.TEXT_MUTED,false);
        int i=handler.lockedSlotIndex();if(i<0)return;var s=handler.getSlot(i);
        c.getMatrices().push();c.getMatrices().translate(0,0,300);
        c.fill(s.x,s.y,s.x+16,s.y+16,0x90301808);c.drawBorder(s.x,s.y,16,16,0xFFD8A93A);
        c.getMatrices().pop();
    }
}
