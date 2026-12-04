package com.aetheria.client.model;
import com.aetheria.expansion.RealmBossEntity;
import com.aetheria.util.FinalEncounterRules;
import net.minecraft.client.model.ModelPart;
import net.minecraft.util.math.MathHelper;
import java.util.Map;

/**
 * Original choreography for the classic Herobrine rig, synchronized with the server timeline of each final pattern:
 * hover, anticipation, strike with overshoot and follow-through. The whole body bends about the waist through the root.
 * Arm yaw follows the committed beam lanes and combo arcs (server rotateY(a) maps to arm yaw -a).
 * On top of the patterns sit his aerial cycle (the spinning launch, the levitation that banks with the drift, the slow
 * contemptuous descent, the kneeling landing of the entrance) and the taunts he performs while the players may hit him.
 */
final class HerobrineAnimations {
    private static final class Pose {float hover,lean,twist,bank,hp,hr,hy,rP,rY,rR,lP,lY,lR,rl,ll,rlR,llR;}
    static void pose(ModelPart root,Map<String,ModelPart> parts,RealmBossEntity boss,float limb,float amount,float age,float yaw,float pitch,float delta){
        ModelPart head=parts.get("head"),hat=parts.get("hat"),body=parts.get("body"),ra=parts.get("right_arm"),la=parts.get("left_arm"),rlp=parts.get("right_leg"),llp=parts.get("left_leg");
        if(head==null||body==null||ra==null||la==null||rlp==null||llp==null)return;
        int attack=boss.attack(),phase=FinalEncounterRules.phase(boss.getHealth(),boss.getMaxHealth()),flight=boss.flight();
        boolean air=flight==RealmBossEntity.RISE||flight==RealmBossEntity.AIR||flight==RealmBossEntity.FALL;
        float t=boss.animationSeconds(delta)*20,w=FinalEncounterRules.warning(phase),ft=boss.flightTicks(delta);
        float walk=air?0:Math.min(amount*1.4F,1),still=1-walk,breath=MathHelper.sin(age*.075F);
        var idle=air?airIdle(boss,age,pitch,delta):groundIdle(boss,limb,walk,still,breath,age,pitch);
        var p=copy(idle);
        int gap=Math.min(3,phase)>=3?14:18,hits=Math.min(3,phase)+1;
        float end=attack==9?40:attack==5?w+hits*gap:attack==2?w+44:attack==1||attack==3||attack>=7?w+42:w+20;
        float a=ramp(t,0,w);
        switch(attack){
            case 1->{ // Chamado: arms overhead, slam, re-raise, second slam on the rebound impact
                float armP=t<w?-2.9F*a:t<w+22?MathHelper.lerp(ramp(t,w+8,w+20),MathHelper.lerp(snap(t,w,5),-2.9F,-.7F),-2.5F):MathHelper.lerp(snap(t,w+22,5),-2.5F,-.7F);
                p.rP=p.lP=armP;p.rR=.28F+.12F*a;p.lR=-p.rR;
                float slam=hump(t,w,12)+hump(t,w+22,12);
                p.lean=-.3F*a*(1-ramp(t,w,w+3))+.42F*slam;p.hp=-.6F*a*(1-ramp(t,w,w+4))+.3F*slam;p.hover=2+5*a*(1-ramp(t,w,w+3))-3*slam;
                p.rl=-.25F*slam;p.ll=.2F*slam;p.twist=.12F*MathHelper.sin(t*.3F)*a*(1-slam);
            }
            case 2->{ // Raio: right arm aims each of the three committed lanes, recoil on every pulse
                float aim=.85F-.85F*ramp(t,w+4,w+12)-.85F*ramp(t,w+18,w+26);
                float recoil=hump(t,w,7)+hump(t,w+14,7)+hump(t,w+28,7);
                p.rP=-1.57F*a+.35F*recoil;p.rY=aim*a;p.rR=0;
                p.lP=.55F*a;p.lR=-.45F*a;p.lY=.2F*a;
                p.twist=aim*.4F*a-.3F*a;p.bank=-aim*.18F*a;p.lean=.08F*a-.16F*recoil;p.hp=-.1F*a;p.hover=2+a+1.2F*recoil;
            }
            case 3->{ // Onda: crouch with crossed arms, then fling wide; smaller fling on the magic return
                float fling=Math.max(snap(t,w,4)*(1-ramp(t,w+10,w+20)),.7F*snap(t,w+22,4)*(1-ramp(t,w+30,w+40)));
                p.rP=p.lP=MathHelper.lerp(fling,-1.25F*a,-.3F);
                p.rR=MathHelper.lerp(fling,-.85F*a,1.6F);p.lR=-p.rR;
                p.lean=MathHelper.lerp(fling,.5F*a,-.32F);p.hp=MathHelper.lerp(fling,.4F*a,-.45F);
                p.hover=MathHelper.lerp(fling,-2.5F*a,5);p.rl=p.ll=-.25F*a*(1-fling);p.rlR=.2F*fling;p.llR=-.2F*fling;
            }
            case 4->{ // Perseguidoras: arms open to the sides, palms turning, then thrown forward
                float thr=snap(t,w,4);
                float swirl=MathHelper.sin(t*.55F)*.45F*a*(1-thr);
                p.rP=MathHelper.lerp(thr,-.2F*a,-1.5F);p.lP=p.rP;
                p.rR=MathHelper.lerp(thr,1.3F*a,.25F);p.lR=-p.rR;p.rY=swirl;p.lY=-swirl;
                p.hover=2+3*a;p.lean=-.12F*a+.3F*hump(t,w,10);p.twist=.25F*MathHelper.sin(t*.18F)*a*(1-thr);
            }
            case 5->{ // Golpes: alternating sweeping arms through the committed arcs, the body twisting with them
                int idx=t<w?-1:Math.min(hits-1,(int)Math.floor((t-w)/gap));
                float local=idx<0?0:t-(w+idx*gap),st=snap(local,0,3);
                float[] armP={-.4F,-.4F},armY={0,0}; // 0 = right arm, 1 = left arm
                if(idx<0){armP[0]=-2.5F*a;armY[0]=-1.55F*.55F*a;}
                else {
                    int s=idx%2;float aim=idx*.9F-.65F,back=ramp(local,gap*.5F,gap);
                    armP[s]=MathHelper.lerp(back,MathHelper.lerp(st,-2.5F,-1.3F),-.4F);armY[s]=MathHelper.lerp(back,MathHelper.lerp(st,aim-.9F,aim+.5F)*.55F,0);
                    if(idx+1<hits){float cock=ramp(local,gap*.35F,gap);armP[1-s]=MathHelper.lerp(cock,-.4F,-2.5F);armY[1-s]=((idx+1)*.9F-.65F-.9F)*.55F*cock;}
                }
                p.rP=armP[0];p.rY=armY[0];p.rR=.2F;p.lP=armP[1];p.lY=armY[1];p.lR=-.2F;
                p.twist=idx<0?-1.55F*.45F*a:MathHelper.lerp(st,idx*.9F-1.55F,idx*.9F-.15F)*.5F;
                p.bank=idx<0?0:(idx%2==0?.15F:-.15F)*(1-ramp(local,gap*.5F,gap));
                p.lean=.26F*(idx<0?a:1);p.hover=1;p.rl=-.3F;p.ll=.25F;
            }
            case 6->{ // Invocação: palms up, head bowed, slow rise; arms lifted wide on release
                float rel=snap(t,w,6);
                p.rP=p.lP=MathHelper.lerp(rel,-1.15F*a,-2.4F);
                p.rR=MathHelper.lerp(rel,.35F*a,.8F);p.lR=-p.rR;
                p.hp=MathHelper.lerp(rel,.45F*a,-.5F);p.hover=2+6*a+2*rel;p.lean=.04F*MathHelper.sin(t*.2F)*a-.12F*rel;
                p.twist=.35F*MathHelper.sin(t*.12F)*a*(1-rel);
            }
            case 7->{ // Cruz: T-pose, snap into an X on release, open and snap again on the rebound
                float x1=snap(t,w,4)*(1-ramp(t,w+8,w+16)),x2=snap(t,w+20,4)*(1-ramp(t,w+28,w+38));
                float x=Math.max(x1,x2);
                p.rR=MathHelper.lerp(x,1.57F*a,.35F);p.lR=-p.rR;
                p.rP=p.lP=MathHelper.lerp(x,0,-1.6F);p.rY=MathHelper.lerp(x,0,-.45F);p.lY=-p.rY;
                p.hp=MathHelper.lerp(x,-.3F*a,.2F);p.lean=.34F*x;p.hover=2+5*a-2*x;
                p.rlR=.12F*a*(1-x);p.llR=-p.rlR;
            }
            case 8->{ // Último Silêncio: finger raised to the sky, a fist slam on every warned impact
                float slam=0,raise=a;
                for(int k=0;k<FinalEncounterRules.silenceHits(phase);k++){float at=w+k*FinalEncounterRules.silenceGap(phase);slam=Math.max(slam,hump(t,at,FinalEncounterRules.silenceGap(phase)));}
                if(t>=w)raise=1-slam;
                p.rP=MathHelper.lerp(raise,-.35F,-3.05F);p.rR=.12F;
                p.lP=.15F;p.lR=-.05F;p.hr=.3F*a*(1-slam);p.hp=-.25F*raise+.35F*slam;
                p.lean=.4F*slam;p.hover=2+6*a*raise-3*slam;p.rl=-.2F*slam;
            }
            case 9->{ // Phase transition: lifts off, arms spread into a V, one slow turn, then settles
                float lift=ramp(t,0,14)*(1-ramp(t,30,40));
                p.hover=2+14*lift;p.lean=-.3F*lift;p.hp=-.6F*lift;
                p.rR=1.9F*lift;p.lR=-p.rR;p.rP=p.lP=-.35F*lift;
                p.twist=smooth(t/40F)*MathHelper.TAU;p.rl=.2F*lift;p.ll=-.1F*lift;
            }
            case 10->{ // Descent from the sky of the End: arms open like wings, legs together, head bowed toward the island
                float prog=boss.descentProgress(),land=ramp(prog,.9F,1),flow=MathHelper.sin(age*.06F);
                if(boss.pillarEntrance()){p=pillarEntrance(prog*RealmBossEntity.DESCENT,age,flow);break;}
                p.rR=MathHelper.lerp(land,1.35F+.08F*flow,.5F);p.lR=-p.rR;p.rP=p.lP=MathHelper.lerp(land,.15F,-.6F);
                p.rY=.2F*flow;p.lY=-p.rY;
                p.hp=MathHelper.lerp(land,.55F,-.15F);p.lean=-.12F*(1-land);p.hover=0;
                p.rl=.12F;p.ll=-.12F;p.twist=.06F*MathHelper.sin(age*.03F);
            }
            default->{}
        }
        // Cast from the air, the whole body is thrown into the release: a lunge, a lift, then it floats back.
        if(air&&attack>=1&&attack<=8){float j=hump(t,w,12);p.lean+=.28F*j;p.hover+=2.5F*j;p.rl-=.35F*j;p.ll+=.3F*j;}
        float k=attack==0?0:ramp(t,0,Math.min(8,w))*(1-ramp(t,end-10,end));
        if(attack==9||attack==10)k=1;
        var f=mix(idle,p,k);
        switch(flight){
            case RealmBossEntity.RISE->f=mix(f,rise(ft,pitch),1-ramp(ft,FinalEncounterRules.RISE_TICKS-8,FinalEncounterRules.RISE_TICKS));
            case RealmBossEntity.FALL->f=mix(f,fall(ft,age,pitch),ramp(ft,0,10)*(1-ramp(ft,FinalEncounterRules.FALL_TICKS-10,FinalEncounterRules.FALL_TICKS)));
            case RealmBossEntity.LANDING->f=mix(f,landing(ft,age),1-ramp(ft,FinalEncounterRules.LANDING_TICKS-10,FinalEncounterRules.LANDING_TICKS));
            default->{}
        }
        int taunt=boss.taunt();
        if(taunt!=0&&attack==0&&flight==RealmBossEntity.GROUND){
            float tt=boss.tauntTicks(delta),len=taunt==RealmBossEntity.TAUNT_BACK?FinalEncounterRules.TAUNT_TICKS+24:FinalEncounterRules.TAUNT_TICKS;
            f=mix(f,taunt(taunt,tt,len,age,pitch,f),ramp(tt,0,7)*(1-ramp(tt,len-9,len)));
        }
        // Bend the whole rig about the waist (12 px): the root carries hover, lean, twist and bank; legs counter the lean.
        root.pivotY=12-f.hover;root.pitch=f.lean;root.yaw=f.twist;root.roll=f.bank;
        for(var part:parts.values())if(part!=root)part.pivotY-=12;
        head.yaw=yaw*MathHelper.RADIANS_PER_DEGREE*(1-Math.min(1,Math.abs(f.twist)/1.5F))+f.hy;head.pitch=f.hp;head.roll=f.hr;
        if(hat!=null){hat.yaw=head.yaw;hat.pitch=head.pitch;hat.roll=head.roll;}
        body.pitch=0;body.xScale=body.zScale=1+.015F*breath;
        ra.pitch=f.rP;ra.yaw=f.rY;ra.roll=f.rR;la.pitch=f.lP;la.yaw=f.lY;la.roll=f.lR;
        rlp.pitch=f.rl-f.lean;llp.pitch=f.ll-f.lean;rlp.roll=.03F*still+f.rlR;llp.roll=-.03F*still+f.llR;
    }

    /** The pillar entrance, by entrance tick: wings open on the way down, the summit landing, arms raised to the light,
     *  a crouch at the edge, and the leap (arms sweep up, then open wide and legs reach for the ground). */
    private static Pose pillarEntrance(float t,float age,float flow){
        float d=RealmBossEntity.DESCENT,arrive=RealmBossEntity.PERCH_ARRIVE*d,crouch=RealmBossEntity.PERCH_CROUCH*d,leap=RealmBossEntity.PERCH_LEAP*d;
        var p=new Pose();
        p.rR=1.35F+.08F*flow;p.lR=-p.rR;p.rP=p.lP=.15F;p.rY=.2F*flow;p.lY=-p.rY;
        p.hp=.55F;p.lean=-.12F;p.rl=.12F;p.ll=-.12F;p.twist=.06F*MathHelper.sin(age*.03F);
        if(t<arrive){float reach=ramp(t,arrive-14,arrive);p.rl=MathHelper.lerp(reach,.12F,-.25F);p.ll=MathHelper.lerp(reach,-.12F,.1F);p.hp=MathHelper.lerp(reach,.55F,.2F);return p;}
        var raised=new Pose();
        raised.rP=raised.lP=-2.75F+.08F*flow;raised.rR=.42F+.05F*flow;raised.lR=-raised.rR;raised.hp=-.42F;raised.lean=-.16F;
        raised.hover=.4F+.3F*MathHelper.sin(age*.08F);raised.rl=.04F;raised.ll=-.04F;raised.rlR=.06F;raised.llR=-.06F;
        float on=t-arrive;
        p=mix(landing(on,age),raised,ramp(on,24,FinalEncounterRules.LANDING_TICKS+6));
        if(t>=crouch){
            var low=new Pose();float shiver=.03F*MathHelper.sin(age*1.7F);
            low.lean=.42F;low.hp=-.35F;low.hover=-2.2F;low.rP=low.lP=.95F+shiver;low.rR=.18F;low.lR=-.18F;low.rl=-.55F;low.ll=-.35F;
            p=mix(p,low,ramp(t-crouch,0,10));
        }
        if(t>=leap){
            float k=(t-leap)/(d-leap);
            var up=new Pose();up.rP=up.lP=-2.5F;up.rR=.3F;up.lR=-.3F;up.lean=-.3F;up.hp=-.2F;up.rl=.55F;up.ll=.35F;up.hover=1;
            var down=new Pose();down.rR=1.35F;down.lR=-1.35F;down.rP=down.lP=-.5F;down.lean=.15F;down.hp=.35F;down.rl=-.45F;down.ll=-.2F;
            p=mix(p,mix(up,down,ramp(k,.35F,.8F)),ramp(t-leap,0,4));
        }
        return p;
    }
    /** On the ground: floats a little above it when still, arms slightly away from the body, slow breathing. */
    private static Pose groundIdle(RealmBossEntity boss,float limb,float walk,float still,float breath,float age,float pitch){
        var idle=new Pose();
        idle.hover=still*(2.4F+1.1F*breath);
        idle.hp=pitch*MathHelper.RADIANS_PER_DEGREE;
        float cycle=(age+boss.getId()*37)%150;
        if(cycle<8)idle.hr=MathHelper.sin(cycle/8*MathHelper.PI)*.42F; // the unsettling head tilt
        idle.rP=MathHelper.cos(limb*.6662F+MathHelper.PI)*walk*.4F+MathHelper.sin(age*.05F)*.04F;
        idle.lP=MathHelper.cos(limb*.6662F)*walk*.4F-MathHelper.sin(age*.05F)*.04F;
        idle.rR=.07F+.03F*breath;idle.lR=-idle.rR;
        idle.rl=MathHelper.cos(limb*.6662F)*1.2F*walk+still*(.1F+MathHelper.sin(age*.07F)*.05F);
        idle.ll=MathHelper.cos(limb*.6662F+MathHelper.PI)*1.2F*walk+still*(-.05F+MathHelper.sin(age*.07F+1)*.05F);
        // He walks like he owns the place: chin up, a slow sway of the shoulders.
        idle.hp-=.12F*walk;idle.lean=-.06F*walk;idle.twist=MathHelper.sin(limb*.6662F)*.1F*walk;
        return idle;
    }
    /** Levitating: legs hanging loose, one ahead of the other, arms open and low, banking into the drift. */
    private static Pose airIdle(RealmBossEntity boss,float age,float pitch,float delta){
        var a=new Pose();float bob=MathHelper.sin(age*.08F),sway=MathHelper.sin(age*.06F);
        a.hover=1.4F*bob;
        a.hp=pitch*MathHelper.RADIANS_PER_DEGREE+.08F;a.hr=.05F*MathHelper.sin(age*.04F);
        a.rR=.5F+.09F*sway;a.lR=-.5F-.09F*MathHelper.sin(age*.06F+.8F);
        a.rP=-.12F+.06F*bob;a.lP=-.12F+.06F*MathHelper.sin(age*.08F+1);
        a.rY=.2F;a.lY=-.2F;
        a.rl=.22F+.07F*MathHelper.sin(age*.07F);a.ll=-.08F+.07F*MathHelper.sin(age*.07F+1.3F);a.rlR=.04F;a.llR=-.07F;
        // Banks with the drift (interpolated motion in his own frame): leans into the way he glides.
        double dx=boss.getX()-boss.prevX,dz=boss.getZ()-boss.prevZ;float by=MathHelper.lerp(delta,boss.prevBodyYaw,boss.bodyYaw)*MathHelper.RADIANS_PER_DEGREE;
        float forward=(float)(-dx*MathHelper.sin(by)+dz*MathHelper.cos(by)),side=(float)(dx*MathHelper.cos(by)+dz*MathHelper.sin(by));
        a.lean=MathHelper.clamp(forward*1.8F,-.3F,.3F);a.bank=MathHelper.clamp(side*2.4F,-.38F,.38F);
        a.rR+=Math.max(0,-a.bank)*.6F;a.lR-=Math.max(0,a.bank)*.6F; // the outer arm opens in the turn
        return a;
    }
    /** The launch: a deep crouch gathering power, then an explosive spin upward with arms thrown into a V. */
    private static Pose rise(float t,float pitch){
        var p=new Pose();
        float c=ramp(t,0,6),l=snap(t,8,6),spin=smooth((t-8)/20F);
        float crouch=c*(1-l);
        p.hover=-4.5F*crouch+3*l;p.lean=.5F*crouch-.38F*l;p.hp=.55F*crouch-.8F*l;
        p.rP=p.lP=MathHelper.lerp(l,.75F*c,-2.75F);p.rR=MathHelper.lerp(l,.35F*c,.5F);p.lR=-p.rR;
        p.rl=p.ll=MathHelper.lerp(l,-.45F*c,.15F);p.rlR=.05F*l;p.llR=-.05F*l;
        // One full turn, wrapped to (-PI, PI] so the blend back to the levitation never unwinds it.
        p.twist=spin*MathHelper.TAU-(spin>.5F?MathHelper.TAU:0);p.hr=.15F*MathHelper.sin(spin*MathHelper.PI);
        return p;
    }
    /** The slow way down: arms open and low, palms out, chin up, looking down his nose at them. */
    private static Pose fall(float t,float age,float pitch){
        var p=new Pose();float touch=hump(t,FinalEncounterRules.FALL_TICKS-8,12);
        p.rR=MathHelper.lerp(ramp(t,56,70),.95F,.35F)+.05F*MathHelper.sin(age*.07F);p.lR=-p.rR;
        p.rP=p.lP=-.25F;p.rY=-.5F;p.lY=.5F;
        p.hp=pitch*MathHelper.RADIANS_PER_DEGREE+.2F;p.hr=.18F*MathHelper.sin(t*.04F);
        p.lean=-.1F+.25F*touch;p.hover=-2.5F*touch;p.twist=.15F*MathHelper.sin(t*.05F);
        p.rl=p.ll=.1F;p.rl-=.3F*touch;
        return p;
    }
    /** The entrance lands like a verdict: one knee and a fist on the stone, a slow rise, arms flung wide. */
    private static Pose landing(float t,float age){
        var p=new Pose();
        float kneel=1-ramp(t,8,28),behold=ramp(t,18,30)*(1-ramp(t,40,48)),impact=hump(t,0,8);
        p.hover=-7*kneel-1.5F*impact;p.lean=.55F*kneel-.2F*behold;p.hp=.6F*kneel-.4F*behold;
        p.rl=-.65F*kneel;p.ll=1.65F*kneel;p.rlR=.1F*kneel; // right foot planted ahead, left knee on the ground
        p.rP=-.35F*kneel-.5F*behold;p.rR=.15F*kneel+1.25F*behold;
        p.lP=.6F*kneel-.5F*behold;p.lR=-.7F*kneel-1.25F*behold;
        p.hr=.08F*MathHelper.sin(age*.1F)*behold;
        return p;
    }
    /** Taunts: each one a short scene of contempt, while he lets the players strike. */
    private static Pose taunt(int kind,float t,float len,float age,float pitch,Pose base){
        var p=copy(base);p.hover=Math.min(base.hover,1.5F);p.rl=p.ll=0;p.lean=0;p.twist=0;p.bank=0;
        float look=pitch*MathHelper.RADIANS_PER_DEGREE;
        switch(kind){
            case RealmBossEntity.TAUNT_CROSS->{ // arms crossed, chin up, weight on one leg
                p.rP=p.lP=-1.05F;p.rY=-.85F;p.lY=.85F;p.rR=-.05F;p.lR=.05F;
                p.hp=look-.22F;p.hr=.12F;p.hy=.12F*MathHelper.sin(t*.05F);p.lean=-.1F;p.rlR=.12F;p.llR=-.1F;p.rl=-.08F;
            }
            case RealmBossEntity.TAUNT_BECKON->{ // "come here": the right hand curls toward him, the left rests on the hip
                float curl=t>8&&t<len-10?.3F*Math.max(0,MathHelper.sin(t*.55F)):0;
                p.rP=-1.45F+curl;p.rY=-.1F;p.rR=.05F;p.lP=.2F;p.lR=-.5F;p.lY=.4F;
                p.hp=look-.1F;p.hr=-.22F;p.lean=-.06F;p.rlR=.08F;p.llR=-.08F;
            }
            case RealmBossEntity.TAUNT_LAUGH->{ // head thrown back laughing, then doubled over
                float doubled=ramp(t,28,38),shake=MathHelper.sin(t*2.2F);
                p.hp=MathHelper.lerp(doubled,-.65F+.08F*shake,.4F+.05F*shake);p.hover+=.6F*Math.abs(MathHelper.sin(t*1.1F));
                p.lP=-.8F;p.lY=.55F;p.lR=.1F;p.rR=.3F+.08F*shake;p.rP=MathHelper.lerp(doubled,.1F,-.4F);
                p.lean=MathHelper.lerp(doubled,-.22F,.3F);
            }
            case RealmBossEntity.TAUNT_SHRUG->{ // palms up, shoulders raised, a slow shake of the head
                p.rP=p.lP=-.55F;p.rR=.6F;p.lR=-.6F;p.rY=.5F;p.lY=-.5F;p.hover+=.8F*hump(t,4,30);
                p.hp=look-.05F;p.hr=.32F;p.hy=.25F*MathHelper.sin(t*.35F);p.lean=-.05F;
            }
            case RealmBossEntity.TAUNT_BACK->{ // turns his back on them, hands clasped behind, a glance over the shoulder
                p.twist=MathHelper.PI*.82F*ramp(t,0,14)*(1-ramp(t,len-14,len));
                p.hy=-1.05F*ramp(t,18,28)*(1-ramp(t,len-20,len-12));
                p.rP=p.lP=.45F;p.rR=-.12F;p.lR=.12F;p.hp=-.15F;p.lean=-.05F;p.rlR=.06F;p.llR=-.06F;
            }
            case RealmBossEntity.TAUNT_BRUSH->{ // dusts off the shoulder where they hit him, then raises the chin
                float brush=t>6&&t<34?.3F*MathHelper.sin(t*1.4F):0,after=ramp(t,32,40);
                p.lP=MathHelper.lerp(after,-2.2F,-.1F);p.lY=MathHelper.lerp(after,-.8F,0);p.lR=MathHelper.lerp(after,.2F+brush,-.07F);
                p.hy=MathHelper.lerp(after,-.55F,0);p.hp=MathHelper.lerp(after,.3F,look-.25F);p.hr=.1F*after;
            }
            default->{}
        }
        return p;
    }
    private static float smooth(float x){x=Math.clamp(x,0,1);return x*x*(3-2*x);}
    private static float ramp(float t,float a,float b){return b<=a?(t>=b?1:0):smooth((t-a)/(b-a));}
    /** Fast ease-out with a little overshoot, starting at tick `at`. */
    private static float snap(float t,float at,float len){float x=Math.clamp((t-at)/len,0,1)-1;return 1+2.7F*x*x*x+1.7F*x*x;}
    /** Quick rise and slower decay after tick `at`, 0 outside [at, at+len]. */
    private static float hump(float t,float at,float len){float x=(t-at)/len;return x<0||x>1?0:Math.min(1,x*6)*(1-x)*(1-x);}
    private static Pose copy(Pose s){return mix(s,s,0);}
    private static Pose mix(Pose a,Pose b,float k){
        var o=new Pose();
        o.hover=MathHelper.lerp(k,a.hover,b.hover);o.lean=MathHelper.lerp(k,a.lean,b.lean);o.twist=MathHelper.lerp(k,a.twist,b.twist);o.bank=MathHelper.lerp(k,a.bank,b.bank);
        o.hp=MathHelper.lerp(k,a.hp,b.hp);o.hr=MathHelper.lerp(k,a.hr,b.hr);o.hy=MathHelper.lerp(k,a.hy,b.hy);
        o.rP=MathHelper.lerp(k,a.rP,b.rP);o.rY=MathHelper.lerp(k,a.rY,b.rY);o.rR=MathHelper.lerp(k,a.rR,b.rR);
        o.lP=MathHelper.lerp(k,a.lP,b.lP);o.lY=MathHelper.lerp(k,a.lY,b.lY);o.lR=MathHelper.lerp(k,a.lR,b.lR);
        o.rl=MathHelper.lerp(k,a.rl,b.rl);o.ll=MathHelper.lerp(k,a.ll,b.ll);o.rlR=MathHelper.lerp(k,a.rlR,b.rlR);o.llR=MathHelper.lerp(k,a.llR,b.llR);
        return o;
    }
    private HerobrineAnimations(){}
}
