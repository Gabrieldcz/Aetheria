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
 * As fileiras de uma mochila sobre o inventário do jogador, dispostas como um baú. No servidor os espaços são uma cópia do
 * componente de contêiner da mochila, gravada de volta na mesma pilha de onde foi aberta a cada mudança. Essa pilha é a que
 * está nas costas ou na mão: aberta pela mão, seu espaço na barra rápida (ou a mão secundária) fica travado enquanto a tela está
 * aberta, e se a pilha ali deixar de ser a mesma mochila (largada, trocada, morte) nada é gravado e
 * nenhum espaço pode ser clicado; a tela fecha no próximo tick.
 */
public final class BackpackScreenHandler extends ScreenHandler {
    public final int rows,locked;
    private final int packSlots;
    private final SimpleInventory pack;
    private final Supplier<ItemStack> source;private final ItemStack original;

    /** Lado do cliente: uma cópia vazia que o servidor preenche. */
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

    /** Lado do servidor: a mochila em {@code stack}, lida e gravada por meio de {@code source} (que deve continuar devolvendo-a). */
    static BackpackScreenHandler server(int sync,PlayerInventory player,int locked,Supplier<ItemStack> source,ItemStack stack){
        int cap=((BackpackItem)stack.getItem()).tier().slots();
        var c=stack.getOrDefault(DataComponentTypes.CONTAINER,ContainerComponent.DEFAULT);
        // Qualquer coisa guardada além do tamanho da mochila (só possível com comandos) é mantida, só não aparece.
        int stored=(int)c.stream().count();
        var list=DefaultedList.ofSize(Math.max(cap,stored),ItemStack.EMPTY);c.copyTo(list);
        var inv=new SimpleInventory(list.size());for(int i=0;i<list.size();i++)inv.setStack(i,list.get(i));
        return new BackpackScreenHandler(sync,player,new Backpacks.OpenData(BackpackTier.rowsFor(cap),locked),inv,source,stack);
    }

    /** Índice em {@link #slots} do espaço travado da barra rápida, -1 quando nenhum é mostrado. */
    public int lockedSlotIndex(){return locked>=0&&locked<9?packSlots+27+locked:-1;}
    public int packSlots(){return packSlots;}
    /** Ainda é a mesma mochila no lugar de onde foi aberta (sempre true no cliente). */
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

    /** True para tudo que uma mochila pode guardar: não outra mochila, nem caixa de shulker ou qualquer coisa que recuse aninhamento. */
    public static boolean storable(ItemStack s){return s.isEmpty()||!(s.getItem() instanceof BackpackItem)&&s.getItem().canBeNested();}
    public static final class PackSlot extends Slot {
        public PackSlot(Inventory inv,int index,int x,int y){super(inv,index,x,y);}
        @Override public boolean canInsert(ItemStack s){return storable(s);}
    }
    /** A mão que segura a mochila aberta: não pode ser tirada, trocada nem substituída até a tela fechar. */
    static final class Locked extends Slot {
        Locked(Inventory inv,int index,int x,int y){super(inv,index,x,y);}
        @Override public boolean canTakeItems(PlayerEntity p){return false;}
        @Override public boolean canInsert(ItemStack s){return false;}
    }
}
