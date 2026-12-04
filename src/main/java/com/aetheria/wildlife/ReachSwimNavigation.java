package com.aetheria.wildlife;

import com.aetheria.util.Tactics;
import net.minecraft.entity.ai.pathing.SwimNavigation;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Water paths for bodies a block or more wide. The game steers such a body at the middle of the two-by-two (or wider)
 * footprint of each node of its path, but decides it has arrived by the distance to the node's corner block: for a
 * shark 1.2 wide the two points lie 0.7 apart and "arrived" asks for 0.6, so a node is never reached by swimming to
 * it (the same holds for the hippocampus, the skelewag, the hammerhead, the orca and the whale; see
 * {@link Tactics#wideBodyMissesNodes}). In open water the game hides this by skipping ahead to any later node it can
 * see in a straight line; round a ledge, a wreck or a pool's wall there is none, and the swimmer hung where it was with
 * its path still "moving" (measured in the QA tank: a frilled shark 1.4 blocks in 15 s). Here arrival is measured
 * where the body is sent.
 */
class ReachSwimNavigation extends SwimNavigation {
    ReachSwimNavigation(MobEntity entity,World world){super(entity,world);}
    @Override protected void continueFollowingPath(){
        if(currentPath!=null&&!currentPath.isFinished()&&Tactics.wideBodyMissesNodes(entity.getWidth())){
            Vec3d at=currentPath.getNodePosition(entity);
            double dx=at.x-entity.getX(),dz=at.z-entity.getZ(),dy=at.y+.5-entity.getBodyY(.5),reach=Tactics.nodeReach(entity.getWidth());
            if(dx*dx+dz*dz<reach*reach&&Math.abs(dy)<1)currentPath.next();
            if(currentPath.isFinished())return;
        }
        super.continueFollowingPath();
    }
}
