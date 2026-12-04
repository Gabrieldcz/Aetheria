package com.aetheria.registry;

import com.aetheria.Aetheria;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Grupos criativos do mod. */
public final class ModItemGroups {

    public static final ItemGroup GENERAL = Registry.register(
            Registries.ITEM_GROUP,
            Identifier.of(Aetheria.MOD_ID, "general"),
            FabricItemGroup.builder()
                    .icon(() -> new ItemStack(ModItems.ECO_DEBUG))
                    .displayName(Text.translatable("itemGroup.aetheria.general"))
                    .entries((context, entries) -> {
                        entries.add(ModItems.ECO_DEBUG);
                        entries.add(ModItems.FRAGMENTO_DE_CRISTAL);
                        entries.add(ModItems.SEIVA_NEGRA);
                        entries.add(ModItems.ROOT_STALKER_SPAWN_EGG);
                        entries.add(ModItems.CRYSTAL_DEER_SPAWN_EGG);
                        entries.add(ModItems.ROOT_WARDEN_SPAWN_EGG);
                        entries.add(ModItems.SEMENTE_DE_VIDA);
                        entries.add(ModItems.HORN_OF_CALLING);
                        entries.add(ModBlocks.BOSS_DOOR_FOREST);
                    })
                    .build());

    public static void register() {
        Aetheria.LOGGER.info("[Aetheria] Grupos criativos registrados.");
    }

    private ModItemGroups() {
    }
}
