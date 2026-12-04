package com.aetheria.client.ocean;

// Gerado pelo auxiliar sea_assets.py junto com as texturas: edite os dois juntos.
import net.minecraft.client.model.*;
import java.util.Map;

/** Geometria de caixas das criaturas marinhas; os nomes das partes são o que o SeaCreatureRenderer anima. */
public final class SeaCreatureModels {
    static TexturedModelData mantaRay(){
        ModelData d=new ModelData();ModelPartData r=d.getRoot();
        ModelPartData p0=r.addChild("body",ModelPartBuilder.create().uv(0,0).cuboid(-5F,-1F,-7F,10F,2F,14F),ModelTransform.of(0F,22F,0F,0F,0F,0F));
        ModelPartData p1=p0.addChild("fin_l",ModelPartBuilder.create().uv(48,0).cuboid(0F,-0.5F,-3F,2F,1F,3F),ModelTransform.of(2.5F,0F,-7F,0F,0F,0F));
        ModelPartData p2=p0.addChild("fin_r",ModelPartBuilder.create().uv(48,4).cuboid(-2F,-0.5F,-3F,2F,1F,3F),ModelTransform.of(-2.5F,0F,-7F,0F,0F,0F));
        ModelPartData p3=p0.addChild("wing_l",ModelPartBuilder.create().uv(0,16).cuboid(0F,-0.5F,-6F,8F,1F,11F),ModelTransform.of(5F,0F,0F,0F,0F,0F));
        ModelPartData p4=p3.addChild("wing_l_tip",ModelPartBuilder.create().uv(0,28).cuboid(0F,-0.5F,-3F,7F,1F,6F),ModelTransform.of(8F,0F,-1F,0F,0F,0F));
        ModelPartData p5=p0.addChild("wing_r",ModelPartBuilder.create().uv(0,36).cuboid(-8F,-0.5F,-6F,8F,1F,11F),ModelTransform.of(-5F,0F,0F,0F,0F,0F));
        ModelPartData p6=p5.addChild("wing_r_tip",ModelPartBuilder.create().uv(0,48).cuboid(-7F,-0.5F,-3F,7F,1F,6F),ModelTransform.of(-8F,0F,-1F,0F,0F,0F));
        ModelPartData p7=p0.addChild("tail",ModelPartBuilder.create().uv(40,16).cuboid(-0.5F,-0.5F,0F,1F,1F,10F),ModelTransform.of(0F,0F,7F,0F,0F,0F));
        return TexturedModelData.of(d,64,64);
    }
    static final Map<String,String[]> MANTA_RAY_PATHS=Map.ofEntries(Map.entry("body",new String[]{"body"}),Map.entry("fin_l",new String[]{"body","fin_l"}),Map.entry("fin_r",new String[]{"body","fin_r"}),Map.entry("wing_l",new String[]{"body","wing_l"}),Map.entry("wing_l_tip",new String[]{"body","wing_l","wing_l_tip"}),Map.entry("wing_r",new String[]{"body","wing_r"}),Map.entry("wing_r_tip",new String[]{"body","wing_r","wing_r_tip"}),Map.entry("tail",new String[]{"body","tail"}));
    static TexturedModelData moonJelly(){
        ModelData d=new ModelData();ModelPartData r=d.getRoot();
        ModelPartData p0=r.addChild("bell",ModelPartBuilder.create().uv(0,0).cuboid(-4F,-6F,-4F,8F,6F,8F).uv(32,0).cuboid(-2.5F,-4.5F,-2.5F,5F,4F,5F),ModelTransform.of(0F,8F,0F,0F,0F,0F));
        ModelPartData p1=p0.addChild("rim",ModelPartBuilder.create().uv(0,14).cuboid(-4.5F,-1F,-4.5F,9F,1F,9F),ModelTransform.of(0F,0F,0F,0F,0F,0F));
        ModelPartData p2=p0.addChild("arm0",ModelPartBuilder.create().uv(0,24).cuboid(-1F,0F,-1F,2F,10F,2F),ModelTransform.of(1F,0F,0F,0F,0F,0F));
        ModelPartData p3=p0.addChild("arm1",ModelPartBuilder.create().uv(8,24).cuboid(-1F,0F,-1F,2F,10F,2F),ModelTransform.of(-1F,0F,0F,0F,0F,0F));
        ModelPartData p4=p0.addChild("tent0",ModelPartBuilder.create().uv(36,14).cuboid(-0.5F,0F,-0.5F,1F,9F,1F),ModelTransform.of(3.06F,0F,0.95F,0F,0F,0F));
        ModelPartData p5=p4.addChild("tent0_end",ModelPartBuilder.create().uv(36,24).cuboid(-0.5F,0F,-0.5F,1F,7F,1F),ModelTransform.of(0F,9F,0F,0F,0F,0F));
        ModelPartData p6=p0.addChild("tent1",ModelPartBuilder.create().uv(40,14).cuboid(-0.5F,0F,-0.5F,1F,9F,1F),ModelTransform.of(0.71F,0F,3.12F,0F,0F,0F));
        ModelPartData p7=p6.addChild("tent1_end",ModelPartBuilder.create().uv(40,24).cuboid(-0.5F,0F,-0.5F,1F,7F,1F),ModelTransform.of(0F,9F,0F,0F,0F,0F));
        ModelPartData p8=p0.addChild("tent2",ModelPartBuilder.create().uv(44,14).cuboid(-0.5F,0F,-0.5F,1F,9F,1F),ModelTransform.of(-2.35F,0F,2.17F,0F,0F,0F));
        ModelPartData p9=p8.addChild("tent2_end",ModelPartBuilder.create().uv(44,24).cuboid(-0.5F,0F,-0.5F,1F,7F,1F),ModelTransform.of(0F,9F,0F,0F,0F,0F));
        ModelPartData p10=p0.addChild("tent3",ModelPartBuilder.create().uv(48,14).cuboid(-0.5F,0F,-0.5F,1F,9F,1F),ModelTransform.of(-3.06F,0F,-0.95F,0F,0F,0F));
        ModelPartData p11=p10.addChild("tent3_end",ModelPartBuilder.create().uv(48,24).cuboid(-0.5F,0F,-0.5F,1F,7F,1F),ModelTransform.of(0F,9F,0F,0F,0F,0F));
        ModelPartData p12=p0.addChild("tent4",ModelPartBuilder.create().uv(52,14).cuboid(-0.5F,0F,-0.5F,1F,9F,1F),ModelTransform.of(-0.71F,0F,-3.12F,0F,0F,0F));
        ModelPartData p13=p12.addChild("tent4_end",ModelPartBuilder.create().uv(52,24).cuboid(-0.5F,0F,-0.5F,1F,7F,1F),ModelTransform.of(0F,9F,0F,0F,0F,0F));
        ModelPartData p14=p0.addChild("tent5",ModelPartBuilder.create().uv(56,14).cuboid(-0.5F,0F,-0.5F,1F,9F,1F),ModelTransform.of(2.35F,0F,-2.17F,0F,0F,0F));
        ModelPartData p15=p14.addChild("tent5_end",ModelPartBuilder.create().uv(56,24).cuboid(-0.5F,0F,-0.5F,1F,7F,1F),ModelTransform.of(0F,9F,0F,0F,0F,0F));
        return TexturedModelData.of(d,64,64);
    }
    static final Map<String,String[]> MOON_JELLY_PATHS=Map.ofEntries(Map.entry("bell",new String[]{"bell"}),Map.entry("rim",new String[]{"bell","rim"}),Map.entry("arm0",new String[]{"bell","arm0"}),Map.entry("arm1",new String[]{"bell","arm1"}),Map.entry("tent0",new String[]{"bell","tent0"}),Map.entry("tent0_end",new String[]{"bell","tent0","tent0_end"}),Map.entry("tent1",new String[]{"bell","tent1"}),Map.entry("tent1_end",new String[]{"bell","tent1","tent1_end"}),Map.entry("tent2",new String[]{"bell","tent2"}),Map.entry("tent2_end",new String[]{"bell","tent2","tent2_end"}),Map.entry("tent3",new String[]{"bell","tent3"}),Map.entry("tent3_end",new String[]{"bell","tent3","tent3_end"}),Map.entry("tent4",new String[]{"bell","tent4"}),Map.entry("tent4_end",new String[]{"bell","tent4","tent4_end"}),Map.entry("tent5",new String[]{"bell","tent5"}),Map.entry("tent5_end",new String[]{"bell","tent5","tent5_end"}));
    static TexturedModelData seaTurtle(){
        ModelData d=new ModelData();ModelPartData r=d.getRoot();
        ModelPartData p0=r.addChild("shell",ModelPartBuilder.create().uv(0,0).cuboid(-6F,-2F,-7F,12F,3F,14F).uv(0,17).cuboid(-5F,-4F,-6F,10F,2F,12F),ModelTransform.of(0F,20F,0F,0F,0F,0F));
        ModelPartData p1=p0.addChild("head",ModelPartBuilder.create().uv(44,17).cuboid(-1.5F,-1.5F,-4F,3F,3F,4F),ModelTransform.of(0F,0F,-7F,0F,0F,0F));
        ModelPartData p2=p0.addChild("flipper_fl",ModelPartBuilder.create().uv(0,31).cuboid(0F,-0.5F,-1.5F,8F,1F,3F),ModelTransform.of(5F,0.5F,-4F,0F,0F,0F));
        ModelPartData p3=p0.addChild("flipper_fr",ModelPartBuilder.create().uv(22,31).cuboid(-8F,-0.5F,-1.5F,8F,1F,3F),ModelTransform.of(-5F,0.5F,-4F,0F,0F,0F));
        ModelPartData p4=p0.addChild("flipper_bl",ModelPartBuilder.create().uv(0,35).cuboid(0F,-0.5F,-1F,4F,1F,2F),ModelTransform.of(4F,0.5F,5F,0F,0F,0F));
        ModelPartData p5=p0.addChild("flipper_br",ModelPartBuilder.create().uv(12,35).cuboid(-4F,-0.5F,-1F,4F,1F,2F),ModelTransform.of(-4F,0.5F,5F,0F,0F,0F));
        ModelPartData p6=p0.addChild("tail",ModelPartBuilder.create().uv(24,35).cuboid(-0.5F,-0.5F,0F,1F,1F,2F),ModelTransform.of(0F,0F,7F,0F,0F,0F));
        return TexturedModelData.of(d,64,64);
    }
    static final Map<String,String[]> SEA_TURTLE_PATHS=Map.ofEntries(Map.entry("shell",new String[]{"shell"}),Map.entry("head",new String[]{"shell","head"}),Map.entry("flipper_fl",new String[]{"shell","flipper_fl"}),Map.entry("flipper_fr",new String[]{"shell","flipper_fr"}),Map.entry("flipper_bl",new String[]{"shell","flipper_bl"}),Map.entry("flipper_br",new String[]{"shell","flipper_br"}),Map.entry("tail",new String[]{"shell","tail"}));
    static TexturedModelData reefCrab(){
        ModelData d=new ModelData();ModelPartData r=d.getRoot();
        ModelPartData p0=r.addChild("body",ModelPartBuilder.create().uv(0,0).cuboid(-4F,-2F,-3F,8F,3F,6F),ModelTransform.of(0F,21F,0F,0F,0F,0F));
        ModelPartData p1=p0.addChild("eye_l",ModelPartBuilder.create().uv(28,0).cuboid(-0.5F,-2F,-0.5F,1F,2F,1F),ModelTransform.of(1.5F,-2F,-2.5F,0F,0F,0F));
        ModelPartData p2=p0.addChild("eye_r",ModelPartBuilder.create().uv(32,0).cuboid(-0.5F,-2F,-0.5F,1F,2F,1F),ModelTransform.of(-1.5F,-2F,-2.5F,0F,0F,0F));
        ModelPartData p3=p0.addChild("claw_l",ModelPartBuilder.create().uv(0,9).cuboid(0F,-1F,-3F,2F,2F,3F),ModelTransform.of(3.5F,0F,-3F,0F,-0.35F,0F));
        ModelPartData p4=p3.addChild("pincer_l",ModelPartBuilder.create().uv(10,9).cuboid(-1.5F,-1.5F,-3F,3F,3F,3F),ModelTransform.of(1F,0F,-3F,0F,0F,0F));
        ModelPartData p5=p0.addChild("claw_r",ModelPartBuilder.create().uv(22,9).cuboid(-2F,-1F,-3F,2F,2F,3F),ModelTransform.of(-3.5F,0F,-3F,0F,0.35F,0F));
        ModelPartData p6=p5.addChild("pincer_r",ModelPartBuilder.create().uv(32,9).cuboid(-1.5F,-1.5F,-3F,3F,3F,3F),ModelTransform.of(-1F,0F,-3F,0F,0F,0F));
        ModelPartData p7=p0.addChild("leg_l0",ModelPartBuilder.create().uv(0,15).cuboid(0F,-0.5F,-0.5F,4F,1F,1F),ModelTransform.of(4F,0.5F,-1F,0F,0F,0.7F));
        ModelPartData p8=p0.addChild("leg_r0",ModelPartBuilder.create().uv(0,17).cuboid(-4F,-0.5F,-0.5F,4F,1F,1F),ModelTransform.of(-4F,0.5F,-1F,0F,0F,-0.7F));
        ModelPartData p9=p0.addChild("leg_l1",ModelPartBuilder.create().uv(10,15).cuboid(0F,-0.5F,-0.5F,4F,1F,1F),ModelTransform.of(4F,0.5F,0.6F,0F,0F,0.7F));
        ModelPartData p10=p0.addChild("leg_r1",ModelPartBuilder.create().uv(10,17).cuboid(-4F,-0.5F,-0.5F,4F,1F,1F),ModelTransform.of(-4F,0.5F,0.6F,0F,0F,-0.7F));
        ModelPartData p11=p0.addChild("leg_l2",ModelPartBuilder.create().uv(20,15).cuboid(0F,-0.5F,-0.5F,4F,1F,1F),ModelTransform.of(4F,0.5F,2.2F,0F,0F,0.7F));
        ModelPartData p12=p0.addChild("leg_r2",ModelPartBuilder.create().uv(20,17).cuboid(-4F,-0.5F,-0.5F,4F,1F,1F),ModelTransform.of(-4F,0.5F,2.2F,0F,0F,-0.7F));
        return TexturedModelData.of(d,64,32);
    }
    static final Map<String,String[]> REEF_CRAB_PATHS=Map.ofEntries(Map.entry("body",new String[]{"body"}),Map.entry("eye_l",new String[]{"body","eye_l"}),Map.entry("eye_r",new String[]{"body","eye_r"}),Map.entry("claw_l",new String[]{"body","claw_l"}),Map.entry("pincer_l",new String[]{"body","claw_l","pincer_l"}),Map.entry("claw_r",new String[]{"body","claw_r"}),Map.entry("pincer_r",new String[]{"body","claw_r","pincer_r"}),Map.entry("leg_l0",new String[]{"body","leg_l0"}),Map.entry("leg_r0",new String[]{"body","leg_r0"}),Map.entry("leg_l1",new String[]{"body","leg_l1"}),Map.entry("leg_r1",new String[]{"body","leg_r1"}),Map.entry("leg_l2",new String[]{"body","leg_l2"}),Map.entry("leg_r2",new String[]{"body","leg_r2"}));
    static TexturedModelData humpbackWhale(){
        ModelData d=new ModelData();ModelPartData r=d.getRoot();
        ModelPartData p0=r.addChild("body",ModelPartBuilder.create().uv(0,0).cuboid(-6F,-5F,-12F,12F,10F,24F).uv(72,0).cuboid(-1F,-7F,6F,2F,2F,3F),ModelTransform.of(0F,19F,0F,0F,0F,0F));
        ModelPartData p1=p0.addChild("head",ModelPartBuilder.create().uv(0,34).cuboid(-5F,-4F,-10F,10F,8F,10F).uv(40,34).cuboid(-4.5F,3F,-9.5F,9F,2F,9F),ModelTransform.of(0F,0.5F,-12F,0F,0F,0F));
        ModelPartData p2=p0.addChild("tail1",ModelPartBuilder.create().uv(0,52).cuboid(-4F,-3.5F,0F,8F,7F,10F),ModelTransform.of(0F,-0.5F,12F,0F,0F,0F));
        ModelPartData p3=p2.addChild("tail2",ModelPartBuilder.create().uv(36,52).cuboid(-2.5F,-2F,0F,5F,4F,7F),ModelTransform.of(0F,0F,10F,0F,0F,0F));
        ModelPartData p4=p3.addChild("fluke",ModelPartBuilder.create().uv(0,70).cuboid(-9F,-0.5F,-1F,18F,1F,7F),ModelTransform.of(0F,0F,7F,0F,0F,0F));
        ModelPartData p5=p0.addChild("fin_l",ModelPartBuilder.create().uv(0,80).cuboid(0F,-0.5F,-2F,15F,1F,4F),ModelTransform.of(6F,3F,-6F,0F,0F,0.35F));
        ModelPartData p6=p0.addChild("fin_r",ModelPartBuilder.create().uv(40,80).cuboid(-15F,-0.5F,-2F,15F,1F,4F),ModelTransform.of(-6F,3F,-6F,0F,0F,-0.35F));
        return TexturedModelData.of(d,128,128);
    }
    static final Map<String,String[]> HUMPBACK_WHALE_PATHS=Map.ofEntries(Map.entry("body",new String[]{"body"}),Map.entry("head",new String[]{"body","head"}),Map.entry("tail1",new String[]{"body","tail1"}),Map.entry("tail2",new String[]{"body","tail1","tail2"}),Map.entry("fluke",new String[]{"body","tail1","tail2","fluke"}),Map.entry("fin_l",new String[]{"body","fin_l"}),Map.entry("fin_r",new String[]{"body","fin_r"}));
    private SeaCreatureModels(){}
}
