package com.aetheria.registry;

import com.aetheria.Aetheria;
import com.aetheria.block.BossDoorBlock;
import com.aetheria.block.CityWaystoneBlock;
import com.aetheria.block.ContractBoardBlock;
import com.aetheria.region.Region;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;

/** Blocos do mod. */
public final class ModBlocks {

    /** Portao do chefe da Regiao 1. Inquebravel: so abre pela provacao. */
    public static final Block BOSS_DOOR_FOREST = register("boss_door_forest",
            new BossDoorBlock(Region.FOREST,
                    AbstractBlock.Settings.create().strength(-1.0F, 3_600_000.0F).nonOpaque()));

    /** Quadro físico de contratos nas praças das cidades. */
    public static final Block CONTRACT_BOARD = register("contract_board",
            new ContractBoardBlock(AbstractBlock.Settings.create().strength(-1.0F, 3_600_000.0F).sounds(BlockSoundGroup.WOOD)));

    /** Marco rúnico de viagem rápida das cidades e de Atlântida. */
    public static final Block CITY_WAYSTONE = register("city_waystone",
            new CityWaystoneBlock(AbstractBlock.Settings.create().strength(-1.0F, 3_600_000.0F).luminance(state -> 11).sounds(BlockSoundGroup.STONE)));

    private static Block register(String name, Block block) {
        Identifier id = Identifier.of(Aetheria.MOD_ID, name);
        Block registered = Registry.register(Registries.BLOCK, id, block);
        Registry.register(Registries.ITEM, id, new BlockItem(registered, new Item.Settings()));
        return registered;
    }

    public static void register() {
        Aetheria.LOGGER.info("[Aetheria] Blocos registrados.");
    }

    private ModBlocks() {
    }
}
