package com.aetheria.city;

import com.aetheria.accessory.Accessories;
import com.aetheria.gear.GemGear;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemConvertible;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potion;
import net.minecraft.potion.Potions;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.village.Merchant;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOfferList;
import net.minecraft.village.TradedItem;
import java.util.Optional;

/**
 * As lojas de Valcoroa (CapitalCity). Cada vendedor fica atrás do balcão da sua loja; falar com ele abre a
 * tela de troca com o que aquela loja vende, pago em esmeraldas (o lapidário também compra gemas de volta).
 */
public final class Shops {
    public enum Kind {
        ARMORY("armaria","Armaria Real","Armeiro","Armeira"),
        JEWELER("joalheria","Joalheria das Mil Luzes","Joalheiro","Joalheira"),
        GROCER("mercearia","Mercearia do Celeiro","Merceeiro","Merceeira"),
        ARMORER("couracaria","Couraçaria do Leão","Couraceiro","Couraceira"),
        LAPIDARY("lapidario","Lapidário e Ferramentas","Lapidário","Lapidária"),
        APOTHECARY("boticario","Boticário da Coroa","Boticário","Boticária"),
        TAVERN("taverna","Taverna do Grifo Dourado","Taverneiro","Taverneira");
        public final String id,sign,man,woman;
        Kind(String id,String sign,String man,String woman){this.id=id;this.sign=sign;this.man=man;this.woman=woman;}
        public static Kind of(String id){for(var k:values())if(k.id.equals(id))return k;return null;}
        /** The keeper's title ("%s" takes the city) and the shop's name, as language keys. */
        public String key(boolean female){return "shop.aetheria.capital."+id+(female?".f":".m");}
        public Text signText(){return Text.translatable("shop.aetheria.capital."+id+".sign");}
    }

    /** Esmeraldas por uma peça de equipamento de gema: uma base por material, proporcional a quanto metal a peça leva. */
    static int price(GemGear.Gem g,String piece){
        int base=switch(g){case COPPER->3;case AMETHYST->5;case EMERALD->9;case TOPAZ->10;case SAPPHIRE->12;case RUBY->13;case OBSIDIAN->15;};
        int mult=switch(piece){case "chestplate"->4;case "leggings"->3;case "shovel"->1;default->2;};
        return Math.min(64,base*mult);
    }
    public static TradeOfferList offers(Kind k){return offers(null,k,CityReputation.Rank.OUTSIDER);}
    public static TradeOfferList offers(net.minecraft.server.world.ServerWorld world,Kind k,CityReputation.Rank rank){
        var list=new TradeOfferList();
        switch(k){
            case ARMORY->{
                for(String piece:new String[]{"sword","bow","axe"})for(var g:GemGear.Gem.values())sell(list,price(g,piece),rank,GemGear.GEAR.get(g.id+"_"+piece),1);
                sell(list,2,rank,Items.ARROW,16);sell(list,3,rank,Items.SPECTRAL_ARROW,8);sell(list,5,rank,Items.SHIELD,1);sell(list,6,rank,Items.CROSSBOW,1);
                sell(list,12,rank,com.aetheria.registry.ModItems.HORN_OF_CALLING,1);
                if(rank.atLeast(CityReputation.Rank.CHAMPION))sell(list,8,rank,RegionalShops.cityBanner(world,CapitalCity.ID));
            }
            case ARMORER->{for(var g:GemGear.Gem.values())for(String piece:new String[]{"helmet","chestplate","leggings","boots"})sell(list,price(g,piece),rank,GemGear.GEAR.get(g.id+"_"+piece),1);}
            case JEWELER->{
                int[] ring={22,18,16,20,18,16,18,20,16,24,24,18,18};int i=0;
                for(var e:Accessories.ITEMS.entrySet()){if(e.getKey().startsWith("ring_"))sell(list,ring[i++%ring.length],rank,e.getValue(),1);}
                int[] mask={44,48,40,40,56,44};i=0;
                for(var e:Accessories.ITEMS.entrySet()){if(e.getKey().startsWith("mask_"))sell(list,mask[i++%mask.length],rank,e.getValue(),1);}
                buy(list,GemGear.RUBY,4);buy(list,GemGear.SAPPHIRE,4);buy(list,GemGear.TOPAZ,3);
            }
            case GROCER->{
                sell(list,2,rank,Items.BREAD,6);sell(list,3,rank,Items.COOKED_BEEF,4);sell(list,3,rank,Items.COOKED_PORKCHOP,4);sell(list,3,rank,Items.COOKED_SALMON,4);
                sell(list,2,rank,Items.BAKED_POTATO,8);sell(list,2,rank,Items.APPLE,6);sell(list,3,rank,Items.PUMPKIN_PIE,3);sell(list,2,rank,Items.COOKIE,12);
                sell(list,5,rank,Items.GOLDEN_CARROT,4);sell(list,4,rank,Items.CAKE,1);sell(list,1,rank,Items.SWEET_BERRIES,12);sell(list,1,rank,Items.MELON_SLICE,12);
                sell(list,2,rank,Items.HONEY_BOTTLE,2);sell(list,16,rank,Items.GOLDEN_APPLE,1);
            }
            case LAPIDARY->{
                for(String piece:new String[]{"pickaxe","shovel"})for(var g:GemGear.Gem.values())sell(list,price(g,piece),rank,GemGear.GEAR.get(g.id+"_"+piece),1);
                sell(list,6,rank,GemGear.RUBY,1);sell(list,6,rank,GemGear.SAPPHIRE,1);sell(list,5,rank,GemGear.TOPAZ,1);
                sell(list,2,rank,Items.AMETHYST_SHARD,4);sell(list,2,rank,Items.COPPER_INGOT,8);sell(list,4,rank,Items.OBSIDIAN,4);
                if(world!=null)for(var map:com.aetheria.exploration.ExplorationMaps.mapsForShop(world,CapitalCity.ID))if(!map.isEmpty())sell(list,9,rank,map);
                buy(list,GemGear.RUBY,3);buy(list,GemGear.SAPPHIRE,3);buy(list,GemGear.TOPAZ,2);buy(list,Items.DIAMOND,6);
            }
            case APOTHECARY->{
                potion(list,5,rank,Potions.HEALING);potion(list,8,rank,Potions.REGENERATION);potion(list,6,rank,Potions.SWIFTNESS);potion(list,8,rank,Potions.STRENGTH);
                potion(list,5,rank,Potions.NIGHT_VISION);potion(list,8,rank,Potions.FIRE_RESISTANCE);potion(list,6,rank,Potions.WATER_BREATHING);potion(list,10,rank,Potions.INVISIBILITY);
                sell(list,3,rank,Items.GLISTERING_MELON_SLICE,1);sell(list,2,rank,Items.GLOWSTONE_DUST,4);
            }
            case TAVERN->{
                sell(list,2,rank,Items.MUSHROOM_STEW,1);sell(list,4,rank,Items.RABBIT_STEW,1);sell(list,2,rank,Items.BEETROOT_SOUP,1);sell(list,3,rank,Items.COOKED_CHICKEN,4);
                sell(list,2,rank,Items.HONEY_BOTTLE,2);sell(list,3,rank,Items.MILK_BUCKET,1);sell(list,2,rank,Items.BREAD,6);
            }
        }
        return list;
    }
    private static void sell(TradeOfferList list,int emeralds,CityReputation.Rank rank,ItemConvertible item,int count){
        sell(list,emeralds,rank,new ItemStack(item,count));
    }
    private static void sell(TradeOfferList list,int emeralds,CityReputation.Rank rank,ItemStack stack){
        var first=new TradedItem(Items.EMERALD,Math.min(64,CityReputation.discountPrice(emeralds,rank)));
        list.add(new TradeOffer(first,Optional.empty(),stack,9999,0,0));
    }
    private static void buy(TradeOfferList list,Item item,int emeralds){list.add(new TradeOffer(new TradedItem(item,1),Optional.empty(),new ItemStack(Items.EMERALD,emeralds),9999,0,0));}
    private static void potion(TradeOfferList list,int emeralds,CityReputation.Rank rank,RegistryEntry<Potion> potion){sell(list,emeralds,rank,PotionContentsComponent.createStack(Items.POTION,potion));}

    /** Abre a tela de troca da loja de um vendedor. */
    public static void open(ServerPlayerEntity p,Entity keeper,Kind k){
        var rank=CityReputation.rank(p.getServerWorld(),CapitalCity.ID,p.getUuid());
        var m=new ShopMerchant(p,offers(p.getServerWorld(),k,rank));m.setCustomer(p);
        Text title=rank.discountPercent>0?Text.translatable("shop.aetheria.title_discount",k.signText(),rank.discountPercent):k.signText();
        m.sendOffers(p,title,0);
    }

    /** O balcão de uma loja: ofertas fixas, sem níveis, nunca acaba. */
    static final class ShopMerchant implements Merchant {
        private final TradeOfferList offers;private PlayerEntity customer;private final PlayerEntity owner;
        ShopMerchant(PlayerEntity owner,TradeOfferList offers){this.owner=owner;this.offers=offers;}
        @Override public void setCustomer(PlayerEntity p){customer=p;}
        @Override public PlayerEntity getCustomer(){return customer;}
        @Override public TradeOfferList getOffers(){return offers;}
        @Override public void setOffersFromServer(TradeOfferList list){}
        @Override public void trade(TradeOffer offer){offer.use();
            if(owner.getWorld() instanceof net.minecraft.server.world.ServerWorld w)w.playSound(null,owner.getBlockPos(),SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,net.minecraft.sound.SoundCategory.NEUTRAL,.6F,1.4F);}
        @Override public void onSellingItem(ItemStack stack){}
        @Override public int getExperience(){return 0;}
        @Override public void setExperienceFromServer(int xp){}
        @Override public boolean isLeveledMerchant(){return false;}
        @Override public SoundEvent getYesSound(){return SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;}
        @Override public boolean isClient(){return false;}
    }
    private Shops(){}
}
