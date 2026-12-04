package com.aetheria.mixin;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
/**
 * O vanilla monta a geometria de todas as partículas a cada frame, inclusive as que estão atrás do jogador; cada uma delas também
 * lê a luz do mundo. Partículas fora do frustum da câmera são puladas (elas continuam com tick e envelhecendo como antes).
 */
@Mixin(ParticleManager.class)
public abstract class ParticleFrustumMixin {
    @Redirect(method="renderParticles",at=@At(value="INVOKE",target="Lnet/minecraft/client/particle/Particle;buildGeometry(Lnet/minecraft/client/render/VertexConsumer;Lnet/minecraft/client/render/Camera;F)V"))
    private void aetheria$cull(Particle particle,VertexConsumer consumer,Camera camera,float delta){
        var frustum=((WorldRendererAccessor)MinecraftClient.getInstance().worldRenderer).aetheria$frustum();
        // Efeitos presos à câmera (o rosto do guardião ancião) não estão onde a caixa deles diz: são sempre desenhados.
        if(com.aetheria.util.AiActivation.ENABLED&&frustum!=null&&!(particle instanceof net.minecraft.client.particle.ElderGuardianAppearanceParticle)&&!frustum.isVisible(particle.getBoundingBox().expand(1)))return;
        particle.buildGeometry(consumer,camera,delta);
    }
}
