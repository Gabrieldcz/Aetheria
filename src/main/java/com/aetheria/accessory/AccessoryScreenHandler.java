package com.aetheria.accessory;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;

/** Dez espaços de anel em duas fileiras abaixo dos espaços de máscara e mochila, e o inventário do jogador embaixo. */
public final class AccessoryScreenHandler extends ScreenHandler {
    public static final int RING_X=62,RING_Y=50,MASK_X=62,MASK_Y=20,BACK_X=136,BACK_Y=20,INV_Y=108;
    private final Inventory accessories;

    public AccessoryScreenHandler(int sync,PlayerInventory player){this(sync,player,new SimpleInventory(Accessories.SIZE));}
    public AccessoryScreenHandler(int sync,PlayerInventory player,Inventory slots){
        super(Accessories.SCREEN,sync);this.accessories=slots;
        for(int i=0;i<Accessories.RINGS;i++)addSlot(new Holder(slots,i,RING_X+(i%5)*18,RING_Y+(i/5)*20,false));
        addSlot(new Holder(slots,Accessories.MASK,MASK_X,MASK_Y,true));
        addSlot(new Holder(slots,Accessories.BACK,BACK_X,BACK_Y,false));
        for(int r=0;r<3;r++)for(int c=0;c<9;c++)addSlot(new Slot(player,9+r*9+c,8+c*18,INV_Y+r*18));
        for(int c=0;c<9;c++)addSlot(new Slot(player,c,8+c*18,INV_Y+58));
    }
    /** Guarda um anel (ou a máscara, ou a mochila) e nada mais. */
    static final class Holder extends Slot {
        final boolean mask;
        Holder(Inventory inv,int index,int x,int y,boolean mask){super(inv,index,x,y);this.mask=mask;}
        @Override public boolean canInsert(ItemStack s){return getIndex()==Accessories.BACK?Accessories.back(s):mask?Accessories.mask(s):Accessories.ring(s);}
        @Override public int getMaxItemCount(){return 1;}
    }
    @Override public boolean canUse(PlayerEntity p){return p.isAlive();}
    @Override public ItemStack quickMove(PlayerEntity p,int index){
        var from=this.getSlot(index);if(!from.hasStack())return ItemStack.EMPTY;
        var stack=from.getStack();var copy=stack.copy();int worn=Accessories.SIZE,end=accessories.size()+36;
        if(index<worn){if(!insertItem(stack,worn,end,true))return ItemStack.EMPTY;}
        else if(Accessories.mask(stack)){if(!insertItem(stack,Accessories.MASK,Accessories.MASK+1,false))return ItemStack.EMPTY;}
        else if(Accessories.back(stack)){if(!insertItem(stack,Accessories.BACK,Accessories.BACK+1,false))return ItemStack.EMPTY;}
        else if(Accessories.ring(stack)){if(!insertItem(stack,0,Accessories.RINGS,false))return ItemStack.EMPTY;}
        else if(index<worn+27){if(!insertItem(stack,worn+27,end,false))return ItemStack.EMPTY;}
        else if(!insertItem(stack,worn,worn+27,false))return ItemStack.EMPTY;
        if(stack.isEmpty())from.setStack(ItemStack.EMPTY);else from.markDirty();
        return copy;
    }
}
