package com.aetheria.mixin;
import net.minecraft.entity.*;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
/** Only natural hostile attempts inside persisted city boxes are refused. */
@Mixin(com.aetheria.wildlife.AetherCreatureEntity.class)
public abstract class CityEcologyProtectionMixin {
 @Inject(method="canSpawn",at=@At("HEAD"),cancellable=true,remap=false)
 private static void aetheria$city(EntityType<?> type,ServerWorldAccess world,SpawnReason reason,BlockPos pos,Random random,CallbackInfoReturnable<Boolean> ci){
  if(com.aetheria.city.CityGenerator.blocksSpawn(world.toServerWorld(),pos,reason,type))ci.setReturnValue(false);
 }
}
