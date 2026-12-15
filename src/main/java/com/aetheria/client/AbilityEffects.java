package com.aetheria.client;

import com.aetheria.character.AbilityFx;
import com.aetheria.client.config.ClientPreferences;
import com.aetheria.network.AbilityFxPayload;
import com.aetheria.util.AbilityMath;
import net.fabricmc.api.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.entity.Entity;
import net.minecraft.particle.*;
import net.minecraft.util.math.*;
import org.joml.Matrix4f;
import java.util.*;

/**
 * Modelos de efeito das habilidades do jogador, animados a cada frame a partir de uma única mensagem do servidor: anéis, avisos, arcos de arma,
 * projéteis (simulados a partir da velocidade de lançamento, gravidade incluída), raios, domos, sigilos, auras e vórtices.
 * Desenhados como luz aditiva, para que fiquem visíveis à noite e nunca escondam o alvo atrás deles.
 */
@Environment(EnvType.CLIENT)
public final class AbilityEffects {
    private static final class Fx {
        final AbilityFxPayload p;final double start;double end;Vec3d stopAt;
        /** Uma cor enviada depois que o efeito começou (um tornado assume a cor do elemento que engoliu); -1 mantém a própria. */
        int tint=-1;
        Fx(AbilityFxPayload p,double start){this.p=p;this.start=start;this.end=start+p.duration()+1;}
        int color(){return tint>=0?tint:p.color();}
    }
    private static final List<Fx> ACTIVE=new ArrayList<>();
    private static net.minecraft.client.world.ClientWorld world;
    private static long created;
    public static long created(){return created;}
    public static int active(){return ACTIVE.size();}
    public static void init(){
        ClientPlayNetworking.registerGlobalReceiver(AbilityFxPayload.ID,(p,ctx)->ctx.client().execute(()->receive(p)));
        ClientTickEvents.END_CLIENT_TICK.register(AbilityEffects::tick);
        WorldRenderEvents.AFTER_TRANSLUCENT.register(AbilityEffects::render);
        ClientPlayConnectionEvents.DISCONNECT.register((h,c)->{ACTIVE.clear();world=null;});
    }
    static void receive(AbilityFxPayload p){
        var c=MinecraftClient.getInstance();if(c.world==null)return;if(world!=c.world){ACTIVE.clear();world=c.world;}
        double now=c.world.getTime();
        if(p.kind()==AbilityFx.RECOLOR){for(var f:ACTIVE)if(f.p.id()==p.id()&&p.id()!=0)f.tint=p.color()&0xFFFFFF;return;}
        if(p.kind()==AbilityFx.END){for(var f:ACTIVE)if(f.p.id()==p.id()&&f.end>now+1){f.end=now+1;f.stopAt=p.from();}add(new AbilityFxPayload(AbilityFx.BURST,0,-1,p.from(),p.from(),p.radius(),p.color(),0,0,10),now);return;}
        add(p,now);
    }
    private static void add(AbilityFxPayload p,double now){
        // Os projéteis já andaram um passo no servidor no tick em que foram lançados.
        if(ACTIVE.size()>=160)ACTIVE.removeFirst();ACTIVE.add(new Fx(p,p.kind()==AbilityFx.ORB?now-1:now));created++;
        if(p.kind()==AbilityFx.BURST)sparks(p.from(),p.color(),(int)Math.min(14,4+p.radius()*4),.35*Math.max(.6,p.radius()));
    }
    private static void sparks(Vec3d at,int rgb,int count,double speed){
        var c=MinecraftClient.getInstance();if(c.world==null||ClientPreferences.get().reducedMotion)return;var r=c.world.random;
        var dust=new DustParticleEffect(new org.joml.Vector3f(((rgb>>16)&255)/255F,((rgb>>8)&255)/255F,(rgb&255)/255F),1.1F);
        for(int i=0;i<count;i++){c.world.addParticle(i%3==0?ParticleTypes.END_ROD:dust,at.x,at.y,at.z,(r.nextDouble()-.5)*speed,r.nextDouble()*speed*.7,(r.nextDouble()-.5)*speed);}
    }
    /** Rastros e partículas; as formas sólidas são desenhadas a cada frame em {@link #render}. */
    private static void tick(MinecraftClient c){
        if(c.world==null||c.world!=world){ACTIVE.clear();world=c.world;return;}
        if(c.isPaused())return;double now=c.world.getTime();ACTIVE.removeIf(f->now>=f.end);
        if(ClientPreferences.get().reducedMotion)return;var r=c.world.random;
        for(var f:ACTIVE){var p=f.p;double age=now-f.start;
            if(p.kind()==AbilityFx.ORB&&age>=0){Vec3d at=orbPos(p,age);
                ParticleEffect trail=switch(p.style()){case AbilityFx.ORB_STORM->ParticleTypes.ELECTRIC_SPARK;case AbilityFx.ORB_FLASK->ParticleTypes.EFFECT;case AbilityFx.ORB_NEEDLE,AbilityFx.ORB_SPEAR->ParticleTypes.CRIT;default->ParticleTypes.END_ROD;};
                if(r.nextFloat()<.7F)c.world.addParticle(trail,at.x,at.y,at.z,(r.nextDouble()-.5)*.03,(r.nextDouble()-.5)*.03,(r.nextDouble()-.5)*.03);}
            if(p.kind()==AbilityFx.AURA&&r.nextFloat()<.45F){Vec3d at=anchor(p,1);double a=r.nextDouble()*Math.PI*2,rad=p.radius()*(.4+r.nextDouble()*.7);
                ParticleEffect mote=switch(p.style()){case 1->ParticleTypes.HAPPY_VILLAGER;case 2->ParticleTypes.NOTE;case 3->ParticleTypes.ELECTRIC_SPARK;case 4->ParticleTypes.FLAME;case 5->ParticleTypes.SPORE_BLOSSOM_AIR;case 6->ParticleTypes.SNEEZE;case AbilityFx.AURA_WOLF->ParticleTypes.WHITE_ASH;default->ParticleTypes.ENCHANT;};
                c.world.addParticle(mote,at.x+Math.cos(a)*rad,at.y+.2+r.nextDouble()*1.6,at.z+Math.sin(a)*rad,0,p.style()==4?.03:.02,0);}
            if(p.kind()==AbilityFx.PILLAR&&p.style()==1&&age>=0&&age<2)sparks(p.from(),p.color(),8,.5);
            if(p.kind()==AbilityFx.WAVE&&age>=0){
                Vec3d at=p.entity()>=0?anchor(p,1):p.from().add(p.to().multiply(age));double half=p.radius();Vec3d v=p.to();double l=Math.max(1e-6,Math.hypot(v.x,v.z));
                for(int i=0;i<2;i++){double s=(r.nextDouble()*2-1)*half;c.world.addParticle(r.nextBoolean()?ParticleTypes.SPLASH:ParticleTypes.BUBBLE_POP,at.x-v.z/l*s,at.y+.3+r.nextDouble()*(p.style()==1?.8:2),at.z+v.x/l*s,v.x*.4,.08,v.z*.4);}
            }
            if(p.kind()==AbilityFx.TORNADO&&age>=0&&r.nextFloat()<.8F){
                Vec3d at=p.entity()>=0?anchor(p,1):p.from().add(p.to().multiply(age));double a=r.nextDouble()*Math.PI*2,h=r.nextDouble()*(p.style()==2?.6:p.radius()*2.4),rad=p.radius()*(p.style()==2?r.nextDouble():.25+.75*h/Math.max(1,p.radius()*2.4));
                c.world.addParticle(p.style()==2?ParticleTypes.SPLASH:ParticleTypes.CLOUD,at.x+Math.cos(a)*rad,at.y+.1+h,at.z+Math.sin(a)*rad,-Math.sin(a)*.12,p.style()==2?.02:.06,Math.cos(a)*.12);
            }
            if(p.kind()==AbilityFx.JET&&age>=0&&p.entity()>=0&&world.getEntityById(p.entity()) instanceof Entity caster){
                Vec3d look=caster.getRotationVec(1),o=caster.getEyePos().add(look.multiply(.6));double t=r.nextDouble();Vec3d at=o.add(look.multiply(p.radius()*t));double s=p.radius()*.28*t;
                c.world.addParticle(r.nextInt(3)==0?ParticleTypes.SMALL_FLAME:ParticleTypes.FLAME,at.x+(r.nextDouble()-.5)*s,at.y+(r.nextDouble()-.5)*s,at.z+(r.nextDouble()-.5)*s,look.x*.25,look.y*.25+.01,look.z*.25);
            }
            if(p.kind()==AbilityFx.VORTEX&&p.style()==2&&r.nextFloat()<.3F){double a=r.nextDouble()*Math.PI*2,rad=r.nextDouble()*p.radius();c.world.addParticle(ParticleTypes.CLOUD,p.from().x+Math.cos(a)*rad,p.from().y,p.from().z+Math.sin(a)*rad,0,-.01,0);}
        }
    }
    /** Onde o efeito está ancorado neste frame: na sua entidade (interpolada), senão onde foi enviado. */
    private static Vec3d anchor(AbilityFxPayload p,float delta){
        if(p.entity()>=0&&world!=null){Entity e=world.getEntityById(p.entity());if(e!=null)return e.getLerpedPos(delta);}
        return p.from();
    }
    /** Mesma integração do servidor: a posição avança pela velocidade, a velocidade perde gravidade a cada tick; interpolação dentro do tick. */
    static Vec3d orbPos(AbilityFxPayload p,double age){
        Vec3d v=p.to();if(p.style()!=AbilityFx.ORB_FLASK)return p.from().add(v.multiply(age));
        double g=AbilityMath.FLASK_GRAVITY;int k=(int)Math.floor(Math.max(0,age));double f=age-k;
        Vec3d at=p.from().add(v.multiply(k)).add(0,-g*k*(k-1)/2.0,0);Vec3d vel=v.add(0,-g*k,0);return at.add(vel.multiply(f));
    }
    private static void render(WorldRenderContext ctx){
        if(ACTIVE.isEmpty()||world==null)return;
        var c=MinecraftClient.getInstance();float delta=ctx.tickCounter().getTickDelta(true);double now=world.getTime()+delta;Vec3d cam=ctx.camera().getPos();
        var immediate=c.getBufferBuilders().getEntityVertexConsumers();VertexConsumer v=immediate.getBuffer(RenderLayer.getLightning());
        // Os vértices são relativos à câmera; a rotação da visão já está na pilha model-view enquanto o mundo é desenhado.
        Matrix4f m=new Matrix4f();var g=new G(v,m,cam);boolean calm=ClientPreferences.get().reducedMotion;
        ElementFx.begin(ctx);var wolves=new ArrayList<Runnable>(0);
        for(var f:ACTIVE){double age=now-f.start;if(age<0||now>f.end)continue;var p=f.p;float life=Math.max(1,p.duration());float k=(float)Math.clamp(age/life,0,1);int rgb=f.color();
            // Nada é desenhado para um efeito a cem blocos de distância.
            if(p.from().squaredDistanceTo(cam)>RANGE*RANGE&&p.entity()<0)continue;
            switch(p.kind()){
                case AbilityFx.RING->{float e=1-(1-k)*(1-k);float a=(1-k)*(1-k)*.9F;g.ring(p.from(),p.radius()*e,.12+.3*(1-k),rgb,a,48);g.ring(p.from(),p.radius()*e*.92,.05,0xFFFFFF,a*.6F,48);ElementFx.ringExtra(p.from(),p.radius()*e,rgb,a,now);}
                case AbilityFx.TELEGRAPH->{double fill=Math.max(1,p.delay());
                    if(age<fill){float f2=(float)(age/fill);float pulse=calm?1:.75F+.25F*MathHelper.sin((float)now*.9F);
                        g.ring(p.from(),p.radius(),.09,rgb,.65F*pulse,48);g.disc(p.from(),p.radius()*f2,rgb,.08F,.32F,32);g.ring(p.from(),p.radius()*f2,.12,0xFFFFFF,.55F,48);
                        for(int i=0;i<4;i++){double ang=i*Math.PI/2+now*.05;g.groundLine(p.from().add(Math.cos(ang)*p.radius()*.86,0,Math.sin(ang)*p.radius()*.86),p.from().add(Math.cos(ang)*p.radius()*1.06,0,Math.sin(ang)*p.radius()*1.06),.05,rgb,.8F);}}
                    else{float t=(float)Math.clamp((age-fill)/Math.max(1,life-fill),0,1);float a=(1-t)*(1-t);g.disc(p.from(),p.radius(),rgb,.55F*a,.2F*a,32);g.ring(p.from(),p.radius()*(1+.25*t),.3,0xFFFFFF,a,48);}}
                case AbilityFx.SLASH->slash(g,p,anchor(p,delta),k,age);
                case AbilityFx.ORB->{Vec3d at=f.stopAt!=null&&now>=f.end-1.0001?f.stopAt:orbPos(p,age);if(p.style()>=AbilityFx.ORB_WINDBLADE)ElementFx.orb(at,p.to(),Math.max(.08F,p.radius()),rgb,p.style(),now);else orb(g,p,at,age,now);}
                case AbilityFx.BEAM->{float a=(1-k);if(p.style()==1)g.lightning(p.from(),p.to(),p.radius(),rgb,a,(long)(Math.floor(now/2)*31+p.from().hashCode()));else{g.ribbon(p.from(),p.to(),p.radius()*2.4,rgb,.35F*a);g.ribbon(p.from(),p.to(),p.radius(),0xFFFFFF,.9F*a);}}
                case AbilityFx.PILLAR->{if(p.style()>=3)ElementFx.pillar(p.from(),p.radius(),rgb,p.style(),age,k,now);else pillar(g,p,age,k,now);}
                case AbilityFx.DOME->{float a=Math.min(1,(float)age/3F)*Math.min(1,(float)(f.end-now)/5F);dome(g,anchor(p,delta),p.radius(),rgb,a,p.style(),now);}
                case AbilityFx.STREAK->{float a=(1-k)*(1-k);if(p.style()==1)g.lightning(p.from(),p.to(),p.radius()*.5,rgb,a,(long)(Math.floor(now/2)*17+p.to().hashCode()));g.ribbon(p.from(),p.to(),p.radius()*(1-k*.6),rgb,.45F*a);g.ribbon(p.from(),p.to(),p.radius()*.3,0xFFFFFF,.7F*a);}
                case AbilityFx.SIGIL->{float a=Math.min(1,(float)age/4F)*Math.min(1,(float)(f.end-now)/6F);double scale=.6+.4*Math.min(1,age/4);sigil(g,anchor(p,delta).add(0,.04,0),p.radius()*scale,rgb,a,p.style(),now);}
                case AbilityFx.AURA->{float a=Math.min(1,(float)age/4F)*Math.min(1,(float)(f.end-now)/6F);if(p.style()==AbilityFx.AURA_WOLF){Entity e=p.entity()<0?null:world.getEntityById(p.entity());aura(g,anchor(p,delta),p.radius(),rgb,a*.6F,0,now);if(e!=null)wolves.add(()->SpectralWolf.draw(e,e.getLerpedPos(delta),cam,rgb,.62F*a,age,delta,immediate));}
                    else if(p.style()>=6)ElementFx.orbiters(anchor(p,delta),p.radius(),rgb,p.style(),a,now);else aura(g,anchor(p,delta),p.radius(),rgb,a,p.style(),now);}
                case AbilityFx.BURST->{float e=1-(1-k)*(1-k)*(1-k);float a=(1-k)*(1-k);g.flare(p.from(),(float)(p.radius()*(.35+.8*e)),rgb,0xFFFFFF,a);g.ring(p.from().add(0,-.3,0),p.radius()*1.2*e,.15,rgb,a*.7F,32);ElementFx.burstExtra(p.from(),p.radius()*(.5+.6*e),rgb,a,now);}
                case AbilityFx.VORTEX->vortex(g,p,p.entity()>=0?anchor(p,delta).add(0,.2,0):p.from(),age,k,now);
                case AbilityFx.FISSURE->ElementFx.fissure(p.from(),p.to(),p.radius(),rgb,p.style(),Math.max(1,p.delay()),age,k,now);
                case AbilityFx.WAVE->{Vec3d at=p.entity()>=0?anchor(p,delta):f.stopAt!=null?f.stopAt:p.from().add(p.to().multiply(age));ElementFx.wave(at,p.to(),p.radius(),rgb,p.style(),age,k,now,life);}
                case AbilityFx.ARC->{Vec3d o=p.entity()>=0?anchor(p,delta).add(0,1.05,0):p.from();ElementFx.arc(o,p.to().subtract(p.from()),p.radius(),rgb,p.style(),p.delay(),k,age,now);}
                case AbilityFx.TORNADO->{Vec3d at=p.entity()>=0?anchor(p,delta):f.stopAt!=null?f.stopAt:p.from().add(p.to().multiply(age));ElementFx.tornado(at,p.radius(),rgb,p.style(),age,now,life,calm);}
                case AbilityFx.JET->{
                    // Relido a cada frame: o jato segue para onde quer que o conjurador esteja olhando agora.
                    Entity caster=p.entity()>=0?world.getEntityById(p.entity()):null;
                    Vec3d look=caster==null?p.to().subtract(p.from()):caster.getRotationVec(delta),o=caster==null?p.from():caster.getCameraPosVec(delta).add(0,-.25,0).add(look.multiply(.7));
                    ElementFx.jet(o,look,p.radius(),rgb,p.style(),age,now,life);
                }
                case AbilityFx.REACTION->ElementFx.reaction(p.from(),p.radius(),rgb,p.style(),k,now);
                case AbilityFx.RIFT->ElementFx.rift(p.from(),p.to(),p.radius(),rgb,k,age,now,calm);
                case AbilityFx.CRACKS->{if(p.style()==2)ElementFx.gather(anchor(p,delta),p.radius(),rgb,k,now);else ElementFx.cracks(p.from(),p.radius(),rgb,p.style(),age,life);}
                default->{}
            }
        }
        immediate.draw(RenderLayer.getLightning());
        // Drawn after the light shapes: asking the shared buffers for another layer would end theirs halfway.
        if(!wolves.isEmpty()){wolves.forEach(Runnable::run);immediate.draw();}
        ElementFx.end();
    }
    private static final double RANGE=96;
    private static void slash(G g,AbilityFxPayload p,Vec3d base,float k,double age){
        Vec3d o=p.entity()>=0?base.add(0,1.0,0):p.from();
        Vec3d fwd=p.to().subtract(p.from());fwd=fwd.lengthSquared()<1e-6?new Vec3d(0,0,1):fwd.normalize();Vec3d flat=new Vec3d(fwd.x,0,fwd.z);flat=flat.lengthSquared()<1e-6?new Vec3d(0,0,1):flat.normalize();
        Vec3d side=flat.crossProduct(new Vec3d(0,1,0)).normalize();double r=Math.max(1,p.radius());int rgb=p.color();float fade=k<.5F?1:1-(k-.5F)/.5F;
        switch(p.style()){
            case AbilityFx.SOUND_CONE->{for(int i=0;i<3;i++){double t=(k*1.6+i/3.0)%1;double rr=r*t;g.arc(o.add(0,-.3,0),flat,side,rr*.92,rr,Math.toRadians(-45),Math.toRadians(45),rgb,(float)(1-t)*fade*.8F,0,24);}}
            case AbilityFx.THRUST->{double reach=r*Math.min(1,k*3.2);Vec3d tip=o.add(fwd.multiply(.4+reach));g.ribbon(o.add(fwd.multiply(.4)),tip,.22F*fade,rgb,.5F*fade);g.ribbon(o.add(fwd.multiply(.4)),tip,.07F,0xFFFFFF,.9F*fade);g.flare(tip,.45F*fade,rgb,0xFFFFFF,fade);}
            default->{
                Vec3d u,w;double from,to,trail;
                switch(p.style()){
                    case AbilityFx.OVERHEAD->{u=flat;w=new Vec3d(0,1,0);from=Math.toRadians(110);to=Math.toRadians(-35);trail=Math.toRadians(100);}
                    case AbilityFx.SPIN->{u=flat;w=side.multiply(-1);from=0;to=Math.PI*2;trail=Math.toRadians(220);}
                    case AbilityFx.SWEEP_LEFT->{u=flat;w=side.multiply(-1).add(0,.25,0).normalize();from=Math.toRadians(-80);to=Math.toRadians(80);trail=Math.toRadians(120);}
                    default->{u=flat;w=side.add(0,-.25,0).normalize();from=Math.toRadians(-80);to=Math.toRadians(80);trail=Math.toRadians(120);}
                }
                // A ponta da lâmina varre rápido, desacelerando no fim; um rastro que afina e esmaece vem atrás.
                float h=1-(1-Math.min(1,k/.45F))*(1-Math.min(1,k/.45F));double head=from+(to-from)*h;double tail=from+(to-from)*Math.max(0,h-trail/Math.abs(to-from));
                Vec3d c=p.style()==AbilityFx.SPIN?o.add(0,-.2,0):o.add(flat.multiply(.2));
                g.arc(c,u,w,r*.35,r,tail,head,rgb,.55F*fade,1,28);g.arc(c,u,w,r*.86,r*1.02,tail,head,0xFFFFFF,.85F*fade,1,28);
                // Uma borda texturizada brilhante acompanha a ponta do golpe.
                if(p.style()!=AbilityFx.SPIN&&k<.6F){Vec3d lead=u.multiply(Math.cos(head)).add(w.multiply(Math.sin(head))),across=lead.crossProduct(u.crossProduct(w)).normalize();ElementFx.slashExtra(c,lead,across,r,rgb,fade*(1-k/.6F));}
            }
        }
    }
    private static void orb(G g,AbilityFxPayload p,Vec3d at,double age,double now){
        int rgb=p.color();float size=Math.max(.08F,p.radius());
        Vec3d back=orbPos(p,Math.max(0,age-3)),mid=orbPos(p,Math.max(0,age-1.5));
        switch(p.style()){
            case AbilityFx.ORB_NEEDLE->{Vec3d tail=orbPos(p,Math.max(0,age-1.4));g.ribbon(tail,at,.07F,rgb,.6F);g.ribbon(tail,at,.025F,0xFFFFFF,.95F);g.flare(at,size*.8F,rgb,0xFFFFFF,.8F);}
            case AbilityFx.ORB_SPEAR->{Vec3d dir=at.subtract(orbPos(p,Math.max(0,age-.5)));dir=dir.lengthSquared()<1e-6?p.to().normalize():dir.normalize();g.ribbon(at.subtract(dir.multiply(1.6)),at,.05F,0xE6DCC0,.9F);g.ribbon(at.subtract(dir.multiply(1.6)),at,.12F,rgb,.35F);g.flare(at,.3F,rgb,0xFFFFFF,.8F);}
            case AbilityFx.ORB_FLASK->{g.ribbon(back,mid,size*.35F,rgb,.25F);g.ribbon(mid,at,size*.45F,rgb,.4F);g.flare(at,size*1.4F,rgb,0xFFFFFF,.9F);g.flare(at.add(0,size*.6,0),size*.5F,0xFFFFFF,rgb,.6F);}
            case AbilityFx.ORB_STORM->{g.flare(at,size*1.6F,rgb,0xFFFFFF,.9F);long seed=(long)Math.floor(now/2)*13+p.id();var r=new Random(seed);
                for(int i=0;i<4;i++){Vec3d d=new Vec3d(r.nextGaussian(),r.nextGaussian(),r.nextGaussian()).normalize().multiply(size*2.2);g.lightning(at,at.add(d),.05,rgb,.9F,seed+i);}}
            default->{g.ribbon(back,mid,size*.45F,rgb,.25F);g.ribbon(mid,at,size*.6F,rgb,.5F);g.flare(at,size*1.5F,rgb,0xFFFFFF,1);}
        }
    }
    private static void pillar(G g,AbilityFxPayload p,double age,float k,double now){
        int rgb=p.color();Vec3d at=p.from();
        switch(p.style()){
            case 1->{float a=age<3?1:(1-k);g.lightning(at.add(0,18,0),at,.18+p.radius()*.2,rgb,a,(long)(Math.floor(now/1.5)*7+at.hashCode()));g.ribbon(at.add(0,18,0),at,p.radius()*1.2F*a,rgb,.15F*a);g.flare(at.add(0,.3,0),(float)p.radius()*2.2F*a,rgb,0xFFFFFF,a);g.disc(at,p.radius()*2,rgb,.5F*a,0,24);}
            case 2->{float fall=Math.min(1,k/.3F);Vec3d tip=at.add(0,10*(1-fall),0);g.ribbon(tip.add(0,1.8,0),tip,.06F,0xE6DCC0,1);g.ribbon(tip.add(0,4,0),tip,.18F,rgb,.4F);if(fall>=1){float a=1-(k-.3F)/.7F;g.flare(at.add(0,.3,0),1.1F*a,rgb,0xFFFFFF,a);}}
            default->{float a=Math.min(1,(float)age/3F)*(1-k*k);double h=3.2+p.radius();g.ribbon(at,at.add(0,h,0),(float)p.radius()*1.3F,rgb,.25F*a);g.ribbon(at,at.add(0,h,0),(float)p.radius()*.45F,0xFFFFFF,.55F*a);g.ring(at,p.radius()*1.3,.12,rgb,.7F*a,32);}
        }
    }
    private static void dome(G g,Vec3d c,double r,int rgb,float a,int style,double now){
        if(a<=.01F)return;Vec3d center=c.add(0,style==1?0:Math.min(1,r*.6),0);double spin=now*(style==2?.02:.05);float pulse=.8F+.2F*MathHelper.sin((float)now*.25F);
        int lats=style==1?2:3;for(int i=0;i<lats;i++){double lat=style==1?(i==0?.15:.55):(i-1)*.6;double rr=r*Math.cos(lat);g.circle(center.add(0,r*Math.sin(lat),0),new Vec3d(1,0,0),new Vec3d(0,0,1),rr,.035,rgb,.55F*a*pulse,40);}
        int ribs=style==2?4:3;for(int i=0;i<ribs;i++){double ang=spin+i*Math.PI/ribs;Vec3d u=new Vec3d(Math.cos(ang),0,Math.sin(ang));g.circle(center,u,new Vec3d(0,1,0),r,.03,rgb,.45F*a*pulse,40);}
        if(style==2)g.disc(c.add(0,.03,0),r,rgb,.05F*a,.18F*a,32);
    }
    private static void sigil(G g,Vec3d c,double r,int rgb,float a,int motif,double now){
        if(a<=.01F)return;double rot=now*.04;
        g.ring(c,r,.07,rgb,.8F*a,48);g.ring(c,r*.8,.04,rgb,.6F*a,48);g.disc(c,r,rgb,.05F*a,.12F*a,24);
        for(int i=0;i<12;i++){double ang=-rot*.5+i*Math.PI/6;g.groundLine(c.add(Math.cos(ang)*r*.82,0,Math.sin(ang)*r*.82),c.add(Math.cos(ang)*r*.96,0,Math.sin(ang)*r*.96),.03,rgb,.7F*a);}
        switch(motif){
            case 6->ElementFx.earthSigil(c,r,rgb,a,now);
            case 1->{for(int i=0;i<2;i++){double ang=now*(i==0?.03:.25);double len=r*(i==0?.45:.68);g.groundLine(c,c.add(Math.cos(ang)*len,0,Math.sin(ang)*len),i==0?.06:.035,0xFFFFFF,.85F*a);}g.ring(c,r*.12,.05,0xFFFFFF,.8F*a,16);}
            case 2->{Vec3d prev=null;for(int i=0;i<=48;i++){double ang=rot+i*Math.PI/24;double rr=r*(.55+.08*Math.sin(i*Math.PI/4+now*.3));Vec3d pt=c.add(Math.cos(ang)*rr,0,Math.sin(ang)*rr);if(prev!=null)g.groundLine(prev,pt,.035,rgb,.8F*a);prev=pt;}}
            case 3->{Vec3d prev=null;for(int i=0;i<=24;i++){double ang=rot*2+i*Math.PI/12;double rr=r*(i%2==0?.48:.66);Vec3d pt=c.add(Math.cos(ang)*rr,0,Math.sin(ang)*rr);if(prev!=null)g.groundLine(prev,pt,.035,0xFFFFFF,.75F*a);prev=pt;}}
            default->{int points=motif==4?6:motif==5?7:5,step=motif==5?3:2;for(int i=0;i<points;i++){double a0=rot+i*2*Math.PI/points,a1=rot+(i+step)*2*Math.PI/points;g.groundLine(c.add(Math.cos(a0)*r*.78,0,Math.sin(a0)*r*.78),c.add(Math.cos(a1)*r*.78,0,Math.sin(a1)*r*.78),.04,rgb,.85F*a);}}
        }
    }
    private static void aura(G g,Vec3d c,double r,int rgb,float a,int style,double now){
        if(a<=.01F)return;int motes=style==2?6:8;double spin=now*(style==3?.25:.09);
        for(int i=0;i<motes;i++){double ang=spin+i*Math.PI*2/motes;double h=style==1?((now*.06+i/(double)motes)%1)*2.1:.9+.6*Math.sin(now*.15+i);double rr=style==1?r*.8:r*(.9+.1*Math.sin(now*.2+i));
            Vec3d at=c.add(Math.cos(ang)*rr,h,Math.sin(ang)*rr);float s=style==2?.22F:.14F;g.flare(at,s,i%2==0?rgb:0xFFFFFF,rgb,.85F*a);
            if(style==3&&((long)(now/2)+i)%3==0){Vec3d next=c.add(Math.cos(ang+.7)*rr,h+.3,Math.sin(ang+.7)*rr);g.lightning(at,next,.03,rgb,.9F*a,(long)(now/2)*5+i);}}
        if(style!=1)g.ring(c.add(0,.05,0),Math.max(.6,r*(style==0||style==3?1:.8)),.05,rgb,.35F*a,32);
    }
    private static void vortex(G g,AbilityFxPayload p,Vec3d c,double age,float k,double now){
        int rgb=p.color();double r=p.radius();float a=Math.min(1,(float)age/3F)*(1-k*k*k);
        switch(p.style()){
            case 1->{for(int i=0;i<4;i++){double t=((age*.08)+i/4.0)%1;g.ring(c.add(0,t*3.2,0),r*(1-t*.6),.06,rgb,(float)(1-t)*.8F*a,32);}}
            case 2->{for(int arm=0;arm<4;arm++){Vec3d prev=null;for(int i=0;i<=20;i++){double t=i/20.0;double ang=now*.03+arm*Math.PI/2+t*3.4;Vec3d pt=c.add(Math.cos(ang)*r*t,-t*.4,Math.sin(ang)*r*t);if(prev!=null)g.ribbon(prev,pt,(float)(.35*(1-t)+.1),rgb,.22F*a);prev=pt;}}if((long)now%9<1)g.flare(c,(float)r*.8F,rgb,0xFFFFFF,.3F*a);}
            default->{double shrink=1-k*.7;for(int arm=0;arm<3;arm++){Vec3d prev=null;for(int i=0;i<=24;i++){double t=i/24.0;double ang=-now*.35+arm*Math.PI*2/3+t*4.2;Vec3d pt=c.add(Math.cos(ang)*r*shrink*(1-t*.85),.1+t*1.2,Math.sin(ang)*r*shrink*(1-t*.85));if(prev!=null)g.ribbon(prev,pt,.09F,rgb,.6F*a*(float)(1-t*.5));prev=pt;}}g.ring(c,r*shrink,.08,rgb,.5F*a,40);}
        }
    }
    /** Geometria em coordenadas relativas à câmera, com duas faces para que toda forma apareça dos dois lados. */
    private static final class G {
        final VertexConsumer v;final Matrix4f m;final Vec3d cam;
        G(VertexConsumer v,Matrix4f m,Vec3d cam){this.v=v;this.m=m;this.cam=cam;}
        private Vec3d rel(Vec3d p){return p.subtract(cam);}
        /** Faixa voltada para a câmera de a até b, brilhante no eixo e transparente nas bordas. */
        void ribbon(Vec3d wa,Vec3d wb,double half,int rgb,float alpha){
            if(half<=.001||alpha<=.01F)return;Vec3d a=rel(wa),b=rel(wb);Vec3d dir=b.subtract(a),side=dir.crossProduct(a.add(b).multiply(.5));
            if(side.lengthSquared()<1e-10)return;side=side.normalize().multiply(half);int mid=argb(alpha,rgb),edge=argb(0,rgb);
            quad(a.add(side),b.add(side),b,a,edge,edge,mid,mid);quad(a,b,b.subtract(side),a.subtract(side),mid,mid,edge,edge);
        }
        void flare(Vec3d wat,float size,int glow,int core,float alpha){
            if(size<=.01F||alpha<=.01F)return;Vec3d at=rel(wat);Vec3d view=at.lengthSquared()<1e-6?new Vec3d(0,0,1):at.normalize(),up=Math.abs(view.y)>.95?new Vec3d(1,0,0):new Vec3d(0,1,0);
            Vec3d s=view.crossProduct(up).normalize(),u=s.crossProduct(view).normalize();
            for(int i=0;i<2;i++){float r=size*(i==0?1:.4F);int rgb=i==0?glow:core,mid=argb(alpha*(i==0?.55F:1),rgb),edge=argb(0,rgb);
                for(int k=0;k<8;k++){double a0=k*Math.PI/4,a1=(k+1)*Math.PI/4;Vec3d p0=at.add(s.multiply(Math.cos(a0)*r)).add(u.multiply(Math.sin(a0)*r)),p1=at.add(s.multiply(Math.cos(a1)*r)).add(u.multiply(Math.sin(a1)*r));quad(at,p0,p1,at,mid,edge,edge,mid);}}
        }
        /** Anel plano no plano do chão (y de c): brilhante no raio do meio. */
        void ring(Vec3d wc,double r,double width,int rgb,float alpha,int segments){
            if(r<=.02||alpha<=.01F)return;Vec3d c=rel(wc);double in=Math.max(0,r-width),out=r+width;int mid=argb(alpha,rgb),edge=argb(0,rgb);
            for(int i=0;i<segments;i++){double a0=i*Math.PI*2/segments,a1=(i+1)*Math.PI*2/segments;double c0=Math.cos(a0),s0=Math.sin(a0),c1=Math.cos(a1),s1=Math.sin(a1);
                Vec3d i0=c.add(c0*in,0,s0*in),i1=c.add(c1*in,0,s1*in),m0=c.add(c0*r,0,s0*r),m1=c.add(c1*r,0,s1*r),o0=c.add(c0*out,0,s0*out),o1=c.add(c1*out,0,s1*out);
                quad(i0,m0,m1,i1,edge,mid,mid,edge);quad(m0,o0,o1,m1,mid,edge,edge,mid);}
        }
        void disc(Vec3d wc,double r,int rgb,float centre,float rim,int segments){
            if(r<=.02||centre<=.01F&&rim<=.01F)return;Vec3d c=rel(wc);int ci=argb(centre,rgb),ri=argb(rim,rgb);
            for(int i=0;i<segments;i++){double a0=i*Math.PI*2/segments,a1=(i+1)*Math.PI*2/segments;quad(c,c.add(Math.cos(a0)*r,0,Math.sin(a0)*r),c.add(Math.cos(a1)*r,0,Math.sin(a1)*r),c,ci,ri,ri,ci);}
        }
        /** Uma faixa fina deitada no chão entre dois pontos. */
        void groundLine(Vec3d wa,Vec3d wb,double half,int rgb,float alpha){
            Vec3d a=rel(wa),b=rel(wb);Vec3d d=b.subtract(a);Vec3d side=new Vec3d(-d.z,0,d.x);if(side.lengthSquared()<1e-10)return;side=side.normalize().multiply(half);int mid=argb(alpha,rgb),edge=argb(0,rgb);
            quad(a.add(side),b.add(side),b,a,edge,edge,mid,mid);quad(a,b,b.subtract(side),a.subtract(side),mid,mid,edge,edge);
        }
        /** Círculo no plano de u e w, desenhado como segmentos voltados para a câmera. */
        void circle(Vec3d c,Vec3d u,Vec3d w,double r,double half,int rgb,float alpha,int segments){
            Vec3d prev=null;for(int i=0;i<=segments;i++){double a=i*Math.PI*2/segments;Vec3d pt=c.add(u.multiply(Math.cos(a)*r)).add(w.multiply(Math.sin(a)*r));if(prev!=null)ribbon(prev,pt,half,rgb,alpha);prev=pt;}
        }
        /** Faixa em crescente entre os raios r1 e r2, do ângulo a0 (cauda, transparente) até a1 (ponta, brilhante). */
        void arc(Vec3d wc,Vec3d u,Vec3d w,double r1,double r2,double a0,double a1,int rgb,float alpha,int taper,int segments){
            if(alpha<=.01F||Math.abs(a1-a0)<1e-3)return;Vec3d c=rel(wc);
            for(int i=0;i<segments;i++){double t0=i/(double)segments,t1=(i+1)/(double)segments;double b0=a0+(a1-a0)*t0,b1=a0+(a1-a0)*t1;
                double in0=taper==1?r2-(r2-r1)*t0:r1,in1=taper==1?r2-(r2-r1)*t1:r1;
                Vec3d d0=u.multiply(Math.cos(b0)).add(w.multiply(Math.sin(b0))),d1=u.multiply(Math.cos(b1)).add(w.multiply(Math.sin(b1)));
                int c0=argb(alpha*(float)(t0*t0),rgb),c1=argb(alpha*(float)(t1*t1),rgb),e0=argb(alpha*(float)(t0*t0)*.15F,rgb),e1=argb(alpha*(float)(t1*t1)*.15F,rgb);
                quad(c.add(d0.multiply(in0)),c.add(d0.multiply(r2)),c.add(d1.multiply(r2)),c.add(d1.multiply(in1)),e0,c0,c1,e1);}
        }
        /** Raio irregular entre dois pontos; a semente muda a cada par de ticks para que ele crepite. */
        void lightning(Vec3d a,Vec3d b,double width,int rgb,float alpha,long seed){
            if(alpha<=.01F)return;var r=new Random(seed);double len=a.distanceTo(b);int n=Math.max(3,(int)(len*1.6));Vec3d d=b.subtract(a);Vec3d any=Math.abs(d.normalize().y)>.9?new Vec3d(1,0,0):new Vec3d(0,1,0);
            Vec3d s1=d.crossProduct(any).normalize(),s2=d.crossProduct(s1).normalize();Vec3d prev=a;double jag=Math.min(.6,len*.08);
            for(int i=1;i<=n;i++){double t=i/(double)n;Vec3d pt=i==n?b:a.add(d.multiply(t)).add(s1.multiply(r.nextGaussian()*jag)).add(s2.multiply(r.nextGaussian()*jag));
                ribbon(prev,pt,width*3,rgb,.3F*alpha);ribbon(prev,pt,width,0xFFFFFF,alpha);prev=pt;}
        }
        void quad(Vec3d p0,Vec3d p1,Vec3d p2,Vec3d p3,int c0,int c1,int c2,int c3){
            v.vertex(m,(float)p0.x,(float)p0.y,(float)p0.z).color(c0);v.vertex(m,(float)p1.x,(float)p1.y,(float)p1.z).color(c1);v.vertex(m,(float)p2.x,(float)p2.y,(float)p2.z).color(c2);v.vertex(m,(float)p3.x,(float)p3.y,(float)p3.z).color(c3);
            v.vertex(m,(float)p3.x,(float)p3.y,(float)p3.z).color(c3);v.vertex(m,(float)p2.x,(float)p2.y,(float)p2.z).color(c2);v.vertex(m,(float)p1.x,(float)p1.y,(float)p1.z).color(c1);v.vertex(m,(float)p0.x,(float)p0.y,(float)p0.z).color(c0);
        }
    }
    private static int argb(float alpha,int rgb){return (Math.clamp((int)(alpha*255),0,255)<<24)|(rgb&0xFFFFFF);}
    private AbilityEffects(){}
}
