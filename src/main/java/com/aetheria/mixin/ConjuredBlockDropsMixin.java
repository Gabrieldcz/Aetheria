package com.aetheria.mixin;

import com.aetheria.worldcontent.ElementalTerrainService;
import net.minecraft.block.AbstractBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.List;

/**
 * A wall, pillar or prison conjured by an elemental ability is never worth anything: however it is destroyed (a pickaxe,
 * a creeper, a piston head), it yields no items. Every drop in the game goes through this one method, so this closes
 * the duplication a temporary block would otherwise open.
 */
@Mixin(AbstractBlock.AbstractBlockState.class)
public abstract class ConjuredBlockDropsMixin {
    @Inject(method="getDroppedStacks",at=@At("HEAD"),cancellable=true)
    private void aetheria$conjuredBlocksDropNothing(LootContextParameterSet.Builder builder,CallbackInfoReturnable<List<ItemStack>> cir){
        if(ElementalTerrainService.active()==0)return;
        var origin=builder.getOptional(LootContextParameters.ORIGIN);
        if(origin!=null&&ElementalTerrainService.conjured(builder.getWorld(),BlockPos.ofFloored(origin),((AbstractBlock.AbstractBlockState)(Object)this).getBlock()))cir.setReturnValue(List.of());
    }
}
