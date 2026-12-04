package com.aetheria.arsenal;

import com.google.gson.Gson;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.*;
import net.minecraft.recipe.Ingredient;
import net.minecraft.registry.*;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Arsenal original: as definições também são usadas pelas receitas, pela validação e pelo manual. */
public final class Arsenal {
    public record Spec(String id,String kind,String school,String action,double cost,int cooldown,
                       double range,float power,int duration,List<String> ingredients) {
        public String cooldownGroup() {
            return "arsenal:" + (kind.equals("consumable")?"supply":action.equals("locate")?"locate":kind);
        }
        public boolean mana() { return !kind.equals("sword"); }
        public boolean scales() { return kind.equals("sword")||kind.equals("staff")&&!Set.of("staff_nature","staff_tide").contains(action); }
        public boolean active() { return !kind.equals("armor")&&!action.equals("scope"); }
    }
    public static final List<Spec> SPECS = load();
    public static final Map<String,Item> ITEMS = new LinkedHashMap<>();
    private static final Map<Item,Spec> BY_ITEM = new IdentityHashMap<>();
    private static final Map<String,RegistryEntry<ArmorMaterial>> ARMOR = new HashMap<>();
    private static List<Spec> load() {
        try(var in=Objects.requireNonNull(Arsenal.class.getResourceAsStream("/aetheria_arsenal.json"));var reader=new InputStreamReader(in,StandardCharsets.UTF_8)) {
            var values=List.of(new Gson().fromJson(reader,Spec[].class));var ids=new HashSet<String>();
            for(var s:values)if(!s.id().matches("[a-z_]+")||!ids.add(s.id())||s.cost()<0||s.cooldown()<0||s.duration()<0||s.range()<0||s.power()<0)throw new IllegalStateException("Invalid arsenal definition: "+s);
            return values;
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    public static Identifier id(String name) { return Identifier.of("aetheria",name); }
    public static Spec spec(Item item) { return BY_ITEM.get(item); }
    public static void init() {
        BowPowerOrigin.init();
        for(var s:SPECS) {
            Item item=switch(s.kind()) {
                case "armor" -> armor(s);
                case "sword" -> new ArsenalItems.Blade(s);
                case "staff" -> new ArsenalItems.Focus(s);
                case "bow" -> new ArsenalItems.Longbow(s);
                case "consumable" -> new ArsenalItems.Supply(s);
                case "relic" -> s.action().equals("scope")?new ArsenalItems.Scope(s):new ArsenalItems.Focus(s);
                default -> throw new IllegalStateException("Unknown arsenal kind: "+s.kind());
            };
            Registry.register(Registries.ITEM,id(s.id()),item);ITEMS.put(s.id(),item);BY_ITEM.put(item,s);
        }
        ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP,id("general"))).register(e->ITEMS.values().forEach(e::add));
        ArsenalCombat.init();
    }
    private static Item armor(Spec s) {
        String family=s.action();boolean sentinel=family.equals("sentinel"),weaver=family.equals("weaver");
        var material=ARMOR.computeIfAbsent(family,k->Registry.registerReference(Registries.ARMOR_MATERIAL,id(k),new ArmorMaterial(
            Map.of(ArmorItem.Type.HELMET,sentinel?2:weaver?1:2,ArmorItem.Type.CHESTPLATE,sentinel?6:weaver?3:4,
                   ArmorItem.Type.LEGGINGS,sentinel?5:weaver?2:3,ArmorItem.Type.BOOTS,sentinel?2:1,ArmorItem.Type.BODY,4),
            weaver?22:sentinel?12:17,SoundEvents.ITEM_ARMOR_EQUIP_LEATHER,
            ()->Ingredient.fromTag(net.minecraft.registry.tag.TagKey.of(RegistryKeys.ITEM,id(k+"_repair_materials"))),
            List.of(new ArmorMaterial.Layer(id(k))),0,sentinel?.05F:0)));
        ArmorItem.Type type=switch(s.id().substring(s.id().indexOf('_')+1)) {case "helmet"->ArmorItem.Type.HELMET;case "chestplate"->ArmorItem.Type.CHESTPLATE;case "leggings"->ArmorItem.Type.LEGGINGS;case "boots"->ArmorItem.Type.BOOTS;default->throw new IllegalStateException(s.id());};
        return new ArsenalItems.Garb(s,material,type,new Item.Settings().maxDamage(type.getMaxDamage(sentinel?22:weaver?14:18)));
    }
    public static int pieces(net.minecraft.entity.LivingEntity player,String family) {
        int n=0;for(var stack:player.getArmorItems()){var s=spec(stack.getItem());if(s!=null&&s.kind().equals("armor")&&s.action().equals(family))n++;}return n;
    }
    private Arsenal() { }
}
