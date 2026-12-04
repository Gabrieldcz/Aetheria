package com.aetheria.ocean;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.*;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.*;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.*;

/** Planta do fundo do mar sempre submersa (alga brilhante, anêmonas): só vive em água parada, como as ervas marinhas. */
public final class SeaPlantBlock extends PlantBlock implements FluidFillable {
    public static final MapCodec<SeaPlantBlock> CODEC=createCodec(SeaPlantBlock::new);
    private static final VoxelShape SHAPE=Block.createCuboidShape(2,0,2,14,12,14);
    public SeaPlantBlock(Settings settings){super(settings);}
    @Override protected MapCodec<? extends PlantBlock> getCodec(){return CODEC;}
    @Override protected VoxelShape getOutlineShape(BlockState s,BlockView w,BlockPos p,ShapeContext c){return SHAPE;}
    @Override protected boolean canPlantOnTop(BlockState floor,BlockView w,BlockPos p){return floor.isSideSolidFullSquare(w,p,Direction.UP)&&!floor.isOf(Blocks.MAGMA_BLOCK);}
    @Override public BlockState getPlacementState(ItemPlacementContext ctx){
        var fluid=ctx.getWorld().getFluidState(ctx.getBlockPos());
        return fluid.isIn(FluidTags.WATER)&&fluid.getLevel()==8?super.getPlacementState(ctx):null;
    }
    @Override protected BlockState getStateForNeighborUpdate(BlockState s,Direction d,BlockState n,WorldAccess w,BlockPos p,BlockPos np){
        var next=super.getStateForNeighborUpdate(s,d,n,w,p,np);
        if(!next.isAir())w.scheduleFluidTick(p,Fluids.WATER,Fluids.WATER.getTickRate(w));
        return next;
    }
    @Override protected FluidState getFluidState(BlockState s){return Fluids.WATER.getStill(false);}
    @Override public boolean canFillWithFluid(PlayerEntity p,BlockView w,BlockPos pos,BlockState s,Fluid f){return false;}
    @Override public boolean tryFillWithFluid(WorldAccess w,BlockPos p,BlockState s,FluidState f){return false;}
}
