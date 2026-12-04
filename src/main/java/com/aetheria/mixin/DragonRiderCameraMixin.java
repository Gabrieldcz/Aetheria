package com.aetheria.mixin;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
/** Montando um dragão, a câmera em terceira pessoa recua o bastante para ficar livre do corpo e das asas. */
@Mixin(Camera.class)
public abstract class DragonRiderCameraMixin {
    @Shadow private Entity focusedEntity;
    @ModifyArg(method="update",at=@At(value="INVOKE",target="Lnet/minecraft/client/render/Camera;clipToSpace(F)F"))
    private float aetheria$dragonDistance(float distance){
        return focusedEntity!=null&&focusedEntity.getVehicle() instanceof com.aetheria.dragon.ElementalDragonEntity?distance*2.8F:distance;
    }
}
