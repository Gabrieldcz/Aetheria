package com.aetheria.mixin;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.particle.ParticleTextureSheet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import java.util.Map;
import java.util.Queue;
/** Visão somente leitura das partículas vivas, para o QA de desempenho (quais tipos enchem a tela). */
@Mixin(ParticleManager.class)
public interface ParticleManagerAccessor {
    @Accessor("particles") Map<ParticleTextureSheet,Queue<Particle>> aetheria$particles();
}
