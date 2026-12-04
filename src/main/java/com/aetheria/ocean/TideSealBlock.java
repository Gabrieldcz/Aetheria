package com.aetheria.ocean;
import net.minecraft.block.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.Properties;
import net.minecraft.util.*;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
public final class TideSealBlock extends Block {
    private final int index;
    public TideSealBlock(int index,Settings s){super(s);this.index=index;setDefaultState(getDefaultState().with(Properties.LIT,false));}
    @Override protected void appendProperties(StateManager.Builder<Block,BlockState> b){b.add(Properties.LIT);}
    @Override protected ActionResult onUse(BlockState state,World w,BlockPos pos,PlayerEntity p,BlockHitResult hit){if(p instanceof ServerPlayerEntity sp){var core=TideAltarBlockEntity.near(sp.getServerWorld(),pos);if(core!=null)core.activate(sp,index,pos);}return ActionResult.SUCCESS;}
}
