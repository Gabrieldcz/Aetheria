package com.aetheria.client;

import com.aetheria.dragon.Dragons;
import com.aetheria.dragon.ElementalDragonEntity;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.*;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Renderiza os dragões elementais: um rig esculpido por elemento (tools/generate_dragons.py) sobre um esqueleto comum, uma
 * camada emissiva para olhos, rachaduras, cristais e veias, e movimento procedural (asas dobradas ou batendo, um pescoço que
 * segue o olhar e se estica para soprar, uma onda que percorre a cauda, um ciclo de caminhada, a reverência da rendição).
 */
public final class DragonRenderer extends MobEntityRenderer<ElementalDragonEntity,DragonRenderer.Model> {
    private static final float SCALE=ElementalDragonEntity.MODEL_SCALE;
    private static final Map<String,EntityModelLayer> LAYERS=new HashMap<>(),ARMOR_LAYERS=new HashMap<>();
    /** Tons de ferro, ouro e diamante para as placas de aço da textura da armadura. */
    private static final int[] ARMOR_TINT={-1,0xFFD6D8DE,0xFFF4CC5A,0xFF7CE6E0};
    private final Map<String,Model> models=new HashMap<>(),armorModels=new HashMap<>();

    public static void register(){
        for(String el:ElementalDragonEntity.ELEMENTS){
            var layer=new EntityModelLayer(Identifier.of("aetheria","elemental_dragon_"+el),"main");
            LAYERS.put(el,layer);
            EntityModelLayerRegistry.registerModelLayer(layer,()->rig(el,Dilation.NONE));
            var armor=new EntityModelLayer(Identifier.of("aetheria","elemental_dragon_"+el),"armor");
            ARMOR_LAYERS.put(el,armor);
            EntityModelLayerRegistry.registerModelLayer(armor,()->rig(el,new Dilation(.35F)));
        }
        EntityRendererRegistry.register(Dragons.DRAGON,DragonRenderer::new);
    }

    private DragonRenderer(EntityRendererFactory.Context c){
        super(c,new Model(c.getPart(LAYERS.get("frost")),"frost"),2.4F);
        for(String el:ElementalDragonEntity.ELEMENTS){models.put(el,new Model(c.getPart(LAYERS.get(el)),el));armorModels.put(el,new Model(c.getPart(ARMOR_LAYERS.get(el)),el));}
        addFeature(new Glow(this));
        addFeature(new Armor(this));
    }

    @Override public void render(ElementalDragonEntity e,float yaw,float delta,MatrixStack m,VertexConsumerProvider v,int light){
        model=models.getOrDefault(e.elementId(),model);
        super.render(e,yaw,delta,m,v,light);
    }
    /** Texturas de pele, brilho e armadura por elemento, resolvidas uma vez em vez de remontar o caminho a cada frame. */
    private static final Identifier[] TEX=textures(""),GLOW=textures("_glow"),ARMOR_TEX=textures("_armor");
    private static Identifier[] textures(String suffix){var out=new Identifier[ElementalDragonEntity.ELEMENTS.length];for(int i=0;i<out.length;i++)out[i]=com.aetheria.client.TextureCache.entity("dragon/"+ElementalDragonEntity.ELEMENTS[i]+suffix);return out;}
    @Override public Identifier getTexture(ElementalDragonEntity e){return TEX[e.element()];}
    @Override protected void scale(ElementalDragonEntity e,MatrixStack m,float delta){m.scale(SCALE,SCALE,SCALE);}

    /** Monta a árvore de modelo de um elemento a partir de assets/aetheria/models/dragon/<element>.json. */
    private static TexturedModelData rig(String element,Dilation dilation){
        JsonObject json=load(element);
        var data=new ModelData();Map<String,ModelPartData> parts=new HashMap<>();
        for(var el:json.getAsJsonArray("bones")){
            var b=el.getAsJsonObject();String name=b.get("name").getAsString();
            var parent=b.get("parent").isJsonNull()?data.getRoot():parts.get(b.get("parent").getAsString());
            var builder=ModelPartBuilder.create();
            for(var ce:b.getAsJsonArray("cubes")){
                var c=ce.getAsJsonObject();var o=c.getAsJsonArray("origin");var s=c.getAsJsonArray("size");var uv=c.getAsJsonArray("uv");
                builder.uv(uv.get(0).getAsInt(),uv.get(1).getAsInt()).cuboid(o.get(0).getAsFloat(),o.get(1).getAsFloat(),o.get(2).getAsFloat(),
                    s.get(0).getAsFloat(),s.get(1).getAsFloat(),s.get(2).getAsFloat(),dilation);
            }
            var pv=b.getAsJsonArray("pivot");var r=b.getAsJsonArray("rotation");float k=MathHelper.RADIANS_PER_DEGREE;
            parts.put(name,parent.addChild(name,builder,ModelTransform.of(pv.get(0).getAsFloat(),pv.get(1).getAsFloat(),pv.get(2).getAsFloat(),
                r.get(0).getAsFloat()*k,r.get(1).getAsFloat()*k,r.get(2).getAsFloat()*k)));
        }
        var size=json.getAsJsonArray("texture_size");
        return TexturedModelData.of(data,size.get(0).getAsInt(),size.get(1).getAsInt());
    }
    private static JsonObject load(String element){
        try(var in=DragonRenderer.class.getResourceAsStream("/assets/aetheria/models/dragon/"+element+".json")){
            return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
        }catch(Exception e){throw new IllegalStateException("dragon rig "+element,e);}
    }

    /** Olhos, rachaduras de lava, cristais e veias de relâmpago brilham no escuro. */
    private static final class Glow extends FeatureRenderer<ElementalDragonEntity,Model> {
        Glow(FeatureRendererContext<ElementalDragonEntity,Model> ctx){super(ctx);}
        @Override public void render(MatrixStack m,VertexConsumerProvider v,int light,ElementalDragonEntity e,float limb,float amount,float delta,float age,float yaw,float pitch){
            if(e.isInvisible())return;
            var layer=RenderLayer.getEyes(GLOW[e.element()]);
            getContextModel().render(m,v.getBuffer(layer),0xF000F0,OverlayTexture.DEFAULT_UV,e.subdued()?0xFF888888:-1);
        }
    }

    /** Placas de aço numa cópia levemente inflada do rig, posada como o dragão e tingida pela armadura equipada. */
    private final class Armor extends FeatureRenderer<ElementalDragonEntity,Model> {
        Armor(FeatureRendererContext<ElementalDragonEntity,Model> ctx){super(ctx);}
        @Override public void render(MatrixStack m,VertexConsumerProvider v,int light,ElementalDragonEntity e,float limb,float amount,float delta,float age,float yaw,float pitch){
            int tier=e.armorTier();if(tier<=0||e.isInvisible())return;
            var armor=armorModels.get(e.elementId());if(armor==null)return;
            armor.copyPose(getContextModel()); // mesmos ossos na mesma ordem: copiar a pose em vez de recalculá-la
            var layer=RenderLayer.getEntityCutoutNoCull(ARMOR_TEX[e.element()]);
            armor.render(m,v.getBuffer(layer),light,OverlayTexture.getUv(0,e.hurtTime>0),ARMOR_TINT[Math.min(tier,3)]);
        }
    }

    public static final class Model extends EntityModel<ElementalDragonEntity> {
        private static final String[] NECK={"neck1","neck2","neck3","neck4"};
        private final ModelPart root;private final Map<String,ModelPart> p=new HashMap<>();
        private final List<ModelPart> tail=new ArrayList<>(),all;
        /** Pernas como [lado e,d][dianteira,traseira][superior,inferior,pé], resolvidas uma vez. */
        private final ModelPart[][][] legs=new ModelPart[2][2][3];
        private static final float[] REST_GROUND={-.55F,-.25F,.05F,.3F,.4F},REST_FLY={.25F,.05F,0,-.05F,-.15F},REST_DOWN={.35F,.3F,.2F,.15F,.25F},REST_BREATH_GROUND={-.15F,.1F,0,-.05F,.05F},REST_BREATH_FLY={.35F,.1F,0,-.05F,.05F};
        private final ModelPart[] neck=new ModelPart[4];private final ModelPart body,head,jaw,saddle;

        Model(ModelPart root,String element){
            this.root=root;
            for(var el:load(element).getAsJsonArray("bones")){
                var b=el.getAsJsonObject();String name=b.get("name").getAsString();
                var parent=b.get("parent").isJsonNull()?root:p.get(b.get("parent").getAsString());
                p.put(name,parent.getChild(name));
            }
            for(int i=1;i<=6;i++)tail.add(p.get("tail"+i));
            all=root.traverse().toList();
            for(int s=0;s<2;s++)for(int f=0;f<2;f++){String n="leg_"+(f==0?"f":"b")+(s==0?"l":"r");legs[s][f][0]=p.get(n);legs[s][f][1]=p.get(n+"_low");legs[s][f][2]=p.get(n+"_foot");}
            for(int i=0;i<4;i++)neck[i]=p.get(NECK[i]);
            body=p.get("body");head=p.get("head");jaw=p.get("jaw");saddle=p.get("saddle");
        }
        void copyPose(Model from){for(int i=0;i<all.size()&&i<from.all.size();i++){var to=all.get(i);var src=from.all.get(i);to.copyTransform(src);to.xScale=src.xScale;to.yScale=src.yScale;to.zScale=src.zScale;to.visible=src.visible;}}
        private ModelPart g(String n){return p.get(n);}
        private static void add(ModelPart part,float pitch,float yaw,float roll){if(part==null)return;part.pitch+=pitch;part.yaw+=yaw;part.roll+=roll;}

        private float delta;
        @Override public void animateModel(ElementalDragonEntity e,float limb,float amount,float delta){this.delta=delta;}
        @Override public void setAngles(ElementalDragonEntity e,float limb,float amount,float age,float yaw,float pitch){
            for(var part:all)part.resetTransform();
            boolean fly=e.flying()&&!e.isOnGround(),down=e.subdued();
            int attack=e.attack();float at=attack==0?0:e.attackSeconds(0);
            boolean breathing=attack==1&&at>.8F&&at<2.3F,diving=attack==2&&at>.7F&&at<2.2F;
            float breath=MathHelper.sin(age*.07F);
            saddle.visible=e.ally()&&e.saddled();

            // corpo: uma respiração lenta no chão; em voo sobe e desce com o bater das asas e inclina na subida ou no mergulho.
            // Os dois vêm da entidade, que põe o cavaleiro na sela com exatamente os mesmos números.
            float beat=age*(breathing?.36F:.24F);
            body.pivotY+=e.bodyBob(age);
            body.pitch+=e.tilt(delta);
            body.roll+=e.bank(delta);

            // asas: jogadas para trás no mergulho, batendo em voo, caídas na rendição, dobradas no chão
            if(fly&&diving)wing(-.05F,-.55F,.15F,.9F,.1F,-.9F);
            else if(fly)wing(-.15F+MathHelper.sin(beat)*.75F,0,.1F+MathHelper.sin(beat-.6F)*.35F,0,MathHelper.sin(beat-1.1F)*.3F,0);
            else if(down)wing(.35F,-.35F,.25F,1.6F,-.2F,-1.9F);
            else wing(-.75F+breath*.03F,-1F,.2F,2.75F,-.1F,-2.85F);

            // pescoço e cabeça: pose de repouso, o olhar, a reverência da rendição, o esticar do ataque de sopro
            float lookYaw=MathHelper.clamp(yaw,-70,70)*MathHelper.RADIANS_PER_DEGREE,lookPitch=MathHelper.clamp(pitch,-40,40)*MathHelper.RADIANS_PER_DEGREE;
            float[] rest=breathing?(fly?REST_BREATH_FLY:REST_BREATH_GROUND):down?REST_DOWN:fly?REST_FLY:REST_GROUND;
            for(int i=0;i<4;i++)add(neck[i],rest[i]+lookPitch*.12F+breath*.02F,lookYaw*.17F+(down?MathHelper.sin(age*.05F+i)*.03F:0),0);
            add(head,rest[4]+lookPitch*.35F,lookYaw*.3F,0);
            float jaw=breathing?.75F+MathHelper.sin(age*.9F)*.05F:attack==1&&at<=.8F?at*.5F:diving&&at>1.6F?.6F:.03F+Math.max(0,breath)*.05F;
            add(this.jaw,down?.08F:jaw,0,0);

            // cauda: uma onda que a percorre, mais preguiçosa no chão, esvoaçando em voo
            float amp=fly?.07F:down?.03F:.11F;
            for(int i=0;i<tail.size();i++){
                float wave=MathHelper.sin(age*.1F-i*.6F)*amp*(1+i*.35F);
                add(tail.get(i),fly?(i==0?-.03F:.02F)+MathHelper.sin(beat-i*.5F)*.03F:(i==0?-.12F:.05F),wave,0);
            }

            // pernas: ciclo de caminhada em pares diagonais, com a parte inferior e o pé acompanhando; recolhidas em voo; dobradas na reverência
            for(int s=0;s<2;s++){
                for(int fi=0;fi<2;fi++){
                    boolean front=fi==0;var leg=legs[s][fi];
                    if(fly){add(leg[0],front?.9F:1.1F,0,0);add(leg[1],front?-.6F:.5F,0,0);add(leg[2],.5F,0,0);continue;}
                    if(down){add(leg[0],front?-1.15F:1F,0,0);add(leg[1],front?1.2F:-1.1F,0,0);continue;}
                    float phase=(front==(s==0))?0:MathHelper.PI;
                    float swing=MathHelper.cos(limb*.5F+phase)*amount*.6F;
                    float bend=Math.max(0,MathHelper.sin(limb*.5F+phase))*amount*.7F*(front?-.3F:1);
                    add(leg[0],swing,0,0);add(leg[1],bend,0,0);add(leg[2],-swing-bend,0,0);
                }
            }
            if(down)body.pivotY+=7;
            if(e.hurtTime>0){float k=e.hurtTime/10F;add(neck[0],-.3F*k,0,0);add(head,-.2F*k,0,0);}
        }

        /** Ângulos da asa esquerda (rolagem do braço, guinada do braço, rolagem do antebraço, guinada do antebraço, rolagem da ponta, guinada da ponta); a asa direita espelha. */
        private void wing(float armRoll,float armYaw,float foreRoll,float foreYaw,float tipRoll,float tipYaw){
            add(g("wing_l"),0,armYaw,armRoll);add(g("wing_r"),0,-armYaw,-armRoll);
            add(g("wing_l_fore"),0,foreYaw,foreRoll);add(g("wing_r_fore"),0,-foreYaw,-foreRoll);
            add(g("wing_l_tip"),0,tipYaw,tipRoll);add(g("wing_r_tip"),0,-tipYaw,-tipRoll);
        }
        @Override public void render(MatrixStack m,VertexConsumer v,int light,int overlay,int color){root.render(m,v,light,overlay,color);}
    }
}
