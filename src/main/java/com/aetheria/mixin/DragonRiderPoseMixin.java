package com.aetheria.mixin;
import com.aetheria.dragon.ElementalDragonEntity;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** Quem monta um dragão se inclina com a subida e o mergulho, girando no assento, para ficar colado à sela inclinada. */
@Mixin(LivingEntityRenderer.class)
public abstract class DragonRiderPoseMixin {
    @Inject(method="setupTransforms",at=@At("TAIL"))
    private void aetheria$leanWithDragon(LivingEntity entity,MatrixStack matrices,float animationProgress,float bodyYaw,float tickDelta,float scale,CallbackInfo ci){
        if(!(entity.getVehicle() instanceof ElementalDragonEntity dragon))return;
        float tilt=dragon.tilt(tickDelta);if(Math.abs(tilt)<1e-3F)return;
        matrices.translate(0,.6F*scale,0);matrices.multiply(RotationAxis.POSITIVE_X.rotation(-tilt));matrices.translate(0,-.6F*scale,0);
    }
}
