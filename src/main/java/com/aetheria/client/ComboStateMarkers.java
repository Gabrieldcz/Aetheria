package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
import com.aetheria.network.ComboStatePayload;
import com.aetheria.util.ComboStateMask;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Pequenas runas brilhantes acima do nome de um inimigo, uma por estado elemental que as habilidades de classe deixaram nele, na
 * cor do estado, para os jogadores verem o que um golpe seguinte dispararia. O servidor manda o conjunto só quando ele muda; as runas
 * expiram aqui por conta própria e esmaecem no último segundo.
 */
public final class ComboStateMarkers {
    private static final ComboStateMask.Tracker TRACKER=new ComboStateMask.Tracker();
    private static net.minecraft.client.world.ClientWorld world;
    private static final double RANGE=32,GLYPH_RANGE=12;

    public static void init(){
        ClientPlayNetworking.registerGlobalReceiver(ComboStatePayload.ID,(p,ctx)->ctx.client().execute(()->receive(p)));
        ClientTickEvents.END_CLIENT_TICK.register(ComboStateMarkers::tick);
        WorldRenderEvents.AFTER_TRANSLUCENT.register(ComboStateMarkers::render);
    }
    /** Os estados elementais numa entidade agora, com os ticks que restam a cada um (o quadro da trava de mira os lista). */
    public static java.util.List<ComboStateMask.Active> active(int entityId,long now){return TRACKER.active(entityId,now);}
    static void receive(ComboStatePayload p){var c=MinecraftClient.getInstance();if(c.world==null)return;if(world!=c.world){TRACKER.clear();world=c.world;}TRACKER.apply(p.entityId(),p.mask(),p.ticks(),c.world.getTime());}
    private static void tick(MinecraftClient c){if(c.world!=world){TRACKER.clear();world=c.world;return;}if(world!=null&&world.getTime()%20==0)TRACKER.prune(world.getTime());}

    private static void render(WorldRenderContext ctx){
        if(TRACKER.isEmpty()||world==null)return;var c=MinecraftClient.getInstance();if(c.player==null||c.world!=world)return;
        float delta=ctx.tickCounter().getTickDelta(true);long tick=world.getTime();double now=tick+delta;
        Vec3d cam=ctx.camera().getPos();boolean calm=ClientPreferences.get().reducedMotion;
        var immediate=c.getBufferBuilders().getEntityVertexConsumers();
        // Vértices relativos à câmera: a rotação da visão já está aplicada enquanto o mundo é desenhado (como em LaserBeams).
        Matrix4f m=new Matrix4f();
        record Rune(Vec3d centre,Vec3d side,Vec3d vert,float size,int rgb,float fade,com.aetheria.util.ComboRules.State state,boolean near){}
        var runes=new java.util.ArrayList<Rune>();
        for(int id:TRACKER.entities()){
            var active=TRACKER.active(id,tick);if(active.isEmpty())continue;
            if(!(world.getEntityById(id) instanceof LivingEntity e)||!e.isAlive()||e.isRemoved()||e.isInvisibleTo(c.player)||e==c.player&&c.options.getPerspective().isFirstPerson())continue;
            Vec3d pos=e.getLerpedPos(delta);double far=pos.squaredDistanceTo(cam);if(far>RANGE*RANGE)continue;
            // Acima do nome vanilla (a altura do rótulo é height+0.5; o rótulo em si tem cerca de um quarto de bloco).
            Vec3d at=pos.add(0,e.getHeight()+.9,0).subtract(cam);
            Vec3d view=at.normalize(),up=Math.abs(view.y)>.95?new Vec3d(1,0,0):new Vec3d(0,1,0);
            Vec3d side=view.crossProduct(up).normalize(),vert=side.crossProduct(view).normalize();
            double spacing=.34,start=-(active.size()-1)*spacing/2;
            for(int i=0;i<active.size();i++){
                var st=active.get(i);float fade=(float)Math.clamp((st.ticksLeft()-delta)/20.0,0,1);if(fade<=.01F)continue;
                float pulse=calm?1:1+.12F*MathHelper.sin((float)now*.22F+i*1.7F);
                runes.add(new Rune(at.add(side.multiply(start+i*spacing)),side,vert,pulse,st.state().color,fade,st.state(),far<GLYPH_RANGE*GLYPH_RANGE));
            }
        }
        if(runes.isEmpty())return;
        // Um brilho aditivo suave atrás, depois a runa em si com mistura normal: uma borda escura e um corpo chapado na cor do
        // próprio estado (só luz aditiva deixa amarelo e laranja brancos contra um céu claro).
        var glow=immediate.getBuffer(RenderLayer.getLightning());
        for(var r:runes)diamond(glow,m,r.centre(),r.side(),r.vert(),.26F*r.size(),r.rgb(),.30F*r.fade(),.0F);
        immediate.draw(RenderLayer.getLightning());
        var solid=immediate.getBuffer(RenderLayer.getDebugQuads());
        for(var r:runes){
            boolean emblem=r.near()&&com.aetheria.client.ui.StateGlyphs.known(r.state());
            diamond(solid,m,r.centre(),r.side(),r.vert(),(emblem?.18F:.16F)*r.size(),0x15121C,.85F*r.fade(),1F);
            if(emblem)continue;
            // From afar the body in the state's colour and a small bright facet are enough.
            diamond(solid,m,r.centre().add(r.side().crossProduct(r.vert()).multiply(.01)),r.side(),r.vert(),.12F*r.size(),r.rgb(),.95F*r.fade(),1F);
            diamond(solid,m,r.centre().add(r.side().crossProduct(r.vert()).multiply(.02)).add(r.vert().multiply(.03*r.size())),r.side(),r.vert(),.035F*r.size(),0xFFFFFF,.7F*r.fade(),1F);
        }
        immediate.draw(RenderLayer.getDebugQuads());
        // Close enough to read, the dark rune carries the state's own painted emblem (flame, snowflake, bolt, drop...),
        // the same one the HUD shows under a locked target, so the states are told apart by shape and not by colour alone.
        var layer=RenderLayer.getText(com.aetheria.client.hud.HudBatch.ATLAS);VertexConsumer art=null;
        for(var r:runes){
            if(!r.near()||!com.aetheria.client.ui.StateGlyphs.known(r.state()))continue;
            if(art==null)art=immediate.getBuffer(layer);
            emblem(art,m,r.centre().add(r.side().crossProduct(r.vert()).multiply(.02)),r.side(),r.vert(),.125F*r.size()/6F,com.aetheria.client.ui.StateGlyphs.sprite(r.state()),argb(r.fade(),0xFFFFFF));
        }
        if(art!=null)immediate.draw(layer);
    }
    /** A piece of the HUD atlas on the camera plane, {@code unit} blocks to the piece's unit, both windings. */
    private static void emblem(VertexConsumer v,Matrix4f m,Vec3d c,Vec3d side,Vec3d up,float unit,com.aetheria.client.hud.HudAtlas.Sprite s,int color){
        double l=s.ox()*unit,rr=(s.ox()+s.w())*unit,t=-s.oy()*unit,b=-(s.oy()+s.h())*unit;int light=net.minecraft.client.render.LightmapTextureManager.MAX_LIGHT_COORDINATE;
        Vec3d[] p={c.add(side.multiply(l)).add(up.multiply(t)),c.add(side.multiply(l)).add(up.multiply(b)),c.add(side.multiply(rr)).add(up.multiply(b)),c.add(side.multiply(rr)).add(up.multiply(t))};
        float[] us={s.u0(),s.u0(),s.u1(),s.u1()},vs={s.v0(),s.v1(),s.v1(),s.v0()};
        for(int i:new int[]{0,1,2,3,3,2,1,0})v.vertex(m,(float)p[i].x,(float)p[i].y,(float)p[i].z).color(color).texture(us[i],vs[i]).light(light);
    }
    /** Uma runa: um losango no plano da câmera, brilhante no centro e transparente nas pontas. */
    /** `edgeAlpha` é a opacidade das pontas em relação ao centro (0 = um brilho que some, 1 = uma forma chapada). */
    private static void diamond(VertexConsumer v,Matrix4f m,Vec3d c,Vec3d side,Vec3d up,float r,int rgb,float alpha,float edgeAlpha){
        int mid=argb(alpha,rgb),edge=argb(alpha*Math.max(.15F,edgeAlpha),rgb);
        Vec3d top=c.add(up.multiply(r*1.25)),right=c.add(side.multiply(r)),bottom=c.subtract(up.multiply(r*1.25)),left=c.subtract(side.multiply(r));
        quad(v,m,c,top,right,c,mid,edge,edge,mid);quad(v,m,c,right,bottom,c,mid,edge,edge,mid);
        quad(v,m,c,bottom,left,c,mid,edge,edge,mid);quad(v,m,c,left,top,c,mid,edge,edge,mid);
    }
    private static void quad(VertexConsumer v,Matrix4f m,Vec3d p0,Vec3d p1,Vec3d p2,Vec3d p3,int c0,int c1,int c2,int c3){
        v.vertex(m,(float)p0.x,(float)p0.y,(float)p0.z).color(c0);v.vertex(m,(float)p1.x,(float)p1.y,(float)p1.z).color(c1);
        v.vertex(m,(float)p2.x,(float)p2.y,(float)p2.z).color(c2);v.vertex(m,(float)p3.x,(float)p3.y,(float)p3.z).color(c3);
        // Os dois sentidos de enrolamento, para que o culling nunca esconda uma runa.
        v.vertex(m,(float)p3.x,(float)p3.y,(float)p3.z).color(c3);v.vertex(m,(float)p2.x,(float)p2.y,(float)p2.z).color(c2);
        v.vertex(m,(float)p1.x,(float)p1.y,(float)p1.z).color(c1);v.vertex(m,(float)p0.x,(float)p0.y,(float)p0.z).color(c0);
    }
    private static int argb(float alpha,int rgb){return (Math.clamp((int)(alpha*255),0,255)<<24)|rgb;}
    private ComboStateMarkers(){}
}
