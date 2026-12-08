package com.aetheria.mixin;

import com.aetheria.util.BiomeHaze;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** F12: the haze of each biome (BiomeHaze): the terrain fog starts closer in thick places, eased over a few seconds. */
@Mixin(BackgroundRenderer.class)
public abstract class BiomeHazeMixin {
    @Unique private static float aetheria$share=1F;

    @Inject(method="applyFog",at=@At("TAIL"))
    private static void aetheria$haze(Camera camera,BackgroundRenderer.FogType type,float viewDistance,boolean thick,float tickDelta,CallbackInfo ci){
        if(type!=BackgroundRenderer.FogType.FOG_TERRAIN||thick||camera.getSubmersionType()!=CameraSubmersionType.NONE)return;
        var world=MinecraftClient.getInstance().world;if(world==null)return;
        var pos=camera.getBlockPos();
        String path=world.getBiome(pos).getKey().map(k->k.getValue().getPath()).orElse("");
        long time=world.getTimeOfDay()%24000L;boolean night=time>13000L&&time<23000L;
        aetheria$share=BiomeHaze.ease(aetheria$share,BiomeHaze.startShare(path,night));
        if(aetheria$share>=.999F)return;
        float end=RenderSystem.getShaderFogEnd(),start=RenderSystem.getShaderFogStart();
        RenderSystem.setShaderFogStart(Math.min(start,end*aetheria$share));
    }
}
