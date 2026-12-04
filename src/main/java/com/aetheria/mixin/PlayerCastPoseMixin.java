package com.aetheria.mixin;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(PlayerEntityModel.class)
public abstract class PlayerCastPoseMixin {
    @Inject(method="setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V",at=@At("TAIL"))
    private void aetheria$pose(LivingEntity entity,float limb,float amount,float age,float yaw,float pitch,CallbackInfo ci){com.aetheria.client.CharacterAnimations.pose(entity,(PlayerEntityModel<?>)(Object)this,age);}
}
