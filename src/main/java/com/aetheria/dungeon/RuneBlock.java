package com.aetheria.dungeon;

import net.minecraft.block.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public final class RuneBlock extends Block {
    private final int rune;
    public RuneBlock(int rune, Settings settings) { super(settings); this.rune = rune; }
    @Override protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (player instanceof ServerPlayerEntity serverPlayer) {
            DungeonService.find(serverPlayer.getServerWorld(), pos).ifPresent(core -> core.interact(serverPlayer, rune, pos));
        }
        return ActionResult.SUCCESS;
    }
}
