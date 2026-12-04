package com.aetheria.client.model;

import com.aetheria.wildlife.AetherCreatureEntity;
import net.minecraft.client.model.ModelPart;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import java.util.List;

/**
 * Movimento secundário somado por cima de toda pose modelada ou procedural, para nenhum mob do mod parecer congelado:
 * respiração, um quique de quem carrega peso ao andar, inclinação lateral e frontal ao voar, um corpo ondulante ao
 * nadar, olhadelas quando parado, e um recuo brusco com uma acomodação mais lenta ao levar dano. Amplitudes pequenas; só aditivo.
 */
final class LifeLayer {
    private static final java.util.regex.Pattern HEAD=java.util.regex.Pattern.compile("(?:head|headbase|headfront|head1|head_base|neck)");
    /** Os papéis dos ossos são decididos uma vez por rig (pelo nome); o loop por frame só testa estas flags. */
    record Part(ModelPart part,boolean body,boolean head,boolean tail,boolean ear,boolean wing,float wingSign){
        Part(String n,ModelPart part){
            this(part,n.startsWith("body")||n.startsWith("torso")||n.startsWith("chest")||n.startsWith("trunk"),HEAD.matcher(n).matches(),
                n.contains("tail"),n.contains("ear"),n.contains("wing"),n.contains("right")||n.contains("_r")?-1:1);
        }
    }

    static void apply(ModelPart root,List<Part> parts,LivingEntity e,float limb,float amount,float age,boolean authored){
        float seed=(e.getId()*37)%100;
        var c=e instanceof AetherCreatureEntity a?a:null;
        boolean resting=c!=null&&c.resting();var spec=c==null?null:c.spec();
        boolean fly=spec!=null&&spec.flying()&&!resting;
        boolean swim=spec!=null&&spec.aquatic()&&e.isTouchingWater();
        float move=Math.clamp(amount,0,1),still=1-move;
        float breath=MathHelper.sin(age*(resting?.045F:.08F)+seed);

        // Dano: um recuo rápido para longe do golpe que volta suavemente (hurtTime conta de 10 para baixo).
        float hurt=e.hurtTime>0?e.hurtTime/(float)Math.max(1,e.maxHurtTime):0;
        float flinch=hurt*hurt;

        if(!authored){
            if(fly){
                float turn=MathHelper.wrapDegrees(e.bodyYaw-e.prevBodyYaw);
                root.roll+=MathHelper.clamp(-turn*.03F,-.35F,.35F);
                root.pitch+=move*.18F+MathHelper.sin(age*.12F+seed)*.03F;
                root.pivotY+=MathHelper.sin(age*.2F+seed)*.6F;
            }else if(swim){
                root.yaw+=MathHelper.sin(age*.15F+seed)*.06F*(.4F+move);
                root.roll+=MathHelper.sin(age*.11F+seed)*.04F;
            }else{
                // Cada passada ergue um pouco o corpo e o assenta, mais pesada quando devagar.
                root.pivotY-=Math.abs(MathHelper.sin(limb*.6662F))*move*1.1F;
                root.roll+=MathHelper.sin(limb*.6662F)*move*.035F;
            }
        }
        root.pitch-=flinch*.18F;

        float scale=1+breath*(resting?.03F:.018F);
        // Olhadelas quando parado: de vez em quando a cabeça vira e se inclina para algo que só ela notou.
        float glance=still*Math.max(0,MathHelper.sin(age*.021F+seed))*Math.max(0,MathHelper.sin(age*.013F+seed*2));
        float tailSwing=MathHelper.sin(age*.09F+seed)*.05F*still+flinch*.3F,ear=MathHelper.sin(age*.3F+seed)*(MathHelper.sin(age*.04F)>.9F?.25F:.01F);
        for(var p:parts){
            ModelPart m=p.part();
            if(p.body()){m.xScale*=scale;m.zScale*=scale;}
            if(authored)continue;
            if(p.head()){m.yaw+=glance*.55F*MathHelper.sin(seed);m.roll+=glance*.18F;m.pitch+=flinch*.35F;}
            if(p.tail())m.pitch+=tailSwing;
            if(p.ear())m.roll+=ear;
            if(p.wing()&&!fly)m.roll+=flinch*.4F*p.wingSign();
        }
    }

    private LifeLayer(){}
}
