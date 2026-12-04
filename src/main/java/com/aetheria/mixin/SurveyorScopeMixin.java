package com.aetheria.mixin;

import com.aetheria.arsenal.ArsenalItems;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vanilla checks the exact spyglass item; enable its native zoom/overlay for our scope as well. */
@Mixin(PlayerEntity.class)
public abstract class SurveyorScopeMixin {
    @Inject(method="isUsingSpyglass",at=@At("HEAD"),cancellable=true)
    private void aetheria$scope(CallbackInfoReturnable<Boolean> result){
        var player=(PlayerEntity)(Object)this;
        if(player.isUsingItem()&&player.getActiveItem().getItem() instanceof ArsenalItems.Scope)result.setReturnValue(true);
    }
}
