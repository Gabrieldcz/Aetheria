package com.aetheria.backpack;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.collection.DefaultedList;
import java.util.ArrayList;
import java.util.function.Supplier;

/**
 * A backpack's rows over the player's inventory, laid out as a chest. On the server the slots are a copy of the pack's
 * container component, written back onto the very stack it was opened from after every change. That stack is the one
 * on the back or in the hand: opened from the hand, its hotbar slot (or the offhand) is locked while the screen is
 * open, and if the stack there is ever no longer the same backpack (dropped, swapped, died) nothing is written and
 * no slot can be clicked; the screen closes on the next tick.
 */
public final class BackpackScreenHandler extends ScreenHandler {
    public final int rows,locked;
    private final int packSlots;
    private final SimpleInventory pack;
    private final Supplier<ItemStack> source;private final ItemStack original;

    /** Client side: an empty copy the server fills. */
    public BackpackScreenHandler(int sync,PlayerInventory player,Backpacks.OpenData data){this(sync,player,data,new SimpleInventory(BackpackTier.rowsFor(data.rows()*9)*9),null,null);}
    private BackpackScreenHandler(int sync,PlayerInventory player,Backpacks.OpenData data,SimpleInventory pack,Supplier<ItemStack> source,ItemStack original){
        super(Backpacks.SCREEN,sync);
        this.rows=BackpackTier.rowsFor(data.rows()*9);this.locked=BackpackTier.handSlot(data.locked())?data.locked():-1;this.packSlots=rows*9;
        this.pack=pack;this.source=source;this.original=original;
        for(int r=0;r<rows;r++)for(int c=0;c<9;c++)addSlot(new PackSlot(pack,c+r*9,8+c*18,18+r*18));
        int off=(rows-4)*18;
        for(int r=0;r<3;r++)for(int c=0;c<9;c++)addSlot(new Slot(player,9+r*9+c,8+c*18,103+r*18+off));
        for(int c=0;c<9;c++)addSlot(c==locked?new Locked(player,c,8+c*18,161+off):new Slot(player,c,8+c*18,161+off));
        pack.onOpen(player.player);
        if(source!=null)pack.addListener(changed->write());
    }

    /** Server side: the pack in {@code stack}, read and written through {@code source} (which must keep returning it). */
    static BackpackScreenHandler server(int sync,PlayerInventory player,int locked,Supplier<ItemStack> source,ItemStack stack){
        int cap=((BackpackItem)stack.getItem()).tier().slots();
        var c=stack.getOrDefault(DataComponentTypes.CONTAINER,ContainerComponent.DEFAULT);
        // Anything stored past the pack's size (only possible with commands) is kept, just not shown.
        int stored=(int)c.stream().count();
        var list=DefaultedList.ofSize(Math.max(cap,stored),ItemStack.EMPTY);c.copyTo(list);
        var inv=new SimpleInventory(list.size());for(int i=0;i<list.size();i++)inv.setStack(i,list.get(i));
        return new BackpackScreenHandler(sync,player,new Backpacks.OpenData(BackpackTier.rowsFor(cap),locked),inv,source,stack);
    }

    /** Index in {@link #slots} of the locked hotbar slot, -1 when none is shown. */
    public int lockedSlotIndex(){return locked>=0&&locked<9?packSlots+27+locked:-1;}
    public int packSlots(){return packSlots;}
    /** Still the same backpack where it was opened from (always true on the client). */
    public boolean valid(){
        if(source==null)return true;
        var now=source.get();return now==original&&!now.isEmpty()&&now.getItem() instanceof BackpackItem;
    }
    private void write(){
        if(source==null||!valid())return;
        var list=new ArrayList<ItemStack>(pack.size());for(var s:pack.getHeldStacks())list.add(s.copy());
        original.set(DataComponentTypes.CONTAINER,ContainerComponent.fromStacks(list));
    }

    @Override public boolean canUse(PlayerEntity p){return p.isAlive()&&valid();}
    @Override public void onSlotClick(int slot,int button,SlotActionType action,PlayerEntity p){
        if(!valid())return;
        if(locked>=0&&(slot>=0&&slot==lockedSlotIndex()||action==SlotActionType.SWAP&&button==locked))return;
        super.onSlotClick(slot,button,action,p);
    }
    @Override public boolean canInsertIntoSlot(ItemStack s,Slot slot){return !(slot instanceof Locked)&&super.canInsertIntoSlot(s,slot);}
    @Override public void onClosed(PlayerEntity p){super.onClosed(p);write();pack.onClose(p);}
    @Override public ItemStack quickMove(PlayerEntity p,int index){
        if(!valid()||index==lockedSlotIndex())return ItemStack.EMPTY;
        var from=slots.get(index);if(!from.hasStack())return ItemStack.EMPTY;
        var stack=from.getStack();var copy=stack.copy();
        if(index<packSlots){if(!insertItem(stack,packSlots,slots.size(),true))return ItemStack.EMPTY;}
        else if(!insertItem(stack,0,packSlots,false))return ItemStack.EMPTY;
        if(stack.isEmpty())from.setStack(ItemStack.EMPTY);else from.markDirty();
        return copy;
    }

    /** True for anything a backpack may hold: not another backpack, nor a shulker box or anything else that refuses nesting. */
    public static boolean storable(ItemStack s){return s.isEmpty()||!(s.getItem() instanceof BackpackItem)&&s.getItem().canBeNested();}
    public static final class PackSlot extends Slot {
        public PackSlot(Inventory inv,int index,int x,int y){super(inv,index,x,y);}
        @Override public boolean canInsert(ItemStack s){return storable(s);}
    }
    /** The hand the open pack is held in: it cannot be taken, swapped or replaced until the screen closes. */
    static final class Locked extends Slot {
        Locked(Inventory inv,int index,int x,int y){super(inv,index,x,y);}
        @Override public boolean canTakeItems(PlayerEntity p){return false;}
        @Override public boolean canInsert(ItemStack s){return false;}
    }
}
