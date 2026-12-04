package com.aetheria.expansion;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.particle.ParticleTypes;
import com.aetheria.network.CombatEffectPayload;
/**
 * Server side of the cosmetic spell shapes; nothing here spawns an entity. ring/line/burst are the planar display
 * meshes (palettes 0 arcane, 1 fire, 2 tide, 3 sap). laser and the frame-rendered shapes below (client SpellFx) take
 * eight palettes: {@link #ARCANE} {@link #FIRE} {@link #TIDE} {@link #SAP} {@link #VOID} {@link #FROST} {@link #STORM}
 * {@link #BONE}. Telegraphs ({@code warning}>0) may be re-sent every few ticks with the remaining warning: the client
 * keeps one effect and its clock. Every shape is finite (lifetime <= 240 ticks).
 */
public final class BossEffects {
    public static final int ARCANE=0,FIRE=1,TIDE=2,SAP=3,VOID=4,FROST=5,STORM=6,BONE=7;
    public static void ring(ServerWorld w,Vec3d at,double radius,boolean fire,int warning){ring(w,at,radius,fire?1:0,warning);}
    public static void line(ServerWorld w,Vec3d a,Vec3d b,boolean fire,int warning){line(w,a,b,fire?1:0,warning);}
    public static void burst(ServerWorld w,Vec3d at,double r,boolean fire){burst(w,at,r,fire?1:0);}
    public static void ring(ServerWorld w,Vec3d at,double radius,int palette,int warning){CombatEffectPayload.send(w,0,at,at,radius,palette,Math.max(0,warning),Math.max(0,warning)+10);}
    public static void line(ServerWorld w,Vec3d a,Vec3d b,int palette,int warning){CombatEffectPayload.send(w,1,a,b,1,palette,Math.max(0,warning),Math.max(0,warning)+8);}
    public static void burst(ServerWorld w,Vec3d at,double r,int palette){CombatEffectPayload.send(w,2,at,at,r,palette,0,12);w.spawnParticles(ParticleTypes.EXPLOSION,at.x,at.y+.2,at.z,1,0,0,0,0);}
    /** A boss laser: a thin flickering telegraph while {@code warning} runs, a full beam when it is 0 (LaserBeams). */
    public static void laser(ServerWorld w,Vec3d a,Vec3d b,int palette,int warning){CombatEffectPayload.send(w,13,a,b,1,palette,Math.max(0,warning),warning>0?warning:12);}
    /** Light and dust racing outward along the ground: real particles, so the wave moves smoothly at any frame rate. */
    public static void shockwave(ServerWorld w,Vec3d at,double radius,int palette){
        var spark=palette==1?ParticleTypes.FLAME:ParticleTypes.END_ROD;
        // End rods slow by 4% a tick, so a speed of radius/25 carries them out to the edge of the struck area.
        double speed=Math.min(1.2,radius/25),dust=speed*.55;
        for(int k=0;k<56;k++){double a=k*Math.PI*2/56;w.spawnParticles(spark,at.x+Math.cos(a)*.5,at.y+.25,at.z+Math.sin(a)*.5,0,Math.cos(a),.015,Math.sin(a),speed);}
        for(int k=0;k<20;k++){double a=k*Math.PI*2/20+.1;w.spawnParticles(ParticleTypes.CLOUD,at.x+Math.cos(a),at.y+.2,at.z+Math.sin(a),0,Math.cos(a),.03,Math.sin(a),dust);}
        w.spawnParticles(ParticleTypes.FLASH,at.x,at.y+.5,at.z,1,0,0,0,0);
    }
    // ---------------------------------------------------------------- frame-rendered shapes (client SpellFx)
    /** 14: an element rune circle on the ground that fills from the centre until {@code warning} runs out, then flashes. */
    public static void sigil(ServerWorld w,Vec3d at,double radius,int palette,int warning){CombatEffectPayload.send(w,14,at,at,radius,palette,Math.max(0,warning),Math.max(0,warning)+10);}
    /** 15: a lane on the ground from a to b, {@code halfWidth} to each side, chevrons running toward b; a streak when it fires. */
    public static void lane(ServerWorld w,Vec3d a,Vec3d b,double halfWidth,int palette,int warning){CombatEffectPayload.send(w,15,a,b,halfWidth,palette,Math.max(0,warning),Math.max(0,warning)+10);}
    /** 16: an impact: a shock ring racing out to {@code radius}, a flash, a column of light and element sparks; shakes nearby cameras. */
    public static void nova(ServerWorld w,Vec3d at,double radius,int palette){CombatEffectPayload.send(w,16,at,at,radius,palette,0,Math.clamp((int)(10+radius*1.2),12,26));}
    /** 17: a breath or spray cone from {@code apex} to {@code end}, {@code endRadius} wide at the far end. Re-send every few ticks
     *  (lifetime a little longer than the gap) while it lasts: the client glides the same cone to the new aim. */
    public static void cone(ServerWorld w,Vec3d apex,Vec3d end,double endRadius,int palette,int lifetime){CombatEffectPayload.send(w,17,apex,end,endRadius,palette,0,Math.clamp(lifetime,2,240));}
    /** 18: a spiral turning inward on the ground; dim while {@code warning} runs, then bright for the rest of {@code lifetime}. */
    public static void vortex(ServerWorld w,Vec3d at,double radius,int palette,int warning,int lifetime){CombatEffectPayload.send(w,18,at,at,radius,palette,Math.max(0,warning),Math.clamp(lifetime,Math.max(0,warning)+2,240));}
    /** 19: an eruption: a warned circle at {@code base}, then a column of light {@code height} tall bursting out of it. */
    public static void pillar(ServerWorld w,Vec3d base,double radius,double height,int palette,int warning){CombatEffectPayload.send(w,19,base,base.add(0,Math.max(1,height),0),radius,palette,Math.max(0,warning),Math.max(0,warning)+14);}
    /** 20: a comet from a to b: its shadow glows on b during {@code warning}, then it falls, arriving exactly {@code flight} ticks later. */
    public static void comet(ServerWorld w,Vec3d a,Vec3d b,double size,int palette,int warning,int flight){CombatEffectPayload.send(w,20,a,b,size,palette,Math.max(0,warning),Math.max(0,warning)+Math.max(1,flight));}
    /** 21: a ground sector from {@code apex} toward {@code toward} ({@code reach} long, {@code halfAngle} radians to each side)
     *  that fills during {@code warning}, then a crescent swing across it at chest height. */
    public static void wedge(ServerWorld w,Vec3d apex,Vec3d toward,double reach,double halfAngle,int palette,int warning){
        Vec3d d=toward.subtract(apex).multiply(1,0,1);if(d.lengthSquared()<1e-6)d=new Vec3d(0,0,1);
        CombatEffectPayload.send(w,21,apex,apex.add(d.normalize().multiply(reach)),Math.clamp(halfAngle,.1,Math.PI),palette,Math.max(0,warning),Math.max(0,warning)+12);
    }
    /** 22: a safe circle (an upright curtain of calm light) that holds until {@code warning} runs out. */
    public static void refuge(ServerWorld w,Vec3d at,double radius,int palette,int warning){CombatEffectPayload.send(w,22,at,at,radius,palette,Math.max(0,warning),Math.max(0,warning)+10);}
    /** 23: a ring that runs outward along the ground at a constant speed, reaching {@code radius} after {@code travel}
     *  ticks (match the damage front: jump it). During {@code warning} a small rune circle marks the source. */
    public static void ripple(ServerWorld w,Vec3d at,double radius,int palette,int warning,int travel){CombatEffectPayload.send(w,23,at,at,radius,palette,Math.max(0,warning),Math.max(0,warning)+Math.clamp(travel,1,200));}
    /** Camera shake for every player near {@code at}, weaker with distance (respects their reduced-motion setting client-side). */
    public static void quake(ServerWorld w,Vec3d at,double reach,int ticks,float strength){
        for(var p:w.getPlayers(p->p.squaredDistanceTo(at)<reach*reach)){float k=(float)Math.max(.3,1-Math.sqrt(p.squaredDistanceTo(at))/reach);com.aetheria.network.CameraShakePayload.send(p,ticks,strength*k);}
    }
    private BossEffects(){}
}
