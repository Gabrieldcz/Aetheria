package com.aetheria.client.model;

import com.aetheria.entity.CrystalDeerEntity;
import com.aetheria.entity.RootStalkerEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.ModelPart;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import java.util.Map;

/**
 * Hand-written motion for the two forest creatures that are not catalog species: the Crystal Deer (a diagonal trot
 * that turns into a bounding gallop when it flees, grazing pauses, an alert head) and the Root Stalker (a six-legged
 * tripod scuttle, twitching palps, a lunge on its bite, and the rearing wind-up of its root burst).
 */
@Environment(EnvType.CLIENT)
public final class WildAnimations {
    private static final float RAD=MathHelper.RADIANS_PER_DEGREE;

    public static boolean handles(Entity e){return e instanceof CrystalDeerEntity||e instanceof RootStalkerEntity;}

    public static boolean pose(Entity e,Map<String,ModelPart> parts,float limb,float amount,float age,float yaw,float pitch){
        if(e instanceof CrystalDeerEntity deer){deer(deer,parts,limb,amount,age,yaw,pitch);return true;}
        if(e instanceof RootStalkerEntity stalker){stalker(stalker,parts,limb,amount,age,yaw,pitch);return true;}
        return false;
    }

    private static void deer(CrystalDeerEntity e,Map<String,ModelPart> p,float limb,float amount,float age,float yaw,float pitch){
        float speed=Math.min(1,amount);
        boolean gallop=speed>.7F;
        float stride=gallop?.45F:.6662F,swing=gallop?1.15F:.9F;
        // trot: diagonal pairs; gallop: front and back pairs, the hind legs a beat behind
        float[] phase=gallop?new float[]{0,.35F,MathHelper.PI,MathHelper.PI+.35F}:new float[]{0,MathHelper.PI,MathHelper.PI,0};
        String[] legs={"leg_fr","leg_fl","leg_br","leg_bl"};
        for(int i=0;i<4;i++){var leg=p.get(legs[i]);if(leg!=null)leg.pitch+=MathHelper.cos(limb*stride+phase[i])*swing*speed;}
        var body=p.get("body");
        if(body!=null){
            body.pivotY-=Math.abs(MathHelper.sin(limb*stride))*speed*(gallop?2.2F:.6F);
            if(gallop)body.pitch+=MathHelper.sin(limb*stride)*.08F;
            body.pivotY+=MathHelper.sin(age*.07F)*.15F; // breath
        }
        var head=p.get("h_head");
        if(head==null)return;
        // every dozen seconds, when standing, it lowers its head to graze and chews for a few seconds
        float cycle=(age+e.getId()*37)%260;
        float graze=speed<.05F&&cycle>190?MathHelper.clamp(Math.min(cycle-190,250-cycle)/12F,0,1):0;
        head.pitch+=graze*.95F+graze*MathHelper.sin(age*.9F)*.05F;
        head.yaw+=MathHelper.clamp(yaw,-40,40)*RAD*(1-graze);
        head.pitch+=MathHelper.clamp(pitch,-25,25)*RAD*(1-graze);
        if(gallop)head.pitch-=.25F; // head up, alert, while it flees
        else head.pitch+=MathHelper.sin(limb*stride*2)*.04F*speed; // the nod of a walking deer
        // a sudden glance now and then
        float glance=(age+e.getId()*13)%140;
        if(speed<.05F&&graze==0&&glance>120)head.yaw+=MathHelper.sin((glance-120)/20F*MathHelper.PI)*.5F;
    }

    private static final String[][] STALKER_LEGS={ // top, mid, bottom, side (+1 left), tripod group
        {"legtopr1_1","legmidr1_2","legbottomr1_1","1","0"},{"legtopr1","legmidr1_1","legbottomr1","-1","1"},
        {"legtopr2","legmidr2","legbottomr2","1","1"},{"legtopr2_1","legmidr2_1","legbottomr2_1","-1","0"},
        {"legtopr3_1","legmidr3_1","legbottomr3_1","1","0"},{"legtopr3","legmidr3","legbottomr3","-1","1"}};

    private static void stalker(RootStalkerEntity e,Map<String,ModelPart> p,float limb,float amount,float age,float yaw,float pitch){
        float speed=Math.min(1,amount*1.4F);
        boolean rooting=e.rooting();
        float bite=e.getHandSwingProgress(MathHelper.fractionalPart(age));
        float lunge=bite>0?MathHelper.sin(bite*MathHelper.PI):0;
        for(int i=0;i<STALKER_LEGS.length;i++){
            var l=STALKER_LEGS[i];float side=Float.parseFloat(l[3]);float ph=l[4].equals("0")?0:MathHelper.PI;
            var top=p.get(l[0]);var mid=p.get(l[1]);if(top==null)continue;
            float s=MathHelper.sin(limb*1.3F+ph),c=MathHelper.cos(limb*1.3F+ph);
            top.yaw+=s*speed*.42F;                                   // sweep forward and back
            top.roll+=Math.max(0,c)*speed*.38F*side;                  // lift on the forward stroke
            top.roll+=MathHelper.sin(age*.17F+i*1.7F)*.025F*side;     // restless twitch at rest
            if(rooting)top.roll+=.25F*side;                           // braced wide for the root burst
            if(mid!=null)mid.roll-=Math.max(0,c)*speed*.3F*side;
        }
        var body=p.get("body2");
        if(body!=null){
            body.pivotY+=Math.abs(MathHelper.sin(limb*2.6F))*speed*.5F+MathHelper.sin(age*.08F)*.2F;
            body.roll+=MathHelper.sin(limb*1.3F)*speed*.05F;
            if(rooting){body.pitch-=.32F+MathHelper.sin(age*1.4F)*.03F;body.pivotY-=1.5F;}
            body.pivotZ-=lunge*3.5F;
        }
        var neck=p.get("neck1");var head=p.get("headbase");
        if(neck!=null){neck.yaw+=MathHelper.clamp(yaw,-40,40)*RAD*.5F;neck.pitch-=lunge*.35F+(rooting?.25F:0);}
        if(head!=null){head.yaw+=MathHelper.clamp(yaw,-40,40)*RAD*.5F;head.pitch+=MathHelper.clamp(pitch,-20,20)*RAD-lunge*.4F;}
        // palps: idle twitch, snapping shut on the bite, spread open while it calls the roots
        float palp=MathHelper.sin(age*.35F)*.12F+(rooting?-.55F+MathHelper.sin(age*2F)*.08F:0)+lunge*.6F;
        for(String n:new String[]{"palptopl1","palptopr1"}){var a=p.get(n);if(a!=null)a.pitch+=palp*(n.endsWith("l1")?1:1.1F);}
        for(String n:new String[]{"palpmidl1","palpmidr1"}){var a=p.get(n);if(a!=null)a.pitch+=palp*.6F;}
        // tail: a slow scorpion sway that curls up and quivers during the wind-up
        var t1=p.get("tail1");var t2=p.get("tail2");
        float sway=MathHelper.sin(age*.09F)*.14F;
        if(t1!=null){t1.yaw+=sway;t1.pitch-=rooting?.6F:0;}
        if(t2!=null){t2.yaw+=MathHelper.sin(age*.09F-.7F)*.18F;t2.pitch-=rooting?.5F+MathHelper.sin(age*2.2F)*.06F:0;}
    }
    private WildAnimations(){}
}
