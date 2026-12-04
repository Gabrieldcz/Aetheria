package com.aetheria.util;
import net.minecraft.entity.mob.MobEntity;
/**
 * Mobs nobody is looking at think less often. A creature or citizen far from every player (beyond 24 blocks) and
 * outside every player's field of view runs its AI one tick in four; physics, gravity and collisions still run every
 * tick, and anything in a fight, ridden, leashed or hurt stays fully awake. Like the activation ranges of server
 * software, but keyed on what players can actually see.
 *
 * <p>Two things keep the saving from costing behaviour. First, only the <i>thinking</i> is skipped: a mob that is
 * walking a path keeps its feet ({@link #motor}) on every tick, so it does not walk three ticks blind between
 * thoughts, past the corner, off the wall-walk or into the door frame. Second, anything with urgent business
 * ({@link #urgent}: fleeing, falling back, running to an alarm, burning, a shield up) never dozes at all. What is left
 * to doze is standing, waiting and strolling, where a thought every fourth tick is plenty. A dozing mob thinks exactly
 * on the ticks where {@code (age+id)%STRIDE==0}; code that runs inside goals or {@code mobTick} must therefore use
 * countdowns or phases that are multiples of the stride, never a phase like {@code %100==50} that cannot fall on one.</p>
 */
public final class AiActivation {
    private static final double NEAR=24*24,SEEN=128*128,FOV_COS=.25;
    /** A dozing mob thinks one tick in this many. */
    public static final int STRIDE=4;
    /** -Daetheria.noCull=true turns view-based savings off, for A/B performance runs. */
    public static final boolean ENABLED=!Boolean.getBoolean("aetheria.noCull");
    public static boolean dormant(MobEntity m){
        if(!ENABLED||m.getWorld().isClient()||(m.age+m.getId())%STRIDE==0)return false;
        if(m.getTarget()!=null||m.hasPassengers()||m.hasVehicle()||m.hurtTime>0||m.isLeashed())return false;
        if(urgent(m))return false;
        for(var p:m.getWorld().getPlayers()){
            if(p.isSpectator())continue;
            double d2=p.squaredDistanceTo(m);
            if(d2<NEAR)return false;
            if(d2<SEEN){
                var look=p.getRotationVec(1F);var eye=p.getEyePos();
                double dx=m.getX()-eye.x,dy=m.getBodyY(.5)-eye.y,dz=m.getZ()-eye.z;
                if(look.x*dx+look.y*dy+look.z*dz>FOV_COS*Math.sqrt(d2))return false; // inside the view cone
            }
        }
        return true;
    }
    /**
     * Business that does not wait for an audience. A citizen says so itself (fleeing a monster, a guard falling back or
     * running to a gate whose bell rings, a shield raised, a talk under way); for the rest it is being on fire, having
     * been struck in the last five seconds, or hurrying (a herd in flight and a retreat both run at 1.3 or more, while
     * strolling, grazing and the daily round stay at 1 or under).
     */
    public static boolean urgent(MobEntity m){
        if(m.isOnFire()||m.isUsingItem())return true;
        if(m.getAttacker()!=null&&m.age-m.getLastAttackedTime()<100)return true;
        if(m instanceof com.aetheria.entity.CitizenEntity c)return c.urgent();
        return !m.getNavigation().isIdle()&&m.getMoveControl().getSpeed()>=1.25;
    }
    /**
     * The part of a skipped AI tick that is never skipped: the feet. While a path is being followed the navigation still
     * advances it and the move and jump controls still steer, exactly as on a waking tick, so the body is never driven
     * blind by the forward speed of three ticks ago. Goals, targeting and {@code mobTick} (the costly part) stay
     * skipped. A mob standing still costs nothing here. In water or lava the jump control is left alone: there "jumping"
     * is how a land animal keeps afloat (SwimGoal sets it on thinking ticks), and clearing it between thoughts would
     * let a dozing swimmer sink.
     */
    public static void motor(MobEntity m){
        if(m.getNavigation().isIdle())return;
        m.getNavigation().tick();m.getMoveControl().tick();
        if(!m.isTouchingWater()&&!m.isInLava())m.getJumpControl().tick();
    }
    private AiActivation(){}
}
