package com.aetheria.util;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
/**
 * Perseguir sem buscar um caminho novo a cada tick: como o goal corpo a corpo do vanilla, um mob refaz o caminho quando a navegação está ociosa,
 * quando o alvo se moveu um bloco e meio desde a última busca, ou no máximo a cada dez ticks.
 */
public final class PathThrottle {
    private int countdown;private double x,y,z;private Entity last;
    public void chase(MobEntity mob,Entity target,double speed){
        if(--countdown>0&&!mob.getNavigation().isIdle()&&target==last&&target.squaredDistanceTo(x,y,z)<2.25)return;
        mob.getNavigation().startMovingTo(target,speed);
        countdown=10;last=target;x=target.getX();y=target.getY();z=target.getZ();
    }
    /** Depois de stop(), a próxima perseguição precisa buscar de novo na hora. */
    public void reset(){countdown=0;last=null;}
}
