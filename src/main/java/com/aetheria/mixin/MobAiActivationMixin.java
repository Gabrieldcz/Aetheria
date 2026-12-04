package com.aetheria.mixin;
import com.aetheria.util.AiActivation;
import net.minecraft.entity.mob.MobEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/**
 * Pula o raciocínio (goals, escolha de alvo, mobTick) da fauna e dos cidadãos do mod nos ticks dormentes deles. Os pés
 * não são pulados: um caminho em andamento continua sendo seguido a cada tick (AiActivation.motor), então nada anda às cegas.
 */
@Mixin(MobEntity.class)
public abstract class MobAiActivationMixin {
    @Inject(method="tickNewAi",at=@At("HEAD"),cancellable=true)
    private void aetheria$dormant(CallbackInfo ci){
        var self=(MobEntity)(Object)this;
        if((self instanceof com.aetheria.wildlife.AetherCreatureEntity||self instanceof com.aetheria.entity.CitizenEntity)&&AiActivation.dormant(self)){AiActivation.motor(self);ci.cancel();}
    }
}
