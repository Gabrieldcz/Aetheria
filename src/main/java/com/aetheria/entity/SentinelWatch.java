package com.aetheria.entity;

import com.aetheria.city.CityDefense;
import com.aetheria.city.CityStreetLife;
import com.aetheria.city.CityWorldState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import java.util.ArrayList;
import java.util.Comparator;

/**
 * A vigia de um arqueiro sentinela na plataforma de uma torre (CityDefense): nunca sai dela (derrubado ou caído, volta a subir),
 * olha ao redor quando a estrada está tranquila, e quando um monstro chega ao alcance das muralhas vai até a seteira
 * voltada para ele, puxa o arco e dispara uma flecha real - mirada considerando a queda, lançada já além do parapeito para que a pedra nunca
 * a pegue, e nunca com um cidadão ou jogador na linha. As flechas da vigia só ferem monstros.
 */
final class SentinelWatch {
    private final CitizenEntity g;
    /** Velocidade da flecha de uma sentinela, em blocos por tick. */
    private static final double SPEED=2.4;
    private LivingEntity foe;private int draw=-1,cooldown,lost;private BlockPos spot;private long quietLog;
    SentinelWatch(CitizenEntity g){this.g=g;}
    LivingEntity foe(){return foe;}

    void tick(ServerWorld w,int phase){
        if(cooldown>0)cooldown--;
        if(phase%20==0&&!keepPost(w))return;
        if(foe!=null&&(!foe.isAlive()||foe.isRemoved()||!CityStreetLife.threat(foe)||g.squaredDistanceTo(foe)>44*44)){foe=null;g.setTarget(null);}
        // Um inimigo é mantido enquanto ainda pode ser atingido (sem trocar de um lado para o outro entre dois); depois o próximo.
        if(phase%10==0&&(foe==null||!shot(w,foe))){var best=pick(w);if(best!=null&&best!=foe){
            if(foe==null)com.aetheria.Aetheria.LOGGER.info("[Defense] sentinel of {} on tower {} takes aim at {} {} blocks off",g.city(),g.towerIndex(),net.minecraft.registry.Registries.ENTITY_TYPE.getId(best.getType()),Math.round(g.distanceTo(best)));
            foe=best;g.setTarget(best);lost=0;}}
        if(foe==null){
            if(draw>=0){g.clearActiveItem();draw=-1;}
            // Tranquilo: de volta ao posto de vez em quando, olhando para fora sobre a terra.
            if(phase%200==0&&g.post()!=null&&g.getBlockPos().getSquaredDistance(g.post())>.5)step(g.post());
            return;
        }
        g.getLookControl().lookAt(foe,30,30);
        if(phase%20==5){var s=crenel(foe);if(s!=null&&!s.equals(spot))step(s);}
        if(draw<0){if(cooldown<=0){g.setCurrentHand(Hand.MAIN_HAND);draw=0;}return;}
        if(++draw<18)return;
        g.clearActiveItem();draw=-1;cooldown=10+g.getRandom().nextInt(10);
        if(!shot(w,foe)){if(++lost>=3){foe=null;g.setTarget(null);}return;}
        lost=0;loose(w,foe);
    }
    /** Na plataforma, na torre ainda de pé; false quando a torre se foi (a sentinela entra nas rondas). */
    private boolean keepPost(ServerWorld w){
        var post=g.post();if(post==null)return false;
        if(w.isChunkLoaded(post)&&w.getBlockState(post.down()).getCollisionShape(w,post.down()).isEmpty()&&w.getBlockState(post.down(2)).getCollisionShape(w,post.down(2)).isEmpty()){g.relieve();return false;}
        double dx=g.getX()-(post.getX()+.5),dz=g.getZ()-(post.getZ()+.5),dy=g.getY()-post.getY();
        int rad=g.towerRadius();
        if(dx*dx+dz*dz>(rad+.6)*(rad+.6)||Math.abs(dy)>1.2){g.getNavigation().stop();g.requestTeleport(post.getX()+.5,post.getY(),post.getZ()+.5);spot=post;}
        return true;
    }
    private void step(BlockPos to){spot=to;g.getNavigation().startMovingTo(to.getX()+.5,to.getY(),to.getZ()+.5,.6);}
    /** A célula da plataforma junto ao parapeito que melhor encara o inimigo. */
    private BlockPos crenel(LivingEntity t){
        var c=g.towerCentre();if(c==null)return null;int rad=g.towerRadius();
        double ax=t.getX()-(c.getX()+.5),az=t.getZ()-(c.getZ()+.5),al=Math.max(1e-3,Math.hypot(ax,az));ax/=al;az/=al;
        BlockPos best=null;double bd=-2;
        for(int dx=-rad;dx<=rad;dx++)for(int dz=-rad;dz<=rad;dz++){
            double d=Math.hypot(dx,dz);if(d>rad-.5||d<=rad-1.5)continue;
            var p=c.add(dx,0,dz);var w=g.getWorld();
            if(!w.getBlockState(p).getCollisionShape(w,p).isEmpty()||!w.getBlockState(p.up()).getCollisionShape(w,p.up()).isEmpty()||w.getBlockState(p.down()).getCollisionShape(w,p.down()).isEmpty())continue;
            double score=(dx*ax+dz*az)/d;if(score>bd){bd=score;best=p;}
        }
        return best;
    }

    /** O monstro mais importante ao alcance das muralhas: os que estão indo atrás de alguém primeiro, depois saqueadores, depois o mais próximo; só o que pode ser atingido daqui. */
    private LivingEntity pick(ServerWorld w){
        var r=CityWorldState.get(w).cities.get(g.city());if(r==null)return null;
        var box=new Box(g.getX()-40,g.getY()-36,g.getZ()-40,g.getX()+40,g.getY()+8,g.getZ()+40);
        var list=new ArrayList<MobEntity>();
        for(var e:w.getEntitiesByClass(MobEntity.class,box,CityStreetLife::threat))if(!e.isInvisible()&&CityDefense.covered(r,e.getX(),e.getZ())&&g.squaredDistanceTo(e)<40*40)list.add(e);
        list.sort(Comparator.comparingDouble(e->Math.sqrt(e.squaredDistanceTo(g))-(CityStreetLife.attacking(e)?14:0)-(e.getCommandTags().contains(com.aetheria.city.CityRaids.TAG)?8:0)));
        int tried=0;
        for(var e:list){if(tried++>=4)break;if(blocked(w,e)==null)return e;}
        // Algo ao alcance mas sem linha livre até ele: dito no log de vez em quando (por que a vigia segura o tiro).
        if(!list.isEmpty()&&w.getTime()>=quietLog){quietLog=w.getTime()+600;var e=list.getFirst();
            com.aetheria.Aetheria.LOGGER.info("[Defense] sentinel of {} on tower {} holds fire at {} {} blocks off: {}",g.city(),g.towerIndex(),net.minecraft.registry.Registries.ENTITY_TYPE.getId(e.getType()),Math.round(g.distanceTo(e)),blocked(w,e));}
        return null;
    }
    private Vec3d aim(LivingEntity t){return new Vec3d(t.getX(),t.getBodyY(.55),t.getZ());}
    /** De onde a flecha sai: na linha até o alvo, logo depois da face externa do parapeito. */
    private Vec3d muzzle(Vec3d aim){
        var eye=g.getEyePos();var c=g.towerCentre();
        double ux=aim.x-eye.x,uz=aim.z-eye.z,h=Math.hypot(ux,uz);if(h<1e-3||c==null)return eye;ux/=h;uz/=h;
        double px=eye.x-(c.getX()+.5),pz=eye.z-(c.getZ()+.5),R=g.towerRadius()+1.0;
        double b=px*ux+pz*uz,cc=px*px+pz*pz-R*R,t=-b+Math.sqrt(Math.max(0,b*b-cc));
        t=Math.clamp(t,.4,Math.max(.4,h*.5));
        // Nunca abaixo do topo do parapeito: um tiro íngreme num inimigo perto do pé da torre começaria dentro da alvenaria.
        double slope=(aim.y-eye.y)/h,y=Math.max(eye.y+slope*t,eye.y-.4);
        var w=g.getWorld();
        for(int i=0;i<4;i++){
            var p=new Vec3d(eye.x+ux*t,y,eye.z+uz*t);var at=BlockPos.ofFloored(p);
            if(w.getBlockState(at).getCollisionShape(w,at).isEmpty())return p;
            t=Math.min(t+.5,Math.max(.4,h*.6));
        }
        return new Vec3d(eye.x+ux*t,y,eye.z+uz*t);
    }
    /** Uma linha livre: nenhum bloco entre a boca de disparo e o alvo, ninguém da cidade nem um jogador perto da linha. */
    private boolean shot(ServerWorld w,LivingEntity t){return blocked(w,t)==null;}
    /** Por que não há tiro no alvo (null: há um). */
    private String blocked(ServerWorld w,LivingEntity t){
        var to=aim(t);var from=muzzle(to);var at=BlockPos.ofFloored(from);
        if(!w.getBlockState(at).getCollisionShape(w,at).isEmpty())return "muzzle inside "+w.getBlockState(at).getBlock()+" at "+at;
        // Ao longo do próprio arco da flecha, não da linha de visão reta: um tiro longo sobe um ou dois blocos no caminho, e uma
        // ameia ou a beirada do telhado da torre sobre a linha o pega (enquanto uma mureta perto do alvo não).
        var bp=CitizenGoals.arcBlocked(w,g,from,to,SPEED);
        if(bp!=null)return "line blocked at "+bp+" "+w.getBlockState(bp).getBlock();
        var seg=to.subtract(from);double len2=seg.lengthSquared();
        for(var e:w.getEntitiesByClass(LivingEntity.class,new Box(from,to).expand(1.5),e->e!=g&&e!=t&&(e instanceof CitizenEntity||e instanceof PlayerEntity p&&!p.isSpectator()))){
            var c=e.getBoundingBox().getCenter();double k=Math.clamp(c.subtract(from).dotProduct(seg)/Math.max(1e-6,len2),0,1);
            if(c.squaredDistanceTo(from.add(seg.multiply(k)))<1.6*1.6)return "friend on the line: "+e.getName().getString();
        }
        return null;
    }
    /** Dispara uma flecha no alvo, mirada alto o bastante para a queda ao longo da distância. */
    private void loose(ServerWorld w,LivingEntity t){
        var to=aim(t).add(t.getVelocity().multiply(6));var from=muzzle(to);
        var bow=g.getMainHandStack();
        var arrow=new ArrowEntity(w,g,new ItemStack(Items.ARROW),bow.isOf(Items.BOW)?bow:null);
        arrow.setPosition(from);
        // O mesmo lançamento elevado que a checagem de linha simulou (GuardTactics.launch): o que foi achado livre é o que é disparado.
        double[] vel=com.aetheria.util.GuardTactics.launch(to.x-from.x,to.y-from.y,to.z-from.z,SPEED);
        arrow.setVelocity(vel[0],vel[1],vel[2],(float)SPEED,1.2F);
        arrow.setDamage(3);arrow.pickupType=PersistentProjectileEntity.PickupPermission.DISALLOWED;
        CityDefense.fired(arrow);
        g.swingHand(Hand.MAIN_HAND);g.playSound(SoundEvents.ENTITY_ARROW_SHOOT,1.2F,1/(g.getRandom().nextFloat()*.4F+.8F));
        w.spawnEntity(arrow);
    }
}
