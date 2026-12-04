package com.aetheria.backpack;

import com.aetheria.Aetheria;
import com.aetheria.accessory.Accessories;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.collection.DefaultedList;
import java.util.ArrayList;
import java.util.Objects;
import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * Só desenvolvimento: /packqa give <tier> | equip | toggle | open | check. "check" registra uma linha "[PackQA] PASS name detail" ou
 * "[PackQA] FAIL name detail" por checagem e uma linha final "[PackQA] DONE pass=N fail=M".
 */
public final class BackpackTestCommands {
    static final int[] EXPECTED={9,18,27,36,45,54,72};
    private static int pass,fail;

    /** Uma mochila deste nível preenchida do jeito do QA: pedregulho x64 primeiro, ferro x7, pão x3, e um diamante no último espaço. */
    static ItemStack filled(BackpackTier t){
        var s=new ItemStack(Backpacks.item(t));var list=DefaultedList.ofSize(t.slots(),ItemStack.EMPTY);
        list.set(0,new ItemStack(Items.COBBLESTONE,64));list.set(1,new ItemStack(Items.IRON_INGOT,7));list.set(2,new ItemStack(Items.BREAD,3));
        list.set(t.slots()-1,new ItemStack(Items.DIAMOND));
        s.set(DataComponentTypes.CONTAINER,ContainerComponent.fromStacks(list));return s;
    }
    static boolean filledContents(ItemStack pack,BackpackTier t){
        var c=pack.get(DataComponentTypes.CONTAINER);if(c==null)return false;
        var list=DefaultedList.ofSize(t.slots(),ItemStack.EMPTY);c.copyTo(list);
        return list.get(0).isOf(Items.COBBLESTONE)&&list.get(0).getCount()==64&&list.get(1).isOf(Items.IRON_INGOT)&&list.get(1).getCount()==7
            &&list.get(2).isOf(Items.BREAD)&&list.get(t.slots()-1).isOf(Items.DIAMOND);
    }

    public static void init(){
        CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(literal("packqa").requires(s->s.hasPermissionLevel(2))
            .then(literal("give").then(argument("tier",StringArgumentType.word()).executes(c->{
                var p=c.getSource().getPlayerOrThrow();var t=BackpackTier.byKey(StringArgumentType.getString(c,"tier"));
                if(t==null){log(c.getSource(),"[PackQA] GIVE unknown tier");return 0;}
                var s=filled(t);var inv=p.getInventory();
                if(inv.getMainHandStack().isEmpty())inv.setStack(inv.selectedSlot,s);else if(!inv.insertStack(s)){log(c.getSource(),"[PackQA] GIVE no room");return 0;}
                log(c.getSource(),"[PackQA] GIVE tier="+t.key()+" slots="+t.slots()+" used="+BackpackItem.used(s));return 1;})))
            .then(literal("equip").executes(c->{var p=c.getSource().getPlayerOrThrow();boolean ok=Backpacks.equipFromHand(p);
                log(c.getSource(),"[PackQA] EQUIP ok="+ok+" back="+Registries.ITEM.getId(Accessories.stack(p,Accessories.BACK).getItem()));return ok?1:0;}))
            .then(literal("toggle").executes(c->{var p=c.getSource().getPlayerOrThrow();Backpacks.toggle(p);
                log(c.getSource(),"[PackQA] TOGGLE back="+Registries.ITEM.getId(Accessories.stack(p,Accessories.BACK).getItem())+" hand="+Registries.ITEM.getId(p.getMainHandStack().getItem()));return 1;}))
            // Tirar das costas e vestir de novo só no servidor (sem o tempo de espaços do cliente): a mochila nunca pode sumir.
            .then(literal("cycle").executes(c->{var p=c.getSource().getPlayerOrThrow();var worn=Accessories.stack(p,Accessories.BACK).copy();
                if(worn.isEmpty()){log(c.getSource(),"[PackQA] FAIL cycle nothing worn");return 0;}
                p.getInventory().selectedSlot=4;p.getInventory().setStack(4,ItemStack.EMPTY);
                Backpacks.toggle(p);boolean off=Accessories.stack(p,Accessories.BACK).isEmpty()&&ItemStack.areEqual(p.getMainHandStack(),worn);
                Backpacks.toggle(p);boolean on=p.getMainHandStack().isEmpty()&&ItemStack.areEqual(Accessories.stack(p,Accessories.BACK),worn);
                log(c.getSource(),"[PackQA] "+(off&&on?"PASS":"FAIL")+" cycle off="+off+" on="+on);return off&&on?1:0;}))
            .then(literal("open").executes(c->{var p=c.getSource().getPlayerOrThrow();Backpacks.openBack(p);
                log(c.getSource(),"[PackQA] OPEN screen="+(p.currentScreenHandler instanceof BackpackScreenHandler h?"backpack rows="+h.rows:"none"));return 1;}))
            .then(literal("check").executes(c->{check(c.getSource());return fail==0?1:0;}))));
    }

    private static void check(ServerCommandSource src) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var p=src.getPlayerOrThrow();pass=0;fail=0;
        // Capacidade: os níveis, e os espaços que a tela de cada um realmente tem.
        var caps=new ArrayList<String>();boolean capOk=true;
        for(var t:BackpackTier.values()){
            var h=new BackpackScreenHandler(0,p.getInventory(),new Backpacks.OpenData(BackpackTier.rowsFor(t.slots()),-1));
            int shown=h.slots.size()-36;caps.add(t.key()+"="+t.slots()+"/"+shown);
            capOk&=t.slots()==EXPECTED[t.ordinal()]&&shown==t.slots()&&Backpacks.item(t).getMaxCount()==1;
        }
        result(src,"capacity",capOk,String.join(" ",caps));
        result(src,"obsidian_fireproof",Backpacks.item(BackpackTier.OBSIDIAN).getComponents().contains(DataComponentTypes.FIRE_RESISTANT),"");
        // O espaço das costas e o que a mochila equipada guarda.
        var worn=Accessories.stack(p,Accessories.BACK);
        result(src,"back_slot",worn.getItem() instanceof BackpackItem,"back="+Registries.ITEM.getId(worn.getItem()));
        if(worn.getItem() instanceof BackpackItem b)result(src,"contents_persisted",filledContents(worn,b.tier()),"tier="+b.tier().key()+" used="+BackpackItem.used(worn));
        else result(src,"contents_persisted",false,"nothing worn (run /packqa give <tier> then /packqa equip)");
        // Nesting.
        var slot=new BackpackScreenHandler.PackSlot(new SimpleInventory(1),0,0,0);boolean nest=true;
        for(var t:BackpackTier.values())nest&=!slot.canInsert(new ItemStack(Backpacks.item(t)));
        nest&=!slot.canInsert(new ItemStack(Items.SHULKER_BOX))&&!slot.canInsert(new ItemStack(Items.RED_SHULKER_BOX))&&slot.canInsert(new ItemStack(Items.COBBLESTONE));
        result(src,"nesting_refused",nest,"");
        // Receitas: couro do zero, toda melhoria mantém o conteúdo.
        var rm=p.getServer().getRecipeManager();
        var leather=rm.get(Backpacks.id(BackpackTier.LEATHER.id()));
        result(src,"recipe_leather",leather.isPresent()&&leather.get().value().getResult(p.getRegistryManager()).isOf(Backpacks.item(BackpackTier.LEATHER)),"");
        for(var t:BackpackTier.values()){
            if(t.previous()==null)continue;
            var entry=rm.get(Backpacks.id(t.id()));
            if(entry.isEmpty()||!(entry.get().value() instanceof BackpackUpgradeRecipe r)){result(src,"recipe_upgrade_"+t.key(),false,"missing");continue;}
            var mat=Registries.ITEM.get(Identifier.of(t.material()));var prev=filled(t.previous());var grid=new ArrayList<ItemStack>(9);
            for(int i=0;i<9;i++)grid.add(i==4?prev.copy():new ItemStack(mat));
            var input=CraftingRecipeInput.create(3,3,grid);
            boolean matches=r.matches(input,p.getWorld());var out=matches?r.craft(input,p.getRegistryManager()):ItemStack.EMPTY;
            boolean ok=matches&&out.isOf(Backpacks.item(t))&&Objects.equals(out.get(DataComponentTypes.CONTAINER),prev.get(DataComponentTypes.CONTAINER));
            result(src,"recipe_upgrade_"+t.key(),ok,"matches="+matches+" used="+BackpackItem.used(out));
        }
        // A tela grava de volta na pilha da mão, trava aquele espaço da barra rápida e para quando a pilha some.
        var inv=p.getInventory();int hot=8;var saved=inv.getStack(hot);
        try{
            var pack=new ItemStack(Backpacks.item(BackpackTier.COPPER));inv.setStack(hot,pack);
            var h=BackpackScreenHandler.server(0,inv,hot,()->inv.getStack(hot),pack);
            h.getSlot(0).setStack(new ItemStack(Items.DIAMOND,5));
            var c=inv.getStack(hot).get(DataComponentTypes.CONTAINER);
            result(src,"write_back",c!=null&&c.copyFirstStack().isOf(Items.DIAMOND)&&c.copyFirstStack().getCount()==5,"used="+BackpackItem.used(inv.getStack(hot)));
            h.onSlotClick(h.lockedSlotIndex(),0,SlotActionType.PICKUP,p);h.onSlotClick(h.lockedSlotIndex(),0,SlotActionType.QUICK_MOVE,p);h.onSlotClick(0,hot,SlotActionType.SWAP,p);
            result(src,"hand_slot_locked",inv.getStack(hot)==pack&&h.getCursorStack().isEmpty()&&h.getSlot(0).getStack().isOf(Items.DIAMOND),"");
            var moved=pack.copy();inv.setStack(hot,moved);
            boolean closed=!h.canUse(p);h.getSlot(1).setStack(new ItemStack(Items.EMERALD,9));
            result(src,"stale_stack_guard",closed&&BackpackItem.used(moved)==1&&BackpackItem.used(pack)==1,"canUse="+!closed+" used="+BackpackItem.used(moved));
        }finally{inv.setStack(hot,saved);}
        log(src,"[PackQA] DONE pass="+pass+" fail="+fail);
    }
    private static void result(ServerCommandSource src,String name,boolean ok,String detail){
        if(ok)pass++;else fail++;
        log(src,"[PackQA] "+(ok?"PASS ":"FAIL ")+name+(detail.isEmpty()?"":" "+detail));
    }
    private static void log(ServerCommandSource src,String line){Aetheria.LOGGER.info(line);src.sendFeedback(()->Text.literal(line),false);}
    private BackpackTestCommands(){}
}
