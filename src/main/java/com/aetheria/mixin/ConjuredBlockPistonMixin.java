package com.aetheria.mixin;

import com.aetheria.worldcontent.ElementalTerrainService;
import net.minecraft.block.BlockState;
import net.minecraft.block.PistonBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pistões não conseguem levar um bloco conjurado para longe do lugar onde ele será desfeito. */
@Mixin(PistonBlock.class)
public abstract class ConjuredBlockPistonMixin {
    @Inject(method="isMovable",at=@At("HEAD"),cancellable=true)
    private static void aetheria$conjuredBlocksStayPut(BlockState state,World world,BlockPos pos,Direction direction,boolean canBreak,Direction pistonDir,CallbackInfoReturnable<Boolean> cir){
        if(ElementalTerrainService.active()>0&&ElementalTerrainService.tracked(world,pos))cir.setReturnValue(false);
    }
}
