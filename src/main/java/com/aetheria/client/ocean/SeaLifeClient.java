package com.aetheria.client.ocean;

import com.aetheria.ocean.*;
import net.fabricmc.api.*;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.minecraft.client.render.RenderLayer;

/** Client wiring for the living-sea pass: creature renderers, plant render layers and the ambient shoals and gulls. */
@Environment(EnvType.CLIENT)
public final class SeaLifeClient {
    public static void init(){
        for(var e:OceanLife.TYPES.entrySet()){
            var k=e.getKey();
            EntityModelLayerRegistry.registerModelLayer(SeaCreatureRenderer.layer(k),()->SeaCreatureRenderer.data(k));
            EntityRendererRegistry.register(e.getValue(),c->new SeaCreatureRenderer(c,k));
        }
        BlockRenderLayerMap.INSTANCE.putBlocks(RenderLayer.getCutout(),OceanLife.GLOW_ALGAE,OceanLife.SEA_ANEMONE);
        ClientTickEvents.END_CLIENT_TICK.register(AmbientSea::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(AmbientSea::render);
    }
    private SeaLifeClient(){}
}
