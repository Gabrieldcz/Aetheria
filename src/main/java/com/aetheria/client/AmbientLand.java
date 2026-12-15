package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
import com.aetheria.util.AmbienceRules;
import com.aetheria.util.LandLifeRules;
import com.aetheria.util.LandLifeRules.Life;
import net.fabricmc.api.*;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.world.Heightmap;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.*;

/**
 * F12: the small life of the land, client-only (the server spends nothing on it): flocks of birds crossing the sky in
 * a loose V by day, butterflies fluttering over flowers and grass, fireflies pulsing low over the ground at night.
 * How many of each a place wants comes from {@link LandLifeRules}; the ambience setting thins them like the particles.
 */
@Environment(EnvType.CLIENT)
public final class AmbientLand {
    private static final Identifier ATLAS=Identifier.of("aetheria","textures/entity/land/ambient.png");
    private static final Random R=new Random();
    private static ClientWorld world;
    private static final List<Flock> FLOCKS=new ArrayList<>();
    private static final List<Fly> BUTTERFLIES=new ArrayList<>(),FIREFLIES=new ArrayList<>();
    /** QA: how many of each are alive now. */
    public static int flocks(){return FLOCKS.size();}
    public static int birds(){return FLOCKS.stream().mapToInt(f->f.n).sum();}
    public static int butterflies(){return BUTTERFLIES.size();}
    public static int fireflies(){return FIREFLIES.size();}

    private static final class Flock{double x,z,px,pz,y,vx,vz;final int n;final float[] beat;int age;
        Flock(double x,double y,double z,double vx,double vz,int n){this.x=px=x;this.y=y;this.z=pz=z;this.vx=vx;this.vz=vz;this.n=n;beat=new float[n];for(int i=0;i<n;i++)beat[i]=R.nextFloat()*6.28F;}}
    private static final class Fly{double x,y,z,px,py,pz,vx,vy,vz,ax,ay,az;final int seed,colour;int age;
        Fly(double x,double y,double z){this.x=px=ax=x;this.y=py=ay=y;this.z=pz=az=z;seed=R.nextInt(1000);colour=R.nextInt(3);}}

    public static void tick(MinecraftClient c){
        if(c.world!=world){world=c.world;FLOCKS.clear();BUTTERFLIES.clear();FIREFLIES.clear();}
        if(c.world==null||c.player==null||c.isPaused())return;
        var w=c.world;var cam=c.gameRenderer.getCamera();Vec3d eye=cam.isReady()?cam.getPos():c.player.getEyePos();
        if(w.getTime()%20==0){
            // Ages in ticks: a flock lives at most 45 s and goes once it is 120 blocks off (or the camera jumped away).
            FLOCKS.removeIf(f->f.age>900||f.age>200&&sq(f.x-eye.x,0,f.z-eye.z)>120*120||sq(f.x-eye.x,0,f.z-eye.z)>200*200);
            BUTTERFLIES.removeIf(b->sq(b.x-eye.x,b.y-eye.y,b.z-eye.z)>26*26);
            FIREFLIES.removeIf(b->sq(b.x-eye.x,b.y-eye.y,b.z-eye.z)>24*24);
            boolean overworld=w.getRegistryKey()==net.minecraft.world.World.OVERWORLD;
            var prefs=ClientPreferences.get();float level=overworld?AmbienceRules.level(prefs.ambience,prefs.reducedMotion):0;
            BlockPos at=BlockPos.ofFloored(eye);String path=w.getBiome(at).getKey().map(k->k.getValue().getPath()).orElse("");
            boolean night=AmbienceRules.night(w.getTimeOfDay()),rain=w.isRaining(),sky=w.isSkyVisible(at);
            int flocks=LandLifeRules.wanted(Life.FLOCK,path,night,rain,sky,level);
            // Night or rain falls: no new flock comes, and those still up are gone within 10 s.
            if(flocks==0)for(var f:FLOCKS)if(f.age<700)f.age=700;
            if(FLOCKS.size()<flocks&&R.nextInt(8)==0)spawnFlock(w,eye);
            int want=LandLifeRules.wanted(Life.BUTTERFLY,path,night,rain,sky,level);
            for(int k=0;k<2&&BUTTERFLIES.size()<want;k++)spawnButterfly(w,eye);
            if(BUTTERFLIES.size()>want&&!BUTTERFLIES.isEmpty())BUTTERFLIES.remove(0);
            want=LandLifeRules.wanted(Life.FIREFLY,path,night,rain,true,level);
            for(int k=0;k<3&&FIREFLIES.size()<want;k++)spawnFirefly(w,eye);
            if(FIREFLIES.size()>want&&!FIREFLIES.isEmpty())FIREFLIES.remove(0);
        }
        for(var f:FLOCKS){f.age++;f.px=f.x;f.pz=f.z;f.x+=f.vx;f.z+=f.vz;for(int i=0;i<f.n;i++)f.beat[i]+=.45F+(i%3)*.04F;}
        for(var b:BUTTERFLIES)flutter(w,b,eye);
        for(var b:FIREFLIES)drift(w,b);
    }
    private static double sq(double x,double y,double z){return x*x+y*y+z*z;}
    private static int ground(ClientWorld w,double x,double z){return w.getTopY(Heightmap.Type.MOTION_BLOCKING,MathHelper.floor(x),MathHelper.floor(z));}

    /** A flock enters 80 blocks off and crosses the sky past the camera, high over the ground. */
    private static void spawnFlock(ClientWorld w,Vec3d eye){
        double a=R.nextDouble()*Math.PI*2,sx=eye.x+Math.cos(a)*80,sz=eye.z+Math.sin(a)*80;
        double tx=eye.x+(R.nextDouble()-.5)*50,tz=eye.z+(R.nextDouble()-.5)*50,dx=tx-sx,dz=tz-sz,l=Math.sqrt(dx*dx+dz*dz),speed=.32+R.nextDouble()*.12;
        double y=Math.max(eye.y+18,Math.max(ground(w,sx,sz),ground(w,eye.x,eye.z))+24)+R.nextInt(14);
        FLOCKS.add(new Flock(sx,y,sz,dx/l*speed,dz/l*speed,LandLifeRules.flockSize(R.nextDouble())));
    }
    /** QA only: a flock that crosses right in front of the camera, so a picture can show one. */
    public static void qaFlockAhead(Vec3d eye,float yaw){
        double fx=-Math.sin(Math.toRadians(yaw)),fz=Math.cos(Math.toRadians(yaw)),sx=-fz,sz=fx;
        double cx=eye.x+fx*30,cz=eye.z+fz*30;FLOCKS.add(new Flock(cx-sx*45,eye.y+14,cz-sz*45,sx*.38,sz*.38,9));
    }
    private static void spawnButterfly(ClientWorld w,Vec3d eye){
        for(int t=0;t<4;t++){
            double x=eye.x+(R.nextDouble()-.5)*24,z=eye.z+(R.nextDouble()-.5)*24;int g=ground(w,x,z);
            var pos=new BlockPos(MathHelper.floor(x),g,MathHelper.floor(z));var on=w.getBlockState(pos);var under=w.getBlockState(pos.down());
            boolean meadow=on.isIn(BlockTags.FLOWERS)||on.isOf(Blocks.SHORT_GRASS)||on.isOf(Blocks.TALL_GRASS)||under.isOf(Blocks.GRASS_BLOCK);
            if(!meadow||!w.getFluidState(pos.down()).isEmpty()||Math.abs(g-eye.y)>12)continue;
            BUTTERFLIES.add(new Fly(x,g+.8+R.nextDouble(),z));return;
        }
    }
    private static void spawnFirefly(ClientWorld w,Vec3d eye){
        for(int t=0;t<4;t++){
            double x=eye.x+(R.nextDouble()-.5)*22,z=eye.z+(R.nextDouble()-.5)*22;int g=ground(w,x,z);
            if(Math.abs(g-eye.y)>10||!w.getFluidState(new BlockPos(MathHelper.floor(x),g-1,MathHelper.floor(z))).isEmpty()&&R.nextInt(3)!=0)continue;
            double y=g+.4+R.nextDouble()*2.6;if(!w.getBlockState(BlockPos.ofFloored(x,y,z)).isAir())continue;
            FIREFLIES.add(new Fly(x,y,z));return;
        }
    }
    /** Erratic flight round a spot near the ground; the spot wanders now and then, and a close camera chases it off. */
    private static void flutter(ClientWorld w,Fly b,Vec3d eye){
        b.px=b.x;b.py=b.y;b.pz=b.z;b.age++;
        if(R.nextInt(90)==0){b.ax+= (R.nextDouble()-.5)*6;b.az+=(R.nextDouble()-.5)*6;b.ay=ground(w,b.ax,b.az)+.7+R.nextDouble()*1.4;}
        double ex=b.x-eye.x,ez=b.z-eye.z,e2=ex*ex+ez*ez;
        if(e2<4){b.ax=b.x+ex*2;b.az=b.z+ez*2;b.ay=b.y+1.5;}
        b.vx=(b.vx+(b.ax-b.x)*.004+(R.nextDouble()-.5)*.03)*.9;b.vy=(b.vy+(b.ay-b.y)*.006+(R.nextDouble()-.5)*.035)*.88;b.vz=(b.vz+(b.az-b.z)*.004+(R.nextDouble()-.5)*.03)*.9;
        double nx=b.x+b.vx,ny=b.y+b.vy,nz=b.z+b.vz;
        if(w.getBlockState(BlockPos.ofFloored(nx,ny,nz)).isSolid()){b.vx=-b.vx;b.vz=-b.vz;b.vy=Math.abs(b.vy)+.02;}else{b.x=nx;b.y=ny;b.z=nz;}
    }
    private static void drift(ClientWorld w,Fly b){
        b.px=b.x;b.py=b.y;b.pz=b.z;b.age++;
        b.vx=(b.vx+(R.nextDouble()-.5)*.006)*.97;b.vy=(b.vy+(b.ay-b.y)*.0015+(R.nextDouble()-.5)*.004)*.96;b.vz=(b.vz+(R.nextDouble()-.5)*.006)*.97;
        double nx=b.x+b.vx,ny=b.y+b.vy,nz=b.z+b.vz;
        if(w.getBlockState(BlockPos.ofFloored(nx,ny,nz)).isSolid()){b.vx=-b.vx;b.vy=-b.vy;b.vz=-b.vz;}else{b.x=nx;b.y=ny;b.z=nz;}
    }

    public static void render(WorldRenderContext ctx){
        if(world==null||FLOCKS.isEmpty()&&BUTTERFLIES.isEmpty()&&FIREFLIES.isEmpty())return;
        var c=MinecraftClient.getInstance();float delta=ctx.tickCounter().getTickDelta(true);Vec3d cam=ctx.camera().getPos();
        var immediate=c.getBufferBuilders().getEntityVertexConsumers();Matrix4f m=new Matrix4f();
        var cut=RenderLayer.getEntityCutoutNoCull(ATLAS);VertexConsumer v=immediate.getBuffer(cut);
        for(var f:FLOCKS){
            double fx0=MathHelper.lerp(delta,f.px,f.x),fz0=MathHelper.lerp(delta,f.pz,f.z);
            if(sq(fx0-cam.x,f.y-cam.y,fz0-cam.z)>160*160)continue;
            double hl=Math.sqrt(f.vx*f.vx+f.vz*f.vz);float fx=(float)(f.vx/hl),fz=(float)(f.vz/hl),sx=-fz,sz=fx;
            int light=WorldRenderer.getLightmapCoordinates(world,BlockPos.ofFloored(fx0,f.y,fz0));
            for(int i=0;i<f.n;i++){
                // A loose V: the leader in front, the others behind on alternate sides, each bobbing a little.
                int rank=(i+1)/2,side=i==0?0:(i%2==0?1:-1);float beatNow=f.beat[i]+.45F*delta;
                double x=fx0-fx*rank*1.9+sx*side*rank*1.6-cam.x,y=f.y+Math.sin(beatNow*.13)*.4-rank*.15-cam.y,z=fz0-fz*rank*1.9+sz*side*rank*1.6-cam.z;
                float flap=((int)(beatNow/6.28F)+i)%4==0?.15F:MathHelper.sin(beatNow)*.7F;
                quad(v,m,light,x,y,z,fx,0,fz,0,1,0,sx,0,sz,.7F,.35F,0,16,8);
                wing(v,m,light,x,y+.05,z,fx,fz,sx,sz,flap,1);wing(v,m,light,x,y+.05,z,fx,fz,sx,sz,flap,-1);
            }
        }
        for(var b:BUTTERFLIES){
            double x=MathHelper.lerp(delta,b.px,b.x)-cam.x,y=MathHelper.lerp(delta,b.py,b.y)-cam.y,z=MathHelper.lerp(delta,b.pz,b.z)-cam.z;
            if(x*x+y*y+z*z>32*32)continue;
            int light=WorldRenderer.getLightmapCoordinates(world,BlockPos.ofFloored(b.x,b.y,b.z));
            double hl=Math.sqrt(b.vx*b.vx+b.vz*b.vz);float fx=hl<1e-4?1:(float)(b.vx/hl),fz=hl<1e-4?0:(float)(b.vz/hl),sx=-fz,sz=fx;
            float open=MathHelper.sin((b.age+delta)*1.3F+b.seed)*.9F+.5F;
            butterflyWing(v,m,light,x,y,z,fx,fz,sx,sz,open,1,b.colour);butterflyWing(v,m,light,x,y,z,fx,fz,sx,sz,open,-1,b.colour);
        }
        immediate.draw(cut);
        if(!FIREFLIES.isEmpty()){
            var glowLayer=RenderLayer.getEntityTranslucentEmissive(ATLAS);VertexConsumer g=immediate.getBuffer(glowLayer);
            var rot=ctx.camera().getRotation();Vector3f right=new Vector3f(1,0,0).rotate(rot),up=new Vector3f(0,1,0).rotate(rot);
            long t=world.getTime();
            for(var b:FIREFLIES){
                float glow=LandLifeRules.glow(t,b.seed);if(glow<=0)continue;
                float x=(float)(MathHelper.lerp(delta,b.px,b.x)-cam.x),y=(float)(MathHelper.lerp(delta,b.py,b.y)-cam.y),z=(float)(MathHelper.lerp(delta,b.pz,b.z)-cam.z);
                // A faint wide halo, then the bright core: at night in the fog of a swamp the core alone was a dot of a pixel or two.
                // Near the eye it is drawn smaller, so it is a spark at arm's length and not a lantern.
                float size=LandLifeRules.sparkle(Math.sqrt(x*x+y*y+z*z));
                glowQuad(g,m,right,up,x,y,z,(.9F+glow*.8F)*size,(int)(glow*90),0xC8FF4A);
                glowQuad(g,m,right,up,x,y,z,(.32F+glow*.4F)*size,(int)(glow*255),0xE8FF8A);
            }
            immediate.draw(glowLayer);
        }
    }
    private static void glowQuad(VertexConsumer g,Matrix4f m,Vector3f right,Vector3f up,float x,float y,float z,float s,int alpha,int rgb){
        int colour=(alpha<<24)|rgb;int full=LightmapTextureManager.MAX_LIGHT_COORDINATE;
        float rx=right.x*s,ry=right.y*s,rz=right.z*s,ux=up.x*s,uy=up.y*s,uz=up.z*s;
        glowVert(g,m,x-rx-ux,y-ry-uy,z-rz-uz,32/64F,8/32F,colour,full);glowVert(g,m,x+rx-ux,y+ry-uy,z+rz-uz,40/64F,8/32F,colour,full);
        glowVert(g,m,x+rx+ux,y+ry+uy,z+rz+uz,40/64F,0,colour,full);glowVert(g,m,x-rx+ux,y-ry+uy,z-rz+uz,32/64F,0,colour,full);
    }
    /** A quad along the forward axis (head first in the texture, u0..u0+16, v0..v0+vh in a 64 x 32 atlas). */
    private static void quad(VertexConsumer v,Matrix4f m,int light,double x,double y,double z,float fx,float fy,float fz,float ux,float uy,float uz,float nx,float ny,float nz,float len,float h,float u0,float v0,int vh){
        float hl=len/2,hh=h/2;float U0=u0/64F,U1=(u0+16)/64F,V0=v0/32F,V1=(v0+vh)/32F;
        float hx=(float)x+fx*hl,hy=(float)y+fy*hl,hz=(float)z+fz*hl,tx=(float)x-fx*hl,ty=(float)y-fy*hl,tz=(float)z-fz*hl;
        vert(v,m,hx+ux*hh,hy+uy*hh,hz+uz*hh,U0,V0,light,nx,ny,nz);vert(v,m,hx-ux*hh,hy-uy*hh,hz-uz*hh,U0,V1,light,nx,ny,nz);
        vert(v,m,tx-ux*hh,ty-uy*hh,tz-uz*hh,U1,V1,light,nx,ny,nz);vert(v,m,tx+ux*hh,ty+uy*hh,tz+uz*hh,U1,V0,light,nx,ny,nz);
    }
    /** A bird's wing hinged at the body, raised by `beat` radians. */
    private static void wing(VertexConsumer v,Matrix4f m,int light,double x,double y,double z,float fx,float fz,float sx,float sz,float beat,int side){
        float span=.75F,chord=.32F,cos=MathHelper.cos(beat),sin=MathHelper.sin(beat);
        float ox=sx*side*span*cos,oy=span*sin,oz=sz*side*span*cos;
        float ax=(float)x+fx*chord*.5F,az=(float)z+fz*chord*.5F,bx=(float)x-fx*chord*.5F,bz=(float)z-fz*chord*.5F,yy=(float)y;
        vert(v,m,ax,yy,az,16/64F,0,light,0,1,0);vert(v,m,bx,yy,bz,32/64F,0,light,0,1,0);
        vert(v,m,bx+ox,yy+oy,bz+oz,32/64F,7/32F,light,0,1,0);vert(v,m,ax+ox,yy+oy,az+oz,16/64F,7/32F,light,0,1,0);
    }
    /** One butterfly wing, root on the body line, opened by `open` radians from flat. */
    private static void butterflyWing(VertexConsumer v,Matrix4f m,int light,double x,double y,double z,float fx,float fz,float sx,float sz,float open,int side,int colour){
        float span=.42F,len=.4F,cos=MathHelper.cos(open),sin=MathHelper.sin(open);
        float ox=sx*side*span*cos,oy=span*sin,oz=sz*side*span*cos;
        float ax=(float)x+fx*len*.5F,az=(float)z+fz*len*.5F,bx=(float)x-fx*len*.5F,bz=(float)z-fz*len*.5F,yy=(float)y;
        float u0=colour*16/64F,u1=(colour*16+15)/64F,v0=8/32F,v1=22/32F;
        vert(v,m,ax,yy,az,u0,v0,light,0,1,0);vert(v,m,bx,yy,bz,u0,v1,light,0,1,0);
        vert(v,m,bx+ox,yy+oy,bz+oz,u1,v1,light,0,1,0);vert(v,m,ax+ox,yy+oy,az+oz,u1,v0,light,0,1,0);
    }
    private static void vert(VertexConsumer v,Matrix4f m,float x,float y,float z,float u,float t,int light,float nx,float ny,float nz){
        v.vertex(m,x,y,z).color(-1).texture(u,t).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(nx,ny,nz);
    }
    private static void glowVert(VertexConsumer v,Matrix4f m,float x,float y,float z,float u,float t,int argb,int light){
        v.vertex(m,x,y,z).color(argb).texture(u,t).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(0,1,0);
    }
    private AmbientLand(){}
}
