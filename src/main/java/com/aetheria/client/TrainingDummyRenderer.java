package com.aetheria.client;

import com.aetheria.Aetheria;
import com.aetheria.entity.TrainingDummyEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/**
 * Boneco de treino esculpido em madeira e juta que balança de forma dinâmica quando atingido.
 */
@Environment(EnvType.CLIENT)
public final class TrainingDummyRenderer extends MobEntityRenderer<TrainingDummyEntity, TrainingDummyRenderer.DummyModel> {
    public static final EntityModelLayer LAYER = new EntityModelLayer(Identifier.of(Aetheria.MOD_ID, "training_dummy"), "main");
    private static final Identifier TEXTURE = Identifier.of(Aetheria.MOD_ID, "textures/entity/training_dummy.png");

    public TrainingDummyRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new DummyModel(ctx.getPart(LAYER)), 0.45F);
    }

    @Override
    public Identifier getTexture(TrainingDummyEntity entity) {
        return TEXTURE;
    }

    public static TexturedModelData getTexturedModelData() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();
        // Placa de base de madeira no chão.
        root.addChild("base",
                ModelPartBuilder.create().uv(0, 48).cuboid(-6.0F, -2.0F, -6.0F, 12.0F, 2.0F, 12.0F, Dilation.NONE),
                ModelTransform.pivot(0.0F, 24.0F, 0.0F));
        // Conjunto do poste articulado (balança quando atingido).
        ModelPartData body = root.addChild("post",
                ModelPartBuilder.create()
                        // Poste vertical de madeira
                        .uv(0, 22).cuboid(-1.5F, -24.0F, -1.5F, 3.0F, 22.0F, 3.0F, Dilation.NONE)
                        // Braços da travessa horizontal
                        .uv(12, 34).cuboid(-10.0F, -20.0F, -1.5F, 20.0F, 3.0F, 3.0F, Dilation.NONE)
                        // Tronco de juta recheado com alvo no peito
                        .uv(0, 0).cuboid(-5.0F, -22.0F, -3.5F, 10.0F, 13.0F, 7.0F, Dilation.NONE)
                        // Ombreiras de couro
                        .uv(34, 0).cuboid(-8.5F, -21.5F, -2.5F, 3.5F, 5.0F, 5.0F, Dilation.NONE)
                        .uv(34, 10).cuboid(5.0F, -21.5F, -2.5F, 3.5F, 5.0F, 5.0F, Dilation.NONE)
                        // Cabeça de juta recheada
                        .uv(14, 20).cuboid(-3.5F, -30.0F, -3.5F, 7.0F, 7.0F, 7.0F, Dilation.NONE),
                ModelTransform.pivot(0.0F, 22.0F, 0.0F));
        // Crista de palha no alto da cabeça.
        body.addChild("straw",
                ModelPartBuilder.create().uv(42, 24).cuboid(-2.0F, -32.0F, -2.0F, 4.0F, 2.0F, 4.0F, Dilation.NONE),
                ModelTransform.NONE);
        return TexturedModelData.of(data, 64, 64);
    }

    public static final class DummyModel extends EntityModel<TrainingDummyEntity> {
        private final ModelPart root;
        private final ModelPart post;

        public DummyModel(ModelPart root) {
            this.root = root;
            this.post = root.getChild("post");
        }

        @Override
        public void setAngles(TrainingDummyEntity entity, float limbAngle, float limbDistance, float animationProgress, float headYaw, float headPitch) {
            post.pitch = 0.0F;
            post.roll = 0.0F;
            if (entity.hurtTime > 0) {
                float t = entity.hurtTime / 10.0F;
                float swing = MathHelper.sin(t * (float) Math.PI * 2.5F) * t;
                post.pitch = swing * 0.28F;
                post.roll = MathHelper.cos(t * (float) Math.PI * 2.0F) * t * 0.14F;
            }
        }

        @Override
        public void render(MatrixStack matrices, VertexConsumer vertices, int light, int overlay, int color) {
            root.render(matrices, vertices, light, overlay, color);
        }
    }
}
