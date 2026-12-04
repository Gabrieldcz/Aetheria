package com.aetheria.client.model;
import com.aetheria.expansion.RealmBossEntity;
import com.aetheria.util.BossEncounterRules;
import net.minecraft.client.model.ModelPart;
import net.minecraft.util.math.MathHelper;
import java.util.Map;

/**
 * Movimento procedural da Guardiã das Marés e do Arauto das Raízes originais (tools/generate_guardian_models.py),
 * sincronizado com os padrões comprometidos do servidor: antecipação durante o aviso, um golpe seco, e então a recuperação.
 * Os braços pendem do corpo, então inclinar o corpo os leva junto. rotateY(a) do servidor corresponde à guinada -a do braço.
 */
final class GuardianAnimations {
    static void pose(Map<String,ModelPart> parts,RealmBossEntity boss,float limb,float amount,float age,float yaw,float pitch,float delta){
        boolean tide=boss.element()==BossEncounterRules.TIDE;
        int attack=boss.attack(),phase=Math.min(3,BossEncounterRules.phase(boss.getHealth(),boss.getMaxHealth()));
        float t=boss.animationSeconds(delta)*20,w=attack==0?1:BossEncounterRules.windup(Math.min(6,attack),phase);
        int gap=phase>=3?14:18,hits=phase+1;
        float end=attack==5?w+hits*gap:attack==2?w+44:attack==1||attack==3?w+42:w+20;
        float a=ramp(t,0,w),k=attack==0?0:ramp(t,0,Math.min(8,w))*(1-ramp(t,end-10,end));
        float walk=Math.min(1,amount*1.4F),breath=MathHelper.sin(age*.07F);
        // Parado e andando.
        float rP=MathHelper.cos(limb*.6662F+MathHelper.PI)*walk*.5F,lP=MathHelper.cos(limb*.6662F)*walk*.5F,rR=.03F*breath,lR=-rR,rY=0,lY=0;
        float fore=-.15F-.05F*breath,lean=.04F*walk,twist=0,hp=0,stomp=0;
        // Alvos do padrão, misturados por k.
        float tP=rP,tLP=lP,tR=rR,tLR=lR,tY=0,tLY=0,tFore=fore,tLean=lean,tTwist=0,tHp=0;
        switch(attack){
            case 1->{ // Meteoro: os dois braços acima da cabeça, pancada no impacto e de novo no ricochete
                float slam=hump(t,w,12)+hump(t,w+22,12);
                float up=t<w?a:t<w+22?MathHelper.lerp(ramp(t,w+8,w+20),1-snap(t,w,4),.9F):1-snap(t,w+22,4);
                tP=tLP=MathHelper.lerp(up,-.4F,-2.8F);tR=.25F;tLR=-.25F;tFore=-.5F*up;tLean=-.15F*up+.35F*slam;tHp=-.4F*up+.2F*slam;stomp=slam;
            }
            case 2->{ // Feixe: o braço direito mira cada faixa comprometida, recuo a cada pulso
                float aim=.85F-.85F*ramp(t,w+4,w+12)-.85F*ramp(t,w+18,w+26),recoil=hump(t,w,7)+hump(t,w+14,7)+hump(t,w+28,7);
                tP=-1.57F*a+.3F*recoil;tY=aim*a;tFore=-.05F;tLP=.5F*a;tLR=-.3F*a;tTwist=aim*.3F*a;tLean=-.1F*recoil;
            }
            case 3->{ // Onda: recolhe embaixo com os braços cruzados, abre com tudo na liberação e no retorno mágico
                float fling=Math.max(snap(t,w,4)*(1-ramp(t,w+10,w+20)),.7F*snap(t,w+22,4)*(1-ramp(t,w+30,w+40)));
                tP=tLP=MathHelper.lerp(fling,-1.2F*a,-.2F);tR=MathHelper.lerp(fling,-.8F*a,1.4F);tLR=-tR;tLean=MathHelper.lerp(fling,.4F*a,-.2F);tHp=.3F*a*(1-fling);stomp=fling*.6F;
            }
            case 4->{ // Perseguidoras: braços abertos para os lados, depois lançados para a frente
                float thr=snap(t,w,4);
                tP=tLP=MathHelper.lerp(thr,-.3F*a,-1.5F);tR=MathHelper.lerp(thr,1.3F*a,.2F);tLR=-tR;tLean=.2F*hump(t,w,10);
            }
            case 5->{ // Combo: varridas alternadas pelos arcos comprometidos
                int idx=t<w?-1:Math.min(hits-1,(int)Math.floor((t-w)/gap));
                float local=idx<0?0:t-(w+idx*gap),st=snap(local,0,3),back=ramp(local,gap*.5F,gap);
                boolean right=idx<0||idx%2==0;float arc=(idx<0?0:idx)*.9F-.65F;
                float armP=idx<0?-2.4F*a:MathHelper.lerp(back,MathHelper.lerp(st,-2.4F,-.9F),-.5F),armY=idx<0?(arc-.9F)*.5F*a:MathHelper.lerp(st,arc-.9F,arc+.5F)*.5F*(1-back);
                if(right){tP=armP;tY=armY;tLP=-.4F;}else{tLP=armP;tLY=armY;tP=-.4F;}
                tTwist=idx<0?-.5F*a:MathHelper.lerp(st,arc-.9F,arc+.5F)*.4F;tLean=.25F*(idx<0?a:1);tFore=-.3F;
            }
            case 6->{ // Invocação: braços à frente e abertos, erguidos bem abertos na liberação, cabeça baixa e depois erguida
                float rel=snap(t,w,6);
                tP=tLP=MathHelper.lerp(rel,-1.1F*a,-2.3F);tR=MathHelper.lerp(rel,.3F*a,.7F);tLR=-tR;tHp=MathHelper.lerp(rel,.4F*a,-.4F);
            }
            default->{}
        }
        rP=MathHelper.lerp(k,rP,tP);lP=MathHelper.lerp(k,lP,tLP);rR=MathHelper.lerp(k,rR,tR);lR=MathHelper.lerp(k,lR,tLR);
        rY=MathHelper.lerp(k,rY,tY);lY=MathHelper.lerp(k,lY,tLY);fore=MathHelper.lerp(k,fore,tFore);
        lean=MathHelper.lerp(k,lean,tLean);twist=MathHelper.lerp(k,twist,tTwist);hp=MathHelper.lerp(k,hp,tHp);stomp*=k;
        var body=parts.get("body");
        if(body!=null){body.pitch=lean;body.yaw=twist;body.roll=.025F*breath*(1-k);body.pivotY+=stomp*1.5F-(tide?2+1.2F*MathHelper.sin(age*.06F):0);}
        var head=parts.get("head");
        if(head!=null){head.yaw=MathHelper.clamp(yaw,-40,40)*MathHelper.RADIANS_PER_DEGREE*(1-k*.6F);head.pitch=MathHelper.clamp(pitch,-25,25)*MathHelper.RADIANS_PER_DEGREE+hp;}
        set(parts.get("arm_right"),rP,rY,rR);set(parts.get("arm_left"),lP,lY,lR);
        for(String s:new String[]{"forearm_right","forearm_left"}){var f=parts.get(s);if(f!=null)f.pitch=fore;}
        float open=k*(attack==4||attack==6?.6F:.25F);
        for(String s:new String[]{"claw_right","claw_left","fin_right","fin_left"}){var c=parts.get(s);if(c!=null){c.pitch=-open;if(s.startsWith("fin"))c.roll=MathHelper.sin(age*.15F+(s.endsWith("left")?1:0))*.15F;}}
        var crown=parts.get("crown");
        if(crown!=null)crown.roll=MathHelper.sin(age*.05F)*.05F+(tide?0:.08F*stomp);
        if(tide){
            // A coluna de água rodopia; os anéis giram em sentidos opostos, aceleram com a carga e incham no golpe.
            float spin=1+2*k*a,bulge=1+.25F*(attack==0||t<w?0:Math.max(0,1-(t-w)/10F))*k;
            for(int i=0;i<5;i++){var ring=parts.get("ring"+i);if(ring==null)continue;ring.yaw=age*(.06F+.025F*i)*(i%2==0?1:-1)*spin;ring.xScale=ring.zScale=bulge;ring.pivotX+=MathHelper.sin(age*.1F+i)*.4F;}
            var drops=parts.get("drops");if(drops!=null){drops.yaw=age*.08F*spin;drops.pivotY+=MathHelper.sin(age*.12F)*1.5F;}
            var vortex=parts.get("vortex");if(vortex!=null)vortex.pivotY-=2+1.2F*MathHelper.sin(age*.06F);
        }else{
            // O treant anda sobre as raízes; uma pancada finca os dois pés.
            for(String s:new String[]{"leg_right","leg_left"}){var leg=parts.get(s);if(leg!=null)leg.pitch=MathHelper.cos(limb*.6662F+(s.endsWith("left")?MathHelper.PI:0))*walk*.7F-lean*.5F;}
        }
    }
    private static void set(ModelPart p,float pitch,float yaw,float roll){if(p==null)return;p.pitch+=pitch;p.yaw+=yaw;p.roll+=roll;}
    private static float smooth(float x){x=Math.clamp(x,0,1);return x*x*(3-2*x);}
    private static float ramp(float t,float a,float b){return b<=a?(t>=b?1:0):smooth((t-a)/(b-a));}
    private static float snap(float t,float at,float len){float x=Math.clamp((t-at)/len,0,1)-1;return 1+2.7F*x*x*x+1.7F*x*x;}
    private static float hump(float t,float at,float len){float x=(t-at)/len;return x<0||x>1?0:Math.min(1,x*6)*(1-x)*(1-x);}
    private GuardianAnimations(){}
}
