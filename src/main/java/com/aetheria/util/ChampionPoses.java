package com.aetheria.util;

import java.util.List;

/**
 * How the four elemental champions move, written against bone names instead of a renderer so that it can be held
 * against their geometry without a game (tools/generate_champion_models.py builds the bodies; the names are the
 * contract). Every pose is additive on the rest pose: breathing and the restlessness of each element when idle, a gait
 * (or a glide, for the two that have no legs), the creature's own melee and spell, the two signature blows of each
 * champion acted out through the warning (anticipation), the tick the blow lands (strike) and the recovery, and a
 * flinch when hurt. With motion reduced, the endless flicker and sway are turned down; the blows are kept, because
 * they are how the fight is read.
 */
public final class ChampionPoses {
    public static final String COLOSSUS="basalt_colossus",FLAME="living_flame",GUARDIAN="tide_guardian",GALE="gale_lord";
    /** The bodies, in the order of the elements: earth, fire, water, air. */
    public static final List<String> RIGS=List.of(COLOSSUS,FLAME,GUARDIAN,GALE);
    /** Actions a creature shows: its own melee and spell (wildlife.AetherCreatureEntity), and a champion's two signature blows. */
    public static final int MELEE=1,CAST=2,SIGNATURE_A=11,SIGNATURE_B=12;
    /** Ticks between the telegraph of a signature blow and the blow (worldevents.ElementalChampions draws the warning for as long). */
    public static final int WARN=28;
    /** The tick of the action on which the blow lands: the warning, or the short lane the Gale Lord's funnel is thrown down. */
    public static int blow(String id,int kind){return GALE.equals(id)&&kind==SIGNATURE_B?16:WARN;}
    /** How long the body acts a signature blow out, recovery included (the funnel is held for as long as it walks). */
    public static int ticks(String id,int kind){return GALE.equals(id)&&kind==SIGNATURE_B?60:WARN+14;}
    public static boolean signature(int action){return action==SIGNATURE_A||action==SIGNATURE_B;}

    /** What a pose is applied to. Angles in radians and offsets in model pixels are added; scales are multiplied. */
    public interface Rig {
        void turn(String bone,float pitch,float yaw,float roll);
        void move(String bone,float x,float y,float z);
        void scale(String bone,float x,float y,float z);
    }
    /** One moment of one champion. A plain holder, so the renderer can reuse a single instance for every frame. */
    public static final class Frame {
        /** Stride position and how much it is moving (0 to 1), as the renderer gives them. */
        public float limb,walk;
        /** Age in ticks (with the partial tick) and a per-creature offset, so two champions never move in step. */
        public float age,seed;
        /** Where the head looks, in degrees from the body. */
        public float yaw,pitch;
        /** The action shown (0 for none), how many ticks into it, how long it lasts and, for a melee, its wind-up. */
        public int action,duration,windup=8;public float t;
        /** 1 on the tick it is hurt, falling to 0. */
        public float hurt;
        /** Reduced motion: the idle flicker and sway are turned down. */
        public boolean calm;
        public Frame idle(float age){this.age=age;limb=0;walk=0;action=0;t=0;duration=0;hurt=0;yaw=0;pitch=0;return this;}
        public Frame acting(int action,float t,int duration){this.action=action;this.t=t;this.duration=duration;return this;}
    }

    private static final float PI=(float)Math.PI,RAD=PI/180;
    private static float sin(float v){return (float)Math.sin(v);}
    private static float cos(float v){return (float)Math.cos(v);}
    private static float clamp(float v,float lo,float hi){return v<lo?lo:Math.min(v,hi);}
    /** 0 before {@code a}, 1 from {@code b}, a straight line between. */
    public static float ramp(float t,float a,float b){return b<=a?(t>=b?1:0):clamp((t-a)/(b-a),0,1);}
    /** One bump of a sine, starting at {@code at} and {@code width} long. */
    public static float hump(float t,float at,float width){float x=(t-at)/width;return x<0||x>1?0:sin(x*PI);}
    /** 0 before {@code at}, 1 from {@code at+len}: a fast ease-out, for blows. */
    public static float snap(float t,float at,float len){float x=ramp(t,at,at+len);return 1-(1-x)*(1-x);}
    /** Eases an action in and out, so a blow never starts or ends with a jerk. */
    private static float envelope(Frame f){return f.action==0?0:ramp(f.t,0,4)*(1-ramp(f.t,f.duration-6,f.duration));}

    /**
     * How bright the body's lit parts are (the alpha of the glow layer, 0 to 255): a slow breath at rest, a swell
     * through the warning of a signature blow that peaks as it lands, then back. Held steady with motion reduced.
     */
    public static int glow(String id,int action,float t,float age,float seed,boolean calm){
        float rest=calm?226:212+22*sin(age*.11F+seed);
        if(!signature(action))return Math.round(rest);
        int blow=blow(id,action);
        float charge=ramp(t,0,blow)*(1-ramp(t,blow+2,blow+12));
        float flicker=calm?0:sin(age*1.3F+seed)*10*charge;
        return Math.round(clamp(rest+(255-rest)*charge+flicker,150,255));
    }

    public static void pose(String id,Rig rig,Frame f){
        switch(id){
            case COLOSSUS->colossus(rig,f);
            case FLAME->flame(rig,f);
            case GUARDIAN->guardian(rig,f);
            case GALE->gale(rig,f);
            default->throw new IllegalArgumentException("Not a champion body: "+id);
        }
    }
    private static void look(Rig r,Frame f,float yawLimit,float pitchLimit){
        r.turn("head",clamp(f.pitch,-pitchLimit,pitchLimit)*RAD,clamp(f.yaw,-yawLimit,yawLimit)*RAD,0);
    }

    // ---------------------------------------------------------------- Colosso de Basalto: weight above all
    private static void colossus(Rig r,Frame f){
        float still=f.calm?.4F:1,breath=sin(f.age*.05F+f.seed),gait=f.limb*.5F,w=f.walk;
        look(r,f,30,18);
        r.move("body",0,.3F*breath*still-Math.abs(sin(gait))*w*1.3F,0);
        r.turn("chest",.015F*breath*still,sin(gait)*w*.08F,sin(gait)*w*.05F);
        r.turn("arm_right",cos(gait+PI)*w*.4F,0,(.04F+.02F*breath)*still);
        r.turn("arm_left",cos(gait)*w*.4F,0,-(.04F+.02F*breath)*still);
        r.turn("leg_right",cos(gait)*w*.7F,0,0);r.turn("leg_left",cos(gait+PI)*w*.7F,0,0);
        r.turn("jaw",.03F+.02F*breath*still,0,0);
        float k=envelope(f),t=f.t;
        switch(f.action){
            case MELEE->{ // one fist drawn back over the shoulder, then brought down
                float up=ramp(t,0,f.windup),hit=snap(t,f.windup,3);
                r.turn("arm_right",k*(-2.3F*up*(1-hit)-1.0F*hit),0,k*.25F*up*(1-hit));r.turn("forearm_right",k*-.5F*up*(1-hit),0,0);
                r.turn("chest",k*(.3F*hit-.08F*up),k*(.35F*up*(1-hit)-.4F*hit),0);r.move("body",0,k*1.2F*hit,0);
            }
            case CAST->{ // both fists overhead, then into the ground
                float rel=t/Math.max(1,f.duration),up=ramp(rel,0,.55F),hit=snap(rel,.6F,.08F);
                both(r,"arm",k*(-2.6F*up*(1-hit)-.5F*hit),k*.2F*up*(1-hit));
                r.turn("chest",k*(-.18F*up*(1-hit)+.5F*hit),0,0);r.turn("jaw",k*.4F*up,0,0);r.move("body",0,k*2*hit,0);
            }
            case SIGNATURE_A->{ // the quake: up on its toes with both fists as high as they go, then everything comes down
                float up=ramp(t,0,20),hit=snap(t,WARN-1,3),tremble=f.calm?0:sin(t*1.4F)*.03F*up*(1-hit);
                both(r,"arm",k*(-2.75F*up*(1-hit)-.3F*hit)+tremble,k*.25F*up*(1-hit));both(r,"forearm",k*-.3F*up*(1-hit),0);
                r.turn("chest",k*(-.22F*up*(1-hit)+.6F*hit),0,0);r.turn("head",k*(-.35F*up*(1-hit)+.3F*hit),0,0);r.turn("jaw",k*.5F*up,0,0);
                r.move("body",0,k*(-1.5F*up*(1-hit)+3*hit),0);r.turn("leg_right",0,0,k*.12F*hit);r.turn("leg_left",0,0,-k*.12F*hit);
                r.turn("crag",k*.1F*hit,0,0);
            }
            case SIGNATURE_B->{ // the cage: an open hand reaches low toward the prey, closes, and hauls the stone up
                float reach=ramp(t,0,12),grip=ramp(t,12,24),pull=snap(t,WARN-1,3);
                r.turn("arm_left",k*(-1.3F*reach*(1-pull)-2.5F*pull),0,-k*.3F*reach);r.turn("forearm_left",k*-.4F*grip*(1-pull),0,0);
                r.turn("arm_right",k*.35F*reach,0,k*.15F*reach);
                r.turn("chest",k*(.2F*reach*(1-pull)-.25F*pull),k*(-.3F*reach*(1-pull)+.15F*pull),0);
                r.turn("head",k*(.15F*reach*(1-pull)-.3F*pull),0,0);r.move("body",0,k*(1.2F*reach*(1-pull)-1.5F*pull),0);
            }
            default->{}
        }
        if(f.hurt>0){r.turn("chest",-.14F*f.hurt,0,0);r.turn("head",-.25F*f.hurt,0,0);both(r,"arm",0,.2F*f.hurt);}
    }
    /** The same turn on a right and a left bone; {@code out} swings both away from the body. */
    private static void both(Rig r,String bone,float pitch,float out){
        boolean arm=bone.equals("arm");
        r.turn(arm?"arm_right":"forearm_right",pitch,0,out);r.turn(arm?"arm_left":"forearm_left",pitch,0,-out);
    }

    // ---------------------------------------------------------------- Chama Viva: a fire is never still
    private static final String[] TONGUES={"tongue1","tongue2","tongue3","tongue4"},LICKS={"lick1","lick2","lick3","lick4"};
    private static void flame(Rig r,Frame f){
        float a=f.age,still=f.calm?.25F:1,w=f.walk,k=envelope(f),t=f.t;
        float flare=0,lean=w*.45F,draw=0,sink=0,thrust=0;
        look(r,f,35,20);
        switch(f.action){
            case MELEE->{ // an arm of fire drawn back and lashed forward
                float up=ramp(t,0,f.windup),hit=snap(t,f.windup,3);
                r.turn("arm_right",k*(1.0F*up*(1-hit)-2.0F*hit),0,k*.5F*up*(1-hit));r.turn("forearm_right",k*-.4F*hit,0,0);
                r.turn("torso",k*.2F*hit,k*(.4F*up*(1-hit)-.45F*hit),0);
            }
            case CAST->{float rel=t/Math.max(1,f.duration),up=ramp(rel,0,.6F);both(r,"arm",k*-2.4F*up,k*.4F*up);r.turn("head",k*-.3F*up,0,0);flare=k*.4F*up;}
            case SIGNATURE_A->{ // the eruptions: it sinks into its own embers and drives its arms into the ground, then surges
                float hit=snap(t,WARN-1,3);sink=k*ramp(t,0,22)*(1-hit);flare=k*hump(t,WARN-1,12);
                both(r,"arm",-.5F*sink-k*2.8F*hit,.6F*sink);both(r,"forearm",.4F*sink,0);r.turn("head",.4F*sink-k*.5F*hit,0,0);
            }
            case SIGNATURE_B->{ // the lane of fire: it leans back and swells as it draws breath, then throws both arms down the lane
                float hit=snap(t,WARN-1,3);draw=k*ramp(t,0,22)*(1-hit);thrust=k*hit;
                both(r,"arm",.9F*draw-1.6F*thrust,.55F*draw+.1F*thrust);both(r,"forearm",-.3F*thrust,0);
                r.turn("head",-.3F*draw+.25F*thrust,0,0);lean+=.5F*thrust;
            }
            default->{}
        }
        for(int i=0;i<4;i++){
            float ph=i*1.7F+f.seed,flick=sin(a*.33F+ph)*.5F+sin(a*.71F+ph*2)*.3F;
            r.scale(TONGUES[i],1,Math.max(.4F,1+flick*.28F*still+flare*.9F),1);r.turn(TONGUES[i],sin(a*.21F+ph)*.12F*still+lean,0,sin(a*.17F+ph)*.1F*still);
            r.scale(LICKS[i],1,Math.max(.4F,1+sin(a*.4F+ph)*.3F*still+flare*1.2F),1);r.turn(LICKS[i],0,0,sin(a*.25F+ph)*.12F*still);
        }
        r.turn("body",w*.22F+.15F*thrust,0,sin(a*.07F+f.seed)*.04F*still);
        r.scale("body",1+.12F*sink,1-.28F*sink+.3F*flare,1+.12F*sink);
        r.move("torso",0,sin(a*.11F+f.seed)*.6F*still+2.5F*sink-3*flare,0);
        r.turn("torso",w*.12F-.38F*draw+.42F*thrust,0,sin(a*.09F)*.03F*still);
        r.scale("torso",1+.14F*draw,1,1+.14F*draw);
        r.turn("back_flame",.1F*sin(a*.13F)*still+w*.5F+.4F*thrust,0,0);r.scale("back_flame",1,Math.max(.4F,1+sin(a*.29F)*.15F*still+.6F*flare),1);
        r.turn("arm_right",.15F+w*.5F+sin(a*.1F)*.08F*still,0,.1F+sin(a*.08F)*.05F*still);
        r.turn("arm_left",.15F+w*.5F+sin(a*.1F+2)*.08F*still,0,-.1F-sin(a*.08F+1)*.05F*still);
        r.turn("forearm_right",sin(a*.12F)*.08F*still,0,0);r.turn("forearm_left",sin(a*.12F+1.5F)*.08F*still,0,0);
        if(f.hurt>0){r.scale("body",1-.1F*f.hurt,1-.12F*f.hurt,1-.1F*f.hurt);r.turn("torso",-.15F*f.hurt,0,sin(a*1.5F)*.08F*f.hurt);}
    }

    // ---------------------------------------------------------------- Guardião da Maré: shield forward, claw waiting
    private static void guardian(Rig r,Frame f){
        float a=f.age,still=f.calm?.4F:1,w=f.walk,gait=f.limb*.6662F,breath=sin(a*.06F+f.seed),k=envelope(f),t=f.t;
        float fan=.18F*sin(a*.09F+f.seed)*still,tailYaw=sin(a*.09F)*.22F*still+sin(gait)*w*.25F,nip=-.12F-.1F*(sin(a*.11F)*.5F+.5F)*still;
        look(r,f,30,18);
        r.move("body",0,.25F*breath*still-Math.abs(sin(gait))*w*.8F,0);r.turn("body",0,0,sin(gait)*w*.06F);
        r.turn("chest",.02F*breath*still,0,0);r.turn("crest",0,0,sin(a*.07F)*.06F*still);
        r.turn("jaw",.05F+.04F*(breath*.5F+.5F),0,0);
        r.turn("arm_left",-.35F,0,0);r.turn("forearm_left",-.25F,0,0);r.turn("arm_right",cos(gait+PI)*w*.35F,0,0);
        r.turn("leg_right",cos(gait)*w*.8F,0,0);r.turn("leg_left",cos(gait+PI)*w*.8F,0,0);
        switch(f.action){
            case MELEE->{ // the claw opens as it is drawn back and snaps shut at the end of the thrust
                float up=ramp(t,0,f.windup),hit=snap(t,f.windup,3);
                r.turn("arm_right",k*(.55F*up*(1-hit)-1.55F*hit),0,k*.45F*up*(1-hit));r.turn("forearm_right",k*-.3F*hit,0,0);
                r.turn("chest",0,k*(.35F*up*(1-hit)-.4F*hit),0);nip+=k*(-.75F*up*(1-hit)+.3F*hit);
            }
            case CAST->{float rel=t/Math.max(1,f.duration),up=ramp(rel,0,.6F);r.turn("chest",k*-.2F*up,0,0);r.turn("arm_right",k*-1.2F*up,0,0);r.turn("arm_left",k*-.9F*up,0,0);}
            case SIGNATURE_A->{ // the wave: it turns side on and hauls the claw far back with its fins spread, then sweeps the sea forward
                float draw=ramp(t,0,22),hit=snap(t,WARN-1,3),back=draw*(1-hit);
                r.turn("chest",k*(.12F*back+.3F*hit),k*(.6F*back-.5F*hit),0);
                r.turn("arm_right",k*(.7F*back-1.65F*hit),k*-.5F*hit,k*.7F*back);r.turn("arm_left",k*(-.2F*draw-1.2F*hit),0,-k*.8F*back);
                r.turn("head",k*(-.15F*back+.25F*hit),0,0);r.move("body",0,k*.8F*back,0);
                fan+=k*.7F*back;tailYaw+=k*(-.6F*back+.8F*hit);nip+=k*-.8F*back;
            }
            case SIGNATURE_B->{ // the geysers: it rears out of its hunch with a roar and lifts the water with both arms
                float rear=ramp(t,0,20),hit=snap(t,WARN-1,3),held=rear*(1-hit);
                r.turn("chest",k*-.38F*rear,0,0);r.turn("head",k*-.4F*held,0,0);r.turn("jaw",k*.5F*rear,0,0);
                r.turn("arm_right",k*(-1.0F*rear-1.5F*hit),0,k*1.1F*held);r.turn("arm_left",k*(-.8F*rear-1.5F*hit),0,-k*1.1F*held);
                r.turn("forearm_right",k*.3F*rear,0,0);r.turn("forearm_left",k*.3F*rear,0,0);
                r.move("body",0,k*(.6F*held-1.6F*hit),0);fan+=k*.5F*rear;
            }
            default->{}
        }
        r.turn("fin_right",0,fan,0);r.turn("fin_left",0,-fan,0);
        r.turn("tail",0,tailYaw,0);r.turn("tail2",0,sin(a*.09F-.7F)*.28F*still+tailYaw*.5F,0);r.turn("fluke",0,sin(a*.09F-1.4F)*.3F*still,0);
        r.turn("pincer",nip,0,0);
        if(f.hurt>0){r.move("head",0,0,2*f.hurt);r.turn("chest",.12F*f.hurt,0,0);r.turn("arm_left",-.5F*f.hurt,0,0);}
    }

    // ---------------------------------------------------------------- Senhor do Vendaval: the air around him does the moving
    private static void gale(Rig r,Frame f){
        float a=f.age,still=f.calm?.35F:1,w=f.walk,k=envelope(f),t=f.t;
        float boost=0,hoop=1,billow=0,lift=0,bodyPitch=w*.3F,bodyYaw=0;
        look(r,f,35,20);
        r.turn("arm_right",0,0,.1F+sin(a*.07F+f.seed)*.05F*still);r.turn("arm_left",0,0,-.1F-sin(a*.07F+f.seed+1)*.05F*still);
        switch(f.action){
            case MELEE->{ // a blade of wind raised across the body and swept through
                float up=ramp(t,0,f.windup),hit=snap(t,f.windup,3);
                r.turn("arm_right",k*(-2.0F*up*(1-hit)-.5F*hit),k*(.5F*up*(1-hit)-.9F*hit),0);r.turn("forearm_right",k*.3F*hit,0,0);
                bodyYaw=k*(.4F*up*(1-hit)-.5F*hit);
            }
            case CAST->{float rel=t/Math.max(1,f.duration),up=ramp(rel,0,.6F);both(r,"arm",k*-.6F*up,k*1.0F*up);boost=t*.25F;hoop+=k*.15F*up;}
            case SIGNATURE_A->{ // the vacuum: arms flung wide then closed as he draws everything in, the hoops tightening; then the burst
                float open=ramp(t,0,5),gather=ramp(t,0,24),hit=snap(t,WARN-1,3),burst=hump(t,WARN-1,12);
                both(r,"arm",k*(-.5F*gather*(1-hit)-.9F*hit),k*(1.3F*open*(1-.7F*gather)*(1-hit)+1.45F*hit));
                r.turn("head",k*(-.3F*gather*(1-hit)+.2F*hit),0,0);
                bodyPitch+=k*(-.25F*gather*(1-hit)+.2F*hit);lift=k*(1.5F*gather*(1-hit)-3*burst);
                hoop+=k*(-.32F*gather*(1-hit)+.5F*burst);billow=k*(.5F*gather+.7F*burst);boost=t*.5F;
            }
            case SIGNATURE_B->{ // the tornado: one hand stirs the air overhead, throws the funnel down the lane and holds it there
                float wind=ramp(t,0,14),cast=snap(t,15,3),stir=wind*(1-cast);
                r.turn("arm_right",k*(-2.7F*stir-1.45F*cast),k*sin(t*.7F)*.35F*stir,k*cos(t*.7F)*.3F*stir);
                r.turn("forearm_right",k*-.3F*stir,0,0);r.turn("blade_right",k*-.5F*cast,0,0);
                r.turn("arm_left",k*-.6F*cast,0,-k*.4F*wind);
                bodyYaw=k*(.35F*stir-.3F*cast);bodyPitch+=k*.2F*cast;boost=t*.35F;billow=k*.3F*cast;
            }
            default->{}
        }
        r.move("body",0,sin(a*.08F+f.seed)*1.2F*still+lift,0);r.turn("body",bodyPitch,bodyYaw,sin(a*.05F)*.03F*still);
        float tilt=f.hurt*.25F;
        r.turn("ring1",sin(a*.05F)*.08F*still+tilt,a*.12F*still+boost,0);r.turn("ring2",-tilt,-(a*.17F*still+boost*1.3F),sin(a*.06F)*.08F*still);
        r.turn("ring3",sin(a*.07F)*.1F*still,a*.23F*still+boost*1.6F,tilt);
        r.scale("ring1",hoop,1,hoop);r.scale("ring2",hoop,1,hoop);r.scale("ring3",hoop,1,hoop);
        r.turn("funnel",-w*.3F,a*.15F*still+boost,sin(a*.1F)*.06F*still);
        r.turn("funnel2",-w*.25F,0,sin(a*.1F-.6F)*.1F*still);r.turn("funnel3",-w*.3F,0,sin(a*.1F-1.2F)*.14F*still);r.turn("funnel4",0,0,sin(a*.1F-1.8F)*.18F*still);
        r.turn("mantle",sin(a*.09F)*.07F*still+w*.55F+billow,0,0);
        r.turn("ribbon_right",w*.4F+sin(a*.13F)*.1F*still+billow*.6F,0,sin(a*.11F)*.12F*still);
        r.turn("ribbon_left",w*.4F+sin(a*.13F+1.3F)*.1F*still+billow*.6F,0,-sin(a*.11F+.8F)*.12F*still);
        r.turn("plume",sin(a*.15F)*.1F*still+w*.4F+billow*.4F,0,0);
        r.turn("forearm_right",-.15F,0,0);r.turn("forearm_left",-.15F,0,0);
        if(f.hurt>0){r.turn("body",-.2F*f.hurt,0,0);r.scale("ring1",1+.1F*f.hurt,1,1+.1F*f.hurt);}
    }
    private ChampionPoses(){}
}
