package com.aetheria.character;
import com.aetheria.network.AbilityFxPayload;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/**
 * Lado servidor dos visuais das habilidades do jogador: diz aos clientes próximos qual modelo de efeito animar. Os tipos são
 * compartilhados com client.AbilityEffects; delay e duração são em ticks.
 */
public final class AbilityFx {
    public static final int RING=0,TELEGRAPH=1,SLASH=2,ORB=3,BEAM=4,PILLAR=5,DOME=6,STREAK=7,SIGIL=8,AURA=9,BURST=10,END=11,VORTEX=12;
    /**
     * Os tipos elementais (desenhados com textura por client.ElementFx): uma rachadura correndo pelo chão, uma parede de
     * água rolando, um crescente varrido à frente de quem conjura, um funil de vento, um jato que segue a mira, o clarão
     * de uma reação elemental, um rasgo no ar e uma mensagem que só muda a cor de um efeito ativo.
     */
    public static final int FISSURE=13,WAVE=14,ARC=15,TORNADO=16,JET=17,REACTION=18,RIFT=19,RECOLOR=20;
    /** The ground giving way where a block is torn out of it (styles in {@link #cracks}) and fragments drawn in to a point. */
    public static final int CRACKS=21;
    /** Estilos de ARC: um chicote de água, um corte de vento (delay 0-2 abre o leque), um corte que abre o vazio. */
    public static final int ARC_WATER=0,ARC_WIND=1,ARC_VOID=2;
    /** Estilos de SLASH. */
    public static final int SWEEP_RIGHT=0,SWEEP_LEFT=1,OVERHEAD=2,SPIN=3,SOUND_CONE=4,THRUST=5;
    /** Estilos de ORB: 0 orbe brilhante, 1 flecha/agulha, 2 frasco arremessado (gravidade), 3 esfera crepitante, 4 lança. BEAM/PILLAR estilo 1 = raio irregular. */
    public static final int ORB_GLOW=0,ORB_NEEDLE=1,ORB_FLASK=2,ORB_STORM=3,ORB_SPEAR=4,ORB_WINDBLADE=5,ORB_SHARD=6,ORB_EMBER=7;
    /** AURA style of the Wolf Aspect: a pale wolf runs beside the wearer (client.SpectralWolf). */
    public static final int AURA_WOLF=9;
    private static int next=1;
    public static int id(){next=next==Integer.MAX_VALUE?1:next+1;return next;}
    /** Isolated QA only: told the kind and the duration of every effect sent (a dome's life against its buff's). */
    public static java.util.function.BiConsumer<Integer,Integer> qaListener;
    /** Isolated QA only: told the kind and the radius of every effect sent (a heal's ring against its reach). */
    public static java.util.function.BiConsumer<Integer,Double> qaRadiusListener;
    /** Isolated QA only: told the kind and the place of every effect sent (a circle on the ground, not in the air). */
    public static java.util.function.BiConsumer<Integer,Vec3d> qaPlaceListener;
    public static void send(ServerWorld w,int kind,int id,int entity,Vec3d from,Vec3d to,double radius,int color,int style,int delay,int duration){
        if(qaListener!=null)qaListener.accept(kind,duration);if(qaRadiusListener!=null)qaRadiusListener.accept(kind,radius);if(qaPlaceListener!=null)qaPlaceListener.accept(kind,from);
        var payload=new AbilityFxPayload(kind,id,entity,from,to,(float)radius,color&0xFFFFFF,style,Math.clamp(delay,0,400),Math.clamp(duration,0,1200));
        for(var p:PlayerLookup.around(w,from,80))ServerPlayNetworking.send(p,payload);
    }
    public static void ring(ServerWorld w,Vec3d c,double r,int color,int duration){send(w,RING,0,-1,c,c,r,color,0,0,duration);}
    public static void telegraph(ServerWorld w,Vec3d c,double r,int color,int fill,int linger){send(w,TELEGRAPH,0,-1,c,c,r,color,0,fill,fill+linger);}
    /** A warning and its pillar under one id, so that {@link #end} can take both back when what they announce will not come (F2). */
    public static int warning(ServerWorld w,Vec3d c,double r,int color,int fill,int linger,double pillar){int id=id();send(w,TELEGRAPH,id,-1,c,c,r,color,0,fill,fill+linger);send(w,PILLAR,id,-1,c,c,pillar,color,0,0,fill);return id;}
    public static void slash(ServerWorld w,Entity caster,Vec3d dir,double reach,int color,int style,int duration){var o=caster.getPos().add(0,caster.getHeight()*.55,0);send(w,SLASH,0,caster.getId(),o,o.add(dir),reach,color,style,0,duration);}
    public static int orb(ServerWorld w,Vec3d from,Vec3d velocity,double size,int color,int style,int life){int id=id();send(w,ORB,id,-1,from,velocity,size,color,style,0,life);return id;}
    public static void beam(ServerWorld w,Vec3d from,Vec3d to,double width,int color,boolean lightning,int duration){send(w,BEAM,0,-1,from,to,width,color,lightning?1:0,0,duration);}
    public static void pillar(ServerWorld w,Vec3d at,double r,int color,int style,int duration){send(w,PILLAR,0,-1,at,at,r,color,style,0,duration);}
    /** A pillar that {@link #end} can take back when what it stands for is gone (a sentry out of shots). */
    public static int pillarId(ServerWorld w,Vec3d at,double r,int color,int style,int duration){int id=id();send(w,PILLAR,id,-1,at,at,r,color,style,0,duration);return id;}
    public static void dome(ServerWorld w,Entity follow,Vec3d at,double r,int color,int style,int duration){send(w,DOME,0,follow==null?-1:follow.getId(),at,at,r,color,style,0,duration);}
    public static void streak(ServerWorld w,Vec3d from,Vec3d to,double width,int color,boolean lightning,int duration){send(w,STREAK,0,-1,from,to,width,color,lightning?1:0,0,duration);}
    public static int sigil(ServerWorld w,Entity follow,Vec3d at,double r,int color,int style,int duration){int id=id();send(w,SIGIL,id,follow==null?-1:follow.getId(),at,at,r,color,style,0,duration);return id;}
    public static void aura(ServerWorld w,Entity follow,Vec3d at,double r,int color,int style,int duration){send(w,AURA,0,follow==null?-1:follow.getId(),at,at,r,color,style,0,duration);}
    /** An aura that {@link #end} can take back early (a meditation broken off). */
    public static int auraId(ServerWorld w,Entity follow,Vec3d at,double r,int color,int style,int duration){int id=id();send(w,AURA,id,follow==null?-1:follow.getId(),at,at,r,color,style,0,duration);return id;}
    public static void burst(ServerWorld w,Vec3d at,double r,int color){send(w,BURST,0,-1,at,at,r,color,0,0,10);}
    public static void end(ServerWorld w,int id,Vec3d at,double r,int color){if(id!=0)send(w,END,id,-1,at,at,r,color,0,0,10);}
    public static void vortex(ServerWorld w,Vec3d c,double r,int color,int style,int duration){send(w,VORTEX,0,-1,c,c,r,color,style,0,duration);}
    /** A vortex that turns around an entity wherever it goes (drawn 0.2 above its feet). */
    public static void vortex(ServerWorld w,Entity follow,double r,int color,int style,int duration){Vec3d c=follow.getPos().add(0,.2,0);send(w,VORTEX,0,follow.getId(),c,c,r,color,style,0,duration);}
    /** estilo 0 terra rachada, 1 estacas de gelo; a frente da rachadura leva {@code run} ticks para chegar a {@code to} e depois permanece. */
    public static void fissure(ServerWorld w,Vec3d from,Vec3d to,double width,int color,int style,int run,int linger){send(w,FISSURE,0,-1,from,to,width,color,style,Math.max(1,run),run+linger);}
    /** estilo 0 uma parede rolando ao longo de {@code velocity} (blocos por tick), 1 uma crista levada sob os pés de {@code follow}. */
    public static int wave(ServerWorld w,Entity follow,Vec3d from,Vec3d velocity,double halfWidth,int color,int style,int life){int id=id();send(w,WAVE,id,follow==null?-1:follow.getId(),from,velocity,halfWidth,color,style,0,life);return id;}
    public static void arc(ServerWorld w,Entity caster,Vec3d dir,double reach,int color,int style,int stage,int duration){var o=caster.getPos().add(0,caster.getHeight()*.55,0);send(w,ARC,0,caster.getId(),o,o.add(dir),reach,color,style,stage,duration);}
    /** estilo 0 um funil viajando ao longo de {@code velocity}, 1 um ciclone vestido por {@code follow}, 2 um redemoinho no chão. */
    public static int tornado(ServerWorld w,Entity follow,Vec3d from,Vec3d velocity,double radius,int color,int style,int life){int id=id();send(w,TORNADO,id,follow==null?-1:follow.getId(),from,velocity,radius,color,style,0,life);return id;}
    public static void recolor(ServerWorld w,int id,Vec3d at,int color){if(id!=0)send(w,RECOLOR,id,-1,at,at,0,color,0,0,1);}
    /** Um jorro saindo dos olhos de quem conjura para onde quer que olhe, relido a cada frame no cliente. */
    public static void jet(ServerWorld w,Entity caster,double range,int color,int style,int duration){send(w,JET,0,caster.getId(),caster.getEyePos(),caster.getEyePos().add(caster.getRotationVector()),range,color,style,0,duration);}
    /** {@code kind}: um ordinal de ComboRules.Kind, ou um dos ElementalAbilities.FX_* para uma explosão elemental simples. */
    public static void reaction(ServerWorld w,Vec3d at,double r,int color,int kind){send(w,REACTION,0,-1,at,at,r,color,kind,0,14);}
    /**
     * Cracks running out over the ground from the top of a block that is being torn out. Style 0: round a real hole,
     * they flare and cool. Style 1: where no block is taken, the same round a dark pit that is only drawn and stays as
     * long as a real hole would.
     */
    public static void cracks(ServerWorld w,Vec3d top,double r,int color,int style,int duration){send(w,CRACKS,0,-1,top,top,r,color,style,0,duration);}
    /** Fragments drawn in to {@code follow} from {@code r} blocks all round it: a rock taking shape where there is no ground to tear it from. */
    public static void gather(ServerWorld w,Entity follow,Vec3d at,double r,int color,int duration){send(w,CRACKS,0,follow==null?-1:follow.getId(),at,at,r,color,2,0,duration);}
    public static void rift(ServerWorld w,Vec3d from,Vec3d to,double width,int color,int duration){send(w,RIFT,0,-1,from,to,width,color,0,0,duration);}
    /** Tremor de câmera para todos perto de um impacto pesado, diminuindo com a distância; a configuração do próprio cliente pode desligá-lo. */
    public static void shake(ServerWorld w,Vec3d at,double reach,int ticks,float strength){
        for(var p:w.getPlayers(p->p.squaredDistanceTo(at)<reach*reach)){float k=(float)Math.max(.25,1-Math.sqrt(p.squaredDistanceTo(at))/reach);com.aetheria.network.CameraShakePayload.send(p,ticks,strength*k);com.aetheria.util.QaCounters.bump("shake_sent");}
    }
    /**
     * A shake felt by the caster and by players who are not the caster's allies: a friend's spell does not rattle a
     * clanmate's view (F2: the absolute zero reached allies twenty blocks off).
     */
    public static void shakeFoes(ServerWorld w,net.minecraft.server.network.ServerPlayerEntity caster,Vec3d at,double reach,int ticks,float strength){
        for(var p:w.getPlayers(p->p.squaredDistanceTo(at)<reach*reach&&(p==caster||!ClassCombat.ally(caster,p)))){
            float k=(float)Math.max(.25,1-Math.sqrt(p.squaredDistanceTo(at))/reach);com.aetheria.network.CameraShakePayload.send(p,ticks,strength*k);com.aetheria.util.QaCounters.bump("shake_sent");}
    }
    private AbilityFx(){}
}
