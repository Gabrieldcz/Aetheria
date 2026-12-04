package com.aetheria.client.model;
import net.minecraft.client.model.ModelPart;
import net.minecraft.util.math.MathHelper;
/** Curvas de articulação originais no rig licenciado do troll, sincronizadas com o impacto do feitiço no servidor. */
final class RootGuardianAnimations {
    static void apply(String name,ModelPart p,com.aetheria.entity.RootWardenEntity boss,float delta){
        int attack=boss.visualAttack();float t=boss.animationSeconds(delta),windup=attack==3?1.5F:1.1F;
        float rise=Math.clamp(t/windup,0,1);rise=rise*rise*(3-2*rise);float recover=1-Math.clamp((t-windup)/.7F,0,1);float weight=rise*recover;
        if(attack==0){if(boss.shielded()&&(name.equals("leftarm")||name.equals("rightarm")))p.pitch-=.3F;return;}
        boolean left=name.startsWith("left"),arm=name.equals("leftarm")||name.equals("rightarm");
        if(arm){p.pitch-=weight*(attack==2?1.1F:attack==3?1.8F:.9F);p.roll+=(left?-.22F:.22F)*weight;}
        if(name.equals("leftarm2")||name.equals("rightarm2"))p.pitch-=.5F*weight;
        if(name.equals("upperbody"))p.pitch-=.18F*weight;
        if(name.equals("body")){p.pivotY+=.5F*weight;if(t>windup&&t<windup+.2F)p.pivotY+=MathHelper.sin((t-windup)*MathHelper.PI/.2F)*1.2F;}
        if(name.equals("jaw"))p.pitch+=weight*(attack==4?.65F:.18F);
        if(name.equals("head")&&attack==4)p.pitch-=.16F*weight;
        if(name.equals("rightleg")&&attack==3)p.pitch-=.4F*weight;
    }
    private RootGuardianAnimations(){}
}
