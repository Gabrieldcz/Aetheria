package com.aetheria.util;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
/**
 * Chasing without searching a new path every tick: like vanilla's melee goal, a mob re-paths when its navigation is idle,
 * when the target has moved a block and a half since the last search, or every ten ticks at most.
 */
public final class PathThrottle {
    private int countdown;private double x,y,z;private Entity last;
    public void chase(MobEntity mob,Entity target,double speed){
        if(--countdown>0&&!mob.getNavigation().isIdle()&&target==last&&target.squaredDistanceTo(x,y,z)<2.25)return;
        mob.getNavigation().startMovingTo(target,speed);
        countdown=10;last=target;x=target.getX();y=target.getY();z=target.getZ();
    }
    /** After stop() the next chase must search again at once. */
    public void reset(){countdown=0;last=null;}
}
