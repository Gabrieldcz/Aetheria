package com.aetheria.mixin;
import com.aetheria.util.AiActivation;
import net.minecraft.entity.mob.MobEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/**
 * Skips the thinking (goals, targeting, mobTick) of the mod's wildlife and citizens on their dormant ticks. The feet are
 * not skipped: a path under way is still followed every tick (AiActivation.motor), so nothing walks blind.
 */
@Mixin(MobEntity.class)
public abstract class MobAiActivationMixin {
    @Inject(method="tickNewAi",at=@At("HEAD"),cancellable=true)
    private void aetheria$dormant(CallbackInfo ci){
        var self=(MobEntity)(Object)this;
        if((self instanceof com.aetheria.wildlife.AetherCreatureEntity||self instanceof com.aetheria.entity.CitizenEntity)&&AiActivation.dormant(self)){AiActivation.motor(self);ci.cancel();}
    }
}
