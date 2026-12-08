package com.aetheria.vault;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** F10: a bronze dial of a regional vault's lock (VaultLockBlockEntity); each use turns it to the next symbol. */
public final class VaultDialBlock extends Block {
    public static final MapCodec<VaultDialBlock> CODEC=createCodec(VaultDialBlock::new);
    public static final IntProperty SYMBOL=IntProperty.of("symbol",0,5);
    public VaultDialBlock(Settings s){super(s);setDefaultState(getDefaultState().with(SYMBOL,0));}
    @Override protected MapCodec<? extends Block> getCodec(){return CODEC;}
    @Override protected void appendProperties(StateManager.Builder<Block,BlockState> b){b.add(SYMBOL);}
    @Override protected ActionResult onUse(BlockState state,World w,BlockPos pos,PlayerEntity p,BlockHitResult hit){
        if(!w.isClient){w.setBlockState(pos,state.with(SYMBOL,(state.get(SYMBOL)+1)%6),Block.NOTIFY_ALL);
            w.playSound(null,pos,SoundEvents.BLOCK_VAULT_INSERT_ITEM,SoundCategory.BLOCKS,.8F,.8F+state.get(SYMBOL)*.08F);}
        return ActionResult.SUCCESS;
    }
}
