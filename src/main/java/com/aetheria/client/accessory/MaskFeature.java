package com.aetheria.client.accessory;

import com.aetheria.accessory.AccessoryItem;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/**
 * Uma máscara em uso: uma placa 10x10 logo à frente do rosto (um pixel do modelo além da cabeça em todos os lados, para orelhas, chifres
 * e tentáculos), com textura de textures/entity/mask/<id>.png e os buracos dos olhos recortados. Ela gira com a cabeça.
 */
public final class MaskFeature extends FeatureRenderer<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> {
    private static final java.util.Map<String,net.minecraft.util.Identifier> TEX=new java.util.HashMap<>();
    public MaskFeature(FeatureRendererContext<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> context){super(context);}
    @Override public void render(MatrixStack m,VertexConsumerProvider buffers,int light,AbstractClientPlayerEntity p,float limb,float limbDistance,float delta,float age,float yaw,float pitch){
        if(p.isInvisible()||!(AccessoryClient.mask(p.getId()) instanceof AccessoryItem mask))return;
        var head=getContextModel().head;if(!head.visible)return;
        m.push();head.rotate(m);
        var tex=TEX.computeIfAbsent(mask.power(),power->com.aetheria.client.TextureCache.entity("mask/"+power));
        var v=buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(tex));var e=m.peek();
        // Só um pouco à frente do rosto, ou da frente do capacete quando há um.
        float z=p.getEquippedStack(net.minecraft.entity.EquipmentSlot.HEAD).isEmpty()?-4.35F/16:-5.15F/16;
        float x0=-5/16F,x1=5/16F,y0=-9/16F,y1=1/16F;
        v.vertex(e,x0,y0,z).color(-1).texture(0,0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e,0,0,-1);
        v.vertex(e,x0,y1,z).color(-1).texture(0,1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e,0,0,-1);
        v.vertex(e,x1,y1,z).color(-1).texture(1,1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e,0,0,-1);
        v.vertex(e,x1,y0,z).color(-1).texture(1,0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e,0,0,-1);
        m.pop();
    }
}
