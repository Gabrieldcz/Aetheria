package com.aetheria.character;

import com.aetheria.util.AbilityMath;
import com.aetheria.util.AimMath;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Where every aimed ability goes: the one set of aiming rules of all 147 (the rock of the geomancer set them, F1). A
 * cast is aimed when it is <b>let go</b>, not when its key is pressed: the server already receives the player's view
 * every tick, so the view at the end of the windup is the one that counts and moving the mouse during the windup moves
 * the shot. An echo (the "echo" keystone) repeats its original and is never aimed again.
 *
 * <p>The <b>mark</b> is, in this order: the foe under the client's <b>lock-on</b>, if the server agrees it is alive, a
 * foe, in sight, within reach and not far from the view (the third-person lock tips the camera down to see over the
 * shoulder, so the view itself is not on the foe); the foe <b>nearest the middle of the view</b>, within the four
 * degrees of the light aim assist or under the crosshair itself, when the player has the assist on (Options of the
 * HUD); otherwise nothing, and the ability goes to the <b>point under the crosshair</b>: the first block or foe the line
 * of sight meets within its range.</p>
 *
 * <p>What each kind of ability asks:</p>
 * <ul>
 *   <li>{@link #direction}: a cut, a cone, a beam, a dash: the way to the mark, else the view.</li>
 *   <li>{@link #projectile}: a bolt in a straight line: through the point it must pass, from the hand (not the eye), and
 *   a mark that walks is <b>led</b> (its place is sampled every tick of the windup; {@link AimMath#intercept}).</li>
 *   <li>{@link #lob}: a thrown flask: an arc that lands on the mark or the point under the crosshair.</li>
 *   <li>{@link #ground}: a circle on the ground (a meteor, a trap, a storm): at the mark's feet, else where the view
 *   meets the ground.</li>
 *   <li>{@link #single}: one foe picked by the look (a curse, a drain, a chain): the mark, else the foe nearest the
 *   view inside the ability's cone.</li>
 * </ul>
 */
public final class AimService {
    /**
     * What a thrown thing is let go at: the view, the point it must pass through, the foe that point belongs to (or
     * null), whether that foe is the locked one, and the ticks the flight takes.
     */
    public record Shot(Vec3d look,Vec3d point,LivingEntity target,boolean locked,int ticks){}
    private static final int SAMPLES=4;
    /** A locked foe farther than this is no longer the mark, whatever the ability's own range. */
    private static final double LOCK_REACH=48;
    private static final class Track{int entity=-1,count;long tick=-1;final Vec3d[] at=new Vec3d[SAMPLES];}
    private static final Map<UUID,Track> TRACKS=new HashMap<>();

    /** The middle of the body, the point the lock-on camera itself looks at. */
    static Vec3d body(LivingEntity e){return e.getPos().add(0,e.getHeight()*.55,0);}
    private static double degrees(Vec3d a,Vec3d b){return AimMath.degrees(a.x,a.y,a.z,b.x,b.y,b.z);}
    /** Abilities whose shot takes long enough to arrive that a walking foe must be led: the rock and every bolt. */
    static boolean leads(String effect){
        return effect.equals("rockthrow")||AbilityMath.isProjectile(effect)&&!AbilityMath.isFlask(effect)&&!effect.equals("balllightning");
    }

    private static LivingEntity locked(ServerPlayerEntity p,int lock,Vec3d eye,Vec3d look){
        if(lock<0||!(p.getServerWorld().getEntityById(lock) instanceof LivingEntity e)||e==p||!e.isAlive()||!ClassCombat.enemy(p,e))return null;
        Vec3d to=body(e).subtract(eye);
        return to.lengthSquared()<=LOCK_REACH*LOCK_REACH&&degrees(look,to)<=AimMath.LOCK_DEGREES&&p.canSee(e)?e:null;
    }
    private static LivingEntity central(ServerPlayerEntity p,Vec3d eye,Vec3d look,double range){
        Vec3d end=eye.add(look.multiply(range));LivingEntity best=null;double bestAngle=Double.MAX_VALUE;
        for(var e:p.getServerWorld().getEntitiesByClass(LivingEntity.class,new Box(eye,end).expand(2.5),e->e!=p&&e.isAlive()&&ClassCombat.enemy(p,e))){
            Vec3d to=body(e).subtract(eye);if(to.lengthSquared()>(range+1)*(range+1))continue;
            double angle=degrees(look,to);
            // A big body close by fills far more of the view than four degrees: whatever the line of sight passes through counts too.
            if(angle>AimMath.ASSIST_DEGREES&&!e.getBoundingBox().contains(eye)&&e.getBoundingBox().expand(.1).raycast(eye,end).isEmpty())continue;
            if(angle<bestAngle&&p.canSee(e)){bestAngle=angle;best=e;}
        }
        return best;
    }
    /** The mark of a cast now: the locked foe, else (with the assist on) the foe in the middle of the view, else null. */
    static LivingEntity mark(ServerPlayerEntity p,ClassCombat.Cast cast,double range){
        if(cast.echo())return null;
        Vec3d eye=p.getEyePos(),look=p.getRotationVector().normalize();
        return target(p,cast,eye,look,range);
    }
    private static LivingEntity target(ServerPlayerEntity p,ClassCombat.Cast cast,Vec3d eye,Vec3d look,double range){
        var e=locked(p,cast.lock(),eye,look);
        return e!=null||!cast.assist()?e:central(p,eye,look,range);
    }
    /** The first block or foe the line of sight meets within the range; the end of the range if it meets nothing. */
    private static Vec3d under(ServerPlayerEntity p,Vec3d eye,Vec3d look,double range){
        var w=p.getServerWorld();Vec3d end=eye.add(look.multiply(range));
        var block=w.raycast(new RaycastContext(eye,end,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p));
        Vec3d point=block.getType()==HitResult.Type.MISS?end:block.getPos();double reach=point.squaredDistanceTo(eye);
        for(var e:w.getEntitiesByClass(LivingEntity.class,new Box(eye,point).expand(1),e->e!=p&&e.isAlive()&&ClassCombat.enemy(p,e))){
            var hit=e.getBoundingBox().raycast(eye,point);
            if(hit.isPresent()&&hit.get().squaredDistanceTo(eye)<reach){reach=hit.get().squaredDistanceTo(eye);point=hit.get();}
        }
        return point;
    }

    private static void sample(ServerPlayerEntity p,LivingEntity e){
        var t=TRACKS.computeIfAbsent(p.getUuid(),k->new Track());long now=p.getServerWorld().getTime();
        if(e==null){t.entity=-1;t.count=0;return;}
        if(t.entity!=e.getId()||now-t.tick>2){t.entity=e.getId();t.count=0;}
        if(t.tick==now&&t.count>0)return;
        System.arraycopy(t.at,0,t.at,1,SAMPLES-1);t.at[0]=e.getPos();t.count=Math.min(SAMPLES,t.count+1);t.tick=now;
    }
    /** Blocks a tick the foe has been moving over the ground these last ticks. */
    private static Vec3d velocity(ServerPlayerEntity p,LivingEntity e){
        var t=TRACKS.get(p.getUuid());
        if(t!=null&&t.entity==e.getId()&&t.count>=2){Vec3d d=t.at[0].subtract(t.at[t.count-1]).multiply(1.0/(t.count-1));return new Vec3d(d.x,0,d.z);}
        return new Vec3d(e.getX()-e.prevX,0,e.getZ()-e.prevZ);
    }

    /** Every tick of the windup: the foe the cast would be let go at now is watched, so it can be led. */
    static void watch(ServerPlayerEntity p,ClassCombat.Cast cast){
        if(!leads(cast.skill().effect()))return;
        Vec3d eye=p.getEyePos(),look=p.getRotationVector().normalize();
        sample(p,target(p,cast,eye,look,ClassCombat.range(p,cast.skill())));
    }
    /**
     * The direction of a cast that arrives at once (a cut, a cone, a beam, a dash): from {@code origin} to the mark when
     * there is one within the ability's reach, else along the view as it is now.
     */
    static Vec3d direction(ServerPlayerEntity p,ClassCombat.Cast cast,Vec3d origin){
        Vec3d look=p.getRotationVector().normalize();
        var e=mark(p,cast,ClassCombat.range(p,cast.skill())+1.5);
        if(e==null)return look;
        Vec3d to=body(e).subtract(origin);
        return to.lengthSquared()<.04?look:to.normalize();
    }
    /** The mark of a thing thrown from {@code from} at {@code speed} blocks a tick, within {@code range} of the eyes. */
    static Shot shot(ServerPlayerEntity p,ClassCombat.Cast cast,Vec3d from,double range,double speed){
        Vec3d eye=p.getEyePos(),look=p.getRotationVector().normalize();
        LivingEntity e=target(p,cast,eye,look,range);
        if(e!=null){
            sample(p,e);Vec3d v=velocity(p,e),to=body(e).subtract(from);
            double[] lead=AimMath.intercept(to.x,to.y,to.z,v.x,v.z,speed);
            return new Shot(look,from.add(lead[0],lead[1],lead[2]),e,e.getId()==cast.lock(),(int)lead[3]);
        }
        Vec3d point=under(p,eye,look,range);
        return new Shot(look,point,null,false,AimMath.flightTicks(point.distanceTo(from),speed));
    }
    /**
     * The way a straight bolt leaves the hand at {@code from}: through the point it must pass (the led mark, else the
     * point under the crosshair), so it does not fly a hand's width below what the player is looking at.
     */
    static Vec3d projectile(ServerPlayerEntity p,ClassCombat.Cast cast,Vec3d from,double range,double speed){
        Vec3d look=p.getRotationVector().normalize();
        if(cast.echo())return cast.direction();
        Vec3d to=shot(p,cast,from,range,speed).point().subtract(from);
        // Something right against the hand (or behind it, under the crosshair) is not worth bending the throw for.
        return to.lengthSquared()<1||to.dotProduct(look)<=0?look:to.normalize();
    }
    /** The first velocity of a flask from {@code from} that lands on the mark's feet or on the point under the crosshair. */
    static Vec3d lob(ServerPlayerEntity p,ClassCombat.Cast cast,Vec3d from,Vec3d dir,double range,double gravity){
        Vec3d goal;
        if(cast.echo())goal=ClassCombat.ground(p,from,dir,range);
        else{var e=mark(p,cast,range);goal=e!=null?e.getPos().add(0,e.getHeight()*.3,0):under(p,p.getEyePos(),p.getRotationVector().normalize(),range);}
        Vec3d to=goal.subtract(from);double[] v=AimMath.lob(to.x,to.y,to.z,gravity);
        return new Vec3d(v[0],v[1],v[2]);
    }
    /** The middle of a circle cast on the ground: under the mark when there is one within range, else where the view meets the floor. */
    static Vec3d ground(ServerPlayerEntity p,ClassCombat.Cast cast,Vec3d origin,Vec3d dir,double range){
        var e=mark(p,cast,range+1);
        if(e!=null&&e.getPos().squaredDistanceTo(origin)<=(range+1)*(range+1))return floor(p,e.getPos());
        if(cast.echo())return ClassCombat.ground(p,origin,dir,range);
        // The point under the crosshair, a foe's body included: looking at a foe puts the circle at its feet, not on
        // the far ground the line of sight would meet behind it.
        return floor(p,under(p,p.getEyePos(),p.getRotationVector().normalize(),range));
    }
    /** How far below an aimed point the floor is looked for. */
    static final double FLOOR_DEPTH=32;
    /** The floor under a point (a flier's shadow), a little above it; the point itself over the void. */
    private static Vec3d floor(ServerPlayerEntity p,Vec3d at){
        // F2: deep enough for a look aimed up (a point well over the ground still finds the floor below it); only the void keeps the point in the air.
        var hit=p.getServerWorld().raycast(new RaycastContext(at.add(0,1,0),at.add(0,-FLOOR_DEPTH,0),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p));
        return hit.getType()==HitResult.Type.MISS?at:hit.getPos().add(0,.1,0);
    }
    /** The one foe an ability picked by the look strikes: the mark within range, else the nearest foe within the cone of {@code dot}. */
    static LivingEntity single(ServerPlayerEntity p,ClassCombat.Cast cast,Vec3d origin,Vec3d dir,double range,double dot){
        var e=mark(p,cast,range);
        if(e!=null&&e.getPos().squaredDistanceTo(origin)<=(range+1)*(range+1))return e;
        return com.aetheria.skills.SkillEffects.findTarget(p.getServerWorld(),p,origin,dir,range,dot);
    }
    static void forget(UUID id){TRACKS.remove(id);}
    private AimService(){}
}
