package com.aetheria.journey;

import com.aetheria.Aetheria;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/** The book every traveler carries from the first day: using it opens the Traveler's Diary. */
public final class DiaryItem extends Item {
    public static final DiaryItem ITEM = Registry.register(Registries.ITEM, Identifier.of(Aetheria.MOD_ID, "traveler_diary"),
            new DiaryItem(new Item.Settings().maxCount(1).rarity(Rarity.UNCOMMON)));
    /** Set by the client: opens the diary screen. The server side of the use only plays the page. */
    public static volatile Runnable opener = () -> { };

    private DiaryItem(Settings settings) {
        super(settings);
    }

    static void register() {
        ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP, Identifier.of(Aetheria.MOD_ID, "general"))).register(e -> e.add(ITEM));
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        if (world.isClient) opener.run();
        else world.playSound(null, user.getBlockPos(), SoundEvents.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, .8F, 1F);
        return TypedActionResult.success(user.getStackInHand(hand), world.isClient);
    }
}
