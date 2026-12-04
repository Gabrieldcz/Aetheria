package com.aetheria.wildlife;

import com.aetheria.util.Tactics;
import net.minecraft.entity.ai.pathing.SwimNavigation;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Caminhos na água para corpos com um bloco ou mais de largura. O jogo guia um corpo assim pelo meio da área de dois por dois (ou maior)
 * ocupada por cada nó do caminho, mas decide que ele chegou pela distância até o bloco do canto do nó: para um
 * tubarão de 1,2 de largura os dois pontos ficam a 0,7 um do outro e "chegou" exige 0,6, então um nó nunca é alcançado nadando até
 * ele (o mesmo vale para o hipocampo, o skelewag, o tubarão-martelo, a orca e a baleia; ver
 * {@link Tactics#wideBodyMissesNodes}). Em águas abertas o jogo esconde isso pulando para qualquer nó posterior que consiga
 * ver em linha reta; contornando uma saliência, um naufrágio ou a parede de uma poça não há nenhum, e o nadador ficava parado onde estava com
 * o caminho ainda "em movimento" (medido no tanque de QA: um tubarão-cobra andou 1,4 bloco em 15 s). Aqui a chegada é medida
 * no ponto para onde o corpo é enviado.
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
