package com.aetheria.client;

import com.aetheria.character.AbilityFx;
import com.aetheria.util.ComboRules;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import java.util.LinkedHashMap;

/**
 * A metade texturizada dos efeitos das habilidades do jogador: tudo o que as classes elementais desenham (rachaduras correndo pelo
 * chão, uma parede de água rolando, crescentes de vento, funis, jatos, o clarão de cada reação elemental, rasgos
 * no ar) e as camadas texturizadas somadas por cima dos arcos, anéis e explosões das classes mais antigas.
 *
 * <p>Luz aditiva com as texturas procedurais de {@code tools/generate_elemental_fx_textures.py} (intensidade sobre preto,
 * tingida pela cor do vértice). Um buffer por textura, todos desenhados juntos no fim do frame, então trocar de efeito
 * nunca força um flush; nada aqui é entidade e nada aloca por vértice. {@link AbilityEffects} é dono da lista, do seu
 * limite, do corte por distância e da opção de movimento reduzido, e chama aqui para cada efeito.</p>
 */
@Environment(EnvType.CLIENT)
final class ElementFx {
    /** O "para cima" do mundo, compartilhado: as colunas, anéis e redemoinhos desenhados a cada frame se apoiam nele. */
    private static final Vec3d UP=new Vec3d(0,1,0);
    private static RenderLayer layer(String name){
        return RenderLayer.of("aetheria_element_"+name,VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,VertexFormat.DrawMode.QUADS,1536,false,true,
            RenderLayer.MultiPhaseParameters.builder().program(RenderPhase.EYES_PROGRAM).texture(new RenderPhase.Texture(Identifier.of("aetheria","textures/effect/"+name+".png"),true,false))
                .transparency(RenderPhase.LIGHTNING_TRANSPARENCY).cull(RenderPhase.DISABLE_CULLING).writeMaskState(RenderPhase.COLOR_MASK).build(false));
    }
    /**
     * A layer for dark marks on the ground (a scar, a pit): the texture's own colour and alpha, blended the ordinary way.
     * The glowing layers above only ever add light, so they cannot darken anything.
     */
    private static RenderLayer shade(String name){
        return RenderLayer.of("aetheria_shade_"+name,VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,VertexFormat.DrawMode.QUADS,1536,false,true,
            RenderLayer.MultiPhaseParameters.builder().program(RenderPhase.ENTITY_TRANSLUCENT_EMISSIVE_PROGRAM).texture(new RenderPhase.Texture(Identifier.of("aetheria","textures/effect/"+name+".png"),true,false))
                .transparency(RenderPhase.TRANSLUCENT_TRANSPARENCY).cull(RenderPhase.DISABLE_CULLING).writeMaskState(RenderPhase.COLOR_MASK).overlay(RenderPhase.ENABLE_OVERLAY_COLOR).build(false));
    }
    static final RenderLayer SCAR=shade("earth_scar"),PIT=shade("earth_pit"),RIP=layer("earth_rip");
    static final RenderLayer WAVE=layer("water_wave"),RIPPLE=layer("water_ripple"),FOAM=layer("foam"),FLAME=layer("flame"),EMBER=layer("ember"),CRACK=layer("earth_crack"),
        RUNE=layer("earth_rune"),SHARD=layer("rock_shard"),BLADE=layer("wind_blade"),SPIRAL=layer("wind_spiral"),IMPACT=layer("impact_ring"),FLASH=layer("reaction_flash"),
        RIFT=layer("void_rift"),ICE=layer("ice_crystal"),STEAM=layer("steam"),GLOW=layer("glow"),STREAK=layer("streak");
    private static final RenderLayer[] ALL={SCAR,PIT,RIP,WAVE,RIPPLE,FOAM,FLAME,EMBER,CRACK,RUNE,SHARD,BLADE,SPIRAL,IMPACT,FLASH,RIFT,ICE,STEAM,GLOW,STREAK};
    private static final VertexConsumerProvider.Immediate BUFFERS;
    static{
        var map=new LinkedHashMap<RenderLayer,BufferAllocator>();
        for(var l:ALL)map.put(l,new BufferAllocator(1<<13));
        BUFFERS=VertexConsumerProvider.immediate(map,new BufferAllocator(1<<12));
    }
    private static Vector3f left=new Vector3f(1,0,0),up=new Vector3f(0,1,0);
    private static Vec3d cam=Vec3d.ZERO;
    private static boolean used;
    static void begin(WorldRenderContext ctx){cam=ctx.camera().getPos();left=ctx.camera().getDiagonalPlane();up=ctx.camera().getVerticalPlane();used=false;}
    static void end(){if(used)BUFFERS.draw();}
    static int argb(float alpha,int rgb){return (Math.clamp((int)(alpha*255),0,255)<<24)|(rgb&0xFFFFFF);}
    private static int white(float alpha){return argb(alpha,0xFFFFFF);}
    /** Uma cor puxada um pouco para o branco: o núcleo brilhante de um efeito no seu próprio tom. */
    static int core(int rgb){int r=(rgb>>16)&255,g=(rgb>>8)&255,b=rgb&255;return ((r+255*2)/3<<16)|((g+255*2)/3<<8)|(b+255*2)/3;}

    // ---------------------------------------------------------------- primitivas (entram posições no mundo, saem relativas à câmera)
    private static void v(VertexConsumer vc,double x,double y,double z,float u,float t,int c){
        vc.vertex((float)(x-cam.x),(float)(y-cam.y),(float)(z-cam.z)).color(c).texture(u,t).overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(0,1,0);
    }
    /** Um paralelogramo: centro, meio-vetor ao longo de U, meio-vetor ao longo de V. */
    static void plane(RenderLayer l,Vec3d c,Vec3d hu,Vec3d hv,float u0,float v0,float u1,float v1,int c0,int c1){
        if((c0>>>24)<3&&(c1>>>24)<3)return;used=true;var vc=BUFFERS.getBuffer(l);
        v(vc,c.x-hu.x-hv.x,c.y-hu.y-hv.y,c.z-hu.z-hv.z,u0,v0,c0);v(vc,c.x+hu.x-hv.x,c.y+hu.y-hv.y,c.z+hu.z-hv.z,u1,v0,c1);
        v(vc,c.x+hu.x+hv.x,c.y+hu.y+hv.y,c.z+hu.z+hv.z,u1,v1,c1);v(vc,c.x-hu.x+hv.x,c.y-hu.y+hv.y,c.z-hu.z+hv.z,u0,v1,c0);
    }
    /** Um quadrado plano no chão, girado por {@code angle}. */
    static void decal(RenderLayer l,Vec3d o,double lift,double half,double angle,int c){
        if(half<=.01||(c>>>24)<3)return;double cs=Math.cos(angle)*half,sn=Math.sin(angle)*half;
        plane(l,o.add(0,lift,0),new Vec3d(cs,0,sn),new Vec3d(-sn,0,cs),0,0,1,1,c,c);
    }
    /** Um quadrado virado para a câmera, girado no plano da tela. */
    static void billboard(RenderLayer l,Vec3d o,double half,double angle,int c){
        if(half<=.01||(c>>>24)<3)return;double cs=Math.cos(angle)*half,sn=Math.sin(angle)*half;
        Vec3d a=new Vec3d(left.x()*cs+up.x()*sn,left.y()*cs+up.y()*sn,left.z()*cs+up.z()*sn),b=new Vec3d(-left.x()*sn+up.x()*cs,-left.y()*sn+up.y()*cs,-left.z()*sn+up.z()*cs);
        plane(l,o,a,b.multiply(-1),0,0,1,1,c,c);
    }
    /** Uma faixa de a até b que se vira para a câmera: u ao longo dela, v atravessando. */
    static void ribbon(RenderLayer l,Vec3d a,Vec3d b,double half,float u0,float u1,float v0,float v1,int ca,int cb){
        if(half<=.005)return;Vec3d dir=b.subtract(a),side=dir.crossProduct(a.add(b).multiply(.5).subtract(cam));if(side.lengthSquared()<1e-8)return;
        plane(l,a.add(b).multiply(.5),dir.multiply(.5),side.normalize().multiply(half),u0,v0,u1,v1,ca,cb);
    }
    /** Uma faixa deitada no chão de a até b: u ao longo dela, v atravessando. */
    static void ground(RenderLayer l,Vec3d a,Vec3d b,double lift,double half,float u0,float u1,int ca,int cb){
        Vec3d dir=b.subtract(a).multiply(1,0,1);if(dir.lengthSquared()<1e-6)return;
        plane(l,a.add(b).multiply(.5).add(0,lift,0),b.subtract(a).multiply(.5),new Vec3d(-dir.z,0,dir.x).normalize().multiply(half),u0,0,u1,1,ca,cb);
    }
    /**
     * Uma faixa em volta de um eixo (um tubo, um cone ou um andar de um funil): {@code repeat} vezes a textura em volta, deslocada
     * por {@code scroll}; v vai de {@code vBase} na base até {@code vTop} no topo.
     */
    static void tube(RenderLayer l,Vec3d base,Vec3d axis,double r0,double r1,double length,int seg,float scroll,float repeat,float vBase,float vTop,int c0,int c1){
        if(length<=.01||(c0>>>24)<3&&(c1>>>24)<3)return;used=true;
        Vec3d n=axis.normalize(),p=Math.abs(n.y)>.95?new Vec3d(1,0,0):n.crossProduct(UP).normalize(),q=n.crossProduct(p),top=base.add(n.multiply(length));
        var vc=BUFFERS.getBuffer(l);
        double px=p.x,py=p.y,pz=p.z,qx=q.x,qy=q.y,qz=q.z,c=1,s=0;
        for(int i=0;i<seg;i++){
            double a1=(i+1)*Math.PI*2/seg,nc=Math.cos(a1),ns=Math.sin(a1);
            float u0=scroll+i*repeat/seg,u1=scroll+(i+1)*repeat/seg;
            double x0=px*c+qx*s,y0=py*c+qy*s,z0=pz*c+qz*s,x1=px*nc+qx*ns,y1=py*nc+qy*ns,z1=pz*nc+qz*ns;
            v(vc,base.x+x0*r0,base.y+y0*r0,base.z+z0*r0,u0,vBase,c0);v(vc,base.x+x1*r0,base.y+y1*r0,base.z+z1*r0,u1,vBase,c0);
            v(vc,top.x+x1*r1,top.y+y1*r1,top.z+z1*r1,u1,vTop,c1);v(vc,top.x+x0*r1,top.y+y0*r1,top.z+z0*r1,u0,vTop,c1);
            c=nc;s=ns;
        }
    }
    private static float ease(float k){float t=1-k;return 1-t*t*t;}
    private static Vec3d flat(Vec3d d){Vec3d h=new Vec3d(d.x,0,d.z);return h.lengthSquared()<1e-8?new Vec3d(0,0,1):h.normalize();}

    // ---------------------------------------------------------------- os tipos elementais
    /** Uma rachadura correndo pelo chão (estilo 0, com entulho lançado na ponta) ou uma fileira de estacas de gelo (estilo 1). */
    static void fissure(Vec3d from,Vec3d to,double width,int rgb,int style,double run,double age,float k,double now){
        Vec3d d=to.subtract(from);double len=d.length();if(len<.2)return;
        float front=(float)Math.clamp(age/Math.max(1,run),0,1);float fade=age<=run?1:(float)Math.pow(Math.max(0,1-(age-run)/Math.max(1,(run/Math.max(.01F,k))*(1-k))),1.4);
        Vec3d head=from.add(d.multiply(front));float reps=(float)(len*front/(width*2.2));int core=core(rgb);
        ground(GLOW,from,head,.03,width*1.5,.5F,.5F,argb(.22F*fade,rgb),argb(.38F*fade,rgb));
        ground(CRACK,from,head,.045,width*.9,0,reps,argb(.95F*fade,rgb),argb(.95F*fade,rgb));
        ground(CRACK,from,head,.05,width*.55,.13F,reps+.13F,argb(.8F*fade,core),argb(.9F*fade,core));
        if(style==1){
            // As estacas ficam onde a frente já passou: cada uma sobe em três ticks e depois vai afinando até sumir.
            Vec3d step=d.multiply(1/len);int n=(int)Math.floor(len*front);
            for(int i=1;i<=n;i++){
                double born=i/len*run,life=age-born;float grow=(float)Math.clamp(life/3,0,1),a=fade*(float)Math.clamp(1.6-life/14,0,1);if(a<=.02F)continue;
                Vec3d at=from.add(step.multiply(i));double h=(1.1+.35*Math.sin(i*2.3))*grow;
                ribbon(ICE,at,at.add(0,h*2,0),h*.55,0,1,0,1,argb(a,rgb),argb(a,core));
            }
            billboard(ICE,head.add(0,.7,0),width*1.1,now*.2,argb(fade*(age<=run?1:.3F),core));
        }else if(age<=run+2){
            billboard(SHARD,head.add(0,.45,0),width*1.25,now*.5,argb(.9F,core(rgb)));
            billboard(GLOW,head.add(0,.3,0),width*1.6,0,argb(.5F,rgb));
        }
    }
    /**
     * The ground giving way round a block torn out of it. The cracks run out from the rim of the hole in three ticks,
     * glow hot and cool to a dark scar. Style 1 is for ground that may not be opened: the hole itself is drawn too, as
     * a dark pit the rock rises through, and stays until {@code life} is up.
     */
    static void cracks(Vec3d top,double r,int rgb,int style,double age,double life){
        float open=ease((float)Math.clamp(age/3,0,1)),hot=(float)Math.clamp(1-age/16,0,1),stay=(float)Math.clamp((life-age)/14,0,1);
        // Every hole is turned its own way, so two rips side by side are not the same picture.
        double turn=(Math.floor(top.x)*12.9898+Math.floor(top.z)*78.233)%6.2831853,half=r*(.5+.5*open);
        if(style==1)decal(PIT,top,.012,.66*open,turn,white(stay*.95F));
        decal(SCAR,top,.02,half,turn,white(stay*.8F));
        decal(RIP,top,.03,half,turn,argb(hot*hot,rgb));
        decal(GLOW,top,.035,r*.55,0,argb(hot*hot*.3F,rgb));
    }
    /** Fragments drawn in to a point from all round it: a rock taking shape where there is no ground to tear it from. */
    static void gather(Vec3d at,double r,int rgb,float k,double now){
        float e=ease(k);int core=core(rgb);Vec3d mid=at.add(0,.4,0);
        for(int i=0;i<12;i++){
            double yaw=i*2.399963,pitch=Math.sin(i*1.7)*.9,d=r*(1-e)*(.55+.45*((i*37)%10)/10.0)+.12;
            billboard(SHARD,mid.add(Math.cos(yaw)*Math.cos(pitch)*d,Math.sin(pitch)*d,Math.sin(yaw)*Math.cos(pitch)*d),.14+.07*(i%3),now*.3+i,argb(.85F*(1-k*.4F),i%2==0?rgb:core));
        }
        billboard(GLOW,mid,.45+.35*e,0,argb(.4F*(1-k),rgb));
    }
    /** The Geomancer's circle: the twelve-sided rune of earth, turning slowly against the outer ring. */
    static void earthSigil(Vec3d c,double r,int rgb,float a,double now){
        decal(RUNE,c,.02,r*.84,-now*.012,argb(a*.95F,rgb));decal(GLOW,c,.015,r*.8,0,argb(a*.22F,rgb));
    }
    /** Uma parede de água rolando conforme sua velocidade (estilo 0) ou a crista em que um surfista anda (estilo 1). */
    static void wave(Vec3d centre,Vec3d velocity,double half,int rgb,int style,double age,float k,double now,double life){
        Vec3d f=flat(velocity),side=new Vec3d(-f.z,0,f.x);int core=core(rgb);
        float a=(float)(Math.min(1,age/3)*Math.min(1,(life-age)/4));if(a<=.02F)return;
        double height=style==1?1.0:2.5;int segs=style==1?6:10;float scroll=(float)(now*.045);
        for(int i=0;i<segs;i++){
            double t0=-1+2.0*i/segs,t1=-1+2.0*(i+1)/segs,tm=(t0+t1)/2;
            // Um arco: o meio vai na frente, as pontas ficam para trás e mais baixas.
            Vec3d p0=centre.add(side.multiply(t0*half)).subtract(f.multiply(t0*t0*half*.4)),p1=centre.add(side.multiply(t1*half)).subtract(f.multiply(t1*t1*half*.4));
            double h=height*(1-.4*tm*tm);Vec3d mid=p0.add(p1).multiply(.5),lean=f.multiply(h*.28);
            float u0=scroll+(float)(i*.9/segs),u1=scroll+(float)((i+1)*.9/segs);float edge=(float)(1-.5*tm*tm);
            Vec3d hu=p1.subtract(p0).multiply(.5),hv=new Vec3d(0,-h/2,0).subtract(lean.multiply(.5));
            Vec3d c=mid.add(0,h/2,0).add(lean.multiply(.5));
            plane(WAVE,c,hu,hv,u0,.04F,u1,.9F,argb(.85F*a*edge,rgb),argb(.85F*a*edge,rgb));
            plane(WAVE,c.add(f.multiply(.12)),hu,hv.multiply(.55).add(0,h*.2,0),u0+.31F,.08F,u1+.31F,.42F,argb(.6F*a*edge,core),argb(.6F*a*edge,core));
        }
        // Espuma onde encontra o chão, e um rastro atrás.
        Vec3d l=centre.subtract(side.multiply(half)),r=centre.add(side.multiply(half));
        plane(FOAM,centre.add(0,.06,0).subtract(f.multiply(.5)),side.multiply(half),f.multiply(1.1),scroll*2,0,scroll*2+(float)half*.5F,.6F,white(.5F*a),white(.5F*a));
        if(style==0)plane(GLOW,centre.add(0,.04,0).subtract(f.multiply(1.6)),side.multiply(half*.9),f.multiply(2.2),0,0,1,1,argb(.22F*a,rgb),argb(.22F*a,rgb));
        billboard(FOAM,l.add(0,.5,0),.6,now*.1,white(.35F*a));billboard(FOAM,r.add(0,.5,0),.6,-now*.1,white(.35F*a));
    }
    /** Um crescente varrido à frente de quem lança: um chicote de água, um corte de vento (mais largo a cada estágio), um corte que abre o vazio. */
    static void arc(Vec3d origin,Vec3d dir,double reach,int rgb,int style,int stage,float k,double age,double now){
        Vec3d f=dir.lengthSquared()<1e-8?new Vec3d(0,0,1):dir.normalize(),flatF=flat(f),side=new Vec3d(-flatF.z,0,flatF.x);
        // O crescente aceso da textura ocupa u .37-.63 e v .07-.93 e se curva para +U: aqui +U é para a frente.
        double tilt=style==AbilityFx.ARC_WIND?(stage%2==0?.35:-.35):style==AbilityFx.ARC_WATER?.5:.15;
        Vec3d lateral=side.multiply(Math.cos(tilt)).add(new Vec3d(0,Math.sin(tilt),0));
        float e=ease(Math.min(1,k/.55F)),a=k<.45F?1:Math.max(0,1-(k-.45F)/.55F);
        double span=reach*(style==AbilityFx.ARC_WIND?.75+.3*stage:style==AbilityFx.ARC_WATER?.8:.6),hf=reach*.95,apex=reach*(.3+.7*e);
        Vec3d c=origin.add(f.multiply(apex-.2*hf));int core=core(rgb);
        plane(BLADE,c,f.multiply(hf),lateral.multiply(span/1.72*2),0,0,1,1,argb(.9F*a,rgb),argb(.9F*a,rgb));
        plane(BLADE,c.add(f.multiply(.12)),f.multiply(hf*.82),lateral.multiply(span/1.72*1.7),0,0,1,1,argb(.85F*a,core),argb(.85F*a,core));
        if(k<.6F)plane(BLADE,c.subtract(f.multiply(reach*.22)),f.multiply(hf*.9),lateral.multiply(span/1.72*1.8),0,0,1,1,argb(.3F*a,rgb),argb(.3F*a,rgb));
        Vec3d tip=origin.add(f.multiply(apex));
        if(style==AbilityFx.ARC_WATER){billboard(FOAM,tip,reach*.22,now*.3,white(.55F*a));billboard(RIPPLE,tip,reach*.3*e,0,argb(.6F*a,rgb));}
        else if(style==AbilityFx.ARC_VOID){ribbon(RIFT,origin.add(f.multiply(.6)).add(0,-.9,0),origin.add(f.multiply(.6)).add(0,.9,0),.5*a,.04F,.96F,.3F,.7F,argb(.7F*a,rgb),argb(.7F*a,core));billboard(GLOW,tip,reach*.2,0,argb(.6F*a,rgb));}
        else billboard(GLOW,tip,reach*.16,0,argb(.4F*a,core));
    }
    /** Um funil de vento: andares girando uns contra os outros, mais largos com a altura; o estilo 1 é vestido por quem lança, o estilo 2 é um redemoinho deitado no chão. */
    static void tornado(Vec3d base,double radius,int rgb,int style,double age,double now,double life,boolean calm){
        float a=(float)(Math.min(1,age/5)*Math.min(1,(life-age)/8));if(a<=.02F)return;int core=core(rgb);
        float spin=calm?0:(float)now;
        if(style==2){
            decal(RIPPLE,base,.05,radius,-spin*.05,argb(.75F*a,rgb));decal(RIPPLE,base,.06,radius*.62,spin*.09,argb(.7F*a,core));
            decal(FOAM,base,.07,radius*.9,spin*.03,white(.3F*a));
            tube(WAVE,base.add(0,.05,0),UP,radius*.2,radius*.95,.9,16,-spin*.03F,2,.9F,.08F,argb(.55F*a,rgb),argb(.2F*a,rgb));
            billboard(GLOW,base.add(0,.4,0),radius*.5,0,argb(.35F*a,core));
            return;
        }
        double height=style==1?2.6:Math.max(4,radius*2.8);int storeys=style==1?4:6;float strength=style==1?.5F:1F;
        for(int i=0;i<storeys;i++){
            double y0=height*i/storeys,y1=height*(i+1)/storeys;
            double r0=radius*(.22+.78*Math.pow((double)i/storeys,.8)),r1=radius*(.22+.78*Math.pow((double)(i+1)/storeys,.8));
            // O funil se inclina e se contorce um pouco enquanto anda.
            double sway=calm?0:.12*radius*Math.sin(now*.11+i*.9);Vec3d b=base.add(sway*i/storeys,y0,sway*.6*i/storeys);
            float dirn=i%2==0?1:-1;float fadeTop=1-.55F*i/storeys;
            tube(SPIRAL,b,new Vec3d(sway*.15,1,0),r0,r1,y1-y0,14,dirn*spin*(.05F+.012F*i),2,1,0,argb(.7F*a*strength*fadeTop,rgb),argb(.6F*a*strength*fadeTop,rgb));
            if(i%2==0)tube(SPIRAL,b,new Vec3d(sway*.15,1,0),r0*.7,r1*.7,y1-y0,12,-spin*.08F,1,1,0,argb(.5F*a*strength,core),argb(.4F*a*strength,core));
        }
        decal(SPIRAL,base,.05,radius*1.2,-spin*.07,argb(.5F*a,rgb));decal(GLOW,base,.04,radius*1.3,0,argb(.25F*a,rgb));
    }
    /** Um jato saindo de {@code origin} ao longo de {@code axis}: um cone rugindo com núcleo incandescente. */
    static void jet(Vec3d origin,Vec3d axis,double range,int rgb,int style,double age,double now,double life){
        float a=(float)(Math.min(1,age/3)*Math.min(1,(life-age)/4));if(a<=.02F)return;int core=core(rgb);float scroll=(float)(now*-.11);
        tube(FLAME,origin,axis,.14,range*.3,range,16,scroll,3,.998F,.03F,argb(.95F*a,rgb),argb(.35F*a,rgb));
        tube(FLAME,origin,axis,.07,range*.16,range*.82,12,scroll*1.6F+.37F,2,.998F,.1F,argb(.9F*a,core),argb(.2F*a,core));
        tube(STREAK,origin,axis,.1,range*.22,range*.9,10,scroll*2,3,.42F,.58F,argb(.45F*a,0xFFFFFF),argb(0,rgb));
        billboard(EMBER,origin,.75,now*.3,argb(a,core));billboard(GLOW,origin.add(axis.normalize().multiply(range*.5)),range*.34,0,argb(.3F*a,rgb));
    }
    /**
     * O clarão de uma reação elemental, diferente para cada uma: vapor para Vaporização, uma explosão de rocha derretida para Escória, uma
     * rajada girando para Dispersão, cristais para as de gelo, entulho para as de pedra, um rasgo para o vazio.
     */
    static void reaction(Vec3d at,double r,int rgb,int kind,float k,double now){
        float e=ease(k),a=(1-k)*(1-k);int core=core(rgb);
        // Uma explosão larga não pode deixar branca a tela de quem está dentro dela: a luz suspensa no ar para
        // de crescer com o raio e fica mais rala conforme se alarga (a marca no chão ainda cobre o raio verdadeiro), e com
        // movimento reduzido não há clarão nenhum.
        double rr=Math.min(r,3.5+r*.3),grow=rr*(.35+.75*e);float big=(float)Math.clamp(3.2/Math.max(.1,r),.3,1);
        if(!com.aetheria.client.config.ClientPreferences.get().reducedMotion)billboard(FLASH,at,rr*.9*(1-k*.4),now*.06,argb(Math.min(1,a*1.3F)*big,core));
        decal(IMPACT,at.add(0,-.35,0),0,r*1.25*e,now*.02,argb(a*.9F,rgb));
        // Each of the twelve reactions draws its own picture (the effects of the elemental engine, codes 20-24, share some).
        if(kind==ComboRules.Kind.VAPORIZE.ordinal()){
            for(int i=0;i<3;i++){double ang=i*2.1+now*.02;billboard(STEAM,at.add(Math.cos(ang)*r*.35*e,.2+e*r*.5+i*.15,Math.sin(ang)*r*.35*e),grow*.8,ang,white(a*.75F));}
        }else if(kind==ComboRules.Kind.THERMAL.ordinal()){
            // Ice cracked by sudden heat: the crack on the ground, one hiss of steam, a spinning flake.
            decal(CRACK,at.add(0,-.34,0),0,r*.95*e,now*.01,argb(a,core));billboard(STEAM,at.add(0,.25+e*.6,0),grow*.6,now*.03,white(a*.55F));
            billboard(SHARD,at,grow*.7,now*.25,argb(a*big,rgb));
        }else if(kind==ComboRules.Kind.OVERLOAD.ordinal()){
            // Fire and lightning at once: a burst of embers with four jagged sparks thrown out of it.
            billboard(EMBER,at,grow*1.05,now*.2,argb(a*big,rgb));
            for(int i=0;i<4;i++){double ang=i*Math.PI/2+now*.05;Vec3d out=new Vec3d(Math.cos(ang),.35*(i%2==0?1:-1),Math.sin(ang)).multiply(rr*(.4+.9*e));
                ribbon(STREAK,at,at.add(out),.08+.1*(1-k),0,1,0,1,argb(a,core),argb(a*.2F,rgb));}
        }else if(kind==ComboRules.Kind.SHATTER.ordinal()){
            // A frozen body breaks: the ice spins apart and five shards fly out.
            billboard(ICE,at,grow*1.1,now*.3,argb(Math.min(1,a*1.4F)*big,core));
            for(int i=0;i<5;i++){double ang=i*1.2566+.4;billboard(SHARD,at.add(Math.cos(ang)*rr*e*.9,.15*i*e,Math.sin(ang)*rr*e*.9),grow*.35,ang+now*.4,argb(a*big,rgb));}
        }else if(kind==ComboRules.Kind.FINISHER.ordinal()){
            // The coup de grâce: two golden cuts across the body.
            double s=rr*(.5+.5*e);
            ribbon(BLADE,at.add(-s,s,0),at.add(s,-s,0),.18*(1-k*.5),0,1,0,1,argb(a,core),argb(a,rgb));
            ribbon(BLADE,at.add(-s,-s,0),at.add(s,s,0),.18*(1-k*.5),0,1,0,1,argb(a,core),argb(a,rgb));billboard(GLOW,at,grow*.7,0,argb(a*.5F,rgb));
        }else if(kind==ComboRules.Kind.ARC.ordinal()){
            // Lightning jumping round the target: three bent arcs that turn.
            for(int i=0;i<3;i++){double ang=i*2.094+now*.3;Vec3d p1=at.add(Math.cos(ang)*rr*.8,.5,Math.sin(ang)*rr*.8),p2=at.add(Math.cos(ang+1)*rr*.4,-.3,Math.sin(ang+1)*rr*.4);
                ribbon(STREAK,at,p1,.07,0,1,0,1,argb(a,core),argb(a*.6F,rgb));ribbon(STREAK,p1,p2,.05,0,1,0,1,argb(a*.6F,rgb),argb(0,rgb));}
        }else if(kind==ComboRules.Kind.DEEP_FREEZE.ordinal()){
            // Water frozen through: still ice, and frost spreading on the ground.
            billboard(ICE,at,grow*1.15,0,argb(Math.min(1,a*1.4F)*big,core));decal(RUNE,at.add(0,-.34,0),0,r*1.1*e,0,argb(a*.7F,rgb));
        }else if(kind==ComboRules.Kind.MUD.ordinal()){
            // Wet earth: a slow brown ring that spreads and a crack under it.
            decal(RIPPLE,at.add(0,-.32,0),0,r*1.2*e,now*.01,argb(a*.9F,rgb));decal(CRACK,at.add(0,-.34,0),0,r*.7,0,argb(a*.6F,rgb));
        }else if(kind==ComboRules.Kind.MAGMA.ordinal()||kind==24){
            billboard(EMBER,at,grow*1.1,now*.2,argb(a*big,rgb));billboard(SHARD,at,grow*.9,-now*.15,argb(a*.8F*big,core));
            tube(FLAME,at.add(0,-.3,0),UP,r*.25,r*.6*e,r*1.2*e,12,(float)now*-.1F,2,.998F,.05F,argb(a*.8F,rgb),argb(0,rgb));
        }else if(kind==ComboRules.Kind.SWIRL.ordinal()){
            tube(SPIRAL,at.add(0,-.6,0),UP,r*.3*e,r*1.1*e,1.6,14,(float)now*.14F,2,1,0,argb(a*.9F,rgb),argb(a*.3F,rgb));decal(SPIRAL,at.add(0,-.5,0),0,r*1.3*e,now*.2,argb(a*.7F,core));
        }else if(kind==21){
            billboard(ICE,at,grow*1.15,0,argb(Math.min(1,a*1.4F)*big,core));billboard(ICE,at,grow*.7,.52,argb(a*big,rgb));
        }else if(kind==ComboRules.Kind.COLLAPSE.ordinal()||kind==20){
            billboard(SHARD,at,grow*1.2,now*.1,argb(Math.min(1,a*1.3F)*big,core));billboard(SHARD,at,grow*.8,1.3,argb(a*big,rgb));decal(RUNE,at.add(0,-.34,0),0,r*.8,0,argb(a*.6F,rgb));
        }else if(kind==22){
            ribbon(RIFT,at.add(0,-r*.7,0),at.add(0,r*.7,0),r*.45*(1-k*.5),.04F,.96F,.3F,.7F,argb(a,rgb),argb(a,core));billboard(GLOW,at,grow,0,argb(a*.5F,rgb));
        }else if(kind==23||kind==ComboRules.Kind.CONDUCT.ordinal()){
            decal(RIPPLE,at.add(0,-.3,0),0,r*1.1*e,0,argb(a,rgb));billboard(FOAM,at,grow*.9,now*.1,white(a*.6F));
        }else billboard(GLOW,at,grow,0,argb(a*.6F,rgb));
    }
    /** Um rasgo no ar entre dois pontos: abre em três ticks, tremeluz e fecha. */
    static void rift(Vec3d from,Vec3d to,double width,int rgb,float k,double age,double now,boolean calm){
        float open=(float)Math.min(1,age/3),a=open*(1-k*k);if(a<=.02F)return;float flicker=calm?1:.85F+.15F*MathHelper.sin((float)now*1.7F);int core=core(rgb);
        ribbon(RIFT,from,to,width*open*flicker,.04F,.96F,.28F,.72F,argb(a,rgb),argb(a,rgb));
        ribbon(RIFT,from,to,width*.55*open,.06F,.94F,.36F,.64F,argb(a*.9F,core),argb(a*.9F,core));
        ribbon(GLOW,from,to,width*1.4*open,.5F,.5F,0,1,argb(a*.35F,rgb),argb(a*.35F,rgb));
    }
    /** Os projéteis elementais: um crescente de vento deitado ao longo do voo, um cristal de gelo girando, uma lança de chamas. */
    static void orb(Vec3d at,Vec3d velocity,double size,int rgb,int style,double now){
        Vec3d f=velocity.lengthSquared()<1e-8?new Vec3d(0,0,1):velocity.normalize();int core=core(rgb);
        if(style==AbilityFx.ORB_WINDBLADE){
            Vec3d side=f.crossProduct(UP);side=side.lengthSquared()<1e-8?new Vec3d(1,0,0):side.normalize();Vec3d lateral=side.multiply(Math.cos(.3)).add(new Vec3d(0,Math.sin(.3),0));
            Vec3d c=at.subtract(f.multiply(size*.25));
            plane(BLADE,c,f.multiply(size*1.3),lateral.multiply(size*1.7),0,0,1,1,argb(.95F,rgb),argb(.95F,rgb));
            plane(BLADE,c.add(f.multiply(.08)),f.multiply(size*1.05),lateral.multiply(size*1.45),0,0,1,1,argb(.9F,core),argb(.9F,core));
            plane(BLADE,c.subtract(f.multiply(size*.7)),f.multiply(size*1.2),lateral.multiply(size*1.6),0,0,1,1,argb(.3F,rgb),argb(.3F,rgb));
        }else if(style==AbilityFx.ORB_SHARD){
            ribbon(STREAK,at.subtract(f.multiply(1.5)),at,size*.5,0,1,.42F,.58F,argb(0,rgb),argb(.7F,rgb));
            billboard(ICE,at,size*1.5,now*.45,argb(1,core));billboard(GLOW,at,size*1.6,0,argb(.45F,rgb));
        }else{
            tube(FLAME,at,f.multiply(-1),size*.6,size*.08,1.9,10,(float)now*-.2F,2,.998F,.05F,argb(.95F,rgb),argb(.1F,rgb));
            billboard(EMBER,at,size*1.7,now*.5,argb(1,core));billboard(GLOW,at,size*2,0,argb(.4F,rgb));
        }
    }
    /** Pilares dos elementos: estilo 3 uma erupção de chamas, estilo 4 um gêiser de água. */
    static void pillar(Vec3d at,double radius,int rgb,int style,double age,float k,double now){
        float rise=(float)Math.min(1,age/3),a=(float)Math.pow(1-k,1.2);int core=core(rgb);
        if(style==3){
            double h=(3.6+radius*1.6)*rise;
            tube(FLAME,at,UP,radius*1.1,radius*.5,h,16,(float)now*-.09F,3,.998F,.03F,argb(a,rgb),argb(a*.4F,rgb));
            tube(FLAME,at,UP,radius*.6,radius*.25,h*1.1,12,(float)now*-.14F+.4F,2,.998F,.06F,argb(a,core),argb(a*.3F,core));
            billboard(EMBER,at.add(0,.4,0),radius*2,now*.2,argb(a,core));decal(IMPACT,at,.05,radius*(1.2+k),now*.03,argb(a,rgb));decal(GLOW,at,.04,radius*2,0,argb(a*.5F,rgb));
        }else{
            double h=(4.6+radius*1.8)*rise;
            tube(WAVE,at,UP,radius*.75,radius*1.05,h,16,(float)now*.05F,2,.9F,.05F,argb(a*.9F,rgb),argb(a*.9F,rgb));
            tube(WAVE,at,UP,radius*.4,radius*.6,h*.95,12,(float)now*.09F+.3F,2,.9F,.1F,argb(a*.8F,core),argb(a*.8F,core));
            billboard(FOAM,at.add(0,h,0),radius*1.7,now*.1,white(a*.8F));decal(RIPPLE,at,.05,radius*(1.3+k*.6),0,argb(a,rgb));decal(FOAM,at,.06,radius*1.4,now*.02,white(a*.4F));
        }
    }
    /** Coisas que circulam um corpo: placas de rocha (6), cristais de gelo (7), lascas do vazio (8). */
    static void orbiters(Vec3d centre,double r,int rgb,int style,float a,double now){
        if(a<=.02F)return;RenderLayer l=style==6?SHARD:style==7?ICE:RIFT;int n=style==8?4:5;int core=core(rgb);
        for(int i=0;i<n;i++){
            double ang=now*(style==8?-.07:.06)+i*Math.PI*2/n,h=.5+.45*Math.sin(now*.09+i*1.7)+(i%2)*.7;
            Vec3d at=centre.add(Math.cos(ang)*r*.85,h,Math.sin(ang)*r*.85);
            billboard(l,at,style==8?.42:.3,style==8?0:now*.05+i,argb(.9F*a,i%2==0?rgb:core));
        }
        decal(style==6?RUNE:IMPACT,centre,.05,r*.95,now*(style==6?.01:-.02),argb(.5F*a,rgb));
    }

    // ---------------------------------------------------------------- extras texturizados para os efeitos mais antigos
    /** Um anel de choque texturizado sob qualquer anel que se expande, e uma estrela de luz em qualquer explosão. */
    static void ringExtra(Vec3d at,double r,int rgb,float alpha,double now){decal(IMPACT,at,.03,r*1.22,now*.01,argb(alpha*.7F,rgb));}
    static void burstExtra(Vec3d at,double r,int rgb,float alpha,double now){billboard(FLASH,at,r*.8,now*.04,argb(alpha*.8F,core(rgb)));}
    /** A borda brilhante de um arco de arma: a textura do crescente estendida ao longo do quarto dianteiro do golpe. */
    static void slashExtra(Vec3d centre,Vec3d forward,Vec3d lateral,double reach,int rgb,float alpha){
        if(alpha<=.02F)return;
        plane(BLADE,centre.add(forward.multiply(reach*.42)),forward.multiply(reach*.62),lateral.multiply(reach*.95),0,0,1,1,argb(alpha*.6F,rgb),argb(alpha*.6F,core(rgb)));
    }
    private ElementFx(){}
}
