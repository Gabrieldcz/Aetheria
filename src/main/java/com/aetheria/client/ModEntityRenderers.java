package com.aetheria.client;

import com.aetheria.Aetheria;
import com.aetheria.entity.ModEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

/**
 * Renderizadores das entidades.
 *
 * <p>As criaturas com modelo proprio (Espreitador de Raiz, Cervo de Cristal, chefes, fauna) sao
 * registradas depois, em client/model/FantasyRenderers.</p>
 */
public final class ModEntityRenderers {

    public static void init() {
        // The Root Stalker and the Crystal Deer are drawn by client/model/FantasyRenderers (registered after this).
        EntityRendererRegistry.register(ModEntities.TRAVELER, TravelerRenderer::new);
        EntityRendererRegistry.register(ModEntities.CITIZEN, CitizenRenderer::new);
        EntityRendererRegistry.register(ModEntities.EARTH_BOULDER, EarthBoulderRenderer::new);
        net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry.registerModelLayer(TrainingDummyRenderer.LAYER, TrainingDummyRenderer::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.TRAINING_DUMMY, TrainingDummyRenderer::new);
        DragonRenderer.register();
        BeastRenderer.register();
        Aetheria.LOGGER.info("[Aetheria] Renderizadores de entidade registrados.");
    }
}
