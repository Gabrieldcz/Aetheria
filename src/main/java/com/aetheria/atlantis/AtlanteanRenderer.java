package com.aetheria.atlantis;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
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
import java.util.*;

/**
 * Atlantes (tools/generate_atlanteans.py): uma pele pintada sobre o corpo de jogador (braços finos para as mulheres), um piscar, uma camada
 * de runas e olhos que brilha no escuro e respira devagar, e seu equipamento nascido do mar em 3D - cristas e barbatanas nas orelhas,
 * ombreiras de concha, uma barbatana dorsal, a coroa da rainha, o capuz da oráculo e mantos que balançam.
 */
@Environment(EnvType.CLIENT)
public final class AtlanteanRenderer extends BipedEntityRenderer<AtlanteanEntity,PlayerEntityModel<AtlanteanEntity>> {
 private static final Identifier ATLAS=Identifier.of("aetheria","textures/entity/atlantean/accessories.png");
 private static final Map<String,Identifier[]> TEXTURES=new HashMap<>();
 private final PlayerEntityModel<AtlanteanEntity> wide,slim;
 public AtlanteanRenderer(EntityRendererFactory.Context ctx){
  super(ctx,new PlayerEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER),false),.5F);
  wide=model;slim=new PlayerEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER_SLIM),true);
  addFeature(new Glow(this));addFeature(new Gear(this));
 }
 @Override public void render(AtlanteanEntity e,float yaw,float delta,MatrixStack m,VertexConsumerProvider v,int light){model=e.looks().slim()?slim:wide;super.render(e,yaw,delta,m,v,light);}
 private static Identifier[] textures(String id){return TEXTURES.computeIfAbsent(id,k->new Identifier[]{Identifier.of("aetheria","textures/entity/atlantean/"+k+".png"),
  Identifier.of("aetheria","textures/entity/atlantean/"+k+"_blink.png"),Identifier.of("aetheria","textures/entity/atlantean/"+k+"_glow.png")});}
 @Override public Identifier getTexture(AtlanteanEntity e){boolean blink=Math.floorMod(e.age+e.getUuid().hashCode(),97)<3;return textures(e.looks().id())[blink?1:0];}

 /** Runas, olhos e reflexos de escamas, iluminados como se pela própria luz. */
 private static final class Glow extends FeatureRenderer<AtlanteanEntity,PlayerEntityModel<AtlanteanEntity>> {
  Glow(FeatureRendererContext<AtlanteanEntity,PlayerEntityModel<AtlanteanEntity>> ctx){super(ctx);}
  @Override public void render(MatrixStack m,VertexConsumerProvider v,int light,AtlanteanEntity e,float limb,float amount,float delta,float age,float yaw,float pitch){
   if(e.isInvisible())return;
   float pulse=.65F+.35F*MathHelper.sin((age+Math.floorMod(e.getUuid().hashCode(),100))*.07F);int c=(int)(255*pulse);
   getContextModel().render(m,v.getBuffer(RenderLayer.getEyes(textures(e.looks().id())[2])),0xF000F0,OverlayTexture.DEFAULT_UV,0xFF000000|c<<16|c<<8|c);
  }
 }
 /** Cada peça é uma âncora vazia que copia a pose da sua parte do corpo, com as caixas como filhas na própria pose de repouso. */
 private static final class Gear extends FeatureRenderer<AtlanteanEntity,PlayerEntityModel<AtlanteanEntity>> {
  private final Map<String,ModelPart> holders=new HashMap<>();private final Map<String,String> anchors=new HashMap<>();
  Gear(FeatureRendererContext<AtlanteanEntity,PlayerEntityModel<AtlanteanEntity>> ctx){
   super(ctx);var data=new ModelData();var root=data.getRoot();
   piece(root,"crest","head",ModelPartBuilder.create().uv(0,0).cuboid(-.5F,-12,-3,1,4,8,new Dilation(.1F)),ModelTransform.NONE);
   piece(root,"fin_r","head",ModelPartBuilder.create().uv(18,0).cuboid(-5.4F,-7.5F,-1.5F,1,5,4),ModelTransform.NONE);
   piece(root,"fin_l","head",ModelPartBuilder.create().uv(28,0).mirrored().cuboid(4.4F,-7.5F,-1.5F,1,5,4),ModelTransform.NONE);
   piece(root,"crown","head",ModelPartBuilder.create().uv(0,12).cuboid(-4.5F,-10,-5,9,2,1).uv(0,12).cuboid(-4.5F,-10,4,9,2,1).uv(20,12).cuboid(-5,-10,-4.5F,1,2,9).uv(20,12).cuboid(4,-10,-4.5F,1,2,9)
    .uv(40,12).cuboid(-.5F,-12.5F,-5.2F,1,3,1).uv(40,12).cuboid(-3.5F,-11.5F,-5.2F,1,2,1).uv(40,12).cuboid(2.5F,-11.5F,-5.2F,1,2,1),ModelTransform.NONE);
   piece(root,"hood","head",ModelPartBuilder.create().uv(64,0).cuboid(-4.5F,-8.8F,-4.5F,9,9,9,new Dilation(.35F)),ModelTransform.NONE);
   piece(root,"mantle","body",ModelPartBuilder.create().uv(0,24).cuboid(-5,0,0,10,20,1),ModelTransform.of(0,0,2.6F,.08F,0,0));
   piece(root,"dorsal","body",ModelPartBuilder.create().uv(48,0).cuboid(-.5F,1,2.6F,1,8,4),ModelTransform.NONE);
   piece(root,"pauldron_r","right_arm",ModelPartBuilder.create().uv(24,24).cuboid(-4,-2.6F,-3,5,3,6,new Dilation(.3F)),ModelTransform.NONE);
   piece(root,"pauldron_l","left_arm",ModelPartBuilder.create().uv(24,24).mirrored().cuboid(-1,-2.6F,-3,5,3,6,new Dilation(.3F)),ModelTransform.NONE);
   var model=TexturedModelData.of(data,128,64).createModel();
   for(var name:anchors.keySet())holders.put(name,model.getChild(name));
  }
  private void piece(ModelPartData root,String name,String anchor,ModelPartBuilder boxes,ModelTransform rest){root.addChild(name,ModelPartBuilder.create(),ModelTransform.NONE).addChild("boxes",boxes,rest);anchors.put(name,anchor);}
  @Override public void render(MatrixStack m,VertexConsumerProvider v,int light,AtlanteanEntity e,float limb,float amount,float delta,float age,float yaw,float pitch){
   var looks=e.looks();if(e.isInvisible()||looks.accessories().isEmpty())return;
   var body=getContextModel();var buffer=v.getBuffer(RenderLayer.getEntityCutoutNoCull(ATLAS));
   int overlay=OverlayTexture.packUv(OverlayTexture.getU(0),OverlayTexture.getV(e.hurtTime>0||e.deathTime>0));
   for(String name:looks.accessories()){
    var holder=holders.get(name);if(holder==null)continue;
    holder.copyTransform(switch(anchors.get(name)){case "head"->body.head;case "body"->body.body;case "right_arm"->body.rightArm;default->body.leftArm;});
    // Os mantos flutuam como numa correnteza, mais ao andar.
    if(name.equals("mantle"))holder.getChild("boxes").pitch=.08F+Math.min(1,amount)*.5F+MathHelper.sin(age*.06F)*.05F;
    holder.render(m,buffer,light,overlay,0xFF000000|looks.tint().getOrDefault(name,0xFFFFFF));
   }
  }
 }
}
