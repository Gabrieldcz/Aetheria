package com.aetheria.accessory;

import com.aetheria.Aetheria;
import com.aetheria.gear.GemGear;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;
import java.util.*;

/**
 * Anéis e máscaras. Todo jogador tem dez espaços de anel e um espaço de máscara próprios, abertos segurando a tecla de
 * acessórios enquanto aperta a tecla do inventário (ou pelo botão de anel no inventário). Cada tipo de anel conta uma vez só,
 * não importa quantos estejam equipados, então dez anéis diferentes fazem a mão mais forte; a máscara dá um poder maior e aparece no rosto.
 * O mesmo mecanismo aplica o bônus de conjunto de uma armadura de gemas completa (gear/GemGear). Um décimo segundo espaço guarda uma mochila
 * nas costas (backpack/Backpacks), usada por cima de qualquer peitoral, mantida após a morte como os anéis e desenhada nas costas.
 */
public final class Accessories {
    public static final int RINGS=10,SIZE=RINGS+2,MASK=RINGS,BACK=RINGS+1;

    /** Um poder: modificadores de atributo, um efeito mantido ativo e um fator sobre a fome. */
    public record Power(String id,List<Mod> mods,RegistryEntry<StatusEffect> effect,float hunger,boolean mending){
        Power(String id,List<Mod> mods){this(id,mods,null,1,false);}
    }
    public record Mod(RegistryEntry<EntityAttribute> attribute,double amount,EntityAttributeModifier.Operation op){}
    private static Mod add(RegistryEntry<EntityAttribute> a,double v){return new Mod(a,v,EntityAttributeModifier.Operation.ADD_VALUE);}
    private static Mod pct(RegistryEntry<EntityAttribute> a,double v){return new Mod(a,v,EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);}

    public static final Map<String,Power> RING_POWERS=new LinkedHashMap<>();
    public static final Map<String,Power> MASK_POWERS=new LinkedHashMap<>();
    public static final Map<String,Power> SET_POWERS=new LinkedHashMap<>();
    static{
        ring(new Power("strength",List.of(add(EntityAttributes.GENERIC_ATTACK_DAMAGE,2))));
        ring(new Power("swiftness",List.of(pct(EntityAttributes.GENERIC_MOVEMENT_SPEED,.12))));
        ring(new Power("satiety",List.of(),null,.6F,false));
        ring(new Power("vitality",List.of(add(EntityAttributes.GENERIC_MAX_HEALTH,4))));
        ring(new Power("guard",List.of(add(EntityAttributes.GENERIC_ARMOR,2),add(EntityAttributes.GENERIC_ARMOR_TOUGHNESS,1))));
        ring(new Power("fortune",List.of(add(EntityAttributes.GENERIC_LUCK,2))));
        ring(new Power("miner",List.of(pct(EntityAttributes.PLAYER_BLOCK_BREAK_SPEED,.25))));
        ring(new Power("reach",List.of(add(EntityAttributes.PLAYER_BLOCK_INTERACTION_RANGE,1.5),add(EntityAttributes.PLAYER_ENTITY_INTERACTION_RANGE,1))));
        ring(new Power("leap",List.of(add(EntityAttributes.GENERIC_JUMP_STRENGTH,.1),add(EntityAttributes.GENERIC_SAFE_FALL_DISTANCE,3))));
        ring(new Power("mending",List.of(),null,1,true));
        ring(new Power("ember",List.of(),StatusEffects.FIRE_RESISTANCE,1,false));
        ring(new Power("tide",List.of(add(EntityAttributes.GENERIC_OXYGEN_BONUS,2),add(EntityAttributes.GENERIC_WATER_MOVEMENT_EFFICIENCY,.35))));
        ring(new Power("bulwark",List.of(add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,.3),add(EntityAttributes.GENERIC_EXPLOSION_KNOCKBACK_RESISTANCE,.3))));
        // Os quatro anéis elementais (forjados com as essências dos campeões, nunca vendidos): um pequeno dom do seu elemento aqui,
        // e +12% nas habilidades desse elemento via gear/ElementalGear.
        ring(new Power("living_earth",List.of(add(EntityAttributes.GENERIC_ARMOR,1),add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,.15))));
        ring(new Power("eternal_flame",List.of(add(EntityAttributes.GENERIC_ATTACK_DAMAGE,1),new Mod(EntityAttributes.GENERIC_BURNING_TIME,-.5,EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL))));
        ring(new Power("deep_tide",List.of(add(EntityAttributes.GENERIC_OXYGEN_BONUS,1),add(EntityAttributes.GENERIC_WATER_MOVEMENT_EFFICIENCY,.2))));
        ring(new Power("gale",List.of(pct(EntityAttributes.GENERIC_MOVEMENT_SPEED,.05),add(EntityAttributes.GENERIC_SAFE_FALL_DISTANCE,2))));
        mask(new Power("wolf",List.of(pct(EntityAttributes.GENERIC_MOVEMENT_SPEED,.18),add(EntityAttributes.GENERIC_JUMP_STRENGTH,.1),pct(EntityAttributes.GENERIC_ATTACK_SPEED,.1))));
        mask(new Power("bear",List.of(add(EntityAttributes.GENERIC_ATTACK_DAMAGE,3),add(EntityAttributes.GENERIC_MAX_HEALTH,6))));
        mask(new Power("owl",List.of(add(EntityAttributes.GENERIC_SAFE_FALL_DISTANCE,4)),StatusEffects.NIGHT_VISION,1,false));
        mask(new Power("fox",List.of(add(EntityAttributes.GENERIC_LUCK,3),add(EntityAttributes.PLAYER_SNEAKING_SPEED,.3)),null,.5F,false));
        mask(new Power("dragon",List.of(add(EntityAttributes.GENERIC_ATTACK_DAMAGE,2),add(EntityAttributes.GENERIC_ARMOR,2)),StatusEffects.FIRE_RESISTANCE,1,false));
        mask(new Power("kraken",List.of(add(EntityAttributes.GENERIC_WATER_MOVEMENT_EFFICIENCY,.6),pct(EntityAttributes.PLAYER_SUBMERGED_MINING_SPEED,2)),StatusEffects.WATER_BREATHING,1,false));
        // A Máscara da Convergência: +5% nas habilidades de todos os elementos, e mais +2% para cada anel elemental diferente equipado.
        mask(new Power("convergence",List.of(add(EntityAttributes.GENERIC_MAX_HEALTH,2),add(EntityAttributes.GENERIC_LUCK,1))));
        set(new Power("copper",List.of(pct(EntityAttributes.PLAYER_BLOCK_BREAK_SPEED,.15))));
        set(new Power("amethyst",List.of(pct(EntityAttributes.GENERIC_ATTACK_SPEED,.15))));
        set(new Power("emerald",List.of(add(EntityAttributes.GENERIC_LUCK,3))));
        set(new Power("topaz",List.of(pct(EntityAttributes.GENERIC_MOVEMENT_SPEED,.1),pct(EntityAttributes.PLAYER_BLOCK_BREAK_SPEED,.2))));
        set(new Power("sapphire",List.of(add(EntityAttributes.GENERIC_OXYGEN_BONUS,3),add(EntityAttributes.GENERIC_WATER_MOVEMENT_EFFICIENCY,.4))));
        set(new Power("ruby",List.of(add(EntityAttributes.GENERIC_ATTACK_DAMAGE,2))));
        set(new Power("obsidian",List.of(add(EntityAttributes.GENERIC_MAX_HEALTH,4),new Mod(EntityAttributes.GENERIC_BURNING_TIME,-.5,EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL))));
    }
    private static void ring(Power p){RING_POWERS.put(p.id(),p);}
    private static void mask(Power p){MASK_POWERS.put(p.id(),p);}
    private static void set(Power p){SET_POWERS.put(p.id(),p);}

    /** Itens de anel e máscara, por id ("ring_strength", "mask_wolf"). */
    public static final Map<String,Item> ITEMS=new LinkedHashMap<>();
    private static final Map<Item,Power> POWER_OF=new IdentityHashMap<>();
    static{
        // Os anéis elementais e a Máscara da Convergência são registrados depois de todo o resto e com ids próprios
        // ("gale_ring", "convergence_mask"): as lojas vendem tudo que se chama "ring_*" ou "mask_*", e estes só são forjados.
        for(var p:RING_POWERS.values())if(!elemental(p))register("ring_"+p.id(),new AccessoryItem(false,p.id(),new Item.Settings().maxCount(1).rarity(Rarity.UNCOMMON)),p);
        for(var p:MASK_POWERS.values())if(!elemental(p))register("mask_"+p.id(),new AccessoryItem(true,p.id(),new Item.Settings().maxCount(1).rarity(Rarity.RARE)),p);
        for(var p:RING_POWERS.values())if(elemental(p))register(p.id()+"_ring",new AccessoryItem(false,p.id(),new Item.Settings().maxCount(1).rarity(Rarity.RARE)),p);
        for(var p:MASK_POWERS.values())if(elemental(p))register(p.id()+"_mask",new AccessoryItem(true,p.id(),new Item.Settings().maxCount(1).rarity(Rarity.EPIC)),p);
    }
    private static boolean elemental(Power p){return com.aetheria.util.ElementalGearRules.RING_ELEMENT.containsKey(p.id())||p.id().equals(com.aetheria.util.ElementalGearRules.MASK);}
    private static void register(String id,Item item,Power p){Registry.register(Registries.ITEM,Identifier.of(Aetheria.MOD_ID,id),item);ITEMS.put(id,item);POWER_OF.put(item,p);}
    public static boolean ring(ItemStack s){return s.getItem() instanceof AccessoryItem a&&!a.mask();}
    public static boolean mask(ItemStack s){return s.getItem() instanceof AccessoryItem a&&a.mask();}
    public static boolean back(ItemStack s){return s.getItem() instanceof com.aetheria.backpack.BackpackItem;}

    /** Dez anéis, uma máscara e uma mochila, salvos com o jogador e mantidos após a morte. */
    public static final AttachmentType<List<ItemStack>> SLOTS=AttachmentRegistry.<List<ItemStack>>create(Identifier.of(Aetheria.MOD_ID,"accessories"),
        b->b.persistent(Codec.list(ItemStack.OPTIONAL_CODEC)).copyOnDeath().initializer(()->List.of()));

    public static final ScreenHandlerType<AccessoryScreenHandler> SCREEN=Registry.register(Registries.SCREEN_HANDLER,Identifier.of(Aetheria.MOD_ID,"accessories"),
        new ScreenHandlerType<>(AccessoryScreenHandler::new,FeatureFlags.VANILLA_FEATURES));

    /** Uma cópia viva dos espaços de um jogador; toda mudança é gravada direto de volta no jogador. */
    public static SimpleInventory inventory(ServerPlayerEntity p){
        var inv=new SimpleInventory(SIZE);var saved=p.getAttachedOrCreate(SLOTS);
        for(int i=0;i<Math.min(SIZE,saved.size());i++)inv.setStack(i,saved.get(i).copy());
        inv.addListener(changed->store(p,(SimpleInventory)changed));
        return inv;
    }
    private static void store(ServerPlayerEntity p,SimpleInventory inv){
        var list=new ArrayList<ItemStack>(SIZE);for(int i=0;i<SIZE;i++)list.add(inv.getStack(i).copy());
        var before=stack(p,MASK);var backBefore=stack(p,BACK);p.setAttached(SLOTS,List.copyOf(list));
        if(!ItemStack.areItemsEqual(before,list.get(MASK)))syncMask(p);
        if(!ItemStack.areItemsEqual(backBefore,list.get(BACK)))syncBack(p);
        apply(p);
    }
    public static ItemStack stack(PlayerEntity p,int slot){var saved=p.getAttachedOrCreate(SLOTS);return slot<saved.size()?saved.get(slot):ItemStack.EMPTY;}

    /** Troca a mochila das costas (EMPTY a retira); a pilha é guardada como veio, sem cópia. */
    public static void setBack(ServerPlayerEntity p,ItemStack pack){
        var saved=p.getAttachedOrCreate(SLOTS);var list=new ArrayList<ItemStack>(SIZE);
        for(int i=0;i<SIZE;i++)list.add(i<saved.size()?saved.get(i):ItemStack.EMPTY);
        list.set(BACK,pack);p.setAttached(SLOTS,List.copyOf(list));syncBack(p);
    }

    /** Põe um anel ou máscara da mão no primeiro espaço livre; false quando não há nenhum. */
    static boolean equip(ServerPlayerEntity p,ItemStack held){
        var inv=inventory(p);int from=mask(held)?MASK:0,to=mask(held)?MASK:RINGS-1;
        for(int i=from;i<=to;i++)if(inv.getStack(i).isEmpty()){inv.setStack(i,held.split(1));return true;}
        return false;
    }

    public static void open(ServerPlayerEntity p){
        if(p.isSpectator())return;
        p.openHandledScreen(new SimpleNamedScreenHandlerFactory((sync,playerInv,player)->new AccessoryScreenHandler(sync,playerInv,inventory(p)),Text.translatable("screen.aetheria.accessories")));
    }

    // ---------------------------------------------------------------- powers

    /** Os poderes que o jogador tem agora: cada tipo de anel uma vez, a máscara, o conjunto de armadura de gemas. */
    public static List<Power> active(PlayerEntity p){
        var out=new ArrayList<Power>();var seen=new HashSet<Power>();
        for(int i=0;i<SIZE;i++){var pw=POWER_OF.get(stack(p,i).getItem());if(pw!=null&&seen.add(pw))out.add(pw);}
        var set=fullSet(p);if(set!=null)out.add(SET_POWERS.get(set.id));
        return out;
    }
    public static GemGear.Gem fullSet(PlayerEntity p){
        GemGear.Gem gem=null;
        for(var slot:new EquipmentSlot[]{EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET}){
            var s=p.getEquippedStack(slot);if(!(s.getItem() instanceof ArmorItem))return null;
            var g=GemGear.material(s.getItem());if(g==null||gem!=null&&g!=gem)return null;gem=g;}
        return gem;
    }
    /** Ids de modificador por poder, montados uma vez em vez de duas por segundo por jogador. */
    private static final Map<Power,Identifier[]> MOD_IDS=new java.util.concurrent.ConcurrentHashMap<>();
    private static Identifier modId(String group,Power p,int i){
        return MOD_IDS.computeIfAbsent(p,pw->{var ids=new Identifier[pw.mods().size()];for(int n=0;n<ids.length;n++)ids[n]=Identifier.of(Aetheria.MOD_ID,"accessory/"+group+"_"+pw.id()+"_"+n);return ids;})[i];
    }
    /** Multiplicador de fome por jogador, renovado por apply(); addExhaustion roda a cada tick enquanto se corre ou nada. */
    private static final Map<PlayerEntity,Float> HUNGER=java.util.Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Power,String> GROUPS=new java.util.IdentityHashMap<>();
    private static String group(Power p){synchronized(GROUPS){return GROUPS.computeIfAbsent(p,pw->RING_POWERS.containsValue(pw)?"ring":MASK_POWERS.containsValue(pw)?"mask":"set");}}
    /** Ajusta os modificadores de atributo do jogador ao que ele está usando agora. */
    public static void apply(ServerPlayerEntity p){
        var on=new HashSet<>(active(p));
        for(var all:List.of(RING_POWERS,MASK_POWERS,SET_POWERS))for(var pw:all.values()){
            for(int i=0;i<pw.mods().size();i++){
                var m=pw.mods().get(i);var inst=p.getAttributeInstance(m.attribute());if(inst==null)continue;var id=modId(group(pw),pw,i);
                if(on.contains(pw)){if(!inst.hasModifier(id))inst.addTemporaryModifier(new EntityAttributeModifier(id,m.amount(),m.op()));}
                else inst.removeModifier(id);
            }
        }
        if(p.getHealth()>p.getMaxHealth())p.setHealth(p.getMaxHealth());
        float f=1;for(var pw:on)f=Math.min(f,pw.hunger());HUNGER.put(p,f);
    }
    /** A fome gasta por um jogador é multiplicada por isto (anéis de saciedade, a máscara de raposa); nunca acumula abaixo do mais forte. */
    public static float hunger(PlayerEntity p){var cached=HUNGER.get(p);if(cached!=null)return cached;float f=1;for(var pw:active(p))f=Math.min(f,pw.hunger());return f;}

    private static void tick(net.minecraft.server.MinecraftServer s){
        if(s.getTicks()%10!=0)return;
        for(var p:s.getPlayerManager().getPlayerList()){
            if(!p.isAlive())continue;
            apply(p);
            for(var pw:active(p)){
                if(pw.effect()!=null){var cur=p.getStatusEffect(pw.effect());
                    // A visão noturna pisca com menos de dez segundos restantes; mantém bem acima disso.
                    if(cur==null||cur.getDuration()<240)p.addStatusEffect(new StatusEffectInstance(pw.effect(),pw.effect()==StatusEffects.NIGHT_VISION?400:120,0,true,false,true));}
                if(pw.mending()&&s.getTicks()%80==0&&p.getHealth()<p.getMaxHealth()&&p.getHungerManager().getFoodLevel()>6)p.heal(1);
            }
        }
    }

    // ---------------------------------------------------------------- a máscara equipada, vista por todos por perto

    private static void syncMask(ServerPlayerEntity p){
        var payload=new MaskPayload(p.getId(),stack(p,MASK).copy());
        ServerPlayNetworking.send(p,payload);
        for(var other:PlayerLookup.tracking(p))if(other!=p)ServerPlayNetworking.send(other,payload);
    }

    /** Só o item é enviado, nunca o que está dentro da mochila. */
    private static BackPayload backPayload(ServerPlayerEntity p){var s=stack(p,BACK);return new BackPayload(p.getId(),s.isEmpty()?ItemStack.EMPTY:new ItemStack(s.getItem()));}
    private static void syncBack(ServerPlayerEntity p){
        var payload=backPayload(p);
        ServerPlayNetworking.send(p,payload);
        for(var other:PlayerLookup.tracking(p))if(other!=p)ServerPlayNetworking.send(other,payload);
    }

    public static void init(){
        PayloadTypeRegistry.playS2C().register(MaskPayload.ID,MaskPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(BackPayload.ID,BackPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(OpenAccessoriesPayload.ID,OpenAccessoriesPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(OpenAccessoriesPayload.ID,(payload,ctx)->ctx.server().execute(()->open(ctx.player())));
        ServerTickEvents.END_SERVER_TICK.register(Accessories::tick);
        EntityTrackingEvents.START_TRACKING.register((entity,player)->{
            if(entity instanceof ServerPlayerEntity worn&&!stack(worn,MASK).isEmpty())ServerPlayNetworking.send(player,new MaskPayload(worn.getId(),stack(worn,MASK).copy()));
            if(entity instanceof ServerPlayerEntity worn&&!stack(worn,BACK).isEmpty())ServerPlayNetworking.send(player,backPayload(worn));});
        ServerPlayConnectionEvents.JOIN.register((h,sender,server)->server.execute(()->{syncMask(h.player);syncBack(h.player);apply(h.player);}));
        ServerPlayerEvents.AFTER_RESPAWN.register((old,now,alive)->{syncMask(now);syncBack(now);apply(now);});
        // QA: nível = poderes ativos + 100 x espaços ocupados; os atributos no log.
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(net.minecraft.server.command.CommandManager.literal("aetheria").requires(src->src.hasPermissionLevel(2))
            .then(net.minecraft.server.command.CommandManager.literal("accessories").executes(c->{var p=c.getSource().getPlayerOrThrow();int worn=0;for(int i=0;i<SIZE;i++)if(!stack(p,i).isEmpty())worn++;
                p.addExperienceLevels(active(p).size()+worn*100-p.experienceLevel);
                Aetheria.LOGGER.info("[Accessories] report worn={} powers={} set={} attack={} speed={} maxHealth={} armor={} luck={} hunger={}",worn,active(p).stream().map(Power::id).toList(),fullSet(p),
                    p.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE),p.getAttributeValue(EntityAttributes.GENERIC_MOVEMENT_SPEED),p.getMaxHealth(),p.getArmor(),p.getAttributeValue(EntityAttributes.GENERIC_LUCK),hunger(p));
                return 1;}))));
        Aetheria.LOGGER.info("[Accessories] {} rings, {} masks, {} armour sets",RING_POWERS.size(),MASK_POWERS.size(),SET_POWERS.size());
    }
    private Accessories(){}
}
