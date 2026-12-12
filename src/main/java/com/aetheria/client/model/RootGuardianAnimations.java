package com.aetheria.client.model;
import net.minecraft.client.model.ModelPart;
import net.minecraft.util.math.MathHelper;
/** Curvas de articulação originais no rig licenciado do troll, sincronizadas com o impacto do feitiço no servidor. */
final class RootGuardianAnimations {
    /**
     * The hammer is raised through the warning (gather, highest a quarter second before the release), comes down in
     * that quarter second and is on the ground on the release tick, when the server lets the spell go (hit), then is
     * lifted back over most of a second. The roar (4) has no blow: the head goes back and the jaw opens instead.
     */
    static void apply(String name,ModelPart p,com.aetheria.entity.RootWardenEntity boss,float delta){
        int attack=boss.visualAttack();float t=boss.animationSeconds(delta),windup=attack==3?1.5F:1.1F;
        if(attack==0){if(boss.shielded()&&(name.equals("leftarm")||name.equals("rightarm")))p.pitch-=.3F;return;}
        float peak=windup-.25F,up=smooth(t/peak),down=smooth((t-peak)/.25F),back=smooth((t-windup-.15F)/.6F);
        float gather=up*(1-down),hit=down*(1-back);
        boolean left=name.startsWith("left"),arm=name.equals("leftarm")||name.equals("rightarm");
        if(attack==4){
            float roar=up*(1-back);
            if(arm){p.pitch-=.7F*roar;p.roll+=(left?-.5F:.5F)*roar;}
            if(name.equals("jaw"))p.pitch+=.65F*roar;
            if(name.equals("head"))p.pitch-=.3F*roar;
            if(name.equals("upperbody"))p.pitch-=.2F*roar;
            return;
        }
        float lift=attack==2?1.9F:attack==3?2.6F:1.6F;
        if(arm){p.pitch-=gather*lift+hit*.35F;p.roll+=(left?-.18F:.18F)*gather;}
        if(name.equals("leftarm2")||name.equals("rightarm2"))p.pitch-=.6F*gather;
        if(name.equals("upperbody"))p.pitch+=-.22F*gather+.35F*hit;
        if(name.equals("body")){p.pivotY+=1.2F*hit;if(t>windup&&t<windup+.2F)p.pivotY+=MathHelper.sin((t-windup)*MathHelper.PI/.2F)*1.2F;}
        if(name.equals("jaw"))p.pitch+=.25F*Math.max(gather,hit);
        if(name.equals("rightleg")&&attack==3)p.pitch-=.6F*gather;
    }
    private static float smooth(float x){x=Math.clamp(x,0,1);return x*x*(3-2*x);}
    private RootGuardianAnimations(){}
}
