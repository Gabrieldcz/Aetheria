package com.aetheria.mixin;

import com.aetheria.arsenal.ArsenalItems;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** O vanilla verifica o item exato da luneta; ativa o zoom/sobreposição nativos dela também para a nossa luneta. */
@Mixin(PlayerEntity.class)
public abstract class SurveyorScopeMixin {
    @Inject(method="isUsingSpyglass",at=@At("HEAD"),cancellable=true)
    private void aetheria$scope(CallbackInfoReturnable<Boolean> result){
        var player=(PlayerEntity)(Object)this;
        if(player.isUsingItem()&&player.getActiveItem().getItem() instanceof ArsenalItems.Scope)result.setReturnValue(true);
    }
}
