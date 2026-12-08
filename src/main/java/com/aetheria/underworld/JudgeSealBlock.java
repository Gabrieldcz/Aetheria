package com.aetheria.underworld;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** F10: a judge's seal at the heart of each ring of the Judgement of the Three (AsphodelJudgement). */
public final class JudgeSealBlock extends Block {
    public static final MapCodec<JudgeSealBlock> CODEC=createCodec(JudgeSealBlock::new);
    public JudgeSealBlock(Settings s){super(s);}
    @Override protected MapCodec<? extends Block> getCodec(){return CODEC;}
    @Override protected ActionResult onUse(BlockState state,World w,BlockPos pos,PlayerEntity p,BlockHitResult hit){
        if(w instanceof ServerWorld sw)AsphodelJudgement.touched(sw,pos,p);
        return ActionResult.SUCCESS;
    }
}
