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
 * Boss lasers, drawn every frame (not every tick) as additive light: a thin flickering telegraph that thickens while
 * the lane is committed, then a beam with a white-hot core, a coloured glow and a wide haze, pulses of energy running
 * along it, flares at both ends, and sparks where it strikes.
 */
public final class LaserBeams {
    private static final class Beam {Vec3d from,to;final int color;final long start;long warnEnd,end;
        Beam(Vec3d from,Vec3d to,int color,long start,long warnEnd,long end){this.from=from;this.to=to;this.color=color;this.start=start;this.warnEnd=warnEnd;this.end=end;}}
    private static final List<Beam> ACTIVE=new ArrayList<>();
    /** Per palette (arcane, fire, tide, sap, void, frost, storm, bone): glow colour and core colour, shared with SpellFx. */
    private static final int[][] COLORS=SpellFx.COLORS;
    private static final ParticleEffect[] SPARKS={ParticleTypes.END_ROD,ParticleTypes.FLAME,ParticleTypes.GLOW,ParticleTypes.COMPOSTER,ParticleTypes.REVERSE_PORTAL,ParticleTypes.SNOWFLAKE,ParticleTypes.ELECTRIC_SPARK,ParticleTypes.WHITE_ASH};
    private static net.minecraft.client.world.ClientWorld world;

    static void receive(CombatEffectPayload p){
        var c=MinecraftClient.getInstance();if(c.world==null)return;
        if(world!=c.world){ACTIVE.clear();world=c.world;}
        long now=c.world.getTime();
        Vec3d dir=p.to().subtract(p.from()).normalize();
        // The same lane comes again every few ticks while it is committed, and once more when it fires: update it in
        // place so the telegraph keeps its own clock, and let the shot replace its telegraph.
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

    /** Sparks where each live beam strikes, and a few drifting along it. */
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
        // The other frame-rendered spells ride on the same hooks (AetheriaClient registers only these two).
        SpellFx.render(ctx);
        if(ACTIVE.isEmpty()||world==null)return;
        var c=MinecraftClient.getInstance();
        float delta=ctx.tickCounter().getTickDelta(true);
        double now=world.getTime()+delta;
        Vec3d cam=ctx.camera().getPos();
        boolean calm=ClientPreferences.get().reducedMotion;
        var immediate=c.getBufferBuilders().getEntityVertexConsumers();
        VertexConsumer v=immediate.getBuffer(RenderLayer.getLightning());
        // Vertices are camera-relative; the view rotation is already on the model-view stack while the world draws.
        Matrix4f m=new Matrix4f();
        for(var b:ACTIVE){
            if(b.from.squaredDistanceTo(cam)>128*128&&b.to.squaredDistanceTo(cam)>128*128)continue;
            Vec3d a=b.from.subtract(cam),e=b.to.subtract(cam);
            double age=now-b.start;
            int glow=COLORS[b.color][0],core=COLORS[b.color][1];
            if(now<b.warnEnd){
                // Telegraph: a thin line that flickers and thickens as the shot nears.
                float k=(float)Math.clamp(age/Math.max(1,b.warnEnd-b.start),0,1);
                float flick=calm?.8F:.65F+.35F*MathHelper.sin((float)now*1.3F);
                ribbon(v,m,a,e,.03F+.07F*k,glow,(.35F+.45F*k)*flick);
                ribbon(v,m,a,e,.012F+.02F*k,core,.5F*flick);
                continue;
            }
            float shot=(float)(now-b.warnEnd),life=Math.max(1,b.end-b.warnEnd),k=shot/life;
            // Swells in two ticks, holds, then narrows out over the last 40%.
            float env=Math.min(1,shot/2F)*(k<.6F?1:Math.max(0,1-(k-.6F)/.4F));
            float pulse=calm?1:1+.12F*MathHelper.sin((float)now*2.1F);
            ribbon(v,m,a,e,1.1F*env*pulse,glow,.22F*env);
            ribbon(v,m,a,e,.48F*env*pulse,glow,.75F*env);
            ribbon(v,m,a,e,.17F*env,core,1F*env);
            // Pulses of energy running from his eyes to the far end.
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

    /** A strip from {@code a} to {@code b} that always faces the camera (at the origin): bright on its axis, clear at
     *  its edges, so from any angle it reads as a round beam of light. */
    private static void ribbon(VertexConsumer v,Matrix4f m,Vec3d a,Vec3d b,float half,int rgb,float alpha){
        if(half<=.001F||alpha<=.01F)return;
        Vec3d dir=b.subtract(a),side=dir.crossProduct(a.add(b).multiply(.5));
        if(side.lengthSquared()<1e-8)return;
        side=side.normalize().multiply(half);
        int mid=argb(alpha,rgb),edge=argb(0,rgb);
        quad(v,m,a.add(side),b.add(side),b,a,edge,edge,mid,mid);
        quad(v,m,a,b,b.subtract(side),a.subtract(side),mid,mid,edge,edge);
    }
    /** A camera-facing star of light at a beam's end. */
    private static void flare(VertexConsumer v,Matrix4f m,Vec3d at,float size,int glow,int core,float alpha){
        if(size<=.01F)return;
        Vec3d view=at.normalize(),up=Math.abs(view.y)>.95?new Vec3d(1,0,0):new Vec3d(0,1,0);
        Vec3d s=view.crossProduct(up).normalize(),u=s.crossProduct(view).normalize();
        for(int i=0;i<2;i++){
            float r=size*(i==0?1:.45F);int rgb=i==0?glow:core,mid=argb(alpha*(i==0?.6F:1),rgb),edge=argb(0,rgb);
            // A fan of eight triangles (quads with a repeated corner): bright in the middle, clear at the rim.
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
        // Both faces: the beam must read from either side.
        v.vertex(m,(float)p3.x,(float)p3.y,(float)p3.z).color(c3);
        v.vertex(m,(float)p2.x,(float)p2.y,(float)p2.z).color(c2);
        v.vertex(m,(float)p1.x,(float)p1.y,(float)p1.z).color(c1);
        v.vertex(m,(float)p0.x,(float)p0.y,(float)p0.z).color(c0);
    }
    private static int argb(float alpha,int rgb){return (Math.clamp((int)(alpha*255),0,255)<<24)|rgb;}
    private LaserBeams(){}
}
