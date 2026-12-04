package com.aetheria.wildlife;
import net.minecraft.entity.ai.pathing.*;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.world.World;

/** Acesso à superfície no estilo do golfinho para a fauna que respira ar e tem tipos de entidade próprios. */
final class BreachingNavigation extends ReachSwimNavigation {
    BreachingNavigation(MobEntity entity,World world){super(entity,world);}
    @Override protected PathNodeNavigator createPathNodeNavigator(int range){nodeMaker=new WaterPathNodeMaker(true);return new PathNodeNavigator(nodeMaker,range);}
    @Override protected boolean isAtValidPosition(){return true;}
}
