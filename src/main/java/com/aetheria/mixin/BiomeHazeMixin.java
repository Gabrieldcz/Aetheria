package com.aetheria.mixin;

import com.aetheria.util.BiomeHaze;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** F12: the haze of each biome (BiomeHaze): the terrain fog starts closer in thick places, eased over a few seconds. */
@Mixin(BackgroundRenderer.class)
public abstract class BiomeHazeMixin {
    @Unique private static float aetheria$share=1F;
    @Shadow private static float red;
    @Shadow private static float green;
    @Shadow private static float blue;

    /** F14: in a sandstorm the sky and fog take the colour of the sand. */
    @Inject(method="render",at=@At("TAIL"))
    private static void aetheria$sandSky(Camera camera,float tickDelta,net.minecraft.client.world.ClientWorld world,int viewDistance,float skyDarkness,CallbackInfo ci){
        float storm=com.aetheria.client.BiomeAmbience.storm();
        if(storm<=0||camera.getSubmersionType()!=CameraSubmersionType.NONE)return;
        float[] c=com.aetheria.util.Sandstorm.tint(red,green,blue,storm,com.aetheria.client.BiomeAmbience.mood()==com.aetheria.util.AmbienceRules.Mood.CANYON);
        red=c[0];green=c[1];blue=c[2];
        RenderSystem.clearColor(red,green,blue,0F);
    }

    @Inject(method="applyFog",at=@At("TAIL"))
    private static void aetheria$haze(Camera camera,BackgroundRenderer.FogType type,float viewDistance,boolean thick,float tickDelta,CallbackInfo ci){
        if(type!=BackgroundRenderer.FogType.FOG_TERRAIN||thick||camera.getSubmersionType()!=CameraSubmersionType.NONE)return;
        var world=MinecraftClient.getInstance().world;if(world==null)return;
        var pos=camera.getBlockPos();
        String path=world.getBiome(pos).getKey().map(k->k.getValue().getPath()).orElse("");
        long time=world.getTimeOfDay()%24000L;boolean night=time>13000L&&time<23000L;
        // F14: a sandstorm closes the haze in further (Sandstorm).
        aetheria$share=BiomeHaze.ease(aetheria$share,com.aetheria.util.Sandstorm.hazeShare(BiomeHaze.startShare(path,night),com.aetheria.client.BiomeAmbience.storm()));
        float storm=com.aetheria.client.BiomeAmbience.storm();
        if(aetheria$share>=.999F&&storm<=0)return;
        float end=RenderSystem.getShaderFogEnd(),start=RenderSystem.getShaderFogStart();
        if(storm>0){end=com.aetheria.util.Sandstorm.fogEnd(end,storm);RenderSystem.setShaderFogEnd(end);}
        RenderSystem.setShaderFogStart(Math.min(start,end*aetheria$share));
    }
}
