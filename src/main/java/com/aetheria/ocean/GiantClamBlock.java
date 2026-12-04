package com.aetheria.ocean;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.*;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.*;
import net.minecraft.item.*;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.*;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.*;

/** Uma concha aberta guarda uma pérola; pegá-la fecha a concha, que reabre sozinha enquanto continuar debaixo d'água. */
public final class GiantClamBlock extends Block implements Waterloggable {
    public static final MapCodec<GiantClamBlock> CODEC=createCodec(GiantClamBlock::new);
    public static final BooleanProperty OPEN=BooleanProperty.of("open");
    public static final BooleanProperty WATERLOGGED=Properties.WATERLOGGED;
    private static final VoxelShape SHUT=Block.createCuboidShape(1,0,1,15,6,15),WIDE=Block.createCuboidShape(1,0,1,15,9,15);
    public GiantClamBlock(Settings s){super(s);setDefaultState(getDefaultState().with(OPEN,true).with(WATERLOGGED,true));}
    @Override protected MapCodec<? extends Block> getCodec(){return CODEC;}
    @Override protected void appendProperties(StateManager.Builder<Block,BlockState> b){b.add(OPEN,WATERLOGGED);}
    @Override protected VoxelShape getOutlineShape(BlockState s,BlockView w,BlockPos p,ShapeContext c){return s.get(OPEN)?WIDE:SHUT;}
    @Override protected VoxelShape getCollisionShape(BlockState s,BlockView w,BlockPos p,ShapeContext c){return SHUT;}
    @Override public BlockState getPlacementState(ItemPlacementContext ctx){return getDefaultState().with(OPEN,false).with(WATERLOGGED,ctx.getWorld().getFluidState(ctx.getBlockPos()).isOf(Fluids.WATER));}
    @Override protected FluidState getFluidState(BlockState s){return s.get(WATERLOGGED)?Fluids.WATER.getStill(false):super.getFluidState(s);}
    @Override protected BlockState getStateForNeighborUpdate(BlockState s,Direction d,BlockState n,WorldAccess w,BlockPos p,BlockPos np){
        if(s.get(WATERLOGGED))w.scheduleFluidTick(p,Fluids.WATER,Fluids.WATER.getTickRate(w));
        return super.getStateForNeighborUpdate(s,d,n,w,p,np);
    }
    @Override protected ActionResult onUse(BlockState s,World w,BlockPos p,PlayerEntity player,BlockHitResult hit){
        if(!s.get(OPEN))return ActionResult.PASS;
        if(w.isClient)return ActionResult.SUCCESS;
        w.setBlockState(p,s.with(OPEN,false),3);
        var pearl=new ItemStack(OceanLife.PEARL);
        if(!player.giveItemStack(pearl))w.spawnEntity(new ItemEntity(w,p.getX()+.5,p.getY()+.7,p.getZ()+.5,pearl));
        w.playSound(null,p,SoundEvents.BLOCK_SHULKER_BOX_CLOSE,SoundCategory.BLOCKS,.7F,1.4F);
        return ActionResult.CONSUME;
    }
    @Override protected boolean hasRandomTicks(BlockState s){return !s.get(OPEN)&&s.get(WATERLOGGED);}
    @Override protected void randomTick(BlockState s,ServerWorld w,BlockPos p,Random r){if(r.nextInt(40)==0)w.setBlockState(p,s.with(OPEN,true),2);}
}
