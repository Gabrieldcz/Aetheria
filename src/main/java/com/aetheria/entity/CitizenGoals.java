package com.aetheria.entity;

import com.aetheria.city.CityStreetLife;
import com.aetheria.util.GuardTactics;
import com.aetheria.util.MobSense;
import java.util.EnumSet;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.DoorInteractGoal;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

/** The guards' fighting: swordsmen close in (from the flank when a comrade is already on the foe), archers keep their distance. */
final class CitizenGoals {
    /** A foe worth fighting: alive, within the walls (or right at the guard's side), and a player only while wanted. */
    static boolean valid(CitizenEntity g,LivingEntity t){
        if(t==null||!t.isAlive()||t.isRemoved()||t instanceof CitizenEntity)return false;
        if(t instanceof PlayerEntity p&&(p.isCreative()||p.isSpectator()||!CityStreetLife.wanted(p,g.city())))return false;
        double d2=g.squaredDistanceTo(t);
        return d2<48*48&&(d2<36||CityStreetLife.inside(g,t));
    }
    /**
     * The line an arrow really takes from {@code from} to {@code to} at this speed (its arc, see {@link GuardTactics#flight})
     * is free of blocks: a line of sight over a lintel, under a jetty or past a merlon is not yet a shot. Null when it
     * is clear, else what it would hit.
     */
    static net.minecraft.util.math.BlockPos arcBlocked(World w,LivingEntity shooter,Vec3d from,Vec3d to,double speed){
        double dx=to.x-from.x,dy=to.y-from.y,dz=to.z-from.z,h=Math.hypot(dx,dz);
        // Legs of two ticks of flight (three on a long shot): the arc bends too little within one to matter.
        double[][] f=GuardTactics.flight(GuardTactics.launch(dx,dy,dz,speed),h,h>24?3:2);
        Vec3d a=from;
        for(int i=1;i<f.length;i++){
            Vec3d b=from.add(f[i][0],f[i][1],f[i][2]);
            var hit=w.raycast(new RaycastContext(a,b,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,shooter));
            // The ground the mark stands on is not in the way.
            if(hit.getType()!=HitResult.Type.MISS&&hit.getPos().squaredDistanceTo(to)>1.6)return ((net.minecraft.util.hit.BlockHitResult)hit).getBlockPos();
            a=b;
        }
        return null;
    }

    static final class GuardCombat extends Goal {
        private final CitizenEntity g;private final com.aetheria.util.PathThrottle chase=new com.aetheria.util.PathThrottle();
        private final com.aetheria.util.Tactics.Stuck stuck=new com.aetheria.util.Tactics.Stuck();
        private int cooldown,shot,repath,allies,backOff,think,failures,noLine,closeIn,detour,side=1;private double nearest=Double.MAX_VALUE;
        GuardCombat(CitizenEntity g){this.g=g;setControls(EnumSet.of(Control.MOVE,Control.LOOK));}
        @Override public boolean canStart(){return g.guard()&&!g.sentinel()&&!g.talking()&&!g.retreating()&&valid(g,g.getTarget());}
        @Override public boolean shouldContinue(){return canStart();}
        @Override public boolean shouldRunEveryTick(){return true;}
        @Override public void start(){g.armUp();chase.reset();stuck.reset();repath=0;shot=10;think=0;failures=0;noLine=0;closeIn=0;detour=0;nearest=Double.MAX_VALUE;side=(g.getUuid().hashCode()&1)==0?1:-1;}
        @Override public void stop(){g.getNavigation().stop();chase.reset();g.clearActiveItem();if(!valid(g,g.getTarget()))g.setTarget(null);}
        @Override public void tick(){
            var t=g.getTarget();if(t==null)return;
            g.getLookControl().lookAt(t,30,30);
            if(cooldown>0)cooldown--;if(repath>0)repath--;if(backOff>0)backOff--;if(closeIn>0)closeIn--;if(detour>0)detour--;
            // Wounded: fall back to heal and let the others hold (CitizenEntity.retreat).
            if(g.getHealth()<g.getMaxHealth()*.35F){g.retreat(t);return;}
            if(g.age%20==0)allies=CityStreetLife.alliesOn(g,t);
            double d2=g.squaredDistanceTo(t);
            if(++think>=5){think=0;if(progress(t,d2))return;}
            if(g.archer())ranged(t,d2);else melee(t,d2);
        }
        /**
         * Four times a second: a guard that is not fighting and is getting no nearer (a foe below the wall-walk, behind a
         * fence, across a moat) reads what is in the way, hops it or walks round, and after four such failures leaves
         * that foe to someone who can reach it instead of standing wedged in a corner. True when the foe was given up.
         */
        private boolean progress(LivingEntity t,double d2){
            double d=Math.sqrt(d2);
            if(d<nearest-1){nearest=d;failures=0;}
            boolean engaged=g.archer()?d2<=20*20&&g.getVisibilityCache().canSee(t):g.isInAttackRange(t)||backOff>0;
            if(engaged){failures=0;stuck.reset();return false;}
            if(!stuck.sample(g.getX(),g.getZ(),true,com.aetheria.util.Tactics.STUCK_SAMPLES))return false;
            stuck.reset();chase.reset();failures++;
            if(GuardTactics.givesUp(failures)){g.shun(t,GuardTactics.SHUN_TICKS);g.getNavigation().stop();g.setTarget(null);return true;}
            // Walk-only recovery: a guard never throws itself off the wall after a monster.
            Vec3d to=t.getPos().subtract(g.getPos());
            if(MobSense.ahead(g,to.x,to.z)==MobSense.Obstacle.STEP&&g.isOnGround()&&MobSense.headroom(g,1.25))g.getJumpControl().setActive();
            else if(MobSense.detour(g,t.getX(),t.getZ(),side,1.15)){detour=25;repath=25;}
            side=-side;
            return false;
        }

        private void melee(LivingEntity t,double d2){
            // A creeper about to burst: one blow, then step back and let it go off alone.
            if(t instanceof CreeperEntity c&&c.getFuseSpeed()>0||backOff>0){if(repath<=0){away(t,6,1.2);repath=8;}shield(true);return;}
            boolean ranged=t instanceof net.minecraft.entity.mob.AbstractSkeletonEntity||t instanceof net.minecraft.entity.ai.RangedAttackMob;
            // Closing on an archer behind the shield; against the rest the shield comes down to strike.
            shield(ranged&&d2>12);
            if(detour>0&&!g.getNavigation().isIdle()){/* walking round whatever was in the way */}
            else if(allies>0&&d2>9){
                // Someone is already on it: come round the side instead of queueing behind them.
                if(repath<=0){var flank=flank(t,2.5,(g.getUuid().hashCode()&1)==0?1:-1);g.getNavigation().startMovingTo(flank.x,flank.y,flank.z,1.15);repath=10;}
            }else chase.chase(g,t,1.15);
            if(cooldown<=0&&g.isInAttackRange(t)&&g.getVisibilityCache().canSee(t)){
                g.clearActiveItem();g.swingHand(Hand.MAIN_HAND);g.tryAttack(t);cooldown=20;
                if(t instanceof CreeperEntity)backOff=30;
            }
        }
        private void ranged(LivingEntity t,double d2){
            boolean sees=g.getVisibilityCache().canSee(t);
            if(detour>0&&!g.getNavigation().isIdle()){/* walking round whatever was in the way */}
            else if(d2<36||t instanceof CreeperEntity&&d2<64){if(repath<=0){away(t,7,1.1);repath=12;}}
            // No line from here after several tries: close the distance to change the angle (never nearer than six blocks).
            else if(d2>14*14||!sees||closeIn>0&&d2>49)chase.chase(g,t,1);
            else if(repath<=0){g.getNavigation().stop();chase.reset();}
            if(--shot>0||!sees||d2>20*20)return;
            var w=(ServerWorld)g.getWorld();
            // Where the arrow leaves (as ArrowEntity places it) and the mark it is loosed at.
            Vec3d from=new Vec3d(g.getX(),g.getEyeY()-.1,g.getZ()),mark=new Vec3d(t.getX(),t.getBodyY(1/3D),t.getZ());
            // The shot must be clear along the arrow's own arc (a lintel, a jetty or a parapet over the line of sight
            // catches it) and of friends; otherwise step to one side, then the other, and in the end move in.
            if(!clear(w,t)||arcBlocked(w,g,from,mark,1.6)!=null){
                if(repath<=0){
                    var step=flank(t,Math.clamp(Math.sqrt(d2),6,12),GuardTactics.lineSide(noLine,side));
                    g.getNavigation().startMovingTo(step.x,step.y,step.z,1);repath=20;
                    if(++noLine>=GuardTactics.NO_LINE_CLOSE_IN){noLine=0;closeIn=60;}
                }
                shot=10;return;
            }
            noLine=0;
            var bow=g.getMainHandStack();
            var arrow=new ArrowEntity(w,g,new ItemStack(Items.ARROW),bow.isOf(Items.BOW)?bow:null);
            double[] v=GuardTactics.launch(mark.x-from.x,mark.y-from.y,mark.z-from.z,1.6);
            arrow.setVelocity(v[0],v[1],v[2],1.6F,3);arrow.pickupType=PersistentProjectileEntity.PickupPermission.DISALLOWED;
            g.swingHand(Hand.MAIN_HAND);g.playSound(SoundEvents.ENTITY_ARROW_SHOOT,1,1/(g.getRandom().nextFloat()*.4F+.8F));
            w.spawnEntity(arrow);shot=28+g.getRandom().nextInt(12);
        }
        /** Nobody of the town or a peaceful player on the line of fire. */
        private boolean clear(ServerWorld w,LivingEntity t){
            var a=g.getEyePos();var b=t.getBoundingBox().getCenter();var seg=b.subtract(a);double len2=seg.lengthSquared();
            for(var e:w.getEntitiesByClass(LivingEntity.class,new Box(a,b).expand(1.2),e->e!=g&&e!=t&&(e instanceof CitizenEntity||e instanceof PlayerEntity p&&!CityStreetLife.wanted(p,g.city())))){
                var c=e.getBoundingBox().getCenter();double k=Math.clamp(c.subtract(a).dotProduct(seg)/Math.max(1e-6,len2),0,1);
                if(c.squaredDistanceTo(a.add(seg.multiply(k)))<1.3*1.3)return false;
            }
            return true;
        }
        /** A point beside the target, about seventy degrees round from this guard to the given side (so two guards come at it from two sides). */
        private Vec3d flank(LivingEntity t,double r,int s){
            double ax=g.getX()-t.getX(),az=g.getZ()-t.getZ(),d=Math.max(.1,Math.hypot(ax,az));ax/=d;az/=d;
            double cos=.34,sin=.94*s;
            return new Vec3d(t.getX()+(ax*cos-az*sin)*r,t.getY(),t.getZ()+(ax*sin+az*cos)*r);
        }
        /**
         * Backs off from the foe onto ground that is really there: straight back if there is floor, else slanting to one
         * side and then the other, at full and at half the distance; never a step off the wall-walk or into a pit.
         * Cornered, the guard simply stands and fights.
         */
        private void away(LivingEntity t,double r,double speed){
            double base=Math.atan2(g.getZ()-t.getZ(),g.getX()-t.getX());World w=g.getWorld();chase.reset();
            for(double reach:new double[]{r,r*.5})for(double turn:GuardTactics.BACK_OFF){
                double a=base+turn*side;
                var at=MobSense.footing(w,g.getX()+Math.cos(a)*reach,g.getY(),g.getZ()+Math.sin(a)*reach,1,true);
                if(at!=null&&g.getNavigation().startMovingTo(at.getX()+.5,at.getY(),at.getZ()+.5,speed))return;
            }
        }
        private void shield(boolean up){
            if(up&&g.getOffHandStack().isOf(Items.SHIELD)&&!g.isUsingItem())g.setCurrentHand(Hand.OFF_HAND);
            else if(!up&&g.isUsingItem())g.clearActiveItem();
        }
    }

    /**
     * Opens the door in a citizen's way and shuts it again - behind the last of the people coming through, not on the
     * heels of the first. Vanilla's door goal closes the door as soon as its own mob is past, which at dusk slams it on
     * everyone walking home behind them (each then has to bump it open again): a knot of people and a flapping door.
     */
    static final class Doorway extends DoorInteractGoal {
        private int ticks;
        Doorway(CitizenEntity c){super(c);}
        // A second open, as vanilla's long door goal gives its own mob; after that only while the doorway is in use.
        @Override public boolean shouldContinue(){return ticks<20||ticks<GuardTactics.DOOR_HOLD&&busy();}
        @Override public void start(){ticks=0;setDoorOpen(true);}
        @Override public void stop(){setDoorOpen(false);}
        @Override public void tick(){ticks++;}
        /** Anyone of the town (this one included) in the doorway or right at it; {@code doorPos} is the door's upper half. */
        private boolean busy(){
            return !mob.getWorld().getEntitiesByClass(CitizenEntity.class,new Box(doorPos).expand(.9,0,.9).stretch(0,-1,0),LivingEntity::isAlive).isEmpty();
        }
    }
    private CitizenGoals(){}
}
