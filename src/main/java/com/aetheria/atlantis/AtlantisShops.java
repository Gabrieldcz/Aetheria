package com.aetheria.atlantis;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentLevelEntry;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.*;
import net.minecraft.potion.Potions;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.village.*;
import java.util.*;

/** As quatro barracas do Mercado das Pérolas: ofertas fixas pagas em esmeraldas (e tesouros do mar comprados de volta), nunca esgotam. */
public final class AtlantisShops {
 public enum Kind{
  PEARLS("perolas","Joias de Pérola","Joalheiro","Joalheira"),
  TRIDENTS("tridentes","Arsenal das Marés","Armeiro","Armeira"),
  ABYSS("abismo","Alquimia do Abismo","Alquimista","Alquimista"),
  MAPS("mapas","Cartografia das Correntes","Cartógrafo","Cartógrafa");
  public final String id,sign,man,woman;
  Kind(String id,String sign,String man,String woman){this.id=id;this.sign=sign;this.man=man;this.woman=woman;}
  public static Kind of(String id){for(var k:values())if(k.id.equals(id))return k;return null;}
  /** The keeper's title and the stall's name, as language keys. */
  public String key(boolean female){return "shop.aetheria.atlantis."+id+(female?".f":".m");}
  public Text signText(){return Text.translatable("shop.aetheria.atlantis."+id+".sign");}
 }
 static TradeOfferList offers(ServerWorld w,Kind k){return offers(w,k,com.aetheria.city.CityReputation.Rank.OUTSIDER);}
 static TradeOfferList offers(ServerWorld w,Kind k,com.aetheria.city.CityReputation.Rank rank){
  var list=new TradeOfferList();
  switch(k){
   case PEARLS->{
    sell(list,24,rank,new ItemStack(AtlantisItems.AMULETO_DE_PEROLAS));sell(list,8,rank,new ItemStack(AtlantisItems.CONCHA_DA_MARE));
    sell(list,30,rank,new ItemStack(Items.HEART_OF_THE_SEA));sell(list,6,rank,new ItemStack(Items.NAUTILUS_SHELL));sell(list,3,rank,new ItemStack(Items.PRISMARINE_CRYSTALS,4));
    buy(list,Items.NAUTILUS_SHELL,1,2);buy(list,Items.PRISMARINE_CRYSTALS,6,1);buy(list,Items.HEART_OF_THE_SEA,1,16);
   }
   case TRIDENTS->{
    sell(list,18,rank,new ItemStack(Items.TRIDENT));
    sell(list,48,rank,trident(w,"atlantean",new Object[]{Enchantments.LOYALTY,3,Enchantments.IMPALING,5,Enchantments.UNBREAKING,3}));
    sell(list,40,rank,trident(w,"storm",new Object[]{Enchantments.CHANNELING,1,Enchantments.IMPALING,3,Enchantments.UNBREAKING,3}));
    sell(list,40,rank,trident(w,"currents",new Object[]{Enchantments.RIPTIDE,3,Enchantments.IMPALING,3,Enchantments.UNBREAKING,3}));
    sell(list,24,rank,book(w,Enchantments.IMPALING,5));sell(list,18,rank,book(w,Enchantments.LOYALTY,3));sell(list,18,rank,book(w,Enchantments.RIPTIDE,3));sell(list,20,rank,book(w,Enchantments.CHANNELING,1));
   }
   case ABYSS->{
    var helm=new ItemStack(Items.TURTLE_HELMET);enchant(w,helm,Enchantments.RESPIRATION,3);enchant(w,helm,Enchantments.AQUA_AFFINITY,1);enchant(w,helm,Enchantments.PROTECTION,4);named(helm,"coral_helm");sell(list,30,rank,helm);
    var boots=new ItemStack(Items.DIAMOND_BOOTS);enchant(w,boots,Enchantments.DEPTH_STRIDER,3);enchant(w,boots,Enchantments.FEATHER_FALLING,4);named(boots,"fin_boots");sell(list,34,rank,boots);
    sell(list,6,rank,PotionContentsComponent.createStack(Items.POTION,Potions.LONG_WATER_BREATHING));sell(list,6,rank,PotionContentsComponent.createStack(Items.POTION,Potions.LONG_NIGHT_VISION));
    sell(list,8,rank,new ItemStack(AtlantisItems.CONCHA_DA_MARE));sell(list,40,rank,new ItemStack(Items.CONDUIT));sell(list,4,rank,new ItemStack(Items.SEA_LANTERN,8));
    sell(list,18,rank,book(w,RegistryKey.of(RegistryKeys.ENCHANTMENT,net.minecraft.util.Identifier.of("aetheria","undertow")),1));
   }
   case MAPS->{
    var map=AtlantisSite.map(w);if(!map.isEmpty())sell(list,6,rank,map);
    sell(list,10,rank,new ItemStack(AtlantisItems.PEROLA_GUIA));sell(list,4,rank,new ItemStack(Items.SPYGLASS));sell(list,2,rank,new ItemStack(Items.MAP));
    sell(list,3,rank,new ItemStack(Items.PRISMARINE_BRICKS,16));sell(list,3,rank,new ItemStack(Items.DARK_PRISMARINE,16));
   }
  }
  return list;
 }
 private static Optional<net.minecraft.registry.entry.RegistryEntry.Reference<Enchantment>> entry(ServerWorld w,RegistryKey<Enchantment> key){return w.getRegistryManager().get(RegistryKeys.ENCHANTMENT).getEntry(key);}
 private static void enchant(ServerWorld w,ItemStack stack,RegistryKey<Enchantment> key,int level){entry(w,key).ifPresent(e->stack.addEnchantment(e,level));}
 @SuppressWarnings("unchecked")
 /** id: the key under item.aetheria.atlantis.trident. that names and describes it. */
 static ItemStack trident(ServerWorld w,String id,Object[] enchants){
  var stack=new ItemStack(Items.TRIDENT);for(int i=0;i<enchants.length;i+=2)enchant(w,stack,(RegistryKey<Enchantment>)enchants[i],(Integer)enchants[i+1]);
  return named(stack,"trident."+id);
 }
 private static ItemStack book(ServerWorld w,RegistryKey<Enchantment> key,int level){var e=entry(w,key);return e.isEmpty()?new ItemStack(Items.BOOK):EnchantedBookItem.forEnchantment(new EnchantmentLevelEntry(e.get(),level));}
 /** Sea gear with its own name and line of lore: item.aetheria.atlantis.<id> and .lore, translated by the reader. */
 static ItemStack named(ItemStack stack,String id){
  stack.set(DataComponentTypes.CUSTOM_NAME,Text.translatable("item.aetheria.atlantis."+id).styled(s->s.withItalic(false).withColor(Formatting.AQUA)));
  stack.set(DataComponentTypes.LORE,new LoreComponent(List.of(Text.translatable("item.aetheria.atlantis."+id+".lore").formatted(Formatting.GRAY))));return stack;
 }
 private static void sell(TradeOfferList list,int emeralds,com.aetheria.city.CityReputation.Rank rank,ItemStack stack){list.add(new TradeOffer(new TradedItem(Items.EMERALD,Math.min(64,com.aetheria.city.CityReputation.discountPrice(emeralds,rank))),Optional.empty(),stack,9999,0,0));}
 private static void buy(TradeOfferList list,Item item,int count,int emeralds){list.add(new TradeOffer(new TradedItem(item,count),Optional.empty(),new ItemStack(Items.EMERALD,emeralds),9999,0,0));}

 static void open(ServerPlayerEntity p,Kind k){
  var rank=com.aetheria.city.CityReputation.rank(p.getServerWorld(),"atlantida",p.getUuid());
  var m=new Stall(p,offers(p.getServerWorld(),k,rank));m.setCustomer(p);
  Text title=rank.discountPercent>0?Text.translatable("shop.aetheria.title_discount",k.signText(),rank.discountPercent):k.signText();
  m.sendOffers(p,title,0);
 }
 private static final class Stall implements Merchant {
  private final TradeOfferList offers;private PlayerEntity customer;private final PlayerEntity owner;
  Stall(PlayerEntity owner,TradeOfferList offers){this.owner=owner;this.offers=offers;}
  @Override public void setCustomer(PlayerEntity p){customer=p;}
  @Override public PlayerEntity getCustomer(){return customer;}
  @Override public TradeOfferList getOffers(){return offers;}
  @Override public void setOffersFromServer(TradeOfferList list){}
  @Override public void trade(TradeOffer offer){offer.use();
   if(owner.getWorld() instanceof ServerWorld w)w.playSound(null,owner.getBlockPos(),SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE,net.minecraft.sound.SoundCategory.NEUTRAL,.6F,1.3F);}
  @Override public void onSellingItem(ItemStack stack){}
  @Override public int getExperience(){return 0;}
  @Override public void setExperienceFromServer(int xp){}
  @Override public boolean isLeveledMerchant(){return false;}
  @Override public SoundEvent getYesSound(){return SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;}
  @Override public boolean isClient(){return false;}
 }
 private AtlantisShops(){}
}
