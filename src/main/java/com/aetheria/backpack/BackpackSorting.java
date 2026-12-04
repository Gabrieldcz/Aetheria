package com.aetheria.backpack;

import com.aetheria.accessory.Accessories;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.collection.DefaultedList;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Duas comodidades para mochilas. O botão "Organizar" da tela da mochila pede ao servidor ({@link SortPayload}) que
 * junte as pilhas da mochila aberta e as disponha por id do item, depois nome, as mais cheias primeiro. E um item apanhado quando o
 * inventário principal não tem espaço nenhum para ele vai para a mochila equipada, se ela tiver espaço (ItemEntityBackpackMixin);
 * só enquanto nenhuma outra tela estiver aberta, para que nenhuma tela aberta guarde uma cópia desatualizada da mochila.
 */
public final class BackpackSorting {
    public record SortPayload() implements CustomPayload {
        public static final Id<SortPayload> ID=new Id<>(Backpacks.id("sort_backpack"));
        public static final PacketCodec<RegistryByteBuf,SortPayload> CODEC=PacketCodec.unit(new SortPayload());
        @Override public Id<? extends CustomPayload> getId(){return ID;}
    }

    public static void init(){
        PayloadTypeRegistry.playC2S().register(SortPayload.ID,SortPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SortPayload.ID,(payload,ctx)->ctx.server().execute(()->sort(ctx.player())));
    }

    /** Organiza a mochila aberta na tela do jogador; false quando nenhuma está aberta (ou ela não é mais válida). */
    public static boolean sort(ServerPlayerEntity p){
        if(!(p.currentScreenHandler instanceof BackpackScreenHandler h)||!h.valid())return false;
        int n=h.packSlots();var items=new ArrayList<ItemStack>(n);
        for(int i=0;i<n;i++){var s=h.getSlot(i).getStack();if(!s.isEmpty())items.add(s.copy());}
        var sorted=sorted(items);
        if(sorted.size()>n)return false;
        for(int i=0;i<n;i++)h.getSlot(i).setStack(i<sorted.size()?sorted.get(i):ItemStack.EMPTY);
        h.sendContentUpdates();
        p.getWorld().playSound(null,p.getBlockPos(),SoundEvents.ITEM_BUNDLE_INSERT,SoundCategory.PLAYERS,.6F,1.1F);
        return true;
    }

    /** As pilhas juntadas (mesmo item e componentes, até o tamanho da pilha) e ordenadas por id do item, nome, depois quantidade (maior primeiro). */
    public static List<ItemStack> sorted(List<ItemStack> in){
        var out=new ArrayList<ItemStack>();
        outer:for(var s:in){if(s.isEmpty())continue;var d=s.copy();
            for(var o:out)if(ItemStack.areItemsAndComponentsEqual(o,d)&&o.getCount()<o.getMaxCount()){int move=Math.min(d.getCount(),o.getMaxCount()-o.getCount());o.increment(move);d.decrement(move);if(d.isEmpty())continue outer;}
            out.add(d);}
        out.sort(Comparator.<ItemStack,String>comparing(s->Registries.ITEM.getId(s.getItem()).toString())
            .thenComparing(s->s.getName().getString()).thenComparing(Comparator.comparingInt(ItemStack::getCount).reversed()));
        return out;
    }

    /**
     * Põe o máximo que couber de {@code stack} na mochila equipada, tirando de {@code stack}, quando o
     * inventário principal do jogador não tem espaço para nada dele. Retorna quantos itens foram movidos.
     */
    public static int storePickup(ServerPlayerEntity p,ItemStack stack){
        if(stack.isEmpty()||p.currentScreenHandler!=p.playerScreenHandler||!BackpackScreenHandler.storable(stack))return 0;
        var worn=Accessories.stack(p,Accessories.BACK);
        if(!(worn.getItem() instanceof BackpackItem b))return 0;
        var inv=p.getInventory();
        if(inv.getEmptySlot()>=0||inv.getOccupiedSlotWithRoomForStack(stack)>=0)return 0;
        int cap=b.tier().slots();var c=worn.getOrDefault(DataComponentTypes.CONTAINER,ContainerComponent.DEFAULT);
        var list=DefaultedList.ofSize(Math.max(cap,(int)c.stream().count()),ItemStack.EMPTY);c.copyTo(list);
        int before=stack.getCount();
        for(int i=0;i<cap&&!stack.isEmpty();i++){var s=list.get(i);
            if(!s.isEmpty()&&ItemStack.areItemsAndComponentsEqual(s,stack)&&s.getCount()<s.getMaxCount()){int move=Math.min(stack.getCount(),s.getMaxCount()-s.getCount());s.increment(move);stack.decrement(move);}}
        for(int i=0;i<cap&&!stack.isEmpty();i++)if(list.get(i).isEmpty())list.set(i,stack.split(Math.min(stack.getCount(),stack.getMaxCount())));
        int moved=before-stack.getCount();
        if(moved>0)worn.set(DataComponentTypes.CONTAINER,ContainerComponent.fromStacks(list));
        return moved;
    }
    private BackpackSorting(){}
}
