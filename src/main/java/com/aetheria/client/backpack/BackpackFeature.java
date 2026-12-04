package com.aetheria.client.backpack;

import com.aetheria.backpack.BackpackItem;
import com.aetheria.backpack.BackpackTier;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ArmorItem;
import net.minecraft.util.Identifier;
import java.util.EnumMap;
import java.util.Map;

/**
 * A mochila nas costas do jogador: uma mochila quadrada (corpo, uma aba sobre o topo, um bolso de cada lado e um do
 * lado de fora) com duas alças sobre os ombros, com textura por nível de textures/entity/backpack/<tier>.png (64x32,
 * organizada por tools/gen_backpack_art.py para casar com as caixas abaixo). Ela gira e se curva com o corpo (agachado
 * inclusive) e fica um pixel mais para fora, alças também, sobre um peitoral.
 */
public final class BackpackFeature extends FeatureRenderer<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> {
    private static final ModelPart BARE=model(0),ARMORED=model(1);
    private static final Map<BackpackTier,Identifier> TEX=new EnumMap<>(BackpackTier.class);
    public BackpackFeature(FeatureRendererContext<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> context){super(context);}

    /** Caixas no espaço do corpo (pixels; o corpo vai de x -4..4, y 0..12, z -2..2), empurradas para fora em {@code d} sobre a armadura. */
    static ModelPart model(int d){
        var data=new ModelData();var root=data.getRoot();float z=2.05F+d;
        root.addChild("pack",ModelPartBuilder.create()
            .uv(0,0).cuboid(-4,1,z,8,10,4)
            .uv(0,14).cuboid(-4,0,z,8,4,4,new Dilation(.3F))
            .uv(24,0).cuboid(-6,5,z+.5F,2,5,3).cuboid(4,5,z+.5F,2,5,3)
            .uv(24,8).cuboid(-3,6,z+4,6,4,1),ModelTransform.NONE);
        root.addChild("straps",ModelPartBuilder.create()
            .uv(40,0).cuboid(-3,-1-d,-2-d,1,1,4+2*d).cuboid(2,-1-d,-2-d,1,1,4+2*d)
            .uv(40,8).cuboid(-3,0,-3.05F-d,1,8,1).cuboid(2,0,-3.05F-d,1,8,1),ModelTransform.NONE);
        return TexturedModelData.of(data,64,32).createModel();
    }

    @Override public void render(MatrixStack m,VertexConsumerProvider buffers,int light,AbstractClientPlayerEntity p,float limb,float limbDistance,float delta,float age,float yaw,float pitch){
        if(p.isInvisible()||!(BackpackClient.worn(p.getId()) instanceof BackpackItem pack))return;
        var body=getContextModel().body;if(!body.visible)return;
        m.push();body.rotate(m);
        var tex=TEX.computeIfAbsent(pack.tier(),t->Identifier.of("aetheria","textures/entity/backpack/"+t.key()+".png"));
        var model=p.getEquippedStack(EquipmentSlot.CHEST).getItem() instanceof ArmorItem?ARMORED:BARE;
        model.render(m,buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(tex)),light,OverlayTexture.DEFAULT_UV);
        m.pop();
    }
}
