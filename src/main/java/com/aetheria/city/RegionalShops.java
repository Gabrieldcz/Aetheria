package com.aetheria.city;

import com.aetheria.Aetheria;
import com.aetheria.atlantis.AtlantisItems;
import com.aetheria.backpack.BackpackTier;
import com.aetheria.backpack.Backpacks;
import com.aetheria.city.CityReputation.Rank;
import com.aetheria.gear.GemGear;
import net.minecraft.block.entity.BannerPattern;
import net.minecraft.block.entity.BannerPatterns;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BannerPatternsComponent;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentLevelEntry;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.EnchantedBookItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemConvertible;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potion;
import net.minecraft.potion.Potions;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Identifier;
import net.minecraft.village.Merchant;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOfferList;
import net.minecraft.village.TradedItem;

import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

/**
 * Telas de Mercador especializadas para as quatro cidades regionais (Limiar, Vidral, Forjaluto, Maré-Vela),
 * integrando os descontos de {@link CityReputation}, recompras regionais e mercadorias especiais liberadas por posto.
 */
public final class RegionalShops {
    public enum Kind {
        // Limiar
        LIMIAR_PROVISIONS("limiar_provisions", "limiar", "shop.aetheria.limiar_provisions", "role.aetheria.provisioner.m", "role.aetheria.provisioner.f"),
        LIMIAR_APOTHECARY("limiar_apothecary", "limiar", "shop.aetheria.limiar_apothecary", "role.aetheria.apothecary.m", "role.aetheria.apothecary.f"),
        LIMIAR_ARMORER("limiar_armorer", "limiar", "shop.aetheria.limiar_armorer", "role.aetheria.armorer.m", "role.aetheria.armorer.f"),
        // Vidral
        VIDRAL_CRYSTALS("vidral_crystals", "vidral", "shop.aetheria.vidral_crystals", "role.aetheria.crystalier.m", "role.aetheria.crystalier.f"),
        VIDRAL_SCHOLAR("vidral_scholar", "vidral", "shop.aetheria.vidral_scholar", "role.aetheria.scholar.m", "role.aetheria.scholar.f"),
        VIDRAL_ALCHEMIST("vidral_alchemist", "vidral", "shop.aetheria.vidral_alchemist", "role.aetheria.alchemist.m", "role.aetheria.alchemist.f"),
        // Forjaluto
        FORJALUTO_FORGE("forjaluto_forge", "forjaluto", "shop.aetheria.forjaluto_forge", "role.aetheria.forgemaster.m", "role.aetheria.forgemaster.f"),
        FORJALUTO_INSCRIPTIONS("forjaluto_inscriptions", "forjaluto", "shop.aetheria.forjaluto_inscriptions", "role.aetheria.runesmith.m", "role.aetheria.runesmith.f"),
        FORJALUTO_MINERS("forjaluto_miners", "forjaluto", "shop.aetheria.forjaluto_miners", "role.aetheria.quartermaster.m", "role.aetheria.quartermaster.f"),
        // Maré-Vela
        MARE_VELA_HARBOR("mare_vela_harbor", "mare_vela", "shop.aetheria.mare_vela_harbor", "role.aetheria.harbormonger.m", "role.aetheria.harbormonger.f"),
        MARE_VELA_CARTOGRAPHER("mare_vela_cartographer", "mare_vela", "shop.aetheria.mare_vela_cartographer", "role.aetheria.cartographer.m", "role.aetheria.cartographer.f"),
        MARE_VELA_SHIPWRIGHT("mare_vela_shipwright", "mare_vela", "shop.aetheria.mare_vela_shipwright", "role.aetheria.shipwright.m", "role.aetheria.shipwright.f");

        public final String id;
        public final String city;
        public final String titleKey;
        public final String manKey;
        public final String womanKey;

        Kind(String id, String city, String titleKey, String manKey, String womanKey) {
            this.id = id;
            this.city = city;
            this.titleKey = titleKey;
            this.manKey = manKey;
            this.womanKey = womanKey;
        }

        public static Kind of(String id) {
            if (id == null) return null;
            for (Kind k : values()) if (k.id.equals(id)) return k;
            return null;
        }

        public static List<Kind> forCity(String city) {
            return switch (city) {
                case "limiar" -> List.of(LIMIAR_PROVISIONS, LIMIAR_APOTHECARY, LIMIAR_ARMORER);
                case "vidral" -> List.of(VIDRAL_CRYSTALS, VIDRAL_SCHOLAR, VIDRAL_ALCHEMIST);
                case "forjaluto" -> List.of(FORJALUTO_FORGE, FORJALUTO_INSCRIPTIONS, FORJALUTO_MINERS);
                case "mare_vela" -> List.of(MARE_VELA_HARBOR, MARE_VELA_CARTOGRAPHER, MARE_VELA_SHIPWRIGHT);
                default -> List.of();
            };
        }

        public static Kind pickForCity(String city, int index) {
            var list = forCity(city);
            if (list.isEmpty()) return null;
            return list.get(Math.floorMod(index, list.size()));
        }
    }

    /** Fornecedor opcional de mapa de explorador, ligado pelos ExplorationMaps da Fase 7. */
    private static volatile BiFunction<ServerWorld, String, List<ItemStack>> mapSupplier = (w, shopId) -> List.of();

    public static void setMapSupplier(BiFunction<ServerWorld, String, List<ItemStack>> supplier) {
        mapSupplier = supplier != null ? supplier : (w, s) -> List.of();
    }

    public static TradeOfferList offers(ServerWorld world, Kind kind, Rank rank) {
        TradeOfferList list = new TradeOfferList();
        switch (kind) {
            case LIMIAR_PROVISIONS -> {
                sell(list, 2, rank, Items.BREAD, 6);
                sell(list, 3, rank, Items.COOKED_BEEF, 4);
                sell(list, 4, rank, Items.GOLDEN_CARROT, 3);
                sell(list, 10, rank, com.aetheria.registry.ModItems.HORN_OF_CALLING, 1);
                sell(list, 10, rank, Backpacks.item(BackpackTier.LEATHER), 1);
                sell(list, 18, rank, Backpacks.item(BackpackTier.COPPER), 1);
                sell(list, 4, rank, Items.COMPASS, 1);
                sell(list, 3, rank, Items.MAP, 1);
                sell(list, 2, rank, Items.LANTERN, 2);
                addExtraMaps(world, kind, rank, list);
                if (rank.atLeast(Rank.PROTECTOR)) sell(list, 26, rank, Backpacks.item(BackpackTier.IRON), 1);
                if (rank.atLeast(Rank.CHAMPION)) {
                    sell(list, 14, rank, Items.GOLDEN_APPLE, 2);
                    sell(list, 6, rank, cityBanner(world, "limiar"));
                }
                buy(list, Items.WHEAT, 16, 1);
                buy(list, Items.LEATHER, 6, 2);
                buy(list, Items.SWEET_BERRIES, 16, 1);
            }
            case LIMIAR_APOTHECARY -> {
                Item antidote = modItem("herbal_antidote");
                if (antidote != Items.AIR) sell(list, 4, rank, antidote, 2);
                potion(list, 5, rank, Potions.HEALING);
                potion(list, 7, rank, Potions.REGENERATION);
                potion(list, 6, rank, Potions.SWIFTNESS);
                potion(list, 5, rank, Potions.NIGHT_VISION);
                sell(list, 2, rank, Items.HONEY_BOTTLE, 2);
                sell(list, 1, rank, Items.GLASS_BOTTLE, 4);
                if (rank.atLeast(Rank.PROTECTOR)) potion(list, 9, rank, Potions.STRONG_HEALING);
                if (rank.atLeast(Rank.CHAMPION)) potion(list, 10, rank, Potions.STRENGTH);
                buy(list, Items.SWEET_BERRIES, 12, 1);
                buy(list, Items.RED_MUSHROOM, 8, 1);
                buy(list, Items.BROWN_MUSHROOM, 8, 1);
            }
            case LIMIAR_ARMORER -> {
                sell(list, 5, rank, Items.SHIELD, 1);
                sell(list, 6, rank, Items.CROSSBOW, 1);
                sell(list, 2, rank, Items.ARROW, 16);
                sell(list, 4, rank, Items.SPECTRAL_ARROW, 8);
                sellGear(list, 6, rank, "copper_sword");
                sellGear(list, 6, rank, "copper_bow");
                sellGear(list, 10, rank, "amethyst_sword");
                sellGear(list, 10, rank, "amethyst_helmet");
                if (rank.atLeast(Rank.PROTECTOR)) sellGear(list, 18, rank, "topaz_sword");
                if (rank.atLeast(Rank.CHAMPION)) sellGear(list, 22, rank, "emerald_bow");
                buy(list, Items.IRON_INGOT, 4, 2);
                buy(list, Items.BONE, 16, 1);
                buy(list, Items.ROTTEN_FLESH, 20, 1);
            }
            case VIDRAL_CRYSTALS -> {
                Item shard = modItem("fragmento_de_cristal");
                if (shard != Items.AIR) sell(list, 6, rank, shard, 2);
                sell(list, 2, rank, Items.AMETHYST_SHARD, 4);
                sell(list, 5, rank, Items.AMETHYST_BLOCK, 2);
                sell(list, 3, rank, Items.TINTED_GLASS, 4);
                sell(list, 2, rank, Items.PURPLE_STAINED_GLASS, 8);
                sell(list, 2, rank, Items.LAPIS_LAZULI, 6);
                sell(list, 14, rank, book(world, Enchantments.UNBREAKING, 3));
                if (rank.atLeast(Rank.PROTECTOR)) sell(list, 20, rank, book(world, Enchantments.FORTUNE, 3));
                if (rank.atLeast(Rank.CHAMPION)) {
                    sell(list, 28, rank, book(world, Enchantments.MENDING, 1));
                    sell(list, 6, rank, cityBanner(world, "vidral"));
                }
                buy(list, Items.AMETHYST_SHARD, 8, 2);
                buy(list, Items.GLOW_INK_SAC, 4, 2);
            }
            case VIDRAL_SCHOLAR -> {
                sell(list, 4, rank, Items.EXPERIENCE_BOTTLE, 3);
                sell(list, 4, rank, Items.BOOKSHELF, 2);
                sell(list, 5, rank, Items.LECTERN, 1);
                sell(list, 3, rank, Items.SPYGLASS, 1);
                sell(list, 3, rank, Items.MAP, 1);
                sell(list, 3, rank, Items.SOUL_LANTERN, 2);
                sell(list, 2, rank, Items.GLOWSTONE_DUST, 4);
                addExtraMaps(world, kind, rank, list);
                if (rank.atLeast(Rank.PROTECTOR)) sell(list, 32, rank, Items.ECHO_SHARD, 1);
                if (rank.atLeast(Rank.CHAMPION)) sell(list, 16, rank, Items.EXPERIENCE_BOTTLE, 16);
                buy(list, Items.PAPER, 24, 1);
                buy(list, Items.BOOK, 6, 2);
            }
            case VIDRAL_ALCHEMIST -> {
                sell(list, 6, rank, Items.BREWING_STAND, 1);
                sell(list, 5, rank, Items.BLAZE_POWDER, 2);
                sell(list, 4, rank, Items.FERMENTED_SPIDER_EYE, 2);
                potion(list, 6, rank, Potions.LONG_NIGHT_VISION);
                potion(list, 8, rank, Potions.INVISIBILITY);
                potion(list, 7, rank, Potions.SLOW_FALLING);
                sellGear(list, 10, rank, "amethyst_bow");
                if (rank.atLeast(Rank.PROTECTOR)) sell(list, 16, rank, modBook(world, "zephyr_stride", 1));
                if (rank.atLeast(Rank.CHAMPION)) sell(list, 28, rank, modBook(world, "zephyr_stride", 2));
                buy(list, Items.GLASS, 16, 1);
                buy(list, Items.AMETHYST_SHARD, 8, 2);
            }
            case FORJALUTO_FORGE -> {
                sell(list, 3, rank, Items.IRON_INGOT, 4);
                sell(list, 2, rank, Items.COPPER_INGOT, 8);
                Item aetherite = modItem("aetherite_ingot");
                if (aetherite != Items.AIR) sell(list, 12, rank, aetherite, 2);
                Item embersteel = modItem("embersteel_ingot");
                if (embersteel != Items.AIR) sell(list, 16, rank, embersteel, 2);
                sellGear(list, 20, rank, "topaz_pickaxe");
                sellGear(list, 26, rank, "ruby_sword");
                if (rank.atLeast(Rank.PROTECTOR)) sellGear(list, 30, rank, "obsidian_pickaxe");
                if (rank.atLeast(Rank.CHAMPION)) {
                    sell(list, 44, rank, Items.NETHERITE_SCRAP, 1);
                    sell(list, 6, rank, cityBanner(world, "forjaluto"));
                }
                buy(list, Items.COAL, 16, 1);
                buy(list, Items.RAW_IRON, 8, 2);
                Item rawAeth = modItem("raw_aetherite");
                if (rawAeth != Items.AIR) buy(list, rawAeth, 3, 4);
                Item rawEmb = modItem("raw_embersteel");
                if (rawEmb != Items.AIR) buy(list, rawEmb, 3, 5);
            }
            case FORJALUTO_INSCRIPTIONS -> {
                sell(list, 8, rank, Items.ANVIL, 1);
                sell(list, 4, rank, Items.GRINDSTONE, 1);
                sell(list, 5, rank, Items.SMITHING_TABLE, 1);
                sell(list, 16, rank, book(world, Enchantments.SHARPNESS, 4));
                sell(list, 14, rank, book(world, Enchantments.FIRE_ASPECT, 2));
                sell(list, 16, rank, book(world, Enchantments.PROTECTION, 4));
                if (rank.atLeast(Rank.FRIEND)) sell(list, 16, rank, modBook(world, "tectonic_edge", 1));
                if (rank.atLeast(Rank.PROTECTOR)) sell(list, 18, rank, modBook(world, "ember_brand", 1));
                if (rank.atLeast(Rank.CHAMPION)) {
                    sell(list, 28, rank, modBook(world, "tectonic_edge", 2));
                    sell(list, 28, rank, modBook(world, "ember_brand", 2));
                }
                buy(list, Items.LAPIS_LAZULI, 12, 1);
                buy(list, Items.MAGMA_CREAM, 4, 2);
            }
            case FORJALUTO_MINERS -> {
                sell(list, 2, rank, Items.TORCH, 32);
                sell(list, 2, rank, Items.LANTERN, 2);
                sell(list, 4, rank, Items.RAIL, 16);
                sell(list, 5, rank, Items.MINECART, 1);
                sell(list, 6, rank, Items.BLAST_FURNACE, 1);
                sell(list, 3, rank, Items.COOKED_PORKCHOP, 4);
                potion(list, 8, rank, Potions.FIRE_RESISTANCE);
                if (rank.atLeast(Rank.PROTECTOR)) sell(list, 18, rank, book(world, Enchantments.EFFICIENCY, 4));
                buy(list, Items.COBBLED_DEEPSLATE, 32, 1);
                buy(list, Items.RAW_COPPER, 12, 1);
            }
            case MARE_VELA_HARBOR -> {
                sell(list, 2, rank, Items.COOKED_COD, 6);
                sell(list, 3, rank, Items.COOKED_SALMON, 6);
                sell(list, 3, rank, Items.PRISMARINE_SHARD, 6);
                sell(list, 4, rank, Items.PRISMARINE_CRYSTALS, 4);
                sell(list, 5, rank, Items.SEA_LANTERN, 2);
                sell(list, 8, rank, Items.NAUTILUS_SHELL, 1);
                potion(list, 6, rank, Potions.WATER_BREATHING);
                sellGear(list, 24, rank, "sapphire_sword");
                if (rank.atLeast(Rank.PROTECTOR)) {
                    sell(list, 16, rank, book(world, Enchantments.DEPTH_STRIDER, 3));
                    sell(list, 16, rank, book(world, Enchantments.RESPIRATION, 3));
                }
                if (rank.atLeast(Rank.CHAMPION)) {
                    sell(list, 18, rank, modBook(world, "undertow", 1));
                    sell(list, 6, rank, cityBanner(world, "mare_vela"));
                }
                buy(list, Items.COD, 12, 1);
                buy(list, Items.SALMON, 10, 1);
                buy(list, Items.KELP, 24, 1);
                buy(list, Items.HEART_OF_THE_SEA, 1, 14);
            }
            case MARE_VELA_CARTOGRAPHER -> {
                sell(list, 4, rank, Items.SPYGLASS, 1);
                sell(list, 4, rank, Items.COMPASS, 1);
                sell(list, 3, rank, Items.MAP, 2);
                sell(list, 3, rank, Items.PRISMARINE_BRICKS, 12);
                sell(list, 3, rank, Items.LANTERN, 2);
                addExtraMaps(world, kind, rank, list);
                if (rank.atLeast(Rank.FRIEND)) sell(list, 12, rank, AtlantisItems.PEROLA_GUIA, 1);
                if (rank.atLeast(Rank.PROTECTOR)) sell(list, 10, rank, AtlantisItems.CONCHA_DA_MARE, 1);
                if (rank.atLeast(Rank.CHAMPION)) sell(list, 26, rank, AtlantisItems.AMULETO_DE_PEROLAS, 1);
                buy(list, Items.PAPER, 24, 1);
                buy(list, Items.INK_SAC, 8, 1);
            }
            case MARE_VELA_SHIPWRIGHT -> {
                sell(list, 2, rank, Items.SPRUCE_PLANKS, 24);
                sell(list, 2, rank, Items.SPRUCE_BOAT, 1);
                sell(list, 3, rank, Items.CHAIN, 8);
                sell(list, 2, rank, Items.BARREL, 4);
                sell(list, 3, rank, Items.LEAD, 2);
                sell(list, 5, rank, Items.FISHING_ROD, 1);
                if (rank.atLeast(Rank.PROTECTOR)) sell(list, 22, rank, Items.TRIDENT, 1);
                if (rank.atLeast(Rank.CHAMPION)) sell(list, 18, rank, book(world, Enchantments.LOYALTY, 3));
                buy(list, Items.SPRUCE_LOG, 16, 1);
                buy(list, Items.STRING, 16, 1);
            }
        }
        return list;
    }

    private static void addExtraMaps(ServerWorld world, Kind kind, Rank rank, TradeOfferList list) {
        if (world == null) return;
        for (ItemStack map : mapSupplier.apply(world, kind.id)) {
            if (!map.isEmpty()) sell(list, 8, rank, map);
        }
    }

    private static Item modItem(String path) {
        return Registries.ITEM.get(Identifier.of(Aetheria.MOD_ID, path));
    }

    private static void sellGear(TradeOfferList list, int baseEmeralds, Rank rank, String key) {
        Item item = GemGear.GEAR.get(key);
        if (item != null) sell(list, baseEmeralds, rank, item, 1);
    }

    private static void sell(TradeOfferList list, int baseEmeralds, Rank rank, ItemConvertible item, int count) {
        if (item == null || item.asItem() == Items.AIR) return;
        sell(list, baseEmeralds, rank, new ItemStack(item, count));
    }

    private static void sell(TradeOfferList list, int baseEmeralds, Rank rank, ItemStack stack) {
        if (stack.isEmpty()) return;
        int price = CityReputation.discountPrice(baseEmeralds, rank);
        list.add(new TradeOffer(new TradedItem(Items.EMERALD, Math.min(64, price)), Optional.empty(), stack, 9999, 0, 0));
    }

    private static void buy(TradeOfferList list, Item item, int count, int emeralds) {
        if (item == null || item == Items.AIR) return;
        list.add(new TradeOffer(new TradedItem(item, count), Optional.empty(), new ItemStack(Items.EMERALD, emeralds), 9999, 0, 0));
    }

    private static void potion(TradeOfferList list, int baseEmeralds, Rank rank, RegistryEntry<Potion> potion) {
        sell(list, baseEmeralds, rank, PotionContentsComponent.createStack(Items.POTION, potion));
    }

    private static ItemStack book(ServerWorld world, RegistryKey<Enchantment> key, int level) {
        if (world == null) return new ItemStack(Items.BOOK);
        var entry = world.getRegistryManager().get(RegistryKeys.ENCHANTMENT).getEntry(key);
        return entry.isEmpty() ? new ItemStack(Items.BOOK) : EnchantedBookItem.forEnchantment(new EnchantmentLevelEntry(entry.get(), level));
    }

    private static ItemStack modBook(ServerWorld world, String path, int level) {
        return book(world, RegistryKey.of(RegistryKeys.ENCHANTMENT, Identifier.of(Aetheria.MOD_ID, path)), level);
    }

    /** Estandarte heráldico da cidade, fabricável/comprável, para jogadores com posto de Campeão. */
    public static ItemStack cityBanner(ServerWorld world, String city) {
        Item base = switch (city) {
            case "vidral" -> Items.PURPLE_BANNER;
            case "forjaluto" -> Items.ORANGE_BANNER;
            case "mare_vela" -> Items.CYAN_BANNER;
            case "valcoroa" -> Items.BLUE_BANNER;
            default -> Items.RED_BANNER;
        };
        ItemStack stack = new ItemStack(base);
        if (world != null) {
            var reg = world.getRegistryManager().get(RegistryKeys.BANNER_PATTERN);
            var layers = new BannerPatternsComponent.Builder();
            BiConsumer<RegistryKey<BannerPattern>, DyeColor> add = (k, c) -> reg.getEntry(k).ifPresent(e -> layers.add(e, c));
            switch (city) {
                case "vidral" -> { add.accept(BannerPatterns.GRADIENT, DyeColor.BLACK); add.accept(BannerPatterns.CIRCLE, DyeColor.WHITE); add.accept(BannerPatterns.BORDER, DyeColor.WHITE); }
                case "forjaluto" -> { add.accept(BannerPatterns.TRIANGLE_BOTTOM, DyeColor.BLACK); add.accept(BannerPatterns.STRIPE_MIDDLE, DyeColor.BLACK); add.accept(BannerPatterns.BORDER, DyeColor.BLACK); }
                case "mare_vela" -> { add.accept(BannerPatterns.STRIPE_BOTTOM, DyeColor.WHITE); add.accept(BannerPatterns.TRIANGLES_BOTTOM, DyeColor.WHITE); add.accept(BannerPatterns.CIRCLE, DyeColor.YELLOW); }
                case "valcoroa" -> { add.accept(BannerPatterns.CIRCLE, DyeColor.YELLOW); add.accept(BannerPatterns.TRIANGLES_TOP, DyeColor.YELLOW); add.accept(BannerPatterns.BORDER, DyeColor.YELLOW); }
                default -> { add.accept(BannerPatterns.BORDER, DyeColor.YELLOW); add.accept(BannerPatterns.CIRCLE, DyeColor.YELLOW); add.accept(BannerPatterns.STRIPE_TOP, DyeColor.YELLOW); }
            }
            stack.set(DataComponentTypes.BANNER_PATTERNS, layers.build());
        }
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.translatable("item.aetheria.city_banner", CityDiscovery.displayName(city)));
        return stack;
    }

    public static void open(ServerPlayerEntity player, Kind kind) {
        ServerWorld world = player.getServerWorld();
        Rank rank = CityReputation.rank(world, kind.city, player.getUuid());
        TradeOfferList offers = offers(world, kind, rank);
        var merchant = new RegionalMerchant(player, offers);
        merchant.setCustomer(player);
        Text title = rank.discountPercent > 0
                ? Text.translatable("shop.aetheria.title_discount", Text.translatable(kind.titleKey), rank.discountPercent)
                : Text.translatable(kind.titleKey);
        merchant.sendOffers(player, title, 0);
    }

    private static final class RegionalMerchant implements Merchant {
        private final TradeOfferList offers;
        private PlayerEntity customer;
        private final PlayerEntity owner;

        RegionalMerchant(PlayerEntity owner, TradeOfferList offers) {
            this.owner = owner;
            this.offers = offers;
        }

        @Override public void setCustomer(PlayerEntity p) { customer = p; }
        @Override public PlayerEntity getCustomer() { return customer; }
        @Override public TradeOfferList getOffers() { return offers; }
        @Override public void setOffersFromServer(TradeOfferList list) {}
        @Override public void trade(TradeOffer offer) {
            offer.use();
            if (owner.getWorld() instanceof ServerWorld w) {
                w.playSound(null, owner.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.NEUTRAL, 0.6F, 1.35F);
            }
        }
        @Override public void onSellingItem(ItemStack stack) {}
        @Override public int getExperience() { return 0; }
        @Override public void setExperienceFromServer(int xp) {}
        @Override public boolean isLeveledMerchant() { return false; }
        @Override public SoundEvent getYesSound() { return SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP; }
        @Override public boolean isClient() { return false; }
    }

    private RegionalShops() {
    }
}
