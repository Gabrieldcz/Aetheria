package com.aetheria.client;

import com.aetheria.Aetheria;
import com.aetheria.entity.ModEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.entity.CowEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.ZombieEntityRenderer;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.passive.CowEntity;
import net.minecraft.util.Identifier;

/**
 * Renderizadores das entidades.
 *
 * <p>Reaproveitam os modelos vanilla com textura propria: o mob e reconhecivel e nunca
 * aparece como textura faltando. Arte definitiva (modelo e animacao proprios) fica para
 * depois da vertical slice.</p>
 */
public final class ModEntityRenderers {

    public static void init() {
        EntityRendererRegistry.register(ModEntities.ROOT_STALKER, RootStalkerRenderer::new);
        EntityRendererRegistry.register(ModEntities.CRYSTAL_DEER, CrystalDeerRenderer::new);
        EntityRendererRegistry.register(ModEntities.TRAVELER, TravelerRenderer::new);
        EntityRendererRegistry.register(ModEntities.CITIZEN, CitizenRenderer::new);
        EntityRendererRegistry.register(ModEntities.EARTH_BOULDER, EarthBoulderRenderer::new);
        net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry.registerModelLayer(TrainingDummyRenderer.LAYER, TrainingDummyRenderer::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.TRAINING_DUMMY, TrainingDummyRenderer::new);
        DragonRenderer.register();
        BeastRenderer.register();
        Aetheria.LOGGER.info("[Aetheria] Renderizadores de entidade registrados.");
    }

    private static final class RootStalkerRenderer extends ZombieEntityRenderer {
        private static final Identifier TEXTURE =
                Identifier.of(Aetheria.MOD_ID, "textures/entity/root_stalker.png");

        RootStalkerRenderer(EntityRendererFactory.Context context) {
            super(context);
        }

        @Override
        public Identifier getTexture(ZombieEntity entity) {
            return TEXTURE;
        }
    }

    private static final class CrystalDeerRenderer extends CowEntityRenderer {
        private static final Identifier TEXTURE =
                Identifier.of(Aetheria.MOD_ID, "textures/entity/crystal_deer.png");

        CrystalDeerRenderer(EntityRendererFactory.Context context) {
            super(context);
        }

        @Override
        public Identifier getTexture(CowEntity entity) {
            return TEXTURE;
        }
    }

    private ModEntityRenderers() {
    }
}
