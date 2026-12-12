package com.aetheria.client;

import com.aetheria.lair.BeastBossEntity;
import com.aetheria.lair.BeastLairs;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.*;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Minotauro, Naja e Sineiro da Cripta, montados a partir dos seus rigs (tools/generate_beasts.py), cada um com seu próprio movimento procedural. */
public final class BeastRenderer extends MobEntityRenderer<BeastBossEntity,BeastRenderer.Model> {
    private static final EntityModelLayer MINOTAUR=new EntityModelLayer(Identifier.of("aetheria","minotaur"),"main");
    private static final EntityModelLayer NAJA=new EntityModelLayer(Identifier.of("aetheria","naja"),"main");
    private static final EntityModelLayer BELLRINGER=new EntityModelLayer(Identifier.of("aetheria","bellringer"),"main");
    private static final EntityModelLayer ABYSS=new EntityModelLayer(Identifier.of("aetheria","abyss"),"main");
    private final Model minotaur,naja,bellringer,abyss;

    public static void register(){
        EntityModelLayerRegistry.registerModelLayer(MINOTAUR,()->rig("minotaur"));
        EntityModelLayerRegistry.registerModelLayer(NAJA,()->rig("naja"));
        EntityModelLayerRegistry.registerModelLayer(BELLRINGER,()->rig("bellringer"));
        EntityModelLayerRegistry.registerModelLayer(ABYSS,()->rig("abyss"));
        EntityRendererRegistry.register(BeastLairs.BEAST,BeastRenderer::new);
    }
    private BeastRenderer(EntityRendererFactory.Context c){super(c,new Model(c.getPart(MINOTAUR)),1.4F);minotaur=getModel();naja=new Model(c.getPart(NAJA));bellringer=new Model(c.getPart(BELLRINGER));abyss=new Model(c.getPart(ABYSS));addFeature(new Glow(this));}
    @Override public void render(BeastBossEntity e,float yaw,float delta,MatrixStack m,net.minecraft.client.render.VertexConsumerProvider v,int light){
        model=e.kind()==0?minotaur:e.kind()==1?naja:e.kind()==3?abyss:bellringer;super.render(e,yaw,delta,m,v,light);
    }
    private static final java.util.Map<String,Identifier> TEX=new java.util.HashMap<>();
    @Override public Identifier getTexture(BeastBossEntity e){return TEX.computeIfAbsent(e.kindId(),k->com.aetheria.client.TextureCache.entity("beast/"+k));}
    @Override protected void scale(BeastBossEntity e,MatrixStack m,float delta){float s=e.kind()==0?1.55F:e.kind()==1?1.7F:e.kind()==3?1.65F:1.5F;m.scale(s,s,s);}

    static TexturedModelData rig(String id){
        com.google.gson.JsonObject json;
        try(var in=BeastRenderer.class.getResourceAsStream("/assets/aetheria/models/"+id+"_rig.json")){json=JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();}
        catch(Exception e){throw new IllegalStateException(id+" rig",e);}
        var data=new ModelData();Map<String,ModelPartData> parts=new HashMap<>();
        for(var el:json.getAsJsonArray("bones")){
            var b=el.getAsJsonObject();String name=b.get("name").getAsString();
            var parent=b.get("parent").isJsonNull()?data.getRoot():parts.get(b.get("parent").getAsString());
            var pv=b.getAsJsonArray("pivot");var o=b.getAsJsonArray("origin");var s=b.getAsJsonArray("size");var uv=b.getAsJsonArray("uv");
            var builder=ModelPartBuilder.create().uv(uv.get(0).getAsInt(),uv.get(1).getAsInt())
                .cuboid(o.get(0).getAsFloat(),o.get(1).getAsFloat(),o.get(2).getAsFloat(),s.get(0).getAsFloat(),s.get(1).getAsFloat(),s.get(2).getAsFloat());
            // The reworked rigs (tools/generate_beast_rigs.py) hang more boxes on a bone: horns, straps, plates, teeth.
            if(b.has("boxes"))for(var extra:b.getAsJsonArray("boxes")){
                var x=extra.getAsJsonObject();var xo=x.getAsJsonArray("origin");var xs=x.getAsJsonArray("size");var xu=x.getAsJsonArray("uv");
                builder.uv(xu.get(0).getAsInt(),xu.get(1).getAsInt()).cuboid(xo.get(0).getAsFloat(),xo.get(1).getAsFloat(),xo.get(2).getAsFloat(),xs.get(0).getAsFloat(),xs.get(1).getAsFloat(),xs.get(2).getAsFloat());
            }
            parts.put(name,parent.addChild(name,builder,ModelTransform.pivot(pv.get(0).getAsFloat(),pv.get(1).getAsFloat(),pv.get(2).getAsFloat())));
        }
        var size=json.getAsJsonArray("texture_size");
        return TexturedModelData.of(data,size.get(0).getAsInt(),size.get(1).getAsInt());
    }

    public static final class Model extends EntityModel<BeastBossEntity> {
        private final ModelPart root;private java.util.List<ModelPart> all;private final Map<String,ModelPart> p=new HashMap<>();
        Model(ModelPart root){this.root=root;index(root);}
        private void index(ModelPart part){
            for(String n:new String[]{"hips","torso","mane","head","muzzle","horn_l","horn_r","arm_l","arm_r","fore_l","fore_r","axe_haft","leg_l","leg_r","shin_l","shin_r","tail",
                "coil0","coil1","neck1","neck2","hood","jaw","tail1","tail2","tail3","tail4","rattle",
                "robe","fore_l","chain1","mallet_haft","post","beam","bell","clapper","lure_stalk","lure_arc","pincer_l","pincer_r","fin","carapace"})p.computeIfAbsent(n,k->find(root,k));
        }
        private static ModelPart find(ModelPart from,String name){
            if(from.hasChild(name))return from.getChild(name);
            for(String c:new String[]{"hips","torso","head","arm_l","arm_r","fore_l","fore_r","leg_l","leg_r","shin_l","shin_r","coil0","coil1","neck1","neck2","tail1","tail2","tail3","tail4",
                "mallet_haft","post","beam","bell","lure_stalk","lure_arc"})
                if(from.hasChild(c)){var r=find(from.getChild(c),name);if(r!=null)return r;}
            return null;
        }
        private final com.aetheria.util.StrikeBeat beat=new com.aetheria.util.StrikeBeat();
        private void add(String n,float pitch,float yaw,float roll){var x=p.get(n);if(x!=null){x.pitch+=pitch;x.yaw+=yaw;x.roll+=roll;}}

        @Override public void setAngles(BeastBossEntity e,float limb,float amount,float age,float yaw,float pitch){
            if(all==null)all=root.traverse().toList();for(var part:all)part.resetTransform();
            float t=e.attackTicks(age-e.age),breath=MathHelper.sin(age*.08F),ly=MathHelper.clamp(yaw,-50,50)*MathHelper.RADIANS_PER_DEGREE,lp=MathHelper.clamp(pitch,-30,30)*MathHelper.RADIANS_PER_DEGREE;
            if(e.kind()==0){
                float walk=MathHelper.cos(limb*.6F)*amount;
                add("leg_l",walk*.8F,0,0);add("leg_r",-walk*.8F,0,0);add("shin_l",Math.max(0,-walk)*.6F,0,0);add("shin_r",Math.max(0,walk)*.6F,0,0);
                add("arm_l",-walk*.5F,0,-.12F);add("arm_r",walk*.5F-.25F,0,.12F);add("fore_r",-.5F,0,0);
                add("torso",.08F+breath*.02F,0,0);add("head",lp*.6F,ly*.7F,0);add("tail",.4F+MathHelper.sin(age*.15F)*.2F,0,MathHelper.sin(age*.1F)*.2F);
                switch(e.attack()){
                    case 1->{float k=Math.min(1,t/22F);add("torso",.55F*k,0,0);add("head",.5F*k,0,0);if(t>22){float run=MathHelper.cos(age*1.2F);add("leg_l",run,0,0);add("leg_r",-run,0,0);}}
                    case 2->{ // the axe goes up and back, then across: it is through its arc on tick 14, when the wedge is struck
                        beat.strike(t,14,26);float g=beat.gather,h=beat.hit;
                        add("arm_r",-2.6F*g-.9F*h,-.4F*g+.55F*h,0);add("fore_r",-.25F*h,0,0);add("torso",-.2F*g+.35F*h,-.5F*g+.45F*h,0);add("head",.15F*h,0,0);}
                    case 3->{ // the hoof is lifted, and is on the ground on tick 16, when the ring starts
                        beat.strike(t,16,26);float g=beat.gather,h=beat.hit;
                        add("leg_r",-1.3F*g+.1F*h,0,0);add("shin_r",.5F*g,0,0);add("arm_l",-1.2F*g-.2F*h,0,-.4F);add("arm_r",-1.2F*g-.2F*h,0,.4F);add("torso",-.12F*g+.22F*h,0,0);}
                    default->{}
                }
            }else if(e.kind()==2){
                // O Sineiro desliza: o manto balança no lugar das pernas, o sino oscila no campanário, a corrente fica pendurada.
                float walk=MathHelper.cos(limb*.5F)*amount,sway=MathHelper.sin(age*.06F);
                add("torso",.12F+breath*.03F+amount*.15F,0,sway*.03F);add("robe",-amount*.25F,0,sway*.05F+walk*.06F);
                add("head",lp*.6F+.1F,ly*.7F,0);
                add("arm_l",-.15F-walk*.3F,0,-.1F);add("fore_l",-.2F,0,0);add("chain1",.15F+amount*.3F,0,MathHelper.sin(age*.11F)*.15F);
                add("arm_r",-.45F+walk*.3F,0,.1F);add("fore_r",-.5F,0,0);
                add("bell",MathHelper.sin(age*.05F)*.1F+walk*.12F,0,sway*.06F);add("clapper",-MathHelper.sin(age*.05F)*.25F,0,0);
                switch(e.attack()){
                    case 1->{ // a marreta sobe por cima do ombro e desce no sino atrás dele
                        // it is on the bell on tick 18, when the toll goes out, not still over the shoulder
                        beat.strike(t,18,30);float g=beat.gather,h=beat.hit;
                        add("arm_r",-2.9F*g-.6F*h,.5F*g+.9F*h,.2F*g);add("fore_r",.3F*g-.4F*h,0,0);add("torso",-.25F*g+.1F*h,.3F*g+.45F*h,0);
                        if(t>=18){float ring=Math.max(0,1-(t-18)/30F)*MathHelper.sin((t-18)*.7F);add("bell",ring*.45F,0,ring*.15F);add("clapper",-ring*.9F,0,0);}}
                    case 2->{beat.strike(t,14,26);float g=beat.gather,h=beat.hit;add("arm_r",-2.4F*g-.9F*h,-.5F*g+.5F*h,0);add("fore_r",-.2F*h,0,0);add("torso",-.15F*g+.4F*h,-.4F*g+.4F*h,0);}
                    case 3->{ // a corrente é girada e depois arremessada direto no alvo
                        if(t<16){add("arm_l",-1.2F,0,-.3F-MathHelper.sin(t*.8F)*.4F);add("chain1",-1.F,MathHelper.sin(t*.8F)*1.2F,0);}
                        else if(t<24){add("arm_l",-1.75F,0,-.1F);add("fore_l",.2F,0,0);add("chain1",-1.45F,0,0);}}
                    case 4->{float up=Math.min(1,t/12F);add("arm_l",-2.8F*up,0,-.35F*up);add("arm_r",-2.8F*up,0,.35F*up);add("head",-.45F*up,0,0);add("torso",-.15F*up,0,0);
                        add("bell",MathHelper.sin(t*.9F)*.25F*up,0,0);}
                    default->{}
                }
            }else if(e.kind()==3){
                // O Vigia espreita curvado, garras baixas; a isca balança na haste, a mandíbula trabalha, a barbatana ondula.
                float walk=MathHelper.cos(limb*.45F)*amount,bob=MathHelper.sin(age*.09F);
                add("torso",.35F+breath*.03F,0,walk*.05F);add("head",-.2F+lp*.5F,ly*.6F,0);add("jaw",.12F+Math.max(0,breath)*.08F,0,0);
                add("lure_stalk",-.25F+bob*.12F,0,bob*.08F);add("lure_arc",.1F-bob*.1F,0,0);add("fin",0,0,MathHelper.sin(age*.15F)*.08F);
                add("leg_l",walk*.6F-.3F,0,-.1F);add("leg_r",-walk*.6F-.3F,0,.1F);add("shin_l",.5F+Math.max(0,-walk)*.5F,0,0);add("shin_r",.5F+Math.max(0,walk)*.5F,0,0);
                add("arm_l",-.45F-walk*.25F,0,-.2F);add("arm_r",-.45F+walk*.25F,0,.2F);add("fore_l",-.5F,0,0);add("fore_r",-.5F,0,0);
                add("pincer_l",.25F+MathHelper.sin(age*.13F)*.12F,0,0);add("pincer_r",.25F+MathHelper.sin(age*.13F+1)*.12F,0,0);
                switch(e.attack()){
                    case 1->{float up=Math.min(1,t/24F);add("torso",-.45F*up,0,0);add("head",-.5F*up,0,0);add("lure_stalk",.9F*up,0,0);add("jaw",.35F*up,0,0);}
                    case 2->{ // the claw opens as it is drawn back and is shut on its prey on tick 14
                        beat.strike(t,14,26);float g=beat.gather,h=beat.hit;
                        add("arm_r",-1.9F*g-1.1F*h,-.3F*g+.35F*h,0);add("pincer_r",.9F*beat.open-.15F*h,0,0);add("torso",-.15F*g+.3F*h,-.4F*g+.35F*h,0);}
                    case 3->{float open=t<18?t/18F:t<40?1:0;add("jaw",.85F*open,0,0);add("head",-.25F*open,0,0);add("torso",.15F*open,0,0);}
                    case 4->{float up=Math.min(1,t/12F);add("arm_l",-2.2F*up,0,-.5F*up);add("arm_r",-2.2F*up,0,.5F*up);add("head",-.6F*up,0,0);add("jaw",.6F*up,0,0);}
                    default->{}
                }
            }else{
                float sway=MathHelper.sin(age*.07F);
                add("neck1",-.15F+sway*.06F+lp*.3F,ly*.3F,sway*.05F);add("neck2",.05F+lp*.3F,ly*.35F,0);add("head",.1F+lp*.3F,ly*.3F,0);
                for(int i=1;i<=4;i++)add("tail"+i,0,MathHelper.sin(age*.12F-i*.7F)*.22F,0);
                add("rattle",0,0,MathHelper.sin(age*1.4F)*.3F);
                add("hood",0,0,0);
                var hood=p.get("hood");if(hood!=null){float flare=e.attack()!=0?1.25F:1F;hood.xScale=flare;}
                switch(e.attack()){
                    case 1->{float open=t>10&&t<34?.6F:0;add("jaw",open,0,0);add("neck1",-.25F*Math.min(1,t/10F),0,0);}
                    case 2->{ // coiled back with the mouth opening, thrown out as it leaves the ground on tick 14, eased down after
                        float u=MathHelper.clamp(t/14F,0,1),v=MathHelper.clamp((t-22)/8F,0,1),coil=t<14?1-(1-u)*(1-u):0,out=t>=14?1-v*v*(3-2*v):0;
                        add("neck1",.6F*coil-.6F*out,0,0);add("neck2",-.8F*coil,0,0);add("jaw",.5F*coil+.2F*out,0,0);}
                    case 3->{ // the tail is drawn to one side and is across on tick 16, when everything around it is struck
                        beat.strike(t,16,28);float sweep=-.5F*beat.gather+1.1F*beat.hit;for(int i=1;i<=4;i++)add("tail"+i,0,sweep*.35F,0);}
                    default->{}
                }
            }
            if(e.hurtTime>0){float k=e.hurtTime/10F;add(e.kind()==1?"neck1":"torso",-.15F*k,0,0);}
        }
        @Override public void render(MatrixStack m,VertexConsumer v,int light,int overlay,int color){root.render(m,v,light,overlay,color);}
    }

    /** Each beast's glow layer: the Vigia's lure, eyes and flank spots pulse; the others burn steady. */
    private static final class Glow extends net.minecraft.client.render.entity.feature.FeatureRenderer<BeastBossEntity,Model> {
        Glow(net.minecraft.client.render.entity.feature.FeatureRendererContext<BeastBossEntity,Model> ctx){super(ctx);}
        @Override public void render(MatrixStack m,net.minecraft.client.render.VertexConsumerProvider v,int light,BeastBossEntity e,float limb,float amount,float delta,float age,float yaw,float pitch){
            if(e.isInvisible())return;
            // Eyes, lures, the Naja's crown gems and the Bellringer's sockets: every beast now has a glow layer of its own.
            var layer=net.minecraft.client.render.RenderLayer.getEyes(com.aetheria.client.TextureCache.entity("beast/"+e.kindId()+"_glow"));
            int pulse=e.kind()==3?(int)(180+75*MathHelper.sin(age*.12F)):255;
            getContextModel().render(m,v.getBuffer(layer),0xF000F0,net.minecraft.client.render.OverlayTexture.DEFAULT_UV,0xFF000000|pulse<<16|pulse<<8|pulse);
        }
    }
}
