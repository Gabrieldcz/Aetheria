package com.aetheria.character;
import com.aetheria.network.AbilityFxPayload;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/**
 * Server side of the player-ability visuals: tells nearby clients which effect model to animate. Kinds are shared
 * with client.AbilityEffects; delay and duration are ticks.
 */
public final class AbilityFx {
    public static final int RING=0,TELEGRAPH=1,SLASH=2,ORB=3,BEAM=4,PILLAR=5,DOME=6,STREAK=7,SIGIL=8,AURA=9,BURST=10,END=11,VORTEX=12;
    /**
     * The elemental kinds (drawn textured by client.ElementFx): a crack running along the ground, a rolling wall of
     * water, a crescent swept in front of the caster, a funnel of wind, a jet that follows the caster's aim, the flash
     * of an elemental reaction, a tear in the air, and a message that only changes the colour of a live effect.
     */
    public static final int FISSURE=13,WAVE=14,ARC=15,TORNADO=16,JET=17,REACTION=18,RIFT=19,RECOLOR=20;
    /** ARC styles: a whip of water, a cut of wind (delay 0-2 widens the fan), a cut that opens the void. */
    public static final int ARC_WATER=0,ARC_WIND=1,ARC_VOID=2;
    /** SLASH styles. */
    public static final int SWEEP_RIGHT=0,SWEEP_LEFT=1,OVERHEAD=2,SPIN=3,SOUND_CONE=4,THRUST=5;
    /** ORB styles: 0 glowing orb, 1 arrow/needle, 2 thrown flask (gravity), 3 crackling sphere, 4 spear. BEAM/PILLAR style 1 = jagged lightning. */
    public static final int ORB_GLOW=0,ORB_NEEDLE=1,ORB_FLASK=2,ORB_STORM=3,ORB_SPEAR=4,ORB_WINDBLADE=5,ORB_SHARD=6,ORB_EMBER=7;
    private static int next=1;
    public static int id(){next=next==Integer.MAX_VALUE?1:next+1;return next;}
    public static void send(ServerWorld w,int kind,int id,int entity,Vec3d from,Vec3d to,double radius,int color,int style,int delay,int duration){
        var payload=new AbilityFxPayload(kind,id,entity,from,to,(float)radius,color&0xFFFFFF,style,Math.clamp(delay,0,400),Math.clamp(duration,0,1200));
        for(var p:PlayerLookup.around(w,from,80))ServerPlayNetworking.send(p,payload);
    }
    public static void ring(ServerWorld w,Vec3d c,double r,int color,int duration){send(w,RING,0,-1,c,c,r,color,0,0,duration);}
    public static void telegraph(ServerWorld w,Vec3d c,double r,int color,int fill,int linger){send(w,TELEGRAPH,0,-1,c,c,r,color,0,fill,fill+linger);}
    public static void slash(ServerWorld w,Entity caster,Vec3d dir,double reach,int color,int style,int duration){var o=caster.getPos().add(0,caster.getHeight()*.55,0);send(w,SLASH,0,caster.getId(),o,o.add(dir),reach,color,style,0,duration);}
    public static int orb(ServerWorld w,Vec3d from,Vec3d velocity,double size,int color,int style,int life){int id=id();send(w,ORB,id,-1,from,velocity,size,color,style,0,life);return id;}
    public static void beam(ServerWorld w,Vec3d from,Vec3d to,double width,int color,boolean lightning,int duration){send(w,BEAM,0,-1,from,to,width,color,lightning?1:0,0,duration);}
    public static void pillar(ServerWorld w,Vec3d at,double r,int color,int style,int duration){send(w,PILLAR,0,-1,at,at,r,color,style,0,duration);}
    public static void dome(ServerWorld w,Entity follow,Vec3d at,double r,int color,int style,int duration){send(w,DOME,0,follow==null?-1:follow.getId(),at,at,r,color,style,0,duration);}
    public static void streak(ServerWorld w,Vec3d from,Vec3d to,double width,int color,boolean lightning,int duration){send(w,STREAK,0,-1,from,to,width,color,lightning?1:0,0,duration);}
    public static int sigil(ServerWorld w,Entity follow,Vec3d at,double r,int color,int style,int duration){int id=id();send(w,SIGIL,id,follow==null?-1:follow.getId(),at,at,r,color,style,0,duration);return id;}
    public static void aura(ServerWorld w,Entity follow,Vec3d at,double r,int color,int style,int duration){send(w,AURA,0,follow==null?-1:follow.getId(),at,at,r,color,style,0,duration);}
    public static void burst(ServerWorld w,Vec3d at,double r,int color){send(w,BURST,0,-1,at,at,r,color,0,0,10);}
    public static void end(ServerWorld w,int id,Vec3d at,double r,int color){if(id!=0)send(w,END,id,-1,at,at,r,color,0,0,10);}
    public static void vortex(ServerWorld w,Vec3d c,double r,int color,int style,int duration){send(w,VORTEX,0,-1,c,c,r,color,style,0,duration);}
    /** style 0 cracked earth, 1 ice stakes; the crack front takes {@code run} ticks to reach {@code to}, then lingers. */
    public static void fissure(ServerWorld w,Vec3d from,Vec3d to,double width,int color,int style,int run,int linger){send(w,FISSURE,0,-1,from,to,width,color,style,Math.max(1,run),run+linger);}
    /** style 0 a wall rolling along {@code velocity} (blocks per tick), 1 a crest carried under {@code follow}'s feet. */
    public static int wave(ServerWorld w,Entity follow,Vec3d from,Vec3d velocity,double halfWidth,int color,int style,int life){int id=id();send(w,WAVE,id,follow==null?-1:follow.getId(),from,velocity,halfWidth,color,style,0,life);return id;}
    public static void arc(ServerWorld w,Entity caster,Vec3d dir,double reach,int color,int style,int stage,int duration){var o=caster.getPos().add(0,caster.getHeight()*.55,0);send(w,ARC,0,caster.getId(),o,o.add(dir),reach,color,style,stage,duration);}
    /** style 0 a funnel travelling along {@code velocity}, 1 a cyclone worn by {@code follow}, 2 a whirlpool on the ground. */
    public static int tornado(ServerWorld w,Entity follow,Vec3d from,Vec3d velocity,double radius,int color,int style,int life){int id=id();send(w,TORNADO,id,follow==null?-1:follow.getId(),from,velocity,radius,color,style,0,life);return id;}
    public static void recolor(ServerWorld w,int id,Vec3d at,int color){if(id!=0)send(w,RECOLOR,id,-1,at,at,0,color,0,0,1);}
    /** A stream from the caster's eyes along wherever they look, re-read every frame on the client. */
    public static void jet(ServerWorld w,Entity caster,double range,int color,int style,int duration){send(w,JET,0,caster.getId(),caster.getEyePos(),caster.getEyePos().add(caster.getRotationVector()),range,color,style,0,duration);}
    /** {@code kind}: a ComboRules.Kind ordinal, or one of ElementalAbilities.FX_* for a plain elemental burst. */
    public static void reaction(ServerWorld w,Vec3d at,double r,int color,int kind){send(w,REACTION,0,-1,at,at,r,color,kind,0,14);}
    public static void rift(ServerWorld w,Vec3d from,Vec3d to,double width,int color,int duration){send(w,RIFT,0,-1,from,to,width,color,0,0,duration);}
    /** Camera shake for everyone near a heavy impact, fading with distance; the client's own setting can switch it off. */
    public static void shake(ServerWorld w,Vec3d at,double reach,int ticks,float strength){
        for(var p:w.getPlayers(p->p.squaredDistanceTo(at)<reach*reach)){float k=(float)Math.max(.25,1-Math.sqrt(p.squaredDistanceTo(at))/reach);com.aetheria.network.CameraShakePayload.send(p,ticks,strength*k);}
    }
    private AbilityFx(){}
}
