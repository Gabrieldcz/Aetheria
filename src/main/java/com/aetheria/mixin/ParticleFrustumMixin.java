package com.aetheria.mixin;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
/**
 * Vanilla builds the geometry of every particle each frame, including the ones behind the player; each of them also
 * reads the world light. Particles outside the camera frustum are skipped (they still tick and age as before).
 */
@Mixin(ParticleManager.class)
public abstract class ParticleFrustumMixin {
    @Redirect(method="renderParticles",at=@At(value="INVOKE",target="Lnet/minecraft/client/particle/Particle;buildGeometry(Lnet/minecraft/client/render/VertexConsumer;Lnet/minecraft/client/render/Camera;F)V"))
    private void aetheria$cull(Particle particle,VertexConsumer consumer,Camera camera,float delta){
        var frustum=((WorldRendererAccessor)MinecraftClient.getInstance().worldRenderer).aetheria$frustum();
        // Camera-anchored effects (the elder guardian's face) are not where their box says: always drawn.
        if(com.aetheria.util.AiActivation.ENABLED&&frustum!=null&&!(particle instanceof net.minecraft.client.particle.ElderGuardianAppearanceParticle)&&!frustum.isVisible(particle.getBoundingBox().expand(1)))return;
        particle.buildGeometry(consumer,camera,delta);
    }
}
