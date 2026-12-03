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
 * In first person, a particle less than a block from the eye is skipped too: a spell bursting around its caster put
 * motes right against the eye, where one covered a fifth of the screen as a flat square (F2 contact sheets). It is
 * drawn again as soon as it drifts away.
 */
@Mixin(ParticleManager.class)
public abstract class ParticleFrustumMixin {
    /** Blocks from the eye within which a particle is not drawn in first person. */
    private static final double NEAR=1.0;
    @Redirect(method="renderParticles",at=@At(value="INVOKE",target="Lnet/minecraft/client/particle/Particle;buildGeometry(Lnet/minecraft/client/render/VertexConsumer;Lnet/minecraft/client/render/Camera;F)V"))
    private void aetheria$cull(Particle particle,VertexConsumer consumer,Camera camera,float delta){
        // Efeitos presos à câmera (o rosto do guardião ancião) não estão onde a caixa deles diz: são sempre desenhados.
        if(particle instanceof net.minecraft.client.particle.ElderGuardianAppearanceParticle){particle.buildGeometry(consumer,camera,delta);return;}
        var box=particle.getBoundingBox();
        if(!camera.isThirdPerson()&&box.getCenter().squaredDistanceTo(camera.getPos())<NEAR*NEAR)return;
        var frustum=((WorldRendererAccessor)MinecraftClient.getInstance().worldRenderer).aetheria$frustum();
        if(com.aetheria.util.AiActivation.ENABLED&&frustum!=null&&!frustum.isVisible(box.expand(1)))return;
        particle.buildGeometry(consumer,camera,delta);
    }
}
