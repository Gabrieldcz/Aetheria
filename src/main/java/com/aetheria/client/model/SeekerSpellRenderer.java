package com.aetheria.client.model;

import com.aetheria.client.SpellFx;
import com.aetheria.entity.EchoBoltEntity;
import com.aetheria.expansion.RealmBossEntity;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** Todo projétil de feitiço (perseguidoras dos guardiões, as rajadas do Guardião das Raízes, feitiços de criaturas) desenhado na própria entidade como luz
 *  aditiva: um halo, uma runa do elemento girando e um núcleo quente, com uma cauda afunilada ao longo do movimento. Por ser desenhado com a
 *  entidade, ele a acompanha frame a frame; a cauda não precisa de histórico, só da velocidade sincronizada. */
public final class SeekerSpellRenderer extends FlyingItemEntityRenderer<EchoBoltEntity> {
    public SeekerSpellRenderer(EntityRendererFactory.Context context){super(context);}
    @Override public void render(EchoBoltEntity e,float yaw,float delta,MatrixStack matrices,VertexConsumerProvider vertices,int light){
        int pal=e.palette(),glow=SpellFx.COLORS[pal][0],core=SpellFx.COLORS[pal][1];
        float size=e.getOwner() instanceof RealmBossEntity?1F:.55F,t=e.age+delta,breathe=.92F+.08F*MathHelper.sin(t*.5F);
        matrices.push();
        matrices.multiply(dispatcher.getRotation());
        Matrix4f m=matrices.peek().getPositionMatrix();
        square(vertices.getBuffer(SpellFx.GLOW),m,size*2.4F*breathe,0,SpellFx.argb(.65F,glow));
        square(vertices.getBuffer(SpellFx.RING[pal]),m,size*1.25F,t*.14F,SpellFx.argb(.85F,glow));
        square(vertices.getBuffer(SpellFx.INNER[pal]),m,size*.95F,-t*.2F,SpellFx.argb(.7F,core));
        square(vertices.getBuffer(SpellFx.FLARE),m,size*1.3F*breathe,t*.09F,SpellFx.argb(1,core));
        matrices.pop();
        // Cauda: oposta ao movimento, mais longa quanto mais rápido voa, sempre virada para a câmera.
        Vec3d vel=e.getVelocity();if(vel.lengthSquared()<1e-4)vel=new Vec3d(e.getX()-e.prevX,e.getY()-e.prevY,e.getZ()-e.prevZ);
        double speed=vel.length();
        if(speed>.02){
            Vec3d back=vel.multiply(-Math.min(3.2,speed*7)/speed),view=e.getLerpedPos(delta).subtract(dispatcher.camera.getPos());
            Vec3d side=back.crossProduct(view);
            if(side.lengthSquared()>1e-8){
                side=side.normalize();Matrix4f p=matrices.peek().getPositionMatrix();var v=vertices.getBuffer(SpellFx.STREAK);float u=-t*.3F;
                tail(v,p,back,side.multiply(size*.55),u,SpellFx.argb(.8F,glow));
                tail(v,p,back.multiply(.6),side.multiply(size*.25),u+.4F,SpellFx.argb(.9F,core));
            }
        }
    }
    private static void tail(VertexConsumer v,Matrix4f m,Vec3d back,Vec3d side,float u,int head){
        int end=head&0xFFFFFF;
        vert(v,m,side,u,0,head);vert(v,m,back,u+1.2F,.5F,end);vert(v,m,back,u+1.2F,.5F,end);vert(v,m,side.multiply(-1),u,1,head);
    }
    private static void square(VertexConsumer v,Matrix4f m,float half,float angle,int c){
        float cs=MathHelper.cos(angle)*half,sn=MathHelper.sin(angle)*half;
        vert(v,m,-cs+sn,-sn-cs,0,1,c);vert(v,m,cs+sn,sn-cs,1,1,c);vert(v,m,cs-sn,sn+cs,1,0,c);vert(v,m,-cs-sn,-sn+cs,0,0,c);
    }
    private static void vert(VertexConsumer v,Matrix4f m,float x,float y,float u,float t,int c){
        v.vertex(m,x,y,0).color(c).texture(u,t).overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(0,0,1);
    }
    private static void vert(VertexConsumer v,Matrix4f m,Vec3d p,float u,float t,int c){
        v.vertex(m,(float)p.x,(float)p.y,(float)p.z).color(c).texture(u,t).overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(0,0,1);
    }
}
