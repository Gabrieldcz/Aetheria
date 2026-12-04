package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
import com.aetheria.network.CombatEffectPayload;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import java.util.*;

/**
 * Formas de feitiço 14-22 de {@link CombatEffectPayload}, desenhadas a cada frame como luz aditiva com texturas procedurais
 * originais (textures/effect): círculos de runa do elemento que se enchem até o momento do impacto, faixas, cunhas, ondas de choque,
 * cones, vórtices, erupções, cometas e ondulações no chão que viajam na mesma velocidade do dano. Nada aqui é entidade; o custo é de alguns quads por efeito, a lista tem
 * limite e efeitos distantes são pulados. Paletas: 0 arcana, 1 fogo, 2 maré, 3 seiva, 4 vazio, 5 gelo, 6 tempestade, 7 osso.
 */
public final class SpellFx {
    public static final int SIGIL=14,LANE=15,NOVA=16,CONE=17,VORTEX=18,PILLAR=19,COMET=20,WEDGE=21,REFUGE=22,RIPPLE=23;
    public static final int PALETTES=8;
    /** Por paleta: cor do brilho, cor do núcleo. LaserBeams usa a mesma tabela. */
    public static final int[][] COLORS={{0xA35CFF,0xF6EEFF},{0xFF6A1A,0xFFF2C8},{0x2EC4FF,0xE4FBFF},{0x6FE03A,0xF2FFD8},{0xB13CFF,0xFFC8F4},{0x8FDFFF,0xFFFFFF},{0xFFC93A,0xFFFBE0},{0xD9D0BC,0xFFFFFF}};
    static final ParticleEffect[] SPARK={ParticleTypes.END_ROD,ParticleTypes.FLAME,ParticleTypes.SPLASH,ParticleTypes.COMPOSTER,ParticleTypes.REVERSE_PORTAL,ParticleTypes.SNOWFLAKE,ParticleTypes.ELECTRIC_SPARK,ParticleTypes.WHITE_ASH};
    private static final ParticleEffect[] MOTE={ParticleTypes.WITCH,ParticleTypes.SMALL_FLAME,ParticleTypes.BUBBLE_POP,ParticleTypes.HAPPY_VILLAGER,ParticleTypes.PORTAL,ParticleTypes.ITEM_SNOWBALL,ParticleTypes.END_ROD,ParticleTypes.POOF};
    private static final int CAP=48;
    private static final double RANGE=96;
    private static final class Fx {
        final int shape,color;final long start;final float seed;
        Vec3d from,to,fromWas,toWas;float radius;long warnEnd,end;double moved=-100;
        Fx(int shape,int color,Vec3d from,Vec3d to,float radius,long start,long warnEnd,long end,float seed){this.shape=shape;this.color=color;this.from=fromWas=from;this.to=toWas=to;this.radius=radius;this.start=start;this.warnEnd=warnEnd;this.end=end;this.seed=seed;}
        /** Jatos (cones) deslizam até cada nova mira ao longo de quatro ticks em vez de pular. */
        Vec3d from(double now){double k=Math.clamp((now-moved)/4,0,1);return fromWas.lerp(from,k);}
        Vec3d to(double now){double k=Math.clamp((now-moved)/4,0,1);return toWas.lerp(to,k);}
    }
    private static final List<Fx> ACTIVE=new ArrayList<>();
    private static net.minecraft.client.world.ClientWorld world;

    // ---------------------------------------------------------------- camadas
    private static RenderLayer layer(String name){
        return RenderLayer.of("aetheria_fx_"+name,VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,VertexFormat.DrawMode.QUADS,1536,false,true,
            RenderLayer.MultiPhaseParameters.builder().program(RenderPhase.EYES_PROGRAM).texture(new RenderPhase.Texture(Identifier.of("aetheria","textures/effect/"+name+".png"),true,false))
                .transparency(RenderPhase.LIGHTNING_TRANSPARENCY).cull(RenderPhase.DISABLE_CULLING).writeMaskState(RenderPhase.COLOR_MASK).build(false));
    }
    public static final RenderLayer[] RING=new RenderLayer[PALETTES],INNER=new RenderLayer[PALETTES];
    public static final RenderLayer GLOW=layer("glow"),SHOCK=layer("shock"),FLARE=layer("flare"),SPIRAL=layer("spiral"),LANES=layer("lane"),STREAK=layer("streak");
    static{for(int i=0;i<PALETTES;i++){RING[i]=layer("sigil_"+i);INNER[i]=layer("inner_"+i);}}
    /** Um buffer por camada, desenhados juntos no fim: sem flush cada vez que um efeito troca de textura. */
    private static final VertexConsumerProvider.Immediate BUFFERS;
    static{
        var map=new LinkedHashMap<RenderLayer,BufferAllocator>();
        for(var l:RING)map.put(l,new BufferAllocator(1<<12));
        for(var l:INNER)map.put(l,new BufferAllocator(1<<12));
        for(var l:new RenderLayer[]{GLOW,SHOCK,FLARE,SPIRAL,LANES,STREAK})map.put(l,new BufferAllocator(1<<14));
        BUFFERS=VertexConsumerProvider.immediate(map,new BufferAllocator(1<<12));
    }
    public static int active(){return ACTIVE.size();}

    // ---------------------------------------------------------------- ciclo de vida
    static void receive(CombatEffectPayload p){
        var c=MinecraftClient.getInstance();if(c.world==null)return;
        if(world!=c.world){ACTIVE.clear();world=c.world;}
        long now=c.world.getTime();int color=Math.clamp(p.color(),0,PALETTES-1);
        for(var f:ACTIVE){
            if(f.shape!=p.shape()||f.color!=color||now>=f.end)continue;
            // Um sopro é remirado a cada poucos ticks: deslizar o mesmo cone até a nova mira e mantê-lo vivo.
            if(p.shape()==CONE&&f.from.squaredDistanceTo(p.from())<36){f.fromWas=f.from(now);f.toWas=f.to(now);f.from=p.from();f.to=p.to();f.radius=p.radius();f.moved=now;f.end=Math.max(f.end,now+p.lifetime());return;}
            // Os avisos são reenviados enquanto estão comprometidos: manter o relógio do primeiro, seguir o novo prazo.
            if(p.warning()>0&&now<f.warnEnd&&f.from.squaredDistanceTo(p.from())<.25&&f.to.squaredDistanceTo(p.to())<.25&&Math.abs(f.radius-p.radius())<.15){f.warnEnd=now+p.warning();f.end=now+Math.max(p.lifetime(),p.warning()+1);return;}
        }
        if(ACTIVE.size()>=CAP)ACTIVE.removeFirst();
        ACTIVE.add(new Fx(p.shape(),color,p.from(),p.to(),p.radius(),now,now+p.warning(),now+Math.max(p.lifetime(),p.warning()+1),c.world.random.nextFloat()*6.28F));
        if(p.shape()==NOVA&&p.warning()==0)shake(c,p.from(),p.radius());
    }
    /** Impactos pesados sacodem a câmera de quem está perto deles, menos com a distância. */
    private static void shake(MinecraftClient c,Vec3d at,float radius){
        if(c.player==null||radius<2)return;
        double d=Math.sqrt(c.player.squaredDistanceTo(at)),reach=radius+8;
        if(d<reach)CombatEffects.quake(Math.min(10,4+(int)(radius/2)),(float)(Math.min(1.2,.35+radius/12)*(1-d/reach*.7)));
    }
    public static void reset(){ACTIVE.clear();world=null;}

    public static void tick(MinecraftClient c){
        if(c.world==null||c.world!=world){ACTIVE.clear();world=c.world;return;}
        if(c.isPaused())return;
        long now=world.getTime();
        ACTIVE.removeIf(f->now>=f.end);
        if(c.player==null||ACTIVE.isEmpty())return;
        var r=world.random;float k=CombatEffects.intensity();Vec3d eye=c.player.getPos();
        for(var f:ACTIVE){
            if(f.from.squaredDistanceTo(eye)>48*48&&f.to.squaredDistanceTo(eye)>48*48)continue;
            long age=now-f.start;boolean warn=now<f.warnEnd;var spark=SPARK[f.color];var mote=MOTE[f.color];Vec3d o=f.from;float rad=f.radius;
            switch(f.shape){
                case SIGIL,REFUGE->{
                    if(warn&&age%3==0)for(int i=0;i<Math.max(1,(int)(rad*.6*k));i++){double a=r.nextDouble()*6.283;world.addParticle(f.shape==REFUGE?ParticleTypes.END_ROD:mote,o.x+Math.cos(a)*rad,o.y+.1,o.z+Math.sin(a)*rad,0,.03+r.nextDouble()*.03,0);}
                    if(now==f.warnEnd&&f.shape==SIGIL)ring(r,spark,o,rad,(int)Math.min(40,8+rad*4*k),.18+rad*.02);
                }
                case LANE->{
                    Vec3d d=f.to.subtract(o);
                    if(warn&&age%3==0)for(int i=0;i<1+(int)(d.length()*.15*k);i++){Vec3d at=o.add(d.multiply(r.nextDouble()));world.addParticle(mote,at.x+(r.nextDouble()-.5)*rad,at.y+.15,at.z+(r.nextDouble()-.5)*rad,d.x*.004,.02,d.z*.004);}
                    if(now==f.warnEnd)for(int i=0;i<(int)Math.min(36,d.length()*1.5*k);i++){Vec3d at=o.add(d.multiply(r.nextDouble()));world.addParticle(spark,at.x,at.y+.3,at.z,(r.nextDouble()-.5)*.2,.12+r.nextDouble()*.15,(r.nextDouble()-.5)*.2);}
                }
                case NOVA->{if(age==0){ring(r,spark,o,.4,(int)Math.min(56,12+rad*4*k),Math.min(1.1,rad/9));for(int i=0;i<(int)(8*k);i++)world.addParticle(mote,o.x+(r.nextDouble()-.5)*rad,o.y+.2,o.z+(r.nextDouble()-.5)*rad,0,.08+r.nextDouble()*.1,0);if(rad>3)world.addParticle(ParticleTypes.FLASH,o.x,o.y+.5,o.z,0,0,0);}}
                case CONE->{
                    Vec3d a=f.from(now),b=f.to(now),d=b.subtract(a);
                    for(int i=0;i<(int)(4*k)+1;i++){double t=r.nextDouble();Vec3d at=a.add(d.multiply(t));double s=rad*t;world.addParticle(i%2==0?spark:mote,at.x+(r.nextDouble()-.5)*s,at.y+(r.nextDouble()-.5)*s,at.z+(r.nextDouble()-.5)*s,d.x*.03,d.y*.03,d.z*.03);}
                }
                case VORTEX->{if(!warn||age%2==0)for(int i=0;i<(int)(3*k)+1;i++){double a=r.nextDouble()*6.283,d=rad*(.6+r.nextDouble()*.4);double x=Math.cos(a)*d,z=Math.sin(a)*d;world.addParticle(spark,o.x+x,o.y+.2+r.nextDouble()*.6,o.z+z,-x*.07-z*.05,.01,-z*.07+x*.05);}}
                case PILLAR->{
                    if(warn&&age%4==0)world.addParticle(mote,o.x+(r.nextDouble()-.5)*rad*2,o.y+.1,o.z+(r.nextDouble()-.5)*rad*2,0,.04,0);
                    if(now==f.warnEnd){double h=Math.max(2,f.to.y-o.y);for(int i=0;i<(int)Math.min(48,(10+rad*6)*k);i++)world.addParticle(spark,o.x+(r.nextDouble()-.5)*rad,o.y+r.nextDouble()*h*.4,o.z+(r.nextDouble()-.5)*rad,(r.nextDouble()-.5)*.15,.25+r.nextDouble()*h*.06,(r.nextDouble()-.5)*.15);shake(c,o,rad*1.5F);}
                }
                case RIPPLE->{if(!warn){double rr=rippleAt(f,now);int n=(int)Math.min(24,4+rr*1.5*k);for(int i=0;i<n;i++){double a=r.nextDouble()*6.283;world.addParticle(i%3==0?spark:ParticleTypes.POOF,o.x+Math.cos(a)*rr,o.y+.15,o.z+Math.sin(a)*rr,Math.cos(a)*.05,.06+r.nextDouble()*.05,Math.sin(a)*.05);}}}
                case COMET->{if(!warn){Vec3d at=cometAt(f,now);for(int i=0;i<(int)(3*k)+1;i++)world.addParticle(i==0?mote:spark,at.x+(r.nextDouble()-.5)*rad,at.y+(r.nextDouble()-.5)*rad,at.z+(r.nextDouble()-.5)*rad,0,.02,0);}}
                case WEDGE->{
                    if(now==f.warnEnd){Vec3d d=f.to.subtract(o).multiply(1,0,1);double reach=d.length(),base=Math.atan2(d.z,d.x);
                        for(int i=0;i<(int)Math.min(30,reach*4*k);i++){double a=base+(r.nextDouble()*2-1)*Math.min(Math.PI,rad),dd=reach*(.4+r.nextDouble()*.6);world.addParticle(spark,o.x+Math.cos(a)*dd,o.y+.9,o.z+Math.sin(a)*dd,Math.cos(a)*.15,.05,Math.sin(a)*.15);}}
                }
                default->{}
            }
        }
    }
    private static void ring(net.minecraft.util.math.random.Random r,ParticleEffect spark,Vec3d o,double rad,int n,double speed){
        for(int i=0;i<n;i++){double a=i*6.283/n+r.nextDouble()*.2;world.addParticle(spark,o.x+Math.cos(a)*rad,o.y+.25,o.z+Math.sin(a)*rad,Math.cos(a)*speed,.03+r.nextDouble()*.05,Math.sin(a)*speed);}
    }
    /** A frente de uma ondulação anda a velocidade constante: ela chega a {@code radius} exatamente quando seu tempo de vida acaba. */
    private static double rippleAt(Fx f,double now){return f.radius*Math.clamp((now-f.warnEnd)/Math.max(1,f.end-f.warnEnd),0,1);}
    /** Um cometa cai acelerando como pela gravidade: devagar no começo, mais rápido no momento em que pousa. */
    private static Vec3d cometAt(Fx f,double now){double q=Math.clamp((now-f.warnEnd)/Math.max(1,f.end-f.warnEnd),0,1);return f.from.lerp(f.to,q*q*(.4+.6*q));}

    // ---------------------------------------------------------------- renderização do frame
    private static Vector3f left,up;
    private static double nowT;

    public static void render(WorldRenderContext ctx){
        if(ACTIVE.isEmpty()||world==null)return;
        float delta=ctx.tickCounter().getTickDelta(true);double now=nowT=world.getTime()+delta;
        Vec3d cam=ctx.camera().getPos();left=ctx.camera().getDiagonalPlane();up=ctx.camera().getVerticalPlane();
        boolean calm=ClientPreferences.get().reducedMotion;
        for(var f:ACTIVE){
            if(f.from.squaredDistanceTo(cam)>RANGE*RANGE&&f.to.squaredDistanceTo(cam)>RANGE*RANGE)continue;
            double age=now-f.start;if(age<0)continue;
            int glow=COLORS[f.color][0],core=COLORS[f.color][1];
            float spin=calm?0:(float)age*.035F;
            Vec3d o=f.from.subtract(cam);
            double warnLen=Math.max(1,f.warnEnd-f.start),k=Math.clamp(age/warnLen,0,1);
            boolean warn=now<f.warnEnd;
            double rel=now-f.warnEnd,relLen=Math.max(1,f.end-f.warnEnd),q=Math.clamp(rel/relLen,0,1);
            float fadeIn=(float)Math.min(1,(age+1)/3);
            switch(f.shape){
                case SIGIL->{
                    float r=f.radius;
                    if(warn){
                        // O círculo é desenhado e depois preenchido do centro para fora; o último quarto pisca.
                        float blink=k>.75&&!calm?.7F+.3F*MathHelper.sin((float)age*1.7F):1;
                        decal(RING[f.color],o,.05,r/.955F,spin*.6F+f.seed,argb(fadeIn*(.55F+.4F*(float)k)*blink,glow));
                        decal(RING[f.color],o,.055,r/.955F,spin*.6F+f.seed,argb(fadeIn*.35F*(float)k*blink,core));
                        if(r>=1.4F)decal(INNER[f.color],o,.06,r*.82F,-spin+f.seed,argb(fadeIn*(.25F+.35F*(float)k),glow));
                        decal(SHOCK,o,.045,(float)(r*k/.9),0,argb(fadeIn*.45F,glow));
                        decal(GLOW,o,.04,r*1.05F,0,argb(fadeIn*.12F,glow));
                    }else{
                        float e=(float)Math.pow(1-q,1.6);
                        decal(RING[f.color],o,.05,(float)(r*(1+.18*q)/.955),spin*.6F+f.seed,argb(e,core));
                        decal(GLOW,o,.04,r*1.2F,0,argb(e*e*.7F,glow));
                        decal(SHOCK,o,.045,(float)(r*(1+.25*q)/.9),0,argb(e*.8F,glow));
                        if(r>=1.4F)decal(INNER[f.color],o,.06,r*.82F,-spin+f.seed,argb(e*.6F,glow));
                    }
                }
                case REFUGE->{
                    // Um círculo seguro se distingue do perigo: uma cortina de luz em pé e um anel calmo e lento.
                    float r=f.radius,e=warn?fadeIn*(.6F+.4F*(float)k):(float)Math.pow(1-q,1.4);
                    decal(RING[f.color],o,.05,r/.955F,-spin*.3F+f.seed,argb(e*.9F,core));
                    decal(GLOW,o,.04,r*1.1F,0,argb(e*.22F,glow));
                    tube(STREAK,o,new Vec3d(0,1,0),r,r,2.6F,20,(float)age*-.03F,argb(e*.45F,glow),argb(0,glow));
                    tube(STREAK,o,new Vec3d(0,1,0),r*.99F,r*.99F,1.2F,20,(float)age*-.05F+.5F,argb(e*.5F,core),argb(0,core));
                }
                case LANE->{
                    Vec3d b=f.to.subtract(cam),d=b.subtract(o);float len=(float)d.length();if(len<.05)break;float half=f.radius;
                    if(warn){
                        float blink=k>.75&&!calm?.7F+.3F*MathHelper.sin((float)age*1.7F):1;
                        float scroll=calm?0:(float)age*-.06F;
                        flat(LANES,o,b,.05,half,scroll,scroll+len/(half*2),argb(fadeIn*(.45F+.4F*(float)k)*blink,glow),argb(fadeIn*(.45F+.4F*(float)k)*blink,glow));
                        flat(GLOW,o,o.add(d.multiply(k)),.045,half,.5F,.5F,argb(fadeIn*.18F,glow),argb(fadeIn*.3F,glow));
                    }else{
                        float e=(float)Math.pow(1-q,1.5);
                        flat(STREAK,o,b,.05,half*1.2F,(float)age*-.15F,(float)age*-.15F+len/4,argb(e,core),argb(e*.6F,glow));
                        ribbon(STREAK,o.add(0,.7,0),b.add(0,.7,0),half*.9F*e,(float)age*-.2F,(float)age*-.2F+len/5,argb(e*.8F,glow),argb(e*.4F,glow));
                    }
                }
                case WEDGE->wedge(f,o,cam,age,k,q,warn,fadeIn,glow,core,calm);
                case NOVA->{
                    float r=f.radius,ease=(float)(1-Math.pow(1-q,3)),e=(float)(1-q);
                    decal(SHOCK,o,.06,Math.max(.3F,r*ease/.9F),f.seed,argb(e,glow));
                    decal(SHOCK,o,.065,Math.max(.2F,r*ease*.92F/.9F),f.seed,argb(e*.6F,core));
                    decal(GLOW,o,.05,r*.75F,0,argb(e*e*e*.9F,core));
                    if(r>=1.5F)decal(RING[f.color],o,.07,r*.6F*(.6F+.4F*ease),spin*2+f.seed,argb(e*.7F,glow));
                    billboard(FLARE,o.add(0,.6,0),Math.max(.8F,r*.55F)*(1-(float)q*.5F),f.seed+spin,argb(e*e,core));
                    tube(STREAK,o,new Vec3d(0,1,0),.35F+r*.06F,.15F+r*.03F,(1.5F+r*.45F)*(.5F+.5F*ease),10,(float)age*-.12F,argb(e*e*.8F,glow),argb(0,core));
                }
                case CONE->{
                    Vec3d a=f.from(now).subtract(cam),b=f.to(now).subtract(cam),axis=b.subtract(a);float len=(float)axis.length();if(len<.1)break;
                    float e=fadeIn*(float)Math.min(1,(f.end-now)/4),scroll=calm?0:(float)now*-.22F;
                    tube(STREAK,a,axis,.15F,f.radius,len,14,scroll,argb(e*.75F,glow),argb(e*.15F,glow));
                    tube(STREAK,a,axis,.08F,f.radius*.55F,len*.85F,12,scroll*1.3F+.37F,argb(e*.8F,core),argb(e*.05F,glow));
                    billboard(FLARE,a,1.1F,spin*3,argb(e*.9F,core));
                    billboard(GLOW,a,1.4F,0,argb(e*.6F,glow));
                }
                case VORTEX->{
                    float r=f.radius,e=warn?fadeIn*(.35F+.4F*(float)k):(float)Math.min(1,(f.end-now)/8);float turn=calm?0:(float)age*-.16F;
                    decal(SPIRAL,o,.06,r,turn+f.seed,argb(e*.85F,glow));
                    decal(SPIRAL,o,.065,r*.62F,turn*1.7F+f.seed+1,argb(e*.7F,core));
                    decal(RING[f.color],o,.05,r/.955F,-turn*.25F,argb(e*.5F,glow));
                    decal(GLOW,o,.04,r*.5F,0,argb(e*.35F,glow));
                    if(!warn)billboard(FLARE,o.add(0,.8,0),1.2F+r*.1F,turn*2,argb(e*.7F,core));
                }
                case PILLAR->{
                    float r=f.radius;double h=Math.max(2,f.to.y-f.from.y);
                    if(warn){
                        float blink=k>.7&&!calm?.65F+.35F*MathHelper.sin((float)age*1.9F):1;
                        decal(RING[f.color],o,.05,r/.955F,spin+f.seed,argb(fadeIn*(.5F+.45F*(float)k)*blink,glow));
                        decal(SHOCK,o,.045,(float)(r*k/.9),0,argb(fadeIn*.45F,glow));
                    }else{
                        float rise=(float)Math.min(1,rel/3),e=(float)Math.pow(1-q,1.3);
                        tube(STREAK,o,new Vec3d(0,1,0),r*.9F,r*.55F,(float)h*rise,16,(float)age*-.25F,argb(e*.8F,glow),argb(0,glow));
                        tube(STREAK,o,new Vec3d(0,1,0),r*.45F,r*.25F,(float)h*rise*1.1F,12,(float)age*-.35F+.4F,argb(e,core),argb(0,core));
                        decal(SHOCK,o,.06,(float)(r*(1+q*.8)/.9),0,argb(e,glow));
                        decal(GLOW,o,.05,r*1.4F,0,argb(e*.6F,glow));
                        billboard(FLARE,o.add(0,h*rise,0),r*.9F*e+.4F,spin,argb(e,core));
                    }
                }
                case RIPPLE->{
                    if(warn){decal(RING[f.color],o,.05,Math.max(1.5F,f.radius*.18F)/.955F,spin+f.seed,argb(fadeIn*(.5F+.4F*(float)k),glow));break;}
                    float rr=(float)rippleAt(f,now),e=(float)(1-q*.6);
                    decal(SHOCK,o,.06,Math.max(.3F,rr/.9F),f.seed,argb(e,glow));
                    decal(SHOCK,o,.065,Math.max(.2F,rr*.97F/.9F),f.seed+1,argb(e*.7F,core));
                    if(q<.3)decal(GLOW,o,.05,2.5F,0,argb((float)(1-q/.3)*.6F,core));
                }
                case COMET->{
                    if(warn){decal(GLOW,f.to.subtract(cam),.05,f.radius*1.6F,0,argb(fadeIn*.3F*(float)k,glow));break;}
                    Vec3d at=cometAt(f,now).subtract(cam),dir=f.to.subtract(f.from);if(dir.lengthSquared()<1e-6)break;dir=dir.normalize();
                    double travelled=f.from.subtract(cam).distanceTo(at);Vec3d tail=at.subtract(dir.multiply(Math.min(7,travelled)));
                    float s=f.radius;
                    ribbon(STREAK,tail,at,s*.9F,(float)now*-.3F,(float)now*-.3F+1.6F,argb(0,glow),argb(.8F,glow));
                    ribbon(STREAK,at.subtract(dir.multiply(Math.min(3.5,travelled))),at,s*.4F,(float)now*-.4F+.3F,(float)now*-.4F+1.2F,argb(0,core),argb(.9F,core));
                    billboard(GLOW,at,s*2.6F,0,argb(.75F,glow));
                    billboard(FLARE,at,s*2F,spin*4+f.seed,argb(1,core));
                    // A sombra dele no alvo cresce conforme ele cai.
                    decal(GLOW,f.to.subtract(cam),.05,s*(1+2*(float)q),0,argb(.25F+.35F*(float)q,glow));
                }
                default->{}
            }
        }
        BUFFERS.draw();
    }

    /** Cunha (forma 21): um setor no chão que se enche até o golpe, depois um crescente varrido por ele. */
    private static void wedge(Fx f,Vec3d o,Vec3d cam,double age,double k,double q,boolean warn,float fadeIn,int glow,int core,boolean calm){
        Vec3d d=f.to.subtract(f.from).multiply(1,0,1);double reach=d.length();if(reach<.2)return;
        double base=Math.atan2(d.z,d.x),half=Math.clamp(f.radius,.1,Math.PI);int n=Math.max(6,(int)(half*10));
        var v=BUFFERS.getBuffer(GLOW);float y=(float)o.y+.05F;
        if(warn){
            float blink=k>.75&&!calm?.7F+.3F*MathHelper.sin((float)age*1.7F):1;
            int in=argb(fadeIn*.05F,glow),out=argb(fadeIn*(.22F+.18F*(float)k)*blink,glow),fill=argb(fadeIn*.32F,glow),rim=argb(fadeIn*(.6F+.35F*(float)k)*blink,core);
            double fr=reach*k;
            for(int i=0;i<n;i++){
                double a0=base-half+2*half*i/n,a1=base-half+2*half*(i+1)/n;
                fan(v,o,y,a0,a1,reach,in,out);
                fan(v,o,y+.004F,a0,a1,fr,in,fill);
                arc(v,o,y+.008F,a0,a1,reach-.12,reach,rim);
            }
            if(half<Math.PI-.01){edge(v,o,y+.008F,base-half,reach,rim);edge(v,o,y+.008F,base+half,reach,rim);}
            return;
        }
        // O golpe atravessa a cunha em cinco ticks, na altura do peito, deixando luz atrás da borda dianteira.
        double rel=nowT-f.warnEnd,sweep=calm?1:Math.min(1,rel/5),lead=base-half+2*half*sweep;float e=(float)Math.pow(1-q,1.4);
        float yy=y+.95F;
        for(int i=0;i<n;i++){
            double a0=base-half+2*half*i/n,a1=base-half+2*half*(i+1)/n;if(a0>lead)break;a1=Math.min(a1,lead);
            float trail=(float)Math.clamp(1-(lead-a1)/(2*half)*.8,0,1)*e;
            arcGrad(v,o,yy,a0,a1,reach*.45,reach,argb(0,glow),argb(trail*.85F,glow));
            arcGrad(v,o,yy+.01F,a0,a1,reach*.8,reach*1.02,argb(0,core),argb(trail,core));
            fan(v,o,y,a0,a1,reach,argb(e*.05F,glow),argb(e*.3F,glow));
        }
    }
    private static void fan(VertexConsumer v,Vec3d o,float y,double a0,double a1,double r,int in,int out){
        float x=(float)o.x,z=(float)o.z;
        tv(v,x,y,z,.5F,.5F,in);tv(v,x+(float)(Math.cos(a0)*r),y,z+(float)(Math.sin(a0)*r),.5F,.5F,out);tv(v,x+(float)(Math.cos(a1)*r),y,z+(float)(Math.sin(a1)*r),.5F,.5F,out);tv(v,x,y,z,.5F,.5F,in);
    }
    private static void arc(VertexConsumer v,Vec3d o,float y,double a0,double a1,double r0,double r1,int c){arcGrad(v,o,y,a0,a1,r0,r1,c,c);}
    private static void arcGrad(VertexConsumer v,Vec3d o,float y,double a0,double a1,double r0,double r1,int cin,int cout){
        float x=(float)o.x,z=(float)o.z;double c0=Math.cos(a0),s0=Math.sin(a0),c1=Math.cos(a1),s1=Math.sin(a1);
        tv(v,x+(float)(c0*r0),y,z+(float)(s0*r0),.5F,.5F,cin);tv(v,x+(float)(c0*r1),y,z+(float)(s0*r1),.5F,.5F,cout);tv(v,x+(float)(c1*r1),y,z+(float)(s1*r1),.5F,.5F,cout);tv(v,x+(float)(c1*r0),y,z+(float)(s1*r0),.5F,.5F,cin);
    }
    private static void edge(VertexConsumer v,Vec3d o,float y,double a,double r,int c){
        float x=(float)o.x,z=(float)o.z,cx=(float)Math.cos(a),sz=(float)Math.sin(a),px=-sz*.06F,pz=cx*.06F;
        tv(v,x+px,y,z+pz,.5F,.5F,c);tv(v,x+cx*(float)r+px,y,z+sz*(float)r+pz,.5F,.5F,c);tv(v,x+cx*(float)r-px,y,z+sz*(float)r-pz,.5F,.5F,c);tv(v,x-px,y,z-pz,.5F,.5F,c);
    }

    /** Um quadrado plano texturizado no chão (centro {@code o}, relativo à câmera), girado por {@code angle}. */
    static void decal(RenderLayer layer,Vec3d o,double lift,float half,float angle,int c){
        if(half<=.01F||(c>>>24)<3)return;
        var v=BUFFERS.getBuffer(layer);
        float x=(float)o.x,y=(float)(o.y+lift),z=(float)o.z,cs=MathHelper.cos(angle)*half,sn=MathHelper.sin(angle)*half;
        tv(v,x-cs+sn,y,z-sn-cs,0,0,c);tv(v,x+cs+sn,y,z+sn-cs,1,0,c);tv(v,x+cs-sn,y,z+sn+cs,1,1,c);tv(v,x-cs-sn,y,z-sn+cs,0,1,c);
    }
    /** Um quadrado virado para a câmera, girado no plano da tela. */
    static void billboard(RenderLayer layer,Vec3d o,float half,float angle,int c){
        if(half<=.01F||(c>>>24)<3)return;
        var v=BUFFERS.getBuffer(layer);
        float cs=MathHelper.cos(angle)*half,sn=MathHelper.sin(angle)*half;
        float ax=left.x()*cs+up.x()*sn,ay=left.y()*cs+up.y()*sn,az=left.z()*cs+up.z()*sn;
        float bx=-left.x()*sn+up.x()*cs,by=-left.y()*sn+up.y()*cs,bz=-left.z()*sn+up.z()*cs;
        float x=(float)o.x,y=(float)o.y,z=(float)o.z;
        tv(v,x-ax-bx,y-ay-by,z-az-bz,0,1,c);tv(v,x+ax-bx,y+ay-by,z+az-bz,1,1,c);tv(v,x+ax+bx,y+ay+by,z+az+bz,1,0,c);tv(v,x-ax+bx,y-ay+by,z-az+bz,0,0,c);
    }
    /** Uma faixa de a até b virada para a câmera (na origem), u ao longo dela, v atravessando. */
    static void ribbon(RenderLayer layer,Vec3d a,Vec3d b,float half,float u0,float u1,int ca,int cb){
        if(half<=.005F)return;
        Vec3d dir=b.subtract(a),side=dir.crossProduct(a.add(b).multiply(.5));if(side.lengthSquared()<1e-8)return;
        side=side.normalize().multiply(half);var v=BUFFERS.getBuffer(layer);
        tv(v,a.add(side),u0,0,ca);tv(v,b.add(side),u1,0,cb);tv(v,b.subtract(side),u1,1,cb);tv(v,a.subtract(side),u0,1,ca);
    }
    /** Uma faixa deitada no chão de a até b. */
    static void flat(RenderLayer layer,Vec3d a,Vec3d b,double lift,float half,float u0,float u1,int ca,int cb){
        Vec3d dir=b.subtract(a).multiply(1,0,1);if(dir.lengthSquared()<1e-6)return;
        Vec3d side=new Vec3d(-dir.z,0,dir.x).normalize().multiply(half),l=new Vec3d(0,lift,0);var v=BUFFERS.getBuffer(layer);
        tv(v,a.add(side).add(l),u0,0,ca);tv(v,b.add(side).add(l),u1,0,cb);tv(v,b.subtract(side).add(l),u1,1,cb);tv(v,a.subtract(side).add(l),u0,1,ca);
    }
    /** Um tubo aberto (ou cone) a partir de {@code base} ao longo de {@code axis}, com energia fluindo por ele enquanto a textura desliza. */
    static void tube(RenderLayer layer,Vec3d base,Vec3d axis,float r0,float r1,float length,int seg,float scroll,int c0,int c1){
        if(length<=.01F)return;
        Vec3d n=axis.normalize(),p=Math.abs(n.y)>.95?new Vec3d(1,0,0):n.crossProduct(new Vec3d(0,1,0)).normalize(),q=n.crossProduct(p);
        Vec3d top=base.add(n.multiply(length));var v=BUFFERS.getBuffer(layer);
        for(int i=0;i<seg;i++){
            double a0=i*Math.PI*2/seg,a1=(i+1)*Math.PI*2/seg;
            Vec3d d0=p.multiply(Math.cos(a0)).add(q.multiply(Math.sin(a0))),d1=p.multiply(Math.cos(a1)).add(q.multiply(Math.sin(a1)));
            float u0=scroll+i*3F/seg,u1=scroll+(i+1)*3F/seg;
            tv(v,base.add(d0.multiply(r0)),u0,.42F,c0);tv(v,base.add(d1.multiply(r0)),u1,.42F,c0);tv(v,top.add(d1.multiply(r1)),u1+.6F,.58F,c1);tv(v,top.add(d0.multiply(r1)),u0+.6F,.58F,c1);
        }
    }
    private static void tv(VertexConsumer v,Vec3d p,float u,float t,int c){tv(v,(float)p.x,(float)p.y,(float)p.z,u,t,c);}
    private static void tv(VertexConsumer v,float x,float y,float z,float u,float t,int c){
        v.vertex(x,y,z).color(c).texture(u,t).overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(0,1,0);
    }
    public static int argb(float alpha,int rgb){return (Math.clamp((int)(alpha*255),0,255)<<24)|(rgb&0xFFFFFF);}
    private SpellFx(){}
}
