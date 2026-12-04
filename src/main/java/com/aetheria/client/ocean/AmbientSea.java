package com.aetheria.client.ocean;

import net.fabricmc.api.*;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.*;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import org.joml.Matrix4f;
import java.util.*;

/**
 * Ambientação marinha só no cliente, sem custo para o servidor: cardumes de peixinhos que rodopiam em volta de um líder errante e
 * se espalham ao ver o jogador, bandos de gaivotas circulando sobre a costa, neve marinha e bolhas em volta de uma câmera submersa.
 * Cada cardume verifica um bloco por tick para o seu líder; os seguidores só corrigem o rumo quando saem da água.
 */
@Environment(EnvType.CLIENT)
public final class AmbientSea {
    private static final Identifier ATLAS=Identifier.of("aetheria","textures/entity/sea/ambient.png");
    private static final int MAX_SCHOOLS=6,MAX_FLOCKS=2;
    private static final List<School> SCHOOLS=new ArrayList<>();
    private static final List<Flock> FLOCKS=new ArrayList<>();
    private static final java.util.Random R=new java.util.Random();
    private static ClientWorld world;
    public static int schools(){return SCHOOLS.size();}
    public static int fish(){return SCHOOLS.stream().mapToInt(s->s.fish.length).sum();}
    public static int gulls(){return FLOCKS.stream().mapToInt(f->f.n).sum();}

    private static final class Fish{double x,y,z,px,py,pz,vx,vy,vz;float phase,size,offA,offR,offY;}
    private static final class School{
        final int species;final Fish[] fish;double x,y,z,heading,climb;int age,scare;
        School(int species,int n,double x,double y,double z){this.species=species;this.x=x;this.y=y;this.z=z;heading=R.nextDouble()*Math.PI*2;fish=new Fish[n];
            for(int i=0;i<n;i++){var f=new Fish();f.x=f.px=x+R.nextGaussian();f.y=f.py=y+R.nextGaussian()*.5;f.z=f.pz=z+R.nextGaussian();f.phase=R.nextFloat()*6.28F;
                f.size=(species==5?.22F:species==0?.32F:.38F)*(.8F+R.nextFloat()*.4F);f.offA=R.nextFloat()*6.28F;f.offR=.6F+R.nextFloat()*(species==0?2.6F:1.6F);f.offY=(R.nextFloat()-.5F)*1.4F;fish[i]=f;}
        }
    }
    private static final class Flock{final double cx,cz,y;final int n;final float[] radius,speed,phase,height;int age;
        Flock(double cx,double cz,double y,int n){this.cx=cx;this.cz=cz;this.y=y;this.n=n;radius=new float[n];speed=new float[n];phase=new float[n];height=new float[n];
            for(int i=0;i<n;i++){radius[i]=6+R.nextFloat()*10;speed[i]=(.02F+R.nextFloat()*.015F)*(R.nextBoolean()?1:-1);phase[i]=R.nextFloat()*6.28F;height[i]=R.nextFloat()*6;}}
    }

    public static void tick(MinecraftClient c){
        if(c.world!=world){world=c.world;SCHOOLS.clear();FLOCKS.clear();}
        if(c.world==null||c.player==null||c.isPaused())return;
        var cam=c.gameRenderer.getCamera();Vec3d eye=cam.isReady()?cam.getPos():c.player.getEyePos();
        int sea=c.world.getSeaLevel();boolean submerged=cam.getSubmersionType()==net.minecraft.block.enums.CameraSubmersionType.WATER;
        var biome=c.world.getBiome(BlockPos.ofFloored(eye));boolean ocean=biome.isIn(BiomeTags.IS_OCEAN),coast=ocean||biome.isIn(BiomeTags.IS_BEACH);
        String path=biome.getKey().map(k->k.getValue().getPath()).orElse("");boolean warm=path.contains("warm"),cold=path.contains("cold")||path.contains("frozen");
        long time=c.world.getTime();
        if(time%20==0){
            SCHOOLS.removeIf(s->sq(s.x-eye.x,s.y-eye.y,s.z-eye.z)>52*52);
            FLOCKS.removeIf(f->sq(f.cx-eye.x,0,f.cz-eye.z)>90*90||++f.age>2400);
            int want=submerged?(ocean?MAX_SCHOOLS:3):ocean&&eye.y<sea+24?2:0;
            if(SCHOOLS.size()<want)spawnSchool(c.world,eye,sea,warm,cold);
            boolean day=c.world.getTimeOfDay()%24000<12500;
            if(coast&&day&&!submerged&&!c.world.isRaining()&&FLOCKS.size()<MAX_FLOCKS&&R.nextInt(6)==0&&Math.abs(eye.y-sea)<40){
                double a=R.nextDouble()*6.28,d=16+R.nextInt(28);FLOCKS.add(new Flock(eye.x+Math.cos(a)*d,eye.z+Math.sin(a)*d,sea+12+R.nextInt(12),4+R.nextInt(4)));
            }
            for(var f:FLOCKS)if(R.nextInt(14)==0){var s=com.aetheria.wildlife.EcologyContent.sound("ecology.seagull.ambient");int i=R.nextInt(f.n);
                if(s!=null)c.world.playSound(f.cx+Math.cos(f.phase[i])*f.radius[i],f.y,f.cz+Math.sin(f.phase[i])*f.radius[i],s,SoundCategory.AMBIENT,.6F,.9F+R.nextFloat()*.3F,false);}
        }
        for(var s:SCHOOLS)step(c.world,s,eye);
        for(var f:FLOCKS){f.age++;for(int i=0;i<f.n;i++)f.phase[i]+=f.speed[i];}
        if(submerged)particles(c.world,eye,sea,warm);
    }
    private static double sq(double x,double y,double z){return x*x+y*y+z*z;}
    private static boolean water(ClientWorld w,double x,double y,double z){return w.getFluidState(BlockPos.ofFloored(x,y,z)).isIn(FluidTags.WATER);}
    private static void spawnSchool(ClientWorld w,Vec3d eye,int sea,boolean warm,boolean cold){
        for(int attempt=0;attempt<3;attempt++){
            double a=R.nextDouble()*6.28,d=10+R.nextInt(18);double x=eye.x+Math.cos(a)*d,z=eye.z+Math.sin(a)*d;
            // Os chunks do cliente não trazem heightmap do fundo do mar, então o ponto só precisa ser água aberta num raio de um bloco.
            double y=Math.min(sea-2,eye.y+R.nextGaussian()*4);
            if(!water(w,x,y,z)||!water(w,x,y+1,z)||!water(w,x,y-1.2,z))continue;
            int depth=sea-MathHelper.floor(y);
            // Peixes de recife coloridos em água quente, sardinhas prateadas em mar aberto e frio, peixes-lanterna nas profundezas.
            int species=depth>28?5:warm?1+R.nextInt(4):cold?0:R.nextInt(3)==0?4:0;
            int n=species==0?14+R.nextInt(14):species==5?8+R.nextInt(8):5+R.nextInt(8);
            SCHOOLS.add(new School(species,n,x,y,z));return;
        }
    }
    private static void step(ClientWorld w,School s,Vec3d eye){
        s.age++;
        double dx=s.x-eye.x,dy=s.y-eye.y,dz=s.z-eye.z,d2=dx*dx+dy*dy+dz*dz;
        // O líder vagueia; uma câmera perto faz o cardume disparar para longe, e depois os peixes se reagrupam.
        if(d2<16&&s.scare<=0)s.scare=40;
        if(s.scare>0){s.scare--;s.heading=Math.atan2(dz,dx);}
        else s.heading+=(R.nextDouble()-.5)*.12+Math.sin(s.age*.013)*.01;
        double speed=s.scare>0?.24:.07;
        if(R.nextInt(40)==0)s.climb=(R.nextDouble()-.5)*.03;
        double nx=s.x+Math.cos(s.heading)*speed,ny=s.y+s.climb,nz=s.z+Math.sin(s.heading)*speed;
        if(!water(w,nx,ny,nz)||!water(w,nx,ny+.8,nz)||!water(w,nx,ny-.8,nz)){s.heading+=Math.PI*(.5+R.nextDouble()*.6);s.climb=-s.climb*.5;}
        else{s.x=nx;s.y=ny;s.z=nz;}
        for(int i=0;i<s.fish.length;i++){
            var f=s.fish[i];f.px=f.x;f.py=f.y;f.pz=f.z;
            // Cada peixe orbita a sua vaga em volta do líder; as vagas giram, então o cardume rodopia.
            double a=f.offA+s.age*(s.species==0?.035:.02)*(i%2==0?1:-1),tx=s.x+Math.cos(a)*f.offR,ty=s.y+f.offY+Math.sin(a*1.7)*.25,tz=s.z+Math.sin(a)*f.offR;
            double ax=(tx-f.x)*.04,ay=(ty-f.y)*.04,az=(tz-f.z)*.04;
            if(s.scare>0){double ex=f.x-eye.x,ey=f.y-eye.y,ez=f.z-eye.z,e2=ex*ex+ey*ey+ez*ez;if(e2<25){double k=.05/Math.sqrt(e2+.01);ax+=ex*k;ay+=ey*k*.5;az+=ez*k;}}
            f.vx=(f.vx+ax)*.9;f.vy=(f.vy+ay)*.9;f.vz=(f.vz+az)*.9;
            double v2=f.vx*f.vx+f.vy*f.vy+f.vz*f.vz,max=s.scare>0?.36:.16;if(v2>max*max){double k=max/Math.sqrt(v2);f.vx*=k;f.vy*=k;f.vz*=k;}
            f.x+=f.vx;f.y+=f.vy;f.z+=f.vz;f.phase+=.6F+(float)Math.sqrt(v2)*3;
            if((s.age+i)%8==0&&!water(w,f.x,f.y,f.z)){f.x=f.px=s.x;f.y=f.py=s.y;f.z=f.pz=s.z;}
        }
    }
    private static void particles(ClientWorld w,Vec3d eye,int sea,boolean warm){
        // Neve marinha descendo, cintilações nas profundezas, algumas bolhas subindo em águas rasas e quentes.
        int depth=sea-MathHelper.floor(eye.y);
        if(R.nextInt(2)==0)w.addParticle(ParticleTypes.WHITE_ASH,eye.x+R.nextGaussian()*6,eye.y+R.nextGaussian()*4,eye.z+R.nextGaussian()*6,0,-.01,0);
        if(depth>22&&R.nextInt(5)==0)w.addParticle(ParticleTypes.GLOW,eye.x+R.nextGaussian()*7,eye.y+R.nextGaussian()*4,eye.z+R.nextGaussian()*7,0,.005,0);
        if(depth<18&&warm&&R.nextInt(6)==0)w.addParticle(ParticleTypes.BUBBLE,eye.x+R.nextGaussian()*5,eye.y-2-R.nextDouble()*3,eye.z+R.nextGaussian()*5,0,.08,0);
    }

    public static void render(WorldRenderContext ctx){
        if(SCHOOLS.isEmpty()&&FLOCKS.isEmpty()||world==null)return;
        var c=MinecraftClient.getInstance();float delta=ctx.tickCounter().getTickDelta(true);Vec3d cam=ctx.camera().getPos();
        var immediate=c.getBufferBuilders().getEntityVertexConsumers();VertexConsumer v=immediate.getBuffer(RenderLayer.getEntityCutoutNoCull(ATLAS));
        // Vértices relativos à câmera; a rotação da vista já está na pilha model-view, como nos outros efeitos do mundo.
        Matrix4f m=new Matrix4f();int sea=world.getSeaLevel();
        for(var s:SCHOOLS){
            if(sq(s.x-cam.x,s.y-cam.y,s.z-cam.z)>48*48)continue;
            int light=s.species==5?LightmapTextureManager.MAX_LIGHT_COORDINATE:WorldRenderer.getLightmapCoordinates(world,BlockPos.ofFloored(s.x,s.y,s.z));
            float u0=s.species<4?s.species*16:(s.species-4)*16,vSide=s.species<4?0:8,vTop=s.species<4?16:20;
            for(var f:s.fish){
                double x=MathHelper.lerp(delta,f.px,f.x)-cam.x,y=MathHelper.lerp(delta,f.py,f.y)-cam.y,z=MathHelper.lerp(delta,f.pz,f.z)-cam.z;
                double hx=f.vx,hz=f.vz,hl=Math.sqrt(hx*hx+hz*hz);if(hl<1e-4){hx=Math.cos(s.heading);hz=Math.sin(s.heading);hl=1;}
                float fx=(float)(hx/hl),fz=(float)(hz/hl),fy=(float)MathHelper.clamp(f.vy/Math.max(.02,hl),-.6,.6);
                float sx=-fz,sz=fx;float len=f.size,hgt=f.size*.5F,wag=MathHelper.sin(f.phase)*.06F*f.size*4;
                // Perfil lateral (cabeça primeiro na textura) e uma tira fina em cima, com a ponta da cauda balançada pelo abano.
                quad(v,m,light,x,y,z,fx,fy,fz,0,1,0,sx,0,sz,len,hgt,wag,u0,vSide,8);
                quad(v,m,light,x,y,z,fx,fy,fz,sx,0,sz,0,1,0,len,hgt*.5F,0,u0,vTop,4);
            }
        }
        for(var f:FLOCKS){
            int light=WorldRenderer.getLightmapCoordinates(world,BlockPos.ofFloored(f.cx,f.y,f.cz));long t=world.getTime();
            for(int i=0;i<f.n;i++){
                double a=f.phase[i]+f.speed[i]*delta;double x=f.cx+Math.cos(a)*f.radius[i]-cam.x,y=f.y+f.height[i]+Math.sin(a*2)*1.2-cam.y,z=f.cz+Math.sin(a)*f.radius[i]-cam.z;
                float dir=Math.signum(f.speed[i]);float fx=(float)(-Math.sin(a)*dir),fz=(float)(Math.cos(a)*dir),sx=-fz,sz=fx;
                // As gaivotas planam na maior parte do tempo, com algumas batidas de asa de vez em quando.
                float beat=((t+i*37)%120)<30?MathHelper.sin((t+delta+i)*.9F)*.6F:.12F;
                quad(v,m,light,x,y,z,fx,0,fz,0,1,0,sx,0,sz,.55F,.28F,0,32,8,8);
                wing(v,m,light,x,y+.04,z,fx,fz,sx,sz,beat,1);wing(v,m,light,x,y+.04,z,fx,fz,sx,sz,beat,-1);
            }
        }
        immediate.draw(RenderLayer.getEntityCutoutNoCull(ATLAS));
    }
    /** Um quad centrado em (x,y,z) cobrindo `len` ao longo do eixo para a frente e `h` ao longo de `up`; o u da textura vai da cabeça (u0) à cauda. */
    private static void quad(VertexConsumer v,Matrix4f m,int light,double x,double y,double z,float fx,float fy,float fz,float ux,float uy,float uz,float nx,float ny,float nz,float len,float h,float wag,float u0,float v0,int vh){
        float hl=len/2,hh=h/2;float U0=u0/64F,U1=(u0+16)/64F,V0=v0/64F,V1=(v0+vh)/64F;
        float hx=(float)x+fx*hl,hy=(float)y+fy*hl,hz=(float)z+fz*hl,tx=(float)x-fx*hl+nx*wag,ty=(float)y-fy*hl,tz=(float)z-fz*hl+nz*wag;
        vert(v,m,hx+ux*hh,hy+uy*hh,hz+uz*hh,U0,V0,light,nx,ny,nz);vert(v,m,hx-ux*hh,hy-uy*hh,hz-uz*hh,U0,V1,light,nx,ny,nz);
        vert(v,m,tx-ux*hh,ty-uy*hh,tz-uz*hh,U1,V1,light,nx,ny,nz);vert(v,m,tx+ux*hh,ty+uy*hh,tz+uz*hh,U1,V0,light,nx,ny,nz);
    }
    private static void wing(VertexConsumer v,Matrix4f m,int light,double x,double y,double z,float fx,float fz,float sx,float sz,float beat,int side){
        float span=.5F,chord=.2F,cos=MathHelper.cos(beat),sin=MathHelper.sin(beat);
        float ox=sx*side*span*cos,oy=span*sin,oz=sz*side*span*cos;
        float ax=(float)x+fx*chord*.5F,az=(float)z+fz*chord*.5F,bx=(float)x-fx*chord*.5F,bz=(float)z-fz*chord*.5F;float yy=(float)y;
        vert(v,m,ax,yy,az,48/64F,9/64F,light,0,1,0);vert(v,m,bx,yy,bz,48/64F,14/64F,light,0,1,0);
        vert(v,m,bx+ox,yy+oy,bz+oz,1,14/64F,light,0,1,0);vert(v,m,ax+ox,yy+oy,az+oz,1,9/64F,light,0,1,0);
    }
    private static void vert(VertexConsumer v,Matrix4f m,float x,float y,float z,float u,float t,int light,float nx,float ny,float nz){
        v.vertex(m,x,y,z).color(-1).texture(u,t).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(nx,ny,nz);
    }
    private AmbientSea(){}
}
