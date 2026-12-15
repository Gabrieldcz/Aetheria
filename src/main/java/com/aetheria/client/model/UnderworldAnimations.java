package com.aetheria.client.model;

import com.aetheria.underworld.UnderworldBoss;
import net.minecraft.client.model.ModelPart;
import net.minecraft.util.math.MathHelper;
import java.util.Map;
import java.util.Set;
import static com.aetheria.util.UnderworldRules.*;

/**
 * Movimento procedural para os rigs originais do Submundo (tools/generate_underworld_models.py), sincronizado com os
 * golpes comprometidos do servidor: antecipação durante o aviso, um golpe seco no tick em que ele acerta, e então a recuperação.
 */
final class UnderworldAnimations {
    static final Set<String> RIGS=Set.of("hades","cerberus","charon","brood_mother","headless_knight","scorpion_king","zeus","wendigo","swamp_hag","cronos","medusa");
    static void pose(String id,Map<String,ModelPart> parts,UnderworldBoss b,float limb,float amount,float age,float yaw,float pitch,float delta){
        int move=b.move();float t=move==0?0:b.moveSeconds(delta)*20;
        float walk=Math.min(1,amount*1.5F);
        var head=parts.get("head");
        if(head!=null&&!id.equals("headless_knight")){head.yaw+=MathHelper.clamp(yaw,-40,40)*MathHelper.RADIANS_PER_DEGREE;head.pitch+=MathHelper.clamp(pitch,-25,25)*MathHelper.RADIANS_PER_DEGREE;}
        switch(id){
            case "hades"->hades(parts,move,t,limb,walk,age);
            case "cerberus"->cerberus(parts,move,t,limb,walk,age,yaw);
            case "charon"->charon(parts,move,t,limb,walk,age);
            case "brood_mother"->brood(parts,move,t,limb,walk,age);
            case "headless_knight"->knight(parts,move,t,limb,walk,age);
            case "scorpion_king"->scorpion(parts,move,t,limb,walk,age);
            case "zeus"->zeus(parts,move,t,limb,walk,age);
            case "wendigo"->wendigo(parts,move,t,limb,walk,age);
            case "swamp_hag"->hag(parts,move,t,limb,walk,age);
            case "cronos"->cronos(parts,move,t,limb,walk,age,b.bossPhase());
            case "medusa"->medusa(parts,move,t,limb,walk,age);
            default->{}
        }
    }
    static float ramp(float t,float a,float b){return b<=a?(t>=b?1:0):MathHelper.clamp((t-a)/(b-a),0,1);}
    static float hump(float t,float at,float width){float x=(t-at)/width;return x<0||x>1?0:MathHelper.sin(x*MathHelper.PI);}
    /** 0 antes de {@code at}, 1 a partir de {@code at+len}: um ease-out rápido para golpes. */
    static float snap(float t,float at,float len){float x=ramp(t,at,at+len);return 1-(1-x)*(1-x);}
    /** A strike that lands on {@code hit}, the tick the server deals the blow: the same ease-out, ending there (F5). */
    static float blow(float t,float hit,float len){return snap(t,hit-len,len);}
    private static void add(Map<String,ModelPart> p,String name,float pitch,float yaw,float roll){var part=p.get(name);if(part!=null){part.pitch+=pitch;part.yaw+=yaw;part.roll+=roll;}}
    private static void lift(Map<String,ModelPart> p,String name,float dy){var part=p.get(name);if(part!=null)part.pivotY+=dy;}
    private static void legs(Map<String,ModelPart> p,float limb,float walk,float k){
        add(p,"leg_right",MathHelper.cos(limb*.6662F)*walk*k,0,0);add(p,"leg_left",MathHelper.cos(limb*.6662F+MathHelper.PI)*walk*k,0,0);
    }

    private static void hades(Map<String,ModelPart> p,int move,float t,float limb,float walk,float age){
        float breath=MathHelper.sin(age*.06F);
        legs(p,limb,walk,.7F);
        add(p,"arm_left",MathHelper.cos(limb*.6662F)*walk*.5F,0,-.05F*breath);
        add(p,"arm_right",-.25F+MathHelper.cos(limb*.6662F+MathHelper.PI)*walk*.2F,0,.04F*breath);
        add(p,"forearm_right",-.35F,0,0);add(p,"forearm_left",-.2F-.05F*breath,0,0);
        add(p,"cape",.06F+walk*.25F+.03F*breath,0,0);add(p,"robe",walk*.08F,0,0);
        lift(p,"body",.3F*breath);
        float k=move==0?0:ramp(t,0,6)*(1-ramp(t,length("hades",move)-8,length("hades",move)));
        switch(move){
            case H_SWEEP->{float up=ramp(t,0,14),hit=blow(t,18,4);
                add(p,"arm_right",k*(-2.2F*up*(1-hit)-.9F*hit),k*(-1.3F*hit),k*(-.5F*up*(1-hit)));add(p,"body",0,k*(.5F*up*(1-hit)-.6F*hit),0);add(p,"forearm_right",k*.3F,0,0);}
            case H_PHLEGETHON->{float up=ramp(t,0,22),hit=blow(t,26,4);
                add(p,"arm_right",k*(-2.7F*up*(1-hit)-1.2F*hit),0,0);add(p,"arm_left",k*(-2.7F*up*(1-hit)-1.2F*hit),0,0);add(p,"body",k*(-.15F*up+.45F*hit),0,0);lift(p,"body",k*2*hit);}
            case H_CHAINS->{float reach=ramp(t,0,8),pull=ramp(t,8,46),slam=blow(t,50,3);
                add(p,"arm_left",k*(-1.55F*reach+1.0F*pull+(-1.2F)*slam),0,0);add(p,"forearm_left",k*(-.4F*pull),0,0);add(p,"body",k*(-.25F*pull+.5F*slam),0,0);
                add(p,"arm_right",k*(-.8F*slam),0,0);}
            case H_SOUL_RAIN->{float up=ramp(t,0,10);add(p,"arm_right",k*-2.9F*up,0,k*.3F);add(p,"arm_left",k*-2.9F*up,0,-k*.3F);add(p,"head",k*-.5F*up,0,0);lift(p,"body",-k*1.5F*up);}
            case H_RAISE->{float up=ramp(t,0,18),hit=blow(t,22,4);add(p,"arm_left",k*(-.6F-1.4F*hit),0,-k*(1.0F*up));add(p,"arm_right",k*(-.6F-1.4F*hit),0,k*(1.0F*up));add(p,"body",k*-.12F*up,0,0);}
            case H_HELM->{float up=ramp(t,56,64),hit=blow(t,70,3);add(p,"arm_right",k*(-2.4F*up*(1-hit)-.6F*hit),0,0);add(p,"body",k*(.4F*hit),0,0);}
            case H_JUDGEMENT->{float up=ramp(t,0,30),hit=blow(t,62,3);add(p,"arm_right",k*(-2.9F*up*(1-hit)-.5F*hit),0,0);add(p,"arm_left",k*(-2.9F*up*(1-hit)-.5F*hit),0,0);lift(p,"body",-k*2.5F*up*(1-hit)+k*1.5F*hit);add(p,"head",k*-.4F*up,0,0);}
            case H_THROW->{float back=ramp(t,0,13),hit=blow(t,16,3);add(p,"arm_right",k*(-2.8F*back*(1-hit)-1.3F*hit),0,0);add(p,"body",0,k*(.4F*back*(1-hit)-.3F*hit),0);}
            default->{}
        }
    }
    private static void cerberus(Map<String,ModelPart> p,int move,float t,float limb,float walk,float age,float yaw){
        float gait=limb*.6662F;
        add(p,"leg_front_right",MathHelper.cos(gait)*walk*1.1F,0,0);add(p,"leg_back_left",MathHelper.cos(gait)*walk*1.1F,0,0);
        add(p,"leg_front_left",MathHelper.cos(gait+MathHelper.PI)*walk*1.1F,0,0);add(p,"leg_back_right",MathHelper.cos(gait+MathHelper.PI)*walk*1.1F,0,0);
        add(p,"tail",MathHelper.sin(age*.08F)*.08F,MathHelper.sin(age*.25F)*.35F,0);
        int i=0;for(String h:new String[]{"mid","left","right"}){float ph=i++*2.1F;add(p,"head_"+h,MathHelper.sin(age*.07F+ph)*.08F,MathHelper.sin(age*.05F+ph)*.12F,0);add(p,"jaw_"+h,.08F+.08F*MathHelper.sin(age*.11F+ph),0,0);}
        lift(p,"body",MathHelper.sin(age*.12F)*.25F);
        float k=move==0?0:ramp(t,0,5)*(1-ramp(t,length("cerberus",move)-6,length("cerberus",move)));
        switch(move){
            case C_POUNCE->{float crouch=ramp(t,0,12)*(1-snap(t,14,2)),air=hump(t,14,14);
                lift(p,"body",k*(2.5F*crouch-1.5F*air));add(p,"body",k*(-.3F*air),0,0);
                add(p,"leg_front_right",k*(-1.1F*air+.3F*crouch),0,0);add(p,"leg_front_left",k*(-1.1F*air+.3F*crouch),0,0);add(p,"leg_back_right",k*.9F*air,0,0);add(p,"leg_back_left",k*.9F*air,0,0);
                for(String h:new String[]{"mid","left","right"}){add(p,"head_"+h,k*(.3F*crouch-.2F*air),0,0);add(p,"jaw_"+h,k*.8F*air,0,0);}}
            case C_BREATH->{float open=ramp(t,10,14)*(1-ramp(t,50,54));for(String h:new String[]{"mid","left","right"}){add(p,"head_"+h,k*(.18F+MathHelper.sin(age*1.3F)*.03F),0,0);add(p,"jaw_"+h,k*1.0F*open,0,0);}}
            case C_HOWL->{float up=ramp(t,0,8)*(1-ramp(t,24,30));for(String h:new String[]{"mid","left","right"}){add(p,"head_"+h,-k*.9F*up,0,0);add(p,"jaw_"+h,k*.7F*up,0,0);}add(p,"body",-k*.15F*up,0,0);}
            case C_PYRES->{float call=hump(t,0,10),raise=ramp(t,8,20)*(1-blow(t,24,3)),slam=blow(t,24,3)*(1-ramp(t,30,38));
                add(p,"leg_front_right",-k*.9F*call,0,0);add(p,"leg_front_left",-k*1.1F*raise,0,0);lift(p,"body",-k*1.2F*slam);
                for(String h:new String[]{"mid","left","right"})add(p,"jaw_"+h,k*(.4F*call+.7F*slam),0,0);}
            default->{}
        }
    }
    private static void charon(Map<String,ModelPart> p,int move,float t,float limb,float walk,float age){
        // O barqueiro nunca anda: ele desliza a um palmo do chão.
        lift(p,"charon_root",-3-MathHelper.sin(age*.08F)*1.2F);
        add(p,"robe",.18F*walk+.04F*MathHelper.sin(age*.1F),0,.03F*MathHelper.sin(age*.07F));add(p,"body",.1F*walk,0,0);
        add(p,"arm_right",-.45F,0,0);add(p,"arm_left",-.7F+.05F*MathHelper.sin(age*.09F),0,0);
        float k=move==0?0:ramp(t,0,5)*(1-ramp(t,length("charon",move)-6,length("charon",move)));
        switch(move){
            case K_OAR->{float up=ramp(t,0,12),hit=blow(t,16,4);add(p,"arm_right",k*(-2.2F*up*(1-hit)-.9F*hit),0,k*(-.4F*up));add(p,"body",0,k*(.6F*up*(1-hit)-1.2F*hit),0);}
            case K_TOLL->{float up=ramp(t,0,10)*(1-ramp(t,40,50)),ring=hump(t,33,6);add(p,"arm_left",-k*2.2F*up,0,k*.5F*ring);add(p,"head",-k*.3F*up,0,0);}
            case K_STYX->{float up=ramp(t,0,11),hit=blow(t,14,3);add(p,"arm_right",k*(-1.6F*up*(1-hit)+.3F*hit),0,0);add(p,"body",k*(.35F*hit),0,0);}
            case K_SHADES->{float up=ramp(t,0,12);add(p,"arm_right",-k*.6F*up,0,k*1.0F*up);add(p,"arm_left",-k*.4F*up,0,-k*1.0F*up);}
            case K_FERRY->{float fold=ramp(t,0,8);add(p,"arm_right",k*.4F*fold,0,0);add(p,"arm_left",k*.4F*fold,0,0);}
            default->{}
        }
    }
    private static void brood(Map<String,ModelPart> p,int move,float t,float limb,float walk,float age){
        for(int i=1;i<=4;i++){float ph=(i%2==0?0:MathHelper.PI)+i*.4F,s=MathHelper.sin(limb*1.3F+ph),c=MathHelper.cos(limb*1.3F+ph);
            add(p,"leg_left"+i,0,s*.45F*walk,Math.max(0,c)*-.35F*walk);add(p,"leg_right"+i,0,-s*.45F*walk,Math.max(0,c)*.35F*walk);}
        add(p,"abdomen",MathHelper.sin(age*.09F)*.05F,0,0);
        add(p,"jaw_left",0,0,MathHelper.sin(age*.3F)*.08F);add(p,"jaw_right",0,0,-MathHelper.sin(age*.3F)*.08F);
        float k=move==0?0:ramp(t,0,5)*(1-ramp(t,length("brood_mother",move)-6,length("brood_mother",move)));
        switch(move){
            // The web: the abdomen cocks up over the back like a catapult and whips forward as the thread flies.
            case B_WEB->{float up=ramp(t,0,10)*(1-.45F*blow(t,14,3)),whip=blow(t,14,3)*(1-ramp(t,18,26));up*=1-ramp(t,18,28);
                add(p,"abdomen",k*(1.15F*up),0,0);add(p,"body",k*(.12F*up+.12F*whip),0,0);lift(p,"body",k*-2*up);fore(p,-k*.35F*whip);}
            case B_POUNCE->{float crouch=ramp(t,0,12)*(1-snap(t,14,2)),air=hump(t,14,14);lift(p,"body",k*(2*crouch-2*air));
                for(int i=1;i<=2;i++){add(p,"leg_left"+i,0,0,-k*.7F*air);add(p,"leg_right"+i,0,0,k*.7F*air);}add(p,"jaw_left",0,0,-k*.5F*air);add(p,"jaw_right",0,0,k*.5F*air);}
            // The brood: she squats with her legs spread, and the abdomen swells twice before the young come out (tick 16).
            case B_BROOD->{float squat=ramp(t,0,6)*(1-ramp(t,20,28)),pulse=hump(t,3,7)+hump(t,10,8);lift(p,"body",k*4*squat);add(p,"body",-k*.2F*squat,0,0);
                for(int i=1;i<=4;i++){add(p,"leg_left"+i,0,0,-k*.35F*squat);add(p,"leg_right"+i,0,0,k*.35F*squat);}
                var sac=p.get("abdomen");if(sac!=null){sac.pitch+=k*.2F*squat;sac.xScale=sac.yScale=1+.22F*k*pulse;}}
            // The venom: the threat of a real spider, front legs high and fangs open, and she drops forward on the splash (tick 22).
            case B_VENOM->{float open=ramp(t,0,9)*(1-ramp(t,28,38)),spit=blow(t,22,4),rear=open*(1-spit);add(p,"jaw_left",0,0,-k*.6F*open);add(p,"jaw_right",0,0,k*.6F*open);
                add(p,"body",k*(-.5F*rear+.15F*spit*open),0,0);lift(p,"body",-k*2*rear);add(p,"abdomen",k*.4F*rear,0,0);add(p,"head",k*(.25F*rear+.3F*spit*open),0,0);fore(p,-k*1.1F*rear);}
            default->{}
        }
    }
    /** Lifts the spider's two front pairs of legs by {@code up} radians (negative), the first pair more. */
    private static void fore(Map<String,ModelPart> p,float up){
        add(p,"leg_left1",0,0,up);add(p,"leg_right1",0,0,-up);add(p,"leg_left2",0,0,up*.6F);add(p,"leg_right2",0,0,-up*.6F);
    }
    private static void knight(Map<String,ModelPart> p,int move,float t,float limb,float walk,float age){
        boolean running=move==N_CHARGE&&t>=16&&t<32;
        float gait=running?age*.9F:limb*.6662F,stride=running?1.1F:walk;
        add(p,"leg_right",MathHelper.cos(gait)*stride,0,0);add(p,"leg_left",MathHelper.cos(gait+MathHelper.PI)*stride,0,0);
        add(p,"arm_right",-.35F+MathHelper.cos(gait+MathHelper.PI)*walk*.3F,0,0);add(p,"arm_left",-.55F+.04F*MathHelper.sin(age*.1F),0,0);
        add(p,"cape",.08F+walk*.4F+(running?.5F:0),0,0);
        var neck=p.get("head");if(neck!=null){neck.xScale=neck.zScale=1+.08F*MathHelper.sin(age*.4F);neck.yScale=1+.15F*MathHelper.sin(age*.55F);}
        float k=move==0?0:ramp(t,0,5)*(1-ramp(t,length("headless_knight",move)-6,length("headless_knight",move)));
        switch(move){
            case N_CHARGE->{float lean=ramp(t,0,14);add(p,"body",k*.3F*lean,0,0);add(p,"arm_right",k*(-1.2F*lean),0,0);}
            case N_PUMPKINS->{float throwing=0;for(int i=0;i<5;i++)throwing=Math.max(throwing,hump(t,i*6+6,8));add(p,"arm_left",k*(-2.2F*throwing),0,0);}
            case N_CLEAVE->{float up=ramp(t,0,13),hit=blow(t,16,3);add(p,"arm_right",k*(-2.8F*up*(1-hit)-.7F*hit),k*(-.9F*hit),k*(-.3F*up));add(p,"body",0,k*(.4F*up*(1-hit)-.5F*hit),0);}
            case N_CRY->{float out=ramp(t,4,14)*(1-ramp(t,24,32));add(p,"arm_right",-k*.5F*out,0,k*1.2F*out);add(p,"arm_left",-k*.3F*out,0,-k*1.2F*out);add(p,"body",-k*.2F*out,0,0);}
            default->{}
        }
    }
    private static void scorpion(Map<String,ModelPart> p,int move,float t,float limb,float walk,float age){
        for(int i=1;i<=4;i++){float ph=(i%2==0?0:MathHelper.PI)+i*.5F,s=MathHelper.sin(limb*1.2F+ph),c=MathHelper.cos(limb*1.2F+ph);
            add(p,"leg_left"+i,0,s*.4F*walk,Math.max(0,c)*-.3F*walk);add(p,"leg_right"+i,0,-s*.4F*walk,Math.max(0,c)*.3F*walk);}
        // A cauda balança pronta para atacar; as garras abrem e fecham um pouco.
        add(p,"tail",MathHelper.sin(age*.06F)*.06F,MathHelper.sin(age*.04F)*.12F,0);
        add(p,"pincer_left",0,.12F+.1F*MathHelper.sin(age*.2F),0);add(p,"pincer_right",0,-.12F-.1F*MathHelper.sin(age*.2F),0);
        float k=move==0?0:ramp(t,0,5)*(1-ramp(t,length("scorpion_king",move)-6,length("scorpion_king",move)));
        switch(move){
            case S_TAIL->{float cock=ramp(t,0,13)*(1-blow(t,16,3)),hit=blow(t,16,3)*(1-ramp(t,24,32));add(p,"tail",k*(-.5F*cock+.9F*hit),0,0);add(p,"tail4",k*(-.3F*cock+.5F*hit),0,0);}
            case S_CLAWS->{float left=hump(t,9,10),right=hump(t,17,10);add(p,"arm_left",0,k*-.7F*left,0);add(p,"arm_right",0,k*.7F*right,0);add(p,"pincer_left",0,k*.6F*left,0);add(p,"pincer_right",0,-k*.6F*right,0);}
            case S_BURROW->{float dig=ramp(t,0,6)*(1-ramp(t,44,48));lift(p,"body",k*6*dig);}
            case S_STORM->{float spin=ramp(t,0,10)*(1-ramp(t,30,38));add(p,"tail",-k*.8F*spin,MathHelper.sin(age*.8F)*k*.6F*spin,0);add(p,"arm_left",-k*.4F*spin,0,0);add(p,"arm_right",-k*.4F*spin,0,0);}
            default->{}
        }
    }
    private static void zeus(Map<String,ModelPart> p,int move,float t,float limb,float walk,float age){
        float breath=MathHelper.sin(age*.06F);
        legs(p,limb,walk,.75F);
        add(p,"arm_left",MathHelper.cos(limb*.6662F)*walk*.5F,0,-.06F*breath);
        add(p,"arm_right",-.3F+MathHelper.cos(limb*.6662F+MathHelper.PI)*walk*.25F,0,.04F*breath);
        add(p,"forearm_right",-.4F,0,0);add(p,"cape",.08F+walk*.3F+.04F*breath,0,0);add(p,"robe",walk*.08F,0,0);
        lift(p,"body",.3F*breath);
        float k=move==0?0:ramp(t,0,5)*(1-ramp(t,length("zeus",move)-6,length("zeus",move)));
        switch(move){
            case Z_BOLT->{float back=ramp(t,0,11),hit=blow(t,14,3);add(p,"arm_right",k*(-2.9F*back*(1-hit)-1.3F*hit),0,0);add(p,"body",0,k*(.45F*back*(1-hit)-.35F*hit),0);}
            case Z_STORM->{float up=ramp(t,0,8);add(p,"arm_right",-k*2.9F*up,0,k*.2F);add(p,"arm_left",-k*2.6F*up,0,-k*.3F);add(p,"head",-k*.5F*up,0,0);}
            case Z_SHOCK->{float up=ramp(t,0,11),hit=blow(t,14,3);add(p,"arm_right",k*(-2.6F*up*(1-hit)-.4F*hit),0,0);add(p,"arm_left",k*(-2.6F*up*(1-hit)-.4F*hit),0,0);lift(p,"body",k*2*hit);add(p,"body",k*.3F*hit,0,0);}
            case Z_HARPIES->{float up=ramp(t,0,12);add(p,"arm_left",-k*.8F*up,0,-k*1.1F*up);add(p,"arm_right",-k*.8F*up,0,k*1.1F*up);}
            case Z_LEAP->{float crouch=ramp(t,0,6)*(1-snap(t,6,2)),air=ramp(t,6,10)*(1-blow(t,30,2));lift(p,"body",k*(2*crouch));
                add(p,"arm_right",-k*2.6F*air,0,0);add(p,"arm_left",-k*2.6F*air,0,0);add(p,"leg_right",-k*.5F*air,0,0);add(p,"leg_left",k*.3F*air,0,0);}
            case Z_CHAIN->{float up=ramp(t,0,11),hit=blow(t,14,3);add(p,"arm_right",k*(-1.6F*up),k*(-.4F*hit),0);add(p,"arm_left",k*(-1.6F*up),k*(.4F*hit),0);}
            case Z_TEMPEST->{float up=ramp(t,0,20);add(p,"arm_right",-k*3F*up,0,k*.15F);add(p,"arm_left",-k*3F*up,0,-k*.15F);lift(p,"body",-k*2*up);add(p,"head",-k*.45F*up,0,0);}
            case Z_GUST->{float wind=ramp(t,0,11),hit=blow(t,14,3);add(p,"arm_left",k*(-.4F*wind-1.4F*hit),k*(.8F*wind-1.2F*hit),0);add(p,"body",0,k*(.4F*wind-.5F*hit),0);}
            default->{}
        }
    }
    private static void wendigo(Map<String,ModelPart> p,int move,float t,float limb,float walk,float age){
        legs(p,limb,walk,.8F);
        // Braços longos pendem e balançam; a cabeça se contrai como algo que escuta.
        add(p,"arm_right",MathHelper.cos(limb*.6662F)*walk*.6F+.05F*MathHelper.sin(age*.05F),0,0);add(p,"arm_left",MathHelper.cos(limb*.6662F+MathHelper.PI)*walk*.6F-.05F*MathHelper.sin(age*.05F),0,0);
        if(MathHelper.sin(age*.3F)>.97F)add(p,"head",0,0,.25F);
        add(p,"jaw",.1F+.08F*MathHelper.sin(age*.12F),0,0);
        float k=move==0?0:ramp(t,0,5)*(1-ramp(t,length("wendigo",move)-6,length("wendigo",move)));
        switch(move){
            case W_LUNGE->{float crouch=ramp(t,0,12)*(1-snap(t,14,2)),air=hump(t,14,14);add(p,"body",k*(.3F*crouch+.3F*air),0,0);add(p,"arm_right",-k*2.2F*air,0,0);add(p,"arm_left",-k*2.2F*air,0,0);add(p,"jaw",k*.8F*air,0,0);}
            case W_BREATH->{float open=ramp(t,10,14)*(1-ramp(t,44,50));add(p,"jaw",k*.9F*open,0,0);add(p,"head",k*.2F*open,0,0);}
            case W_HOWL->{float up=ramp(t,0,10)*(1-ramp(t,26,34));add(p,"head",-k*1F*up,0,0);add(p,"jaw",k*.8F*up,0,0);add(p,"body",-k*.35F*up,0,0);add(p,"arm_right",-k*.4F*up,0,k*.6F*up);add(p,"arm_left",-k*.4F*up,0,-k*.6F*up);}
            case W_SPIKES->{float slam=blow(t,22,3)*(1-ramp(t,30,40)),up=ramp(t,0,18)*(1-blow(t,22,3));add(p,"arm_right",-k*(2.6F*up+.6F*slam),0,0);add(p,"arm_left",-k*(2.6F*up+.6F*slam),0,0);add(p,"body",k*.4F*slam,0,0);}
            default->{}
        }
    }
    private static void hag(Map<String,ModelPart> p,int move,float t,float limb,float walk,float age){
        add(p,"robe",.1F*walk+.03F*MathHelper.sin(age*.08F),0,.04F*MathHelper.sin(limb*.6662F)*walk);
        add(p,"body",.04F*MathHelper.sin(age*.07F),0,.05F*MathHelper.sin(limb*.6662F)*walk);
        add(p,"hat",.04F*MathHelper.sin(age*.09F),0,0);
        float k=move==0?0:ramp(t,0,5)*(1-ramp(t,length("swamp_hag",move)-6,length("swamp_hag",move)));
        switch(move){
            case G_HEX->{float throwing=0;for(int i=0;i<5;i++)throwing=Math.max(throwing,hump(t,i*6+4,8));add(p,"arm_left",-k*2.3F*throwing,0,0);}
            case G_CURSE->{float point=ramp(t,0,11),jab=blow(t,14,3)*(1-ramp(t,20,26));add(p,"arm_right",-k*1.2F*point,0,0);add(p,"arm_left",-k*(1.5F*point+.5F*jab),0,0);add(p,"body",k*.2F*jab,0,0);}
            case G_FROGS->{float stir=ramp(t,0,6)*(1-ramp(t,24,30));add(p,"arm_right",-k*.6F*stir,k*.6F*MathHelper.sin(t*.6F)*stir,0);add(p,"arm_left",-k*.8F*stir,0,0);}
            case G_BREW->{float drink=ramp(t,0,8)*(1-ramp(t,14,18));add(p,"arm_left",-k*2.4F*drink,k*.4F*drink,0);add(p,"head",-k*.6F*drink,0,0);}
            case G_BOG->{float slam=blow(t,14,3)*(1-ramp(t,24,34)),up=ramp(t,0,11)*(1-blow(t,14,3));add(p,"arm_right",-k*(1.4F*up-.2F*slam),0,0);add(p,"body",k*.3F*slam,0,0);}
            default->{}
        }
    }
    private static void cronos(Map<String,ModelPart> p,int move,float t,float limb,float walk,float age,int phase){
        float breath=MathHelper.sin(age*.05F);
        legs(p,limb,walk,.6F);
        add(p,"arm_left",-.35F+MathHelper.cos(limb*.6662F)*walk*.3F,0,-.05F*breath);
        add(p,"arm_right",-.2F+MathHelper.cos(limb*.6662F+MathHelper.PI)*walk*.2F,0,.04F*breath);
        add(p,"forearm_right",-.3F,0,0);add(p,"forearm_left",-.55F,0,0);
        add(p,"cape",.05F+walk*.2F+.03F*breath,0,0);add(p,"robe",walk*.06F,0,0);
        lift(p,"body",.35F*breath);
        // O mostrador atrás da cabeça avança uma hora a cada meio segundo; no mostrador e no rebobinar ele dispara.
        float hour=(float)Math.floor(age/10F)*MathHelper.PI/6;
        if(move==T_DIAL)hour=(float)Math.floor(Math.max(0,t-DIAL_START)/DIAL_STEP)*MathHelper.PI/6;
        if(move==T_REWIND)hour=-age*.45F;
        add(p,"dial_hand",0,0,hour);
        add(p,"hourglass",0,0,.06F*MathHelper.sin(age*.07F));
        float k=move==0?0:ramp(t,0,6)*(1-ramp(t,length("cronos",move)-8,length("cronos",move)));
        switch(move){
            case T_SCYTHE->{float up=ramp(t,0,16),hit=blow(t,20,4);
                add(p,"arm_right",k*(-2.4F*up*(1-hit)-.8F*hit),k*(-1.4F*hit),k*(-.6F*up*(1-hit)));add(p,"body",0,k*(.55F*up*(1-hit)-.7F*hit),0);add(p,"forearm_right",k*.25F,0,0);}
            case T_SANDS->{float up=ramp(t,0,12)*(1-ramp(t,30,40));add(p,"arm_left",-k*2.3F*up,0,0);add(p,"hourglass",0,0,k*MathHelper.PI*ramp(t,8,22));add(p,"head",-k*.3F*up,0,0);}
            case T_REWIND->{float out=ramp(t,0,10)*(1-ramp(t,58,64));add(p,"arm_right",-k*.4F*out,0,k*1.3F*out);add(p,"arm_left",-k*.4F*out,0,-k*1.3F*out);add(p,"head",-k*.45F*out,0,0);lift(p,"body",-k*1.5F*out);}
            case T_DEVOUR->{float reach=ramp(t,0,8),pull=ramp(t,8,48),bite=blow(t,58,3);
                add(p,"arm_right",k*(-1.6F*reach+1.1F*pull-1.2F*bite),0,0);add(p,"arm_left",k*(-1.6F*reach+1.1F*pull-1.2F*bite),0,0);add(p,"body",k*(-.2F*pull+.55F*bite),0,0);add(p,"head",k*(.3F*bite),0,0);}
            case T_STOMP->{float lift1=ramp(t,0,12)*(1-blow(t,14,2)),lift2=phase>=2?ramp(t,18,28)*(1-blow(t,30,2)):0;
                add(p,"leg_right",-k*1.1F*lift1,0,0);add(p,"leg_left",-k*1.1F*lift2,0,0);add(p,"body",k*(-.15F*(lift1+lift2)),0,0);
                add(p,"arm_right",-k*.5F*(lift1+lift2),0,k*.4F*(lift1+lift2));add(p,"arm_left",-k*.5F*(lift1+lift2),0,-k*.4F*(lift1+lift2));}
            case T_AGES->{float up=ramp(t,0,16),hit=blow(t,20,4);add(p,"arm_left",k*(-.7F-1.3F*hit),0,-k*1.0F*up);add(p,"arm_right",k*(-.7F-1.3F*hit),0,k*1.0F*up);add(p,"body",-k*.1F*up,0,0);}
            case T_STOP->{float up=ramp(t,0,6);add(p,"arm_left",-k*2.9F*up,0,-k*.2F);add(p,"arm_right",-k*.6F*up,0,k*.8F*up);add(p,"head",-k*.4F*up,0,0);}
            case T_DIAL->{float up=ramp(t,0,14);add(p,"arm_right",-k*2.8F*up,0,k*.2F);add(p,"arm_left",-k*2.8F*up,0,-k*.2F);lift(p,"body",-k*2.2F*up);add(p,"head",-k*.4F*up,0,0);}
            default->{}
        }
    }
    private static void medusa(Map<String,ModelPart> p,int move,float t,float limb,float walk,float age){
        // A cauda serpenteia numa onda que a percorre; acelera quando ela se move. As cobras do cabelo dela nunca descansam.
        float speed=.12F+walk*.25F;
        for(int i=2;i<=5;i++)add(p,"tail"+i,0,MathHelper.sin(age*speed-i*.9F)*(.22F+walk*.15F),0);
        add(p,"tail",0,MathHelper.sin(age*speed)*.08F,0);
        for(int i=1;i<=7;i++)add(p,"snake"+i,MathHelper.sin(age*.15F+i*1.3F)*.25F,0,MathHelper.cos(age*.12F+i*.9F)*.2F);
        add(p,"body",.04F*MathHelper.sin(age*.06F),MathHelper.sin(age*speed)*.06F,0);
        add(p,"arm_right",.05F*MathHelper.sin(age*.07F),0,0);
        float k=move==0?0:ramp(t,0,5)*(1-ramp(t,length("medusa",move)-6,length("medusa",move)));
        switch(move){
            case M_GAZE->{float up=ramp(t,0,10)*(1-ramp(t,36,44)),flash=hump(t,26,8);
                add(p,"arm_right",-k*.4F*up,0,k*1.1F*up);add(p,"arm_left",-k*.4F*up,0,-k*1.1F*up);add(p,"head",-k*(.15F*up-.25F*flash),0,0);add(p,"body",-k*.2F*up,0,0);
                for(int i=1;i<=7;i++)add(p,"snake"+i,-k*.6F*up,0,0);}
            case M_ARROWS->{float draw=ramp(t,0,12)*(1-blow(t,14,2)),aim=ramp(t,0,6)*(1-ramp(t,26,32));
                add(p,"arm_left",-k*1.5F*aim,k*.2F*aim,0);add(p,"arm_right",-k*1.5F*aim,-k*.5F*draw,0);add(p,"body",0,k*.25F*aim,0);}
            case M_TAIL->{float wind=ramp(t,0,11)*(1-blow(t,14,3)),sweep=blow(t,14,3)*(1-ramp(t,22,30));
                add(p,"body",0,k*(.5F*wind-.9F*sweep),0);for(int i=2;i<=5;i++)add(p,"tail"+i,0,k*(-.4F*wind+.7F*sweep),0);}
            case M_VENOM->{float lean=ramp(t,0,10)*(1-ramp(t,30,40));add(p,"body",k*.4F*lean,0,0);add(p,"head",k*.3F*lean,0,0);}
            case M_SNAKES->{float down=ramp(t,0,10)*(1-ramp(t,22,30));add(p,"arm_right",k*.2F*down,0,k*.9F*down);add(p,"arm_left",k*.2F*down,0,-k*.9F*down);for(int i=1;i<=7;i++)add(p,"snake"+i,k*.5F*down,0,0);}
            default->{}
        }
    }
    private UnderworldAnimations(){}
}
