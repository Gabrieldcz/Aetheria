package com.aetheria.ocean;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.*;
import net.minecraft.block.entity.*;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.Properties;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.world.World;

/** F10: the hidden heart of the Pressure Gate, set in the hall's floor; it rotates with the structure piece. */
public final class PressureCoreBlock extends BlockWithEntity {
    public static final MapCodec<PressureCoreBlock> CODEC=createCodec(PressureCoreBlock::new);
    public PressureCoreBlock(Settings s){super(s);setDefaultState(getDefaultState().with(Properties.HORIZONTAL_FACING,Direction.NORTH));}
    @Override protected MapCodec<? extends BlockWithEntity> getCodec(){return CODEC;}
    @Override protected void appendProperties(StateManager.Builder<Block,BlockState> b){b.add(Properties.HORIZONTAL_FACING);}
    @Override public BlockState getPlacementState(ItemPlacementContext c){return getDefaultState().with(Properties.HORIZONTAL_FACING,c.getHorizontalPlayerFacing());}
    @Override protected BlockState rotate(BlockState s,BlockRotation r){return s.with(Properties.HORIZONTAL_FACING,r.rotate(s.get(Properties.HORIZONTAL_FACING)));}
    @Override protected BlockState mirror(BlockState s,BlockMirror m){return s.rotate(m.getRotation(s.get(Properties.HORIZONTAL_FACING)));}
    @Override public BlockRenderType getRenderType(BlockState s){return BlockRenderType.MODEL;}
    @Override public BlockEntity createBlockEntity(BlockPos p,BlockState s){return new PressureGateBlockEntity(p,s);}
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World w,BlockState s,BlockEntityType<T> t){return w.isClient?null:validateTicker(t,OceanContent.PRESSURE,PressureGateBlockEntity::tick);}
}
