package com.aetheria.registry;

import com.aetheria.Aetheria;
import com.aetheria.entity.ModEntities;
import net.minecraft.item.Item;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

/**
 * Registro de todos os itens do mod.
 *
 * <p>Regra: todo item precisa de model em {@code assets/aetheria/models/item/} e
 * textura em {@code assets/aetheria/textures/item/} no mesmo commit.</p>
 */
public final class ModItems {

    /** Item de debug do M0: prova que registro, textura, modelo e grupo criativo funcionam. */
    public static final Item ECO_DEBUG = register("eco_debug",
            new Item(new Item.Settings().rarity(Rarity.UNCOMMON)));

    /** Drop do Cervo Cristalino. */
    public static final Item FRAGMENTO_DE_CRISTAL = register("fragmento_de_cristal",
            new Item(new Item.Settings()));

    /** Drop do Espreitador das Raizes. */
    public static final Item SEIVA_NEGRA = register("seiva_negra",
            new Item(new Item.Settings()));

    public static final Item ROOT_STALKER_SPAWN_EGG = register("root_stalker_spawn_egg",
            new SpawnEggItem(ModEntities.ROOT_STALKER, 0x2F6B2F, 0x142A14, new Item.Settings()));

    public static final Item CRYSTAL_DEER_SPAWN_EGG = register("crystal_deer_spawn_egg",
            new SpawnEggItem(ModEntities.CRYSTAL_DEER, 0x8FD4E8, 0x2A5A7A, new Item.Settings()));

    public static final Item ROOT_WARDEN_SPAWN_EGG = register("root_warden_spawn_egg",
            new SpawnEggItem(ModEntities.ROOT_WARDEN, 0x1E4A32, 0x0A1A10, new Item.Settings()));

    /** Quatro plantadas no coração concedem mais um coração (stats/LifeSeeds). */
    public static final Item SEMENTE_DE_VIDA = register("semente_de_vida",
            new Item(new Item.Settings().rarity(Rarity.RARE).maxCount(16)) {
                @Override public net.minecraft.util.TypedActionResult<net.minecraft.item.ItemStack> use(net.minecraft.world.World world, net.minecraft.entity.player.PlayerEntity user, net.minecraft.util.Hand hand) {
                    return com.aetheria.stats.LifeSeeds.use(world, user, hand);
                }
                @Override public void appendTooltip(net.minecraft.item.ItemStack stack, Item.TooltipContext context, java.util.List<net.minecraft.text.Text> tooltip, net.minecraft.item.tooltip.TooltipType type) {
                    tooltip.add(net.minecraft.text.Text.translatable("item.aetheria.semente_de_vida.desc").formatted(net.minecraft.util.Formatting.GRAY));
                }
            });

    /** Chifre do Chamado: convoca dragões aliados e montarias domadas próximos na mesma dimensão. */
    public static final Item HORN_OF_CALLING = register("horn_of_calling",
            new com.aetheria.dragon.HornOfCallingItem(new Item.Settings().maxCount(1).rarity(Rarity.UNCOMMON)));

    private static Item register(String name, Item item) {
        return Registry.register(Registries.ITEM, Identifier.of(Aetheria.MOD_ID, name), item);
    }

    public static void register() {
        com.aetheria.stats.LifeSeeds.init(SEMENTE_DE_VIDA);
        Aetheria.LOGGER.info("[Aetheria] Itens registrados.");
    }

    private ModItems() {
    }
}
