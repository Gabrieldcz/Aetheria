package com.aetheria.backpack;

import com.aetheria.Aetheria;
import com.aetheria.accessory.Accessories;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Mochilas, de couro (uma fileira) a obsidiana (oito fileiras). Uma é usada no espaço das costas da tela de acessórios,
 * por cima de qualquer peitoral; a tecla "abrir mochila" abre a equipada, a tecla "vestir/tirar" a move entre as costas
 * e a mão, e usar uma na mão a abre (agachado: veste). Toda mochila pode ser melhorada na grade de criação
 * cercando-a com oito do material seguinte, mantendo o que há dentro (BackpackUpgradeRecipe).
 */
public final class Backpacks {
    public static final Map<BackpackTier,BackpackItem> ITEMS=new EnumMap<>(BackpackTier.class);
    static{
        for(var t:BackpackTier.values()){
            var s=new Item.Settings().maxCount(1).rarity(t.ordinal()>=5?Rarity.RARE:t.ordinal()>=3?Rarity.UNCOMMON:Rarity.COMMON);
            if(t==BackpackTier.OBSIDIAN)s.fireproof();
            ITEMS.put(t,Registry.register(Registries.ITEM,id(t.id()),new BackpackItem(t,s)));
        }
    }
    public static BackpackItem item(BackpackTier t){return ITEMS.get(t);}

    /** O que o cliente precisa para montar a tela: fileiras da mochila, e o espaço do inventário travado enquanto ela está aberta (-1: nas costas). */
    public record OpenData(int rows,int locked){
        public static final PacketCodec<RegistryByteBuf,OpenData> CODEC=PacketCodec.tuple(PacketCodecs.VAR_INT,OpenData::rows,PacketCodecs.VAR_INT,OpenData::locked,OpenData::new);
    }
    public static final ExtendedScreenHandlerType<BackpackScreenHandler,OpenData> SCREEN=Registry.register(Registries.SCREEN_HANDLER,id("backpack"),
        new ExtendedScreenHandlerType<>(BackpackScreenHandler::new,OpenData.CODEC));
    public static final BackpackUpgradeRecipe.Serializer UPGRADE=Registry.register(Registries.RECIPE_SERIALIZER,id("backpack_upgrade"),new BackpackUpgradeRecipe.Serializer());

    /** Teclas apertadas no cliente: abrir a mochila equipada, e vesti-la ou tirá-la. */
    public record OpenPayload() implements CustomPayload {
        public static final Id<OpenPayload> ID=new Id<>(id("open_backpack"));
        public static final PacketCodec<RegistryByteBuf,OpenPayload> CODEC=PacketCodec.unit(new OpenPayload());
        @Override public Id<? extends CustomPayload> getId(){return ID;}
    }
    public record WearPayload() implements CustomPayload {
        public static final Id<WearPayload> ID=new Id<>(id("wear_backpack"));
        public static final PacketCodec<RegistryByteBuf,WearPayload> CODEC=PacketCodec.unit(new WearPayload());
        @Override public Id<? extends CustomPayload> getId(){return ID;}
    }

    // ---------------------------------------------------------------- opening

    public static void openBack(ServerPlayerEntity p){
        if(p.isSpectator()||!p.isAlive())return;
        var worn=Accessories.stack(p,Accessories.BACK);
        if(!Accessories.back(worn)){tell(p,"backpack.aetheria.none_worn",Formatting.RED);return;}
        open(p,worn,-1,()->Accessories.stack(p,Accessories.BACK));
    }
    public static void openHand(ServerPlayerEntity p,Hand hand){
        if(p.isSpectator()||!p.isAlive())return;
        var held=p.getStackInHand(hand);if(!Accessories.back(held))return;
        int slot=hand==Hand.MAIN_HAND?p.getInventory().selectedSlot:PlayerInventory.OFF_HAND_SLOT;
        if(p.getInventory().getStack(slot)!=held)return;
        open(p,held,slot,()->p.getInventory().getStack(slot));
    }
    private static void open(ServerPlayerEntity p,ItemStack pack,int locked,Supplier<ItemStack> source){
        var data=new OpenData(BackpackTier.rowsFor(((BackpackItem)pack.getItem()).tier().slots()),locked);
        p.openHandledScreen(new ExtendedScreenHandlerFactory<OpenData>(){
            @Override public OpenData getScreenOpeningData(ServerPlayerEntity player){return data;}
            @Override public Text getDisplayName(){return pack.getName();}
            @Override public ScreenHandler createMenu(int sync,PlayerInventory inv,PlayerEntity player){return BackpackScreenHandler.server(sync,inv,locked,source,pack);}
        });
        p.getWorld().playSound(null,p.getBlockPos(),SoundEvents.ITEM_ARMOR_EQUIP_LEATHER.value(),SoundCategory.PLAYERS,.6F,1.2F);
    }

    // ---------------------------------------------------------------- o espaço das costas

    /** Fecha antes qualquer contêiner aberto, para que nenhuma tela guarde uma cópia desatualizada do espaço das costas ou da mochila. */
    private static void closeScreens(ServerPlayerEntity p){if(p.currentScreenHandler!=p.playerScreenHandler)p.closeHandledScreen();}

    /** Põe nas costas a mochila da mão principal; false (com mensagem) quando não há nenhuma ou as costas já estão ocupadas. */
    public static boolean equipFromHand(ServerPlayerEntity p){
        if(p.isSpectator()||!p.isAlive())return false;
        closeScreens(p);
        var held=p.getMainHandStack();
        if(!Accessories.back(held)){tell(p,"backpack.aetheria.hold_one",Formatting.RED);return false;}
        if(!Accessories.stack(p,Accessories.BACK).isEmpty()){tell(p,"backpack.aetheria.already_worn",Formatting.RED);return false;}
        var pack=held.copyAndEmpty();p.setStackInHand(Hand.MAIN_HAND,ItemStack.EMPTY);Accessories.setBack(p,pack);
        p.getWorld().playSound(null,p.getBlockPos(),SoundEvents.ITEM_ARMOR_EQUIP_LEATHER.value(),SoundCategory.PLAYERS,.9F,.9F);
        p.sendMessage(Text.translatable("backpack.aetheria.equipped",pack.getName()).formatted(Formatting.GOLD),true);
        return true;
    }
    /** A tecla de vestir: tira a mochila das costas (para a mão principal vazia, senão o primeiro espaço livre) ou veste a que está na mão. */
    public static void toggle(ServerPlayerEntity p){
        if(p.isSpectator()||!p.isAlive())return;
        closeScreens(p);
        var worn=Accessories.stack(p,Accessories.BACK);
        if(worn.isEmpty()){equipFromHand(p);return;}
        var inv=p.getInventory();int to=inv.getStack(inv.selectedSlot).isEmpty()?inv.selectedSlot:inv.getEmptySlot();
        if(to<0){tell(p,"backpack.aetheria.no_room",Formatting.RED);return;}
        var pack=worn.copy();Accessories.setBack(p,ItemStack.EMPTY);inv.setStack(to,pack);
        p.getWorld().playSound(null,p.getBlockPos(),SoundEvents.ITEM_ARMOR_EQUIP_LEATHER.value(),SoundCategory.PLAYERS,.9F,1.1F);
        p.sendMessage(Text.translatable("backpack.aetheria.removed",pack.getName()).formatted(Formatting.GOLD),true);
    }
    private static void tell(ServerPlayerEntity p,String key,Formatting f){p.sendMessage(Text.translatable(key).formatted(f),true);}

    public static Identifier id(String path){return Identifier.of(Aetheria.MOD_ID,path);}

    public static void init(){
        PayloadTypeRegistry.playC2S().register(OpenPayload.ID,OpenPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(WearPayload.ID,WearPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(OpenPayload.ID,(payload,ctx)->ctx.server().execute(()->openBack(ctx.player())));
        ServerPlayNetworking.registerGlobalReceiver(WearPayload.ID,(payload,ctx)->ctx.server().execute(()->toggle(ctx.player())));
        ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP,id("general"))).register(e->ITEMS.values().forEach(e::add));
        if(net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment())BackpackTestCommands.init();
        Aetheria.LOGGER.info("[Backpacks] {} backpacks, {} to {} slots",ITEMS.size(),BackpackTier.LEATHER.slots(),BackpackTier.OBSIDIAN.slots());
    }
    private Backpacks(){}
}
