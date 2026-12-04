package com.aetheria.client.model;

import com.aetheria.entity.*;
import net.fabricmc.api.*;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.minecraft.client.model.*;
import net.minecraft.client.render.entity.*;
import net.minecraft.client.render.entity.model.*;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

@Environment(EnvType.CLIENT)
public final class EchoRenderers {
    private static final EntityModelLayer TREANT = new EntityModelLayer(Identifier.of("aetheria","treant"),"main");
    private static final EntityModelLayer BIRD = new EntityModelLayer(Identifier.of("aetheria","songbird"),"main");
    public static void init() {
        EntityModelLayerRegistry.registerModelLayer(TREANT, TreantModel::data);
        EntityModelLayerRegistry.registerModelLayer(BIRD, BirdModel::data);
        EntityRendererRegistry.register(ModEntities.ROOT_WARDEN, TreantRenderer::new);
        EntityRendererRegistry.register(ModEntities.SONGBIRD, BirdRenderer::new);
        EntityRendererRegistry.register(ModEntities.GLOWFINCH, BirdRenderer::new);
        EntityRendererRegistry.register(ModEntities.ECHO_GUIDE, VillagerEntityRenderer::new);
        EntityRendererRegistry.register(ModEntities.ECHO_BOLT, SeekerSpellRenderer::new);
    }
    private static final class TreantRenderer extends MobEntityRenderer<RootWardenEntity,TreantModel> {
        TreantRenderer(EntityRendererFactory.Context context) { super(context,new TreantModel(context.getPart(TREANT)),1.2F); }
        @Override public Identifier getTexture(RootWardenEntity entity) { return com.aetheria.client.TextureCache.entity("ancient_treant"); }
    }
    private static final class BirdRenderer extends MobEntityRenderer<SongbirdEntity,BirdModel> {
        BirdRenderer(EntityRendererFactory.Context context) { super(context,new BirdModel(context.getPart(BIRD)),.2F); }
        @Override public Identifier getTexture(SongbirdEntity entity) { return com.aetheria.client.TextureCache.entity(entity.getType()==ModEntities.GLOWFINCH?"glowfinch":"songbird"); }
    }
    private static final class TreantModel extends SinglePartEntityModel<RootWardenEntity> {
        private final ModelPart root, head, leftArm, rightArm, leftLeg, rightLeg;
        TreantModel(ModelPart root) { this.root=root; head=root.getChild("head"); leftArm=root.getChild("left_arm"); rightArm=root.getChild("right_arm"); leftLeg=root.getChild("left_leg"); rightLeg=root.getChild("right_leg"); }
        static TexturedModelData data() {
            ModelData data=new ModelData(); ModelPartData root=data.getRoot();
            root.addChild("trunk",ModelPartBuilder.create().uv(0,0).cuboid(-8,-20,-7,16,30,14).uv(64,0).cuboid(-5,-12,-9,10,12,3),ModelTransform.pivot(0,-5,0));
            root.addChild("heart",ModelPartBuilder.create().uv(80,96).cuboid(-3,-3,-1,6,6,2),ModelTransform.of(0,-11,-10,0,0,.785F));
            root.addChild("back_crystal",ModelPartBuilder.create().uv(80,96).cuboid(-3,-3,-1,6,6,2),ModelTransform.of(0,-11,9,0,0,.785F));
            ModelPartData head=root.addChild("head",ModelPartBuilder.create().uv(0,48).cuboid(-7,-11,-6,14,13,12).uv(80,96).cuboid(-5,-6,-7,3,2,1).uv(80,96).cuboid(2,-6,-7,3,2,1),ModelTransform.pivot(0,-27,0));
            head.addChild("crown_l",ModelPartBuilder.create().uv(64,28).cuboid(-2,-17,-2,4,18,4).uv(64,50).cuboid(-5,-18,-4,10,6,9),ModelTransform.of(-6,-7,0,0,0,-.45F));
            head.addChild("crown_r",ModelPartBuilder.create().uv(64,28).cuboid(-2,-17,-2,4,18,4).uv(64,50).cuboid(-5,-18,-4,10,6,9),ModelTransform.of(6,-7,0,0,0,.45F));
            head.addChild("leaves",ModelPartBuilder.create().uv(64,50).cuboid(-7,-17,-6,14,6,12),ModelTransform.NONE);
            root.addChild("left_arm",ModelPartBuilder.create().uv(0,80).cuboid(-4,0,-5,9,29,10).uv(66,70).cuboid(-5,24,-7,12,8,13),ModelTransform.pivot(12,-23,0));
            root.addChild("right_arm",ModelPartBuilder.create().uv(0,80).mirrored().cuboid(-5,0,-5,9,29,10).uv(66,70).cuboid(-7,24,-7,12,8,13),ModelTransform.pivot(-12,-23,0));
            root.getChild("left_arm").addChild("canopy",ModelPartBuilder.create().uv(64,50).cuboid(-5,-3,-6,10,7,12),ModelTransform.NONE);
            root.getChild("right_arm").addChild("canopy",ModelPartBuilder.create().uv(64,50).cuboid(-5,-3,-6,10,7,12),ModelTransform.NONE);
            root.addChild("left_leg",ModelPartBuilder.create().uv(36,80).cuboid(-5,-5,-5,10,22,11),ModelTransform.pivot(6,7,0));
            root.addChild("right_leg",ModelPartBuilder.create().uv(36,80).cuboid(-5,-5,-5,10,22,11),ModelTransform.pivot(-6,7,0));
            return TexturedModelData.of(data,128,128);
        }
        @Override public ModelPart getPart(){return root;}
        @Override public void setAngles(RootWardenEntity e,float limb,float amount,float age,float yaw,float pitch){
            head.yaw=yaw*MathHelper.RADIANS_PER_DEGREE; head.pitch=pitch*MathHelper.RADIANS_PER_DEGREE;
            leftLeg.pitch=MathHelper.cos(limb*.5F)*.55F*amount; rightLeg.pitch=-leftLeg.pitch;
            leftArm.pitch=e.casting()?-2F:MathHelper.cos(limb*.5F+MathHelper.PI)*.3F*amount;
            rightArm.pitch=e.casting()?-2F:-leftArm.pitch;
            leftArm.roll=-.15F-MathHelper.sin(age*.045F)*.06F; rightArm.roll=-leftArm.roll;
        }
    }
    private static final class BirdModel extends SinglePartEntityModel<SongbirdEntity> {
        private final ModelPart root, body, left, right, head, feet;private java.util.List<ModelPart> all;
        BirdModel(ModelPart root){this.root=root;body=root.getChild("body");left=root.getChild("left");right=root.getChild("right");head=root.getChild("head");feet=root.getChild("feet");}
        static TexturedModelData data(){
            ModelData data=new ModelData();var r=data.getRoot();
            r.addChild("body",ModelPartBuilder.create().uv(0,0).cuboid(-2.5F,-6,-3,5,6,8).uv(0,15).cuboid(-2,-1,4,4,1,7),ModelTransform.pivot(0,22,0));
            r.addChild("head",ModelPartBuilder.create().uv(20,0).cuboid(-2.5F,-5,-4,5,5,5).uv(0,26).cuboid(-1,-2,-6,2,2,3),ModelTransform.pivot(0,16,-2));
            r.addChild("left",ModelPartBuilder.create().uv(20,12).cuboid(0,0,-3,1,5,8),ModelTransform.pivot(2.5F,16,0));
            r.addChild("right",ModelPartBuilder.create().uv(20,12).cuboid(-1,0,-3,1,5,8),ModelTransform.pivot(-2.5F,16,0));
            r.addChild("feet",ModelPartBuilder.create().uv(0,26).cuboid(-2,0,-1,1,3,1).cuboid(1,0,-1,1,3,1),ModelTransform.pivot(0,21,0));
            return TexturedModelData.of(data,64,32);
        }
        @Override public ModelPart getPart(){return root;}
        /**
         * No chão ele saltita, bica e inclina a cabeça; no ar bate as asas em rajadas e plana entre elas, com o corpo
         * inclinado no voo e os pés recolhidos.
         */
        @Override public void setAngles(SongbirdEntity e,float limb,float amount,float age,float yaw,float pitch){
            if(all==null)all=root.traverse().toList();for(var part:all)part.resetTransform();
            head.yaw=yaw*MathHelper.RADIANS_PER_DEGREE;head.pitch=pitch*MathHelper.RADIANS_PER_DEGREE;
            float seed=e.getId()*17;
            if(!e.isOnGround()){
                float burst=MathHelper.sin(age*.13F+seed)>-.35F?1:.12F; // rajadas de batidas, depois um planeio com as asas abertas
                left.roll=-.2F+MathHelper.cos(age*1.6F)*1.15F*burst-(1-burst)*.9F;right.roll=-left.roll;
                body.pitch=.25F;head.pitch-=.2F;
                feet.pitch=1.2F;feet.pivotZ+=1.5F;
                root.pivotY=MathHelper.sin(age*1.6F)*.6F*burst;
                return;
            }
            left.roll=.08F;right.roll=-.08F;
            float hop=amount>.03F?Math.abs(MathHelper.sin(limb*1.8F)):0;
            root.pivotY=-hop*1.8F;
            body.pitch=-hop*.15F;
            // parado: bicadas rápidas no chão, cabeça inclinada, uma sacudida de asa de vez em quando
            float t=(age+seed)%90;
            if(amount<=.03F&&t>60&&t<75){float k=MathHelper.sin((t-60)/15F*MathHelper.PI*3);head.pitch+=Math.max(0,k)*.9F;head.pivotY+=Math.max(0,k)*.8F;}
            if(amount<=.03F&&t>20&&t<40)head.roll=MathHelper.sin((t-20)/20F*MathHelper.PI)*.45F;
            if((age+seed)%140>134){left.roll=.5F;right.roll=-.5F;}
        }
    }
    private EchoRenderers() { }
}
