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
 * Luz jorrando do Herobrine: raios de luz saindo do peito e um corpo incandescente enquanto ele desce do céu
 * do End, um clarão ofuscante quando pousa, um lampejo a cada lançamento ao ar e a cada troca de fase.
 */
final class HerobrineRadiance {
    private static final float HALF_SQRT_3=(float)(Math.sqrt(3)/2);
    private static long lastQuake=Long.MIN_VALUE;
    /** Só na thread de renderização: reutilizado em vez de alocado a cada frame. */
    private static final Random RANDOM=Random.create();private static final Quaternionf ROTATION=new Quaternionf();

    /** Intensidade da luz neste frame: 0 é nenhuma, 1 é total, o clarão do pouso passa disso. */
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

    /** Raios de luz irradiando de {@code chestY} acima dos pés, no espaço de renderização da entidade alinhado ao mundo. */
    static void render(RealmBossEntity b,float delta,MatrixStack m,VertexConsumerProvider v,float chestY){
        quake(b,delta);
        float r=intensity(b,delta);if(r<.03F)return;
        float time=b.age+delta,t=b.flightTicks(delta);
        // Os raios do pouso disparam para fora junto com a onda de choque.
        float reach=b.flight()==RealmBossEntity.LANDING?1+1.8F*ramp(t,0,26):1;
        // Lá no alto do céu ele é um pontinho: os raios vão muito mais longe para a luz ser vista da ilha lá embaixo.
        if(b.attack()==10)reach*=b.descentProgress()<.55F?2F:1.4F; // no topo a luz inunda o santuário inteiro
        int count=Math.min(56,(int)(8+r*30));
        VertexConsumer buffer=v.getBuffer(RenderLayer.getDragonRays());
        Random random=RANDOM;random.setSeed(5813L+b.getId()); // mesma semente em todo frame: os raios ficam parados
        int edge=0x00FFE2A0; // desvanece num dourado quente transparente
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
    /** Alfa da cópia incandescente do corpo dele desenhada por cima da skin. */
    static float bodyGlow(RealmBossEntity b,float delta){return Math.min(.85F,intensity(b,delta)*.6F);}

    /** O chão treme uma vez quando ele pousa, e brevemente a cada lançamento perto do jogador. */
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
