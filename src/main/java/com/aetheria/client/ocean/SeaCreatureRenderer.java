package com.aetheria.client.ocean;

import com.aetheria.ocean.SeaCreatureEntity;
import com.aetheria.ocean.SeaCreatureEntity.Kind;
import net.fabricmc.api.*;
import net.minecraft.client.model.*;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.*;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import java.util.*;

/** Modelos de caixas animados à mão: raias voam com as asas, águas-vivas pulsam, tartarugas remam, caranguejos correm de lado, baleias varrem a cauda. */
@Environment(EnvType.CLIENT)
public final class SeaCreatureRenderer extends MobEntityRenderer<SeaCreatureEntity,SeaCreatureRenderer.Model> {
    public static EntityModelLayer layer(Kind k){return new EntityModelLayer(Identifier.of("aetheria","sea_"+k.id),"main");}
    public static TexturedModelData data(Kind k){
        return switch(k){case MANTA->SeaCreatureModels.mantaRay();case JELLY->SeaCreatureModels.moonJelly();case TURTLE->SeaCreatureModels.seaTurtle();case CRAB->SeaCreatureModels.reefCrab();case WHALE->SeaCreatureModels.humpbackWhale();};
    }
    private static Map<String,String[]> paths(Kind k){
        return switch(k){case MANTA->SeaCreatureModels.MANTA_RAY_PATHS;case JELLY->SeaCreatureModels.MOON_JELLY_PATHS;case TURTLE->SeaCreatureModels.SEA_TURTLE_PATHS;case CRAB->SeaCreatureModels.REEF_CRAB_PATHS;case WHALE->SeaCreatureModels.HUMPBACK_WHALE_PATHS;};
    }
    private final Identifier texture;private final float scale;
    public SeaCreatureRenderer(EntityRendererFactory.Context c,Kind k){
        super(c,new Model(c.getPart(layer(k)),k),k==Kind.WHALE?2.4F:k.width*.45F);
        texture=Identifier.of("aetheria","textures/entity/sea/"+k.id+".png");
        scale=switch(k){case WHALE->2.6F;case MANTA->1.15F;case CRAB->.85F;default->1F;};
        if(k==Kind.JELLY){
            var glow=Identifier.of("aetheria","textures/entity/sea/moon_jelly_glow.png");
            addFeature(new FeatureRenderer<>(this){
                @Override public void render(MatrixStack m,VertexConsumerProvider v,int light,SeaCreatureEntity e,float limb,float amount,float delta,float age,float yaw,float pitch){
                    if(e.isInvisible()||!e.glowing())return;
                    float pulse=.65F+.35F*MathHelper.sin((e.age+delta)*.11F+e.getId());
                    getContextModel().render(m,v.getBuffer(RenderLayer.getEyes(glow)),15728880,OverlayTexture.DEFAULT_UV,net.minecraft.util.math.ColorHelper.Argb.fromFloats(1F,pulse,pulse,pulse));
                }
            });
        }
    }
    @Override public Identifier getTexture(SeaCreatureEntity e){return texture;}
    @Override protected void scale(SeaCreatureEntity e,MatrixStack m,float delta){m.scale(scale,scale,scale);}
    @Override protected RenderLayer getRenderLayer(SeaCreatureEntity e,boolean visible,boolean translucent,boolean outline){
        if(visible&&e.kind==Kind.JELLY)return RenderLayer.getEntityTranslucent(texture);
        return super.getRenderLayer(e,visible,translucent,outline);
    }
    /** Os nadadores se inclinam conforme sobem; a rolagem de morte vanilla é pulada para a baleia, que simplesmente afunda. */
    @Override protected void setupTransforms(SeaCreatureEntity e,MatrixStack m,float animationProgress,float bodyYaw,float delta,float scale){
        super.setupTransforms(e,m,animationProgress,bodyYaw,delta,scale);
        if(e.kind!=Kind.CRAB&&e.kind!=Kind.JELLY)m.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(-MathHelper.lerp(delta,e.prevPitch,e.getPitch())*.8F));
    }
    @Override protected float getLyingAngle(SeaCreatureEntity e){return e.kind==Kind.WHALE?0:super.getLyingAngle(e);}

    @Environment(EnvType.CLIENT)
    public static final class Model extends SinglePartEntityModel<SeaCreatureEntity> {
        private final ModelPart root;private final Kind kind;private final Map<String,ModelPart> parts=new HashMap<>();
        Model(ModelPart root,Kind kind){
            this.root=root;this.kind=kind;
            for(var e:paths(kind).entrySet()){ModelPart p=root;for(String s:e.getValue())p=p.getChild(s);parts.put(e.getKey(),p);}
        }
        private ModelPart p(String n){return parts.get(n);}
        @Override public ModelPart getPart(){return root;}
        @Override public void setAngles(SeaCreatureEntity e,float limb,float amount,float age,float headYaw,float headPitch){
            root.traverse().forEach(ModelPart::resetTransform);
            float t=age+e.getId()*13;double speed=e.getVelocity().length();
            switch(kind){
                case MANTA->{
                    // Batidas de asa lentas e profundas com as pontas acompanhando atrás; mais rápidas quando se move depressa.
                    float rate=.12F+(float)Math.min(.1,speed*.6),f=MathHelper.sin(t*rate);
                    p("wing_l").roll=-f*.38F;p("wing_r").roll=f*.38F;
                    p("wing_l_tip").roll=-MathHelper.sin(t*rate-.7F)*.45F;p("wing_r_tip").roll=MathHelper.sin(t*rate-.7F)*.45F;
                    p("tail").yaw=MathHelper.sin(t*.07F)*.18F;p("tail").pitch=MathHelper.sin(t*rate-1.4F)*.12F;
                    p("fin_l").pitch=MathHelper.sin(t*.2F)*.2F-.2F;p("fin_r").pitch=MathHelper.sin(t*.2F+1)*.2F-.2F;
                    p("body").pivotY+=MathHelper.sin(t*rate+1.6F)*.6F;
                }
                case JELLY->{
                    // Um pulso a cada 56 ticks (quando o servidor a ergue): a campânula se contrai, os tentáculos se estendem atrás.
                    float phase=((e.age+e.getId()*7)%56+(age-e.age))/56F,squeeze=phase<.25F?MathHelper.sin(phase/.25F*MathHelper.PI):0;
                    var bell=p("bell");bell.xScale=bell.zScale=1-.18F*squeeze;bell.yScale=1+.12F*squeeze;
                    for(int i=0;i<6;i++){
                        float a=i*MathHelper.PI*2/6+.3F,sway=MathHelper.sin(t*.09F+i*1.3F)*.18F+squeeze*.1F;
                        var tp=p("tent"+i);tp.pitch=MathHelper.sin(a)*sway;tp.roll=-MathHelper.cos(a)*sway;
                        var end=p("tent"+i+"_end");end.pitch=MathHelper.sin(a)*sway*1.4F;end.roll=-MathHelper.cos(a)*sway*1.4F;
                    }
                    p("arm0").roll=MathHelper.sin(t*.06F)*.12F;p("arm1").roll=-MathHelper.sin(t*.06F+1)*.12F;
                    root.getChild("bell").yaw=t*.004F;
                }
                case TURTLE->{
                    float rate=e.isTouchingWater()?.13F:.35F,f=MathHelper.sin(t*rate);
                    p("flipper_fl").roll=-f*.55F;p("flipper_fr").roll=f*.55F;p("flipper_fl").yaw=-MathHelper.cos(t*rate)*.35F;p("flipper_fr").yaw=MathHelper.cos(t*rate)*.35F;
                    p("flipper_bl").yaw=f*.35F;p("flipper_br").yaw=-f*.35F;
                    p("head").pitch=headPitch*.0174F;p("head").yaw=MathHelper.sin(t*.03F)*.15F;
                }
                case CRAB->{
                    boolean walking=e.getVelocity().horizontalLengthSquared()>4e-4;
                    for(int i=0;i<3;i++){
                        float w=walking?MathHelper.sin(t*.9F+i*2.1F)*.45F:0;
                        p("leg_l"+i).yaw=w;p("leg_r"+i).yaw=-w;p("leg_l"+i).roll+=walking?Math.abs(MathHelper.cos(t*.9F+i*2.1F))*-.25F:0;p("leg_r"+i).roll-=walking?Math.abs(MathHelper.cos(t*.9F+i*2.1F))*-.25F:0;
                    }
                    // Caranguejos parados erguem e estalam as garras.
                    float snap=walking?0:Math.max(0,MathHelper.sin(t*.25F))*.5F;
                    p("claw_l").pitch=-snap*.6F;p("claw_r").pitch=-Math.max(0,MathHelper.sin(t*.25F+2))*.3F;
                    p("pincer_l").yaw=snap;p("pincer_r").yaw=-snap*.5F;
                    p("eye_l").pitch=MathHelper.sin(t*.05F)*.15F;p("eye_r").pitch=MathHelper.sin(t*.05F+1)*.15F;
                }
                case WHALE->{
                    // A cauda inteira ondula para cima e para baixo, cada segmento atrasado em relação ao anterior.
                    float rate=.075F,f=MathHelper.sin(t*rate);
                    p("tail1").pitch=f*.12F;p("tail2").pitch=MathHelper.sin(t*rate-.6F)*.22F;p("fluke").pitch=MathHelper.sin(t*rate-1.2F)*.32F;
                    p("head").pitch=-f*.04F;
                    p("fin_l").roll+=MathHelper.sin(t*.03F)*.12F;p("fin_r").roll-=MathHelper.sin(t*.03F)*.12F;
                    p("fin_l").yaw=-.25F+MathHelper.sin(t*.04F)*.08F;p("fin_r").yaw=.25F-MathHelper.sin(t*.04F)*.08F;
                }
            }
        }
    }
}
