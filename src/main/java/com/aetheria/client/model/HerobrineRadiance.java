package com.aetheria.client.model;
import com.aetheria.expansion.RealmBossEntity;
import com.aetheria.util.FinalEncounterRules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.random.Random;
import org.joml.Quaternionf;

/**
 * Light pouring out of Herobrine: shafts of light from his chest and a white-hot body while he descends from the sky
 * of the End, a blinding burst when he lands, a flare on every launch into the air and on each phase change.
 */
final class HerobrineRadiance {
    private static final float HALF_SQRT_3=(float)(Math.sqrt(3)/2);
    private static long lastQuake=Long.MIN_VALUE;
    /** Render thread only: reused instead of allocated per frame. */
    private static final Random RANDOM=Random.create();private static final Quaternionf ROTATION=new Quaternionf();

    /** Strength of the light this frame: 0 is none, 1 is full, the landing burst goes beyond. */
    static float intensity(RealmBossEntity b,float delta){
        float r=0;
        if(b.attack()==10){float p=b.descentProgress();r=.35F+.75F*p*p;}
        if(b.attack()==9){float t=b.animationSeconds(delta)*20;r=Math.max(r,1.1F*ramp(t,0,10)*(1-ramp(t,24,40)));}
        float t=b.flightTicks(delta);
        switch(b.flight()){
            case RealmBossEntity.LANDING->r=Math.max(r,1.7F*(1-ramp(t,2,FinalEncounterRules.LANDING_TICKS-6)));
            case RealmBossEntity.RISE->r=Math.max(r,Math.max(1.15F*ramp(t,5,9)*(1-ramp(t,12,FinalEncounterRules.RISE_TICKS)),.16F*ramp(t,18,FinalEncounterRules.RISE_TICKS)));
            case RealmBossEntity.AIR->r=Math.max(r,.16F);
            case RealmBossEntity.FALL->r=Math.max(r,.16F*(1-ramp(t,FinalEncounterRules.FALL_TICKS-20,FinalEncounterRules.FALL_TICKS)));
            default->{}
        }
        return r;
    }

    /** Shafts of light radiating from {@code chestY} above his feet, in the entity's world-aligned render space. */
    static void render(RealmBossEntity b,float delta,MatrixStack m,VertexConsumerProvider v,float chestY){
        quake(b,delta);
        float r=intensity(b,delta);if(r<.03F)return;
        float time=b.age+delta,t=b.flightTicks(delta);
        // The landing rays race outward along with the shockwave.
        float reach=b.flight()==RealmBossEntity.LANDING?1+1.8F*ramp(t,0,26):1;
        // High in the sky he is a speck: the shafts reach much farther so the light reads from the island below.
        if(b.attack()==10)reach*=b.descentProgress()<.55F?2F:1.4F; // on the summit the light floods the whole sanctuary
        int count=Math.min(56,(int)(8+r*30));
        VertexConsumer buffer=v.getBuffer(RenderLayer.getDragonRays());
        Random random=RANDOM;random.setSeed(5813L+b.getId()); // same seed every frame: the rays hold still
        int edge=0x00FFE2A0; // fades into a transparent warm gold
        Quaternionf q=ROTATION;
        m.push();m.translate(0,chestY,0);m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(time*.7F));
        for(int i=0;i<count;i++){
            m.push();
            q.rotationXYZ(random.nextFloat()*MathHelper.TAU,random.nextFloat()*MathHelper.TAU,random.nextFloat()*MathHelper.TAU)
                .rotateXYZ(random.nextFloat()*MathHelper.TAU,random.nextFloat()*MathHelper.TAU,random.nextFloat()*MathHelper.TAU+time*.012F);
            m.multiply(q);
            float flicker=.78F+.22F*MathHelper.sin(time*.27F+i*1.9F);
            float len=(random.nextFloat()*4.5F+2.5F)*(.55F+.55F*Math.min(r,1.2F))*reach*flicker,width=(random.nextFloat()*.45F+.2F)*(.6F+.4F*Math.min(r,1.2F));
            int core=ColorHelper.Argb.fromFloats(Math.min(1,r*.7F*flicker),1F,.97F,.88F);
            var e=m.peek();
            float nx=-HALF_SQRT_3*width,px=HALF_SQRT_3*width,zz=-.5F*width;
            buffer.vertex(e,0,0,0).color(core);buffer.vertex(e,nx,len,zz).color(edge);buffer.vertex(e,px,len,zz).color(edge);
            buffer.vertex(e,0,0,0).color(core);buffer.vertex(e,px,len,zz).color(edge);buffer.vertex(e,0,len,width).color(edge);
            buffer.vertex(e,0,0,0).color(core);buffer.vertex(e,0,len,width).color(edge);buffer.vertex(e,nx,len,zz).color(edge);
            m.pop();
        }
        m.pop();
    }
    /** Alpha of the white-hot copy of his body drawn over the skin. */
    static float bodyGlow(RealmBossEntity b,float delta){return Math.min(.85F,intensity(b,delta)*.6F);}

    /** The ground shakes once when he lands, and briefly on each launch near the player. */
    private static void quake(RealmBossEntity b,float delta){
        var c=MinecraftClient.getInstance();if(c.player==null)return;
        int f=b.flight();float t=b.flightTicks(0);long start=b.getWorld().getTime()-(long)t;
        if(start==lastQuake)return;
        if(f==RealmBossEntity.LANDING&&t<3&&c.player.squaredDistanceTo(b)<64*64){lastQuake=start;com.aetheria.client.CombatEffects.quake(16);}
        else if(f==RealmBossEntity.RISE&&t>=8&&t<11&&c.player.squaredDistanceTo(b)<20*20){lastQuake=start;com.aetheria.client.CombatEffects.quake(6);}
    }
    private static float smooth(float x){x=Math.clamp(x,0,1);return x*x*(3-2*x);}
    private static float ramp(float t,float a,float b){return smooth((t-a)/(b-a));}
    private HerobrineRadiance(){}
}
