package com.aetheria.expansion;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** F10: one moon of the Lunar Archive's ring (0 new, 1 crescent, 2 half, 3 full); touching it asks the ring to wax. */
public final class MoonTileBlock extends Block {
    public static final MapCodec<MoonTileBlock> CODEC=createCodec(MoonTileBlock::new);
    public static final IntProperty PHASE=IntProperty.of("phase",0,3);
    public MoonTileBlock(Settings s){super(s);setDefaultState(getDefaultState().with(PHASE,3));}
    @Override protected MapCodec<? extends Block> getCodec(){return CODEC;}
    @Override protected void appendProperties(StateManager.Builder<Block,BlockState> b){b.add(PHASE);}
    @Override protected ActionResult onUse(BlockState state,World w,BlockPos pos,PlayerEntity p,BlockHitResult hit){
        if(p instanceof ServerPlayerEntity sp){var ring=MoonRingBlockEntity.near(sp.getServerWorld(),pos);if(ring!=null)ring.touch(sp,pos);}
        return ActionResult.SUCCESS;
    }
}
