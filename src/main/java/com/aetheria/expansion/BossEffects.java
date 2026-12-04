package com.aetheria.expansion;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.particle.ParticleTypes;
import com.aetheria.network.CombatEffectPayload;
/**
 * Lado do servidor das formas cosméticas de feitiço; nada aqui faz spawn de entidade. ring/line/burst são as malhas
 * planas de exibição (paletas 0 arcano, 1 fogo, 2 maré, 3 seiva). laser e as formas renderizadas por frame abaixo (SpellFx no cliente) aceitam
 * oito paletas: {@link #ARCANE} {@link #FIRE} {@link #TIDE} {@link #SAP} {@link #VOID} {@link #FROST} {@link #STORM}
 * {@link #BONE}. Os avisos ({@code warning}>0) podem ser reenviados a cada poucos ticks com o aviso restante: o cliente
 * mantém um só efeito e o relógio dele. Toda forma é finita (duração <= 240 ticks).
 */
public final class BossEffects {
    public static final int ARCANE=0,FIRE=1,TIDE=2,SAP=3,VOID=4,FROST=5,STORM=6,BONE=7;
    public static void ring(ServerWorld w,Vec3d at,double radius,boolean fire,int warning){ring(w,at,radius,fire?1:0,warning);}
    public static void line(ServerWorld w,Vec3d a,Vec3d b,boolean fire,int warning){line(w,a,b,fire?1:0,warning);}
    public static void burst(ServerWorld w,Vec3d at,double r,boolean fire){burst(w,at,r,fire?1:0);}
    public static void ring(ServerWorld w,Vec3d at,double radius,int palette,int warning){CombatEffectPayload.send(w,0,at,at,radius,palette,Math.max(0,warning),Math.max(0,warning)+10);}
    public static void line(ServerWorld w,Vec3d a,Vec3d b,int palette,int warning){CombatEffectPayload.send(w,1,a,b,1,palette,Math.max(0,warning),Math.max(0,warning)+8);}
    public static void burst(ServerWorld w,Vec3d at,double r,int palette){CombatEffectPayload.send(w,2,at,at,r,palette,0,12);w.spawnParticles(ParticleTypes.EXPLOSION,at.x,at.y+.2,at.z,1,0,0,0,0);}
    /** Um laser de boss: um aviso fino e tremeluzente enquanto {@code warning} corre, um feixe completo quando chega a 0 (LaserBeams). */
    public static void laser(ServerWorld w,Vec3d a,Vec3d b,int palette,int warning){CombatEffectPayload.send(w,13,a,b,1,palette,Math.max(0,warning),warning>0?warning:12);}
    /** Luz e poeira correndo para fora pelo chão: partículas de verdade, para a onda andar suave em qualquer taxa de quadros. */
    public static void shockwave(ServerWorld w,Vec3d at,double radius,int palette){
        var spark=palette==1?ParticleTypes.FLAME:ParticleTypes.END_ROD;
        // End rods perdem 4% de velocidade por tick, então uma velocidade de raio/25 as leva até a borda da área atingida.
        double speed=Math.min(1.2,radius/25),dust=speed*.55;
        for(int k=0;k<56;k++){double a=k*Math.PI*2/56;w.spawnParticles(spark,at.x+Math.cos(a)*.5,at.y+.25,at.z+Math.sin(a)*.5,0,Math.cos(a),.015,Math.sin(a),speed);}
        for(int k=0;k<20;k++){double a=k*Math.PI*2/20+.1;w.spawnParticles(ParticleTypes.CLOUD,at.x+Math.cos(a),at.y+.2,at.z+Math.sin(a),0,Math.cos(a),.03,Math.sin(a),dust);}
        w.spawnParticles(ParticleTypes.FLASH,at.x,at.y+.5,at.z,1,0,0,0,0);
    }
    // ---------------------------------------------------------------- formas renderizadas por frame (SpellFx no cliente)
    /** 14: um círculo rúnico do elemento no chão que se enche a partir do centro até {@code warning} acabar, e então brilha. */
    public static void sigil(ServerWorld w,Vec3d at,double radius,int palette,int warning){CombatEffectPayload.send(w,14,at,at,radius,palette,Math.max(0,warning),Math.max(0,warning)+10);}
    /** 15: uma faixa no chão de a até b, {@code halfWidth} para cada lado, com setas correndo rumo a b; um rastro quando dispara. */
    public static void lane(ServerWorld w,Vec3d a,Vec3d b,double halfWidth,int palette,int warning){CombatEffectPayload.send(w,15,a,b,halfWidth,palette,Math.max(0,warning),Math.max(0,warning)+10);}
    /** 16: um impacto: um anel de choque correndo até {@code radius}, um clarão, uma coluna de luz e faíscas do elemento; sacode as câmeras próximas. */
    public static void nova(ServerWorld w,Vec3d at,double radius,int palette){CombatEffectPayload.send(w,16,at,at,radius,palette,0,Math.clamp((int)(10+radius*1.2),12,26));}
    /** 17: um cone de sopro ou jato de {@code apex} até {@code end}, com {@code endRadius} de largura na ponta. Reenvie a cada poucos ticks
     *  (duração um pouco maior que o intervalo) enquanto durar: o cliente desliza o mesmo cone até a nova mira. */
    public static void cone(ServerWorld w,Vec3d apex,Vec3d end,double endRadius,int palette,int lifetime){CombatEffectPayload.send(w,17,apex,end,endRadius,palette,0,Math.clamp(lifetime,2,240));}
    /** 18: uma espiral girando para dentro no chão; fraca enquanto {@code warning} corre, depois forte pelo resto de {@code lifetime}. */
    public static void vortex(ServerWorld w,Vec3d at,double radius,int palette,int warning,int lifetime){CombatEffectPayload.send(w,18,at,at,radius,palette,Math.max(0,warning),Math.clamp(lifetime,Math.max(0,warning)+2,240));}
    /** 19: uma erupção: um círculo de aviso em {@code base}, depois uma coluna de luz de {@code height} de altura saindo dele. */
    public static void pillar(ServerWorld w,Vec3d base,double radius,double height,int palette,int warning){CombatEffectPayload.send(w,19,base,base.add(0,Math.max(1,height),0),radius,palette,Math.max(0,warning),Math.max(0,warning)+14);}
    /** 20: um cometa de a até b: a sombra dele brilha em b durante {@code warning}, então ele cai, chegando exatamente {@code flight} ticks depois. */
    public static void comet(ServerWorld w,Vec3d a,Vec3d b,double size,int palette,int warning,int flight){CombatEffectPayload.send(w,20,a,b,size,palette,Math.max(0,warning),Math.max(0,warning)+Math.max(1,flight));}
    /** 21: um setor no chão de {@code apex} rumo a {@code toward} ({@code reach} de comprimento, {@code halfAngle} radianos para cada lado)
     *  que se enche durante {@code warning}, e depois um golpe em meia-lua atravessando-o na altura do peito. */
    public static void wedge(ServerWorld w,Vec3d apex,Vec3d toward,double reach,double halfAngle,int palette,int warning){
        Vec3d d=toward.subtract(apex).multiply(1,0,1);if(d.lengthSquared()<1e-6)d=new Vec3d(0,0,1);
        CombatEffectPayload.send(w,21,apex,apex.add(d.normalize().multiply(reach)),Math.clamp(halfAngle,.1,Math.PI),palette,Math.max(0,warning),Math.max(0,warning)+12);
    }
    /** 22: um círculo seguro (uma cortina vertical de luz calma) que se mantém até {@code warning} acabar. */
    public static void refuge(ServerWorld w,Vec3d at,double radius,int palette,int warning){CombatEffectPayload.send(w,22,at,at,radius,palette,Math.max(0,warning),Math.max(0,warning)+10);}
    /** 23: um anel que corre para fora pelo chão em velocidade constante, chegando a {@code radius} depois de {@code travel}
     *  ticks (bate com a frente de dano: pule-o). Durante {@code warning} um pequeno círculo rúnico marca a origem. */
    public static void ripple(ServerWorld w,Vec3d at,double radius,int palette,int warning,int travel){CombatEffectPayload.send(w,23,at,at,radius,palette,Math.max(0,warning),Math.max(0,warning)+Math.clamp(travel,1,200));}
    /** Tremor de câmera para todo jogador perto de {@code at}, mais fraco com a distância (respeita a opção de movimento reduzido no cliente). */
    public static void quake(ServerWorld w,Vec3d at,double reach,int ticks,float strength){
        for(var p:w.getPlayers(p->p.squaredDistanceTo(at)<reach*reach)){float k=(float)Math.max(.3,1-Math.sqrt(p.squaredDistanceTo(at))/reach);com.aetheria.network.CameraShakePayload.send(p,ticks,strength*k);}
    }
    private BossEffects(){}
}
