package com.aetheria.mixin;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Camera.class)
public abstract class CombatCameraMixin {
    @Shadow public abstract float getYaw();
    @Shadow public abstract float getPitch();
    @Shadow protected abstract void setRotation(float yaw,float pitch);
    @Inject(method="update",at=@At("TAIL"))
    private void aetheria$impact(net.minecraft.world.BlockView area,net.minecraft.entity.Entity focused,boolean third,boolean inverse,float delta,CallbackInfo ci){
        float offset=com.aetheria.client.CombatEffects.cameraOffset();if(offset!=0)setRotation(getYaw()+offset,getPitch()+offset*.5F);
    }
}
