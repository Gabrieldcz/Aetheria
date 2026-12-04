package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
import com.aetheria.network.CombatEffectPayload;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import java.util.*;

/**
 * Lasers dos chefes, desenhados a cada frame (não a cada tick) como luz aditiva: um aviso fino e tremeluzente que engrossa enquanto
 * a faixa está comprometida, depois um feixe com núcleo incandescente, um brilho colorido e uma névoa larga, pulsos de energia correndo
 * por ele, clarões nas duas pontas e faíscas onde ele acerta.
 */
public final class LaserBeams {
    private static final class Beam {Vec3d from,to;final int color;final long start;long warnEnd,end;
        Beam(Vec3d from,Vec3d to,int color,long start,long warnEnd,long end){this.from=from;this.to=to;this.color=color;this.start=start;this.warnEnd=warnEnd;this.end=end;}}
    private static final List<Beam> ACTIVE=new ArrayList<>();
    /** Por paleta (arcana, fogo, maré, seiva, vazio, gelo, tempestade, osso): cor do brilho e cor do núcleo, compartilhadas com SpellFx. */
    private static final int[][] COLORS=SpellFx.COLORS;
    private static final ParticleEffect[] SPARKS={ParticleTypes.END_ROD,ParticleTypes.FLAME,ParticleTypes.GLOW,ParticleTypes.COMPOSTER,ParticleTypes.REVERSE_PORTAL,ParticleTypes.SNOWFLAKE,ParticleTypes.ELECTRIC_SPARK,ParticleTypes.WHITE_ASH};
    private static net.minecraft.client.world.ClientWorld world;

    static void receive(CombatEffectPayload p){
        var c=MinecraftClient.getInstance();if(c.world==null)return;
        if(world!=c.world){ACTIVE.clear();world=c.world;}
        long now=c.world.getTime();
        Vec3d dir=p.to().subtract(p.from()).normalize();
        // A mesma faixa volta a cada poucos ticks enquanto está comprometida, e mais uma vez quando dispara: atualizá-la
        // no lugar para o aviso manter o próprio relógio, e deixar o disparo substituir o aviso.
        for(var it=ACTIVE.iterator();it.hasNext();){
            var b=it.next();
            if(now>=b.warnEnd||b.from.squaredDistanceTo(p.from())>2.25||b.to.subtract(b.from).normalize().dotProduct(dir)<.995)continue;
            if(p.warning()>0){b.from=p.from();b.to=p.to();b.warnEnd=now+p.warning();b.end=b.warnEnd;return;}
            it.remove();
        }
        if(ACTIVE.size()>=24)ACTIVE.removeFirst();
        ACTIVE.add(new Beam(p.from(),p.to(),Math.clamp(p.color(),0,SpellFx.PALETTES-1),now,now+p.warning(),now+Math.max(p.lifetime(),p.warning())));
        if(p.warning()==0&&c.player!=null&&c.player.squaredDistanceTo(p.to())<100)CombatEffects.quake(5,.7F);
    }

    /** Faíscas onde cada feixe ativo acerta, e algumas flutuando ao longo dele. */
    public static void tick(MinecraftClient c){
        SpellFx.tick(c);
        if(c.world==null||c.world!=world){ACTIVE.clear();world=c.world;return;}
        if(c.isPaused())return;
        long now=c.world.getTime();
        ACTIVE.removeIf(b->now>=b.end);
        var r=c.world.random;
        for(var b:ACTIVE){
            if(now<b.warnEnd||c.player!=null&&c.player.squaredDistanceTo(b.to)>64*64&&c.player.squaredDistanceTo(b.from)>64*64)continue;
            var spark=SPARKS[b.color];
            for(int i=0;i<4;i++)c.world.addParticle(spark,b.to.x,b.to.y,b.to.z,(r.nextDouble()-.5)*.5,r.nextDouble()*.35,(r.nextDouble()-.5)*.5);
            c.world.addParticle(ParticleTypes.FLASH,b.to.x,b.to.y,b.to.z,0,0,0);
            Vec3d at=b.from.lerp(b.to,r.nextDouble());
            c.world.addParticle(spark,at.x,at.y,at.z,(r.nextDouble()-.5)*.08,(r.nextDouble()-.5)*.08,(r.nextDouble()-.5)*.08);
        }
    }

    public static void render(WorldRenderContext ctx){
        // Os outros feitiços renderizados por frame pegam carona nos mesmos ganchos (o AetheriaClient registra só estes dois).
        SpellFx.render(ctx);
        if(ACTIVE.isEmpty()||world==null)return;
        var c=MinecraftClient.getInstance();
        float delta=ctx.tickCounter().getTickDelta(true);
        double now=world.getTime()+delta;
        Vec3d cam=ctx.camera().getPos();
        boolean calm=ClientPreferences.get().reducedMotion;
        var immediate=c.getBufferBuilders().getEntityVertexConsumers();
        VertexConsumer v=immediate.getBuffer(RenderLayer.getLightning());
        // Os vértices são relativos à câmera; a rotação da vista já está na pilha model-view enquanto o mundo é desenhado.
        Matrix4f m=new Matrix4f();
        for(var b:ACTIVE){
            if(b.from.squaredDistanceTo(cam)>128*128&&b.to.squaredDistanceTo(cam)>128*128)continue;
            Vec3d a=b.from.subtract(cam),e=b.to.subtract(cam);
            double age=now-b.start;
            int glow=COLORS[b.color][0],core=COLORS[b.color][1];
            if(now<b.warnEnd){
                // Aviso: uma linha fina que tremeluz e engrossa conforme o disparo se aproxima.
                float k=(float)Math.clamp(age/Math.max(1,b.warnEnd-b.start),0,1);
                float flick=calm?.8F:.65F+.35F*MathHelper.sin((float)now*1.3F);
                ribbon(v,m,a,e,.03F+.07F*k,glow,(.35F+.45F*k)*flick);
                ribbon(v,m,a,e,.012F+.02F*k,core,.5F*flick);
                continue;
            }
            float shot=(float)(now-b.warnEnd),life=Math.max(1,b.end-b.warnEnd),k=shot/life;
            // Incha em dois ticks, se mantém, e depois afina nos últimos 40%.
            float env=Math.min(1,shot/2F)*(k<.6F?1:Math.max(0,1-(k-.6F)/.4F));
            float pulse=calm?1:1+.12F*MathHelper.sin((float)now*2.1F);
            ribbon(v,m,a,e,1.1F*env*pulse,glow,.22F*env);
            ribbon(v,m,a,e,.48F*env*pulse,glow,.75F*env);
            ribbon(v,m,a,e,.17F*env,core,1F*env);
            // Pulsos de energia correndo dos olhos dele até a ponta distante.
            double length=a.distanceTo(e);
            if(length>1&&!calm)for(int i=0;i<3;i++){
                double head=((now*1.6+i*length/3)%length)/length,tail=Math.max(0,head-2.2/length);
                ribbon(v,m,a.lerp(e,tail),a.lerp(e,head),.26F*env,glow,.4F*env);
            }
            flare(v,m,e,1.4F*env*pulse,glow,core,env);
            flare(v,m,a,.8F*env,glow,core,env);
        }
        immediate.draw(RenderLayer.getLightning());
    }

    /** Uma faixa de {@code a} até {@code b} sempre virada para a câmera (na origem): brilhante no eixo, transparente nas
     *  bordas, de modo que de qualquer ângulo ela parece um feixe redondo de luz. */
    private static void ribbon(VertexConsumer v,Matrix4f m,Vec3d a,Vec3d b,float half,int rgb,float alpha){
        if(half<=.001F||alpha<=.01F)return;
        Vec3d dir=b.subtract(a),side=dir.crossProduct(a.add(b).multiply(.5));
        if(side.lengthSquared()<1e-8)return;
        side=side.normalize().multiply(half);
        int mid=argb(alpha,rgb),edge=argb(0,rgb);
        quad(v,m,a.add(side),b.add(side),b,a,edge,edge,mid,mid);
        quad(v,m,a,b,b.subtract(side),a.subtract(side),mid,mid,edge,edge);
    }
    /** Uma estrela de luz virada para a câmera na ponta de um feixe. */
    private static void flare(VertexConsumer v,Matrix4f m,Vec3d at,float size,int glow,int core,float alpha){
        if(size<=.01F)return;
        Vec3d view=at.normalize(),up=Math.abs(view.y)>.95?new Vec3d(1,0,0):new Vec3d(0,1,0);
        Vec3d s=view.crossProduct(up).normalize(),u=s.crossProduct(view).normalize();
        for(int i=0;i<2;i++){
            float r=size*(i==0?1:.45F);int rgb=i==0?glow:core,mid=argb(alpha*(i==0?.6F:1),rgb),edge=argb(0,rgb);
            // Um leque de oito triângulos (quads com um canto repetido): brilhante no meio, transparente na borda.
            for(int k=0;k<8;k++){
                double a0=k*Math.PI/4,a1=(k+1)*Math.PI/4;
                Vec3d p0=at.add(s.multiply(Math.cos(a0)*r)).add(u.multiply(Math.sin(a0)*r)),p1=at.add(s.multiply(Math.cos(a1)*r)).add(u.multiply(Math.sin(a1)*r));
                quad(v,m,at,p0,p1,at,mid,edge,edge,mid);
            }
        }
    }
    private static void quad(VertexConsumer v,Matrix4f m,Vec3d p0,Vec3d p1,Vec3d p2,Vec3d p3,int c0,int c1,int c2,int c3){
        v.vertex(m,(float)p0.x,(float)p0.y,(float)p0.z).color(c0);
        v.vertex(m,(float)p1.x,(float)p1.y,(float)p1.z).color(c1);
        v.vertex(m,(float)p2.x,(float)p2.y,(float)p2.z).color(c2);
        v.vertex(m,(float)p3.x,(float)p3.y,(float)p3.z).color(c3);
        // As duas faces: o feixe precisa ser visto dos dois lados.
        v.vertex(m,(float)p3.x,(float)p3.y,(float)p3.z).color(c3);
        v.vertex(m,(float)p2.x,(float)p2.y,(float)p2.z).color(c2);
        v.vertex(m,(float)p1.x,(float)p1.y,(float)p1.z).color(c1);
        v.vertex(m,(float)p0.x,(float)p0.y,(float)p0.z).color(c0);
    }
    private static int argb(float alpha,int rgb){return (Math.clamp((int)(alpha*255),0,255)<<24)|rgb;}
    private LaserBeams(){}
}
