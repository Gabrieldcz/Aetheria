package com.aetheria.mixin;

import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Anéis de saciedade e a máscara de raposa fazem toda ação gastar menos fome (accessory/Accessories.hunger). */
@Mixin(PlayerEntity.class)
abstract class AccessoryHungerMixin {
    @ModifyVariable(method="addExhaustion",at=@At("HEAD"),argsOnly=true)
    private float aetheria$satiety(float exhaustion){
        var self=(PlayerEntity)(Object)this;
        return self.getWorld().isClient?exhaustion:exhaustion*com.aetheria.accessory.Accessories.hunger(self);
    }
}
