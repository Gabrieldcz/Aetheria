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
 * Rings and masks. Every player has ten ring slots and one mask slot of their own, opened with the accessory key held
 * while pressing the inventory key (or the ring button on the inventory). Each kind of ring counts once however many
 * are worn, so ten different rings make the strongest hand; a mask gives a bigger power and is drawn over the face.
 * The same engine applies the set bonus of a full suit of gem armour (gear/GemGear). A twelfth slot holds a backpack
 * on the back (backpack/Backpacks), worn over any chestplate, kept through death like the rings and drawn on the back.
 */
public final class Accessories {
    public static final int RINGS=10,SIZE=RINGS+2,MASK=RINGS,BACK=RINGS+1;

    /** One power: attribute modifiers, an effect kept on, and a factor on hunger. */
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
        // The four elemental rings (forged from the champions' essences, never sold): a small gift of their element here,
        // and +12% to abilities of that element through gear/ElementalGear.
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
        // The Mask of Convergence: +5% to abilities of every element, and +2% more for each different elemental ring worn.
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

    /** Ring and mask items, by id ("ring_strength", "mask_wolf"). */
    public static final Map<String,Item> ITEMS=new LinkedHashMap<>();
    private static final Map<Item,Power> POWER_OF=new IdentityHashMap<>();
    static{
        // The elemental rings and the Mask of Convergence are registered after everything else and under ids of their own
        // ("gale_ring", "convergence_mask"): the shops sell whatever is called "ring_*" or "mask_*", and these are only forged.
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

    /** Ten rings, a mask and a backpack, saved with the player and kept through death. */
    public static final AttachmentType<List<ItemStack>> SLOTS=AttachmentRegistry.<List<ItemStack>>create(Identifier.of(Aetheria.MOD_ID,"accessories"),
        b->b.persistent(Codec.list(ItemStack.OPTIONAL_CODEC)).copyOnDeath().initializer(()->List.of()));

    public static final ScreenHandlerType<AccessoryScreenHandler> SCREEN=Registry.register(Registries.SCREEN_HANDLER,Identifier.of(Aetheria.MOD_ID,"accessories"),
        new ScreenHandlerType<>(AccessoryScreenHandler::new,FeatureFlags.VANILLA_FEATURES));

    /** A live copy of a player's slots; every change is written straight back to the player. */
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

    /** Replaces the backpack on the back (EMPTY takes it off); the stack is stored as given, not copied. */
    public static void setBack(ServerPlayerEntity p,ItemStack pack){
        var saved=p.getAttachedOrCreate(SLOTS);var list=new ArrayList<ItemStack>(SIZE);
        for(int i=0;i<SIZE;i++)list.add(i<saved.size()?saved.get(i):ItemStack.EMPTY);
        list.set(BACK,pack);p.setAttached(SLOTS,List.copyOf(list));syncBack(p);
    }

    /** Puts a ring or mask from the hand into the first free slot; false when there is none. */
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

    /** The powers a player has now: each ring kind once, the mask, the gem armour set. */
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
    /** Modifier ids per power, built once instead of twice a second per player. */
    private static final Map<Power,Identifier[]> MOD_IDS=new java.util.concurrent.ConcurrentHashMap<>();
    private static Identifier modId(String group,Power p,int i){
        return MOD_IDS.computeIfAbsent(p,pw->{var ids=new Identifier[pw.mods().size()];for(int n=0;n<ids.length;n++)ids[n]=Identifier.of(Aetheria.MOD_ID,"accessory/"+group+"_"+pw.id()+"_"+n);return ids;})[i];
    }
    /** Hunger multiplier per player, refreshed by apply(); addExhaustion runs every tick while sprinting or swimming. */
    private static final Map<PlayerEntity,Float> HUNGER=java.util.Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Power,String> GROUPS=new java.util.IdentityHashMap<>();
    private static String group(Power p){synchronized(GROUPS){return GROUPS.computeIfAbsent(p,pw->RING_POWERS.containsValue(pw)?"ring":MASK_POWERS.containsValue(pw)?"mask":"set");}}
    /** Brings the player's attribute modifiers in line with what they wear now. */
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
    /** Hunger drawn by a player is multiplied by this (rings of satiety, the fox mask); never stacks below the strongest. */
    public static float hunger(PlayerEntity p){var cached=HUNGER.get(p);if(cached!=null)return cached;float f=1;for(var pw:active(p))f=Math.min(f,pw.hunger());return f;}

    private static void tick(net.minecraft.server.MinecraftServer s){
        if(s.getTicks()%10!=0)return;
        for(var p:s.getPlayerManager().getPlayerList()){
            if(!p.isAlive())continue;
            apply(p);
            for(var pw:active(p)){
                if(pw.effect()!=null){var cur=p.getStatusEffect(pw.effect());
                    // Night vision flickers under ten seconds left; keep it well above that.
                    if(cur==null||cur.getDuration()<240)p.addStatusEffect(new StatusEffectInstance(pw.effect(),pw.effect()==StatusEffects.NIGHT_VISION?400:120,0,true,false,true));}
                if(pw.mending()&&s.getTicks()%80==0&&p.getHealth()<p.getMaxHealth()&&p.getHungerManager().getFoodLevel()>6)p.heal(1);
            }
        }
    }

    // ---------------------------------------------------------------- the worn mask, seen by everyone near

    private static void syncMask(ServerPlayerEntity p){
        var payload=new MaskPayload(p.getId(),stack(p,MASK).copy());
        ServerPlayNetworking.send(p,payload);
        for(var other:PlayerLookup.tracking(p))if(other!=p)ServerPlayNetworking.send(other,payload);
    }

    /** Only the item goes out, never what is inside the pack. */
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
        // QA: level = active powers + 100 x worn slots; the attributes in the log.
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
