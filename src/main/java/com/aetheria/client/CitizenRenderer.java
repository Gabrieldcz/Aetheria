package com.aetheria.client;

import com.aetheria.entity.CitizenEntity;
import com.aetheria.entity.CitizenLooks;
import net.minecraft.client.model.*;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import java.util.HashMap;
import java.util.Map;

/**
 * Moradores da cidade (tools/generate_citizens.py): uma skin pintada por variante sobre o corpo do jogador (braços finos para mulheres), uma piscada
 * a cada poucos segundos e acessórios 3D por cima - capacetes de aba com plumas, ombreiras e capas para os guardas, chapéus,
 * capuzes, toucas, bonés, mochilas e bolsas para todos os outros - tingidos por variante.
 */
public final class CitizenRenderer extends BipedEntityRenderer<CitizenEntity,PlayerEntityModel<CitizenEntity>> {
    private static final Identifier ATLAS=Identifier.of("aetheria","textures/entity/citizen/accessories.png");
    private final PlayerEntityModel<CitizenEntity> wide,slim;

    public CitizenRenderer(EntityRendererFactory.Context ctx){
        super(ctx,new PlayerEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER),false),.5F);
        wide=model;slim=new PlayerEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER_SLIM),true);
        addFeature(new Accessories(this));
    }
    @Override public void render(CitizenEntity c,float yaw,float delta,MatrixStack m,VertexConsumerProvider v,int light){
        model=c.looks().slim()?slim:wide;
        // Um arco sendo puxado (os arqueiros, as sentinelas nas torres) e um escudo erguido aparecem nos braços.
        var active=c.isUsingItem()?c.getActiveItem():net.minecraft.item.ItemStack.EMPTY;
        model.rightArmPose=active.isOf(net.minecraft.item.Items.BOW)?net.minecraft.client.render.entity.model.BipedEntityModel.ArmPose.BOW_AND_ARROW:net.minecraft.client.render.entity.model.BipedEntityModel.ArmPose.EMPTY;
        model.leftArmPose=active.isOf(net.minecraft.item.Items.SHIELD)?net.minecraft.client.render.entity.model.BipedEntityModel.ArmPose.BLOCK:net.minecraft.client.render.entity.model.BipedEntityModel.ArmPose.EMPTY;
        super.render(c,yaw,delta,m,v,light);
    }
    private static final Map<String,Identifier[]> TEXTURES=new HashMap<>();
    /** Nunca o atlas de acessórios: aquela folha de 128x128 esticada sobre o modelo do jogador era o cidadão embaralhado. */
    @Override public Identifier getTexture(CitizenEntity c){
        var looks=c.looks();
        // Cada cidadão pisca no seu próprio ritmo, por três ticks a cada quatro segundos, mais ou menos.
        boolean blink=Math.floorMod(c.age+c.getUuid().hashCode(),83)<3;
        return TEXTURES.computeIfAbsent(looks.id(),id->new Identifier[]{Identifier.of("aetheria","textures/entity/citizen/"+id+".png"),Identifier.of("aetheria","textures/entity/citizen/"+id+"_blink.png")})[blink?1:0];
    }

    /** As caixas dos acessórios de citizens.json, cada uma presa à parte do corpo que acompanha. */
    private static final class Accessories extends FeatureRenderer<CitizenEntity,PlayerEntityModel<CitizenEntity>> {
        private final ModelPart root;
        private final Map<String,ModelPart> parts=new HashMap<>();
        private final Map<String,String> anchorOf=new HashMap<>();
        private final Map<String,Float> restPitch=new HashMap<>();
        private final Map<String,ModelPart> anchorPart=new HashMap<>();private ModelPart head,body,rightArm,leftArm;

        Accessories(FeatureRendererContext<CitizenEntity,PlayerEntityModel<CitizenEntity>> ctx){
            super(ctx);
            var json=CitizenLooks.json();var data=new ModelData();var anchors=new HashMap<String,ModelPartData>();
            for(String a:new String[]{"head","body","right_arm","left_arm"})anchors.put(a,data.getRoot().addChild(a,ModelPartBuilder.create(),ModelTransform.NONE));
            float k=MathHelper.RADIANS_PER_DEGREE;
            for(var el:json.getAsJsonArray("bones")){
                var b=el.getAsJsonObject();var builder=ModelPartBuilder.create();
                for(var ce:b.getAsJsonArray("cubes")){
                    var c=ce.getAsJsonObject();var o=c.getAsJsonArray("origin");var s=c.getAsJsonArray("size");var uv=c.getAsJsonArray("uv");
                    builder.uv(uv.get(0).getAsInt(),uv.get(1).getAsInt()).cuboid(o.get(0).getAsFloat(),o.get(1).getAsFloat(),o.get(2).getAsFloat(),
                        s.get(0).getAsFloat(),s.get(1).getAsFloat(),s.get(2).getAsFloat(),new Dilation(c.get("dilation").getAsFloat()));
                }
                var pv=b.getAsJsonArray("pivot");var r=b.getAsJsonArray("rotation");String name=b.get("name").getAsString(),anchor=b.get("anchor").getAsString();
                anchors.get(anchor).addChild(name,builder,ModelTransform.of(pv.get(0).getAsFloat(),pv.get(1).getAsFloat(),pv.get(2).getAsFloat(),
                    r.get(0).getAsFloat()*k,r.get(1).getAsFloat()*k,r.get(2).getAsFloat()*k));
                anchorOf.put(name,anchor);restPitch.put(name,r.get(0).getAsFloat()*k);
            }
            var size=json.getAsJsonArray("texture_size");
            root=TexturedModelData.of(data,size.get(0).getAsInt(),size.get(1).getAsInt()).createModel();
            for(var e:anchorOf.entrySet()){parts.put(e.getKey(),root.getChild(e.getValue()).getChild(e.getKey()));anchorPart.put(e.getKey(),root.getChild(e.getValue()));}
            head=root.getChild("head");body=root.getChild("body");rightArm=root.getChild("right_arm");leftArm=root.getChild("left_arm");
        }

        @Override public void render(MatrixStack m,VertexConsumerProvider v,int light,CitizenEntity c,float limb,float amount,float delta,float age,float yaw,float pitch){
            var looks=c.looks();if(c.isInvisible()||looks.accessories().isEmpty())return;
            var body=getContextModel();
            head.copyTransform(body.head);this.body.copyTransform(body.body);rightArm.copyTransform(body.rightArm);leftArm.copyTransform(body.leftArm);
            var buffer=v.getBuffer(RenderLayer.getEntityCutoutNoCull(ATLAS));int overlay=getOverlay(c,0);
            for(String name:looks.accessories()){
                var part=parts.get(name);if(part==null)continue;
                // A capa se ergue atrás de um guarda caminhando.
                if(name.equals("cape"))part.pitch=restPitch.get(name)+Math.min(1,amount)*.55F+MathHelper.sin(age*.08F)*.03F;
                int tint=0xFF000000|looks.tint().getOrDefault(name,0xFFFFFF);
                m.push();root.rotate(m);anchorPart.get(name).rotate(m);
                part.render(m,buffer,light,overlay,tint);
                m.pop();
            }
        }
        private static int getOverlay(CitizenEntity c,float u){return OverlayTexture.packUv(OverlayTexture.getU(u),OverlayTexture.getV(c.hurtTime>0||c.deathTime>0));}
    }
}
