package com.aetheria.client.model;

import com.aetheria.wildlife.AetherCreatureEntity;
import net.minecraft.client.model.ModelPart;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import java.util.List;

/**
 * Secondary motion added on top of every authored or procedural pose, so no mob of the mod ever looks frozen:
 * breathing, a weight-carrying bounce when walking, banking and pitching when flying, an undulating body when
 * swimming, idle glances, and a sharp flinch with a slower settle when hurt. Small amplitudes; additive only.
 */
final class LifeLayer {
    private static final java.util.regex.Pattern HEAD=java.util.regex.Pattern.compile("(?:head|headbase|headfront|head1|head_base|neck)");
    /** Bone roles are decided once per rig (by name); the per-frame loop only tests these flags. */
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

        // Hurt: a quick recoil away from the hit that eases back (hurtTime counts down from 10).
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
                // Each stride lifts the body a little and settles it, heavier when slow.
                root.pivotY-=Math.abs(MathHelper.sin(limb*.6662F))*move*1.1F;
                root.roll+=MathHelper.sin(limb*.6662F)*move*.035F;
            }
        }
        root.pitch-=flinch*.18F;

        float scale=1+breath*(resting?.03F:.018F);
        // Idle glances: now and then the head turns and tilts toward something only it noticed.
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
