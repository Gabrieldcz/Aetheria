package com.aetheria.ocean;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** F10: a valve of the Pressure Gate (0 left, 1 right, 2 drain); it turns the nearest gate core's water. */
public final class PressureValveBlock extends Block {
    private final int index;
    public PressureValveBlock(int index,Settings s){super(s);this.index=index;}
    @Override protected MapCodec<? extends Block> getCodec(){return createCodec(s->new PressureValveBlock(index,s));}
    @Override protected ActionResult onUse(BlockState state,World w,BlockPos pos,PlayerEntity p,BlockHitResult hit){
        if(p instanceof ServerPlayerEntity sp){var core=PressureGateBlockEntity.near(sp.getServerWorld(),pos);if(core!=null)core.turn(sp,index,pos);}
        return ActionResult.SUCCESS;
    }
}
