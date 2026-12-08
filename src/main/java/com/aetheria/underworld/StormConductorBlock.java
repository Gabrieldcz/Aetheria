package com.aetheria.underworld;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** F10: one piece of the Storm Conductors (puzzle/StormGrid): straight or bent copper, turned a quarter per use; lit while the storm runs through it. */
public final class StormConductorBlock extends Block {
    public static final MapCodec<StormConductorBlock> CODEC=createCodec(StormConductorBlock::new);
    public static final IntProperty SHAPE=IntProperty.of("shape",0,1),TURN=IntProperty.of("turn",0,3);
    public static final BooleanProperty LIT=BooleanProperty.of("lit");
    public StormConductorBlock(Settings s){super(s);setDefaultState(getDefaultState().with(SHAPE,0).with(TURN,0).with(LIT,false));}
    @Override protected MapCodec<? extends Block> getCodec(){return CODEC;}
    @Override protected void appendProperties(StateManager.Builder<Block,BlockState> b){b.add(SHAPE,TURN,LIT);}
    @Override protected ActionResult onUse(BlockState state,World w,BlockPos pos,PlayerEntity p,BlockHitResult hit){
        if(w instanceof ServerWorld sw&&!StormConductors.locked(sw,pos)){
            sw.setBlockState(pos,state.with(TURN,(state.get(TURN)+1)&3),Block.NOTIFY_ALL);
            sw.playSound(null,pos,SoundEvents.BLOCK_COPPER_GRATE_PLACE,SoundCategory.BLOCKS,1F,1.2F);
            StormConductors.turned(sw,pos,p);
        }
        return ActionResult.SUCCESS;
    }
}
