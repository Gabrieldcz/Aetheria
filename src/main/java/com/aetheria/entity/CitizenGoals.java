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

/** O combate dos guardas: espadachins se aproximam (pelo flanco quando um companheiro já está no inimigo), arqueiros mantêm distância. */
final class CitizenGoals {
    /** Um inimigo que vale a luta: vivo, dentro das muralhas (ou bem ao lado do guarda), e um jogador só enquanto procurado. */
    static boolean valid(CitizenEntity g,LivingEntity t){
        if(t==null||!t.isAlive()||t.isRemoved()||t instanceof CitizenEntity)return false;
        if(t instanceof PlayerEntity p&&(p.isCreative()||p.isSpectator()||!CityStreetLife.wanted(p,g.city())))return false;
        double d2=g.squaredDistanceTo(t);
        return d2<48*48&&(d2<36||CityStreetLife.inside(g,t));
    }
    /**
     * A linha que uma flecha realmente faz de {@code from} até {@code to} nesta velocidade (seu arco, veja {@link GuardTactics#flight})
     * está livre de blocos: uma linha de visão por cima de uma verga, por baixo de um balanço ou passando por uma ameia ainda não é um tiro. Null quando
     * está livre, senão o que ela atingiria.
     */
    static net.minecraft.util.math.BlockPos arcBlocked(World w,LivingEntity shooter,Vec3d from,Vec3d to,double speed){
        double dx=to.x-from.x,dy=to.y-from.y,dz=to.z-from.z,h=Math.hypot(dx,dz);
        // Trechos de dois ticks de voo (três num tiro longo): o arco curva pouco demais dentro de um para fazer diferença.
        double[][] f=GuardTactics.flight(GuardTactics.launch(dx,dy,dz,speed),h,h>24?3:2);
        Vec3d a=from;
        for(int i=1;i<f.length;i++){
            Vec3d b=from.add(f[i][0],f[i][1],f[i][2]);
            var hit=w.raycast(new RaycastContext(a,b,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,shooter));
            // O chão em que o alvo está não conta como obstáculo.
            if(hit.getType()!=HitResult.Type.MISS&&hit.getPos().squaredDistanceTo(to)>1.6)return ((net.minecraft.util.hit.BlockHitResult)hit).getBlockPos();
            a=b;
        }
        return null;
    }

    static final class GuardCombat extends Goal {
        private final CitizenEntity g;private final com.aetheria.util.PathThrottle chase=new com.aetheria.util.PathThrottle();
        private final com.aetheria.util.Tactics.Stuck stuck=new com.aetheria.util.Tactics.Stuck();
        private int blow;private LivingEntity struck;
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
            // Ferido: recua para se curar e deixa os outros segurarem (CitizenEntity.retreat).
            if(g.getHealth()<g.getMaxHealth()*.35F){g.retreat(t);return;}
            if(g.age%20==0)allies=CityStreetLife.alliesOn(g,t);
            double d2=g.squaredDistanceTo(t);
            if(++think>=5){think=0;if(progress(t,d2))return;}
            if(g.archer())ranged(t,d2);else melee(t,d2);
        }
        /**
         * Quatro vezes por segundo: um guarda que não está lutando e não está se aproximando (um inimigo abaixo do adarve, atrás de uma
         * cerca, do outro lado de um fosso) lê o que está no caminho, pula ou contorna, e depois de quatro falhas assim deixa
         * esse inimigo para quem consegue alcançá-lo em vez de ficar entalado num canto. True quando o inimigo foi abandonado.
         */
        private boolean progress(LivingEntity t,double d2){
            double d=Math.sqrt(d2);
            if(d<nearest-1){nearest=d;failures=0;}
            boolean engaged=g.archer()?d2<=20*20&&g.getVisibilityCache().canSee(t):g.isInAttackRange(t)||backOff>0;
            if(engaged){failures=0;stuck.reset();return false;}
            if(!stuck.sample(g.getX(),g.getZ(),true,com.aetheria.util.Tactics.STUCK_SAMPLES))return false;
            stuck.reset();chase.reset();failures++;
            if(GuardTactics.givesUp(failures)){g.shun(t,GuardTactics.SHUN_TICKS);g.getNavigation().stop();g.setTarget(null);return true;}
            // Recuperação só andando: um guarda nunca se joga da muralha atrás de um monstro.
            Vec3d to=t.getPos().subtract(g.getPos());
            if(MobSense.ahead(g,to.x,to.z)==MobSense.Obstacle.STEP&&g.isOnGround()&&MobSense.headroom(g,1.25))g.getJumpControl().setActive();
            else if(MobSense.detour(g,t.getX(),t.getZ(),side,1.15)){detour=25;repath=25;}
            side=-side;
            return false;
        }

        private void melee(LivingEntity t,double d2){
            // Um creeper prestes a explodir: um golpe, depois um passo para trás e deixa ele explodir sozinho.
            if(t instanceof CreeperEntity c&&c.getFuseSpeed()>0||backOff>0){if(repath<=0){away(t,6,1.2);repath=8;}shield(true);return;}
            boolean ranged=t instanceof net.minecraft.entity.mob.AbstractSkeletonEntity||t instanceof net.minecraft.entity.ai.RangedAttackMob;
            // Avançando sobre um arqueiro atrás do escudo; contra os demais o escudo abaixa para golpear.
            shield(ranged&&d2>12);
            if(detour>0&&!g.getNavigation().isIdle()){/* contornando o que estava no caminho */}
            else if(allies>0&&d2>9){
                // Alguém já está nele: vem pelo lado em vez de fazer fila atrás.
                if(repath<=0){var flank=flank(t,2.5,(g.getUuid().hashCode()&1)==0?1:-1);g.getNavigation().startMovingTo(flank.x,flank.y,flank.z,1.15);repath=10;}
            }else chase.chase(g,t,1.15);
            // The blow swung a moment ago lands now, if its foe is still within the blade's reach.
            if(blow>0&&--blow==0&&struck==t&&t.isAlive()&&GuardTactics.reaches(g.getBoundingBox(),t.getBoundingBox(),GuardTactics.BLOW_REACH,.6)&&g.tryAttack(t)&&g.getWorld() instanceof ServerWorld w)
                com.aetheria.registry.ModSounds.play(w,t.getPos().add(0,t.getHeight()*.6,0),"hit_blade",net.minecraft.sound.SoundCategory.NEUTRAL,.7F,.95F+g.getRandom().nextFloat()*.15F);
            if(cooldown<=0&&g.isInAttackRange(t)&&g.getVisibilityCache().canSee(t)){
                g.clearActiveItem();g.swingHand(Hand.MAIN_HAND);blow=GuardTactics.BLOW_DELAY;struck=t;cooldown=20;com.aetheria.util.QaCounters.bump("guard_swing");
                if(g.getWorld() instanceof ServerWorld w)com.aetheria.registry.ModSounds.play(w,g.getPos().add(0,1.2,0),"cast_slash",net.minecraft.sound.SoundCategory.NEUTRAL,.5F,1.05F);
                if(t instanceof CreeperEntity)backOff=30;
            }
        }
        private void ranged(LivingEntity t,double d2){
            boolean sees=g.getVisibilityCache().canSee(t);
            if(detour>0&&!g.getNavigation().isIdle()){/* contornando o que estava no caminho */}
            else if(d2<36||t instanceof CreeperEntity&&d2<64){if(repath<=0){away(t,7,1.1);repath=12;}}
            // Sem linha daqui depois de várias tentativas: encurta a distância para mudar o ângulo (nunca a menos de seis blocos).
            else if(d2>14*14||!sees||closeIn>0&&d2>49)chase.chase(g,t,1);
            else if(repath<=0){g.getNavigation().stop();chase.reset();}
            if(--shot>0||!sees||d2>20*20)return;
            var w=(ServerWorld)g.getWorld();
            // De onde a flecha sai (como ArrowEntity a posiciona) e o alvo para o qual é disparada.
            Vec3d from=new Vec3d(g.getX(),g.getEyeY()-.1,g.getZ()),mark=new Vec3d(t.getX(),t.getBodyY(1/3D),t.getZ());
            // O tiro tem que estar livre ao longo do próprio arco da flecha (uma verga, um balanço ou um parapeito sobre a linha de visão
            // a pega) e de amigos; senão dá um passo para um lado, depois para o outro, e no fim se aproxima.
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
        /** Ninguém da cidade nem um jogador pacífico na linha de tiro. */
        private boolean clear(ServerWorld w,LivingEntity t){
            var a=g.getEyePos();var b=t.getBoundingBox().getCenter();var seg=b.subtract(a);double len2=seg.lengthSquared();
            for(var e:w.getEntitiesByClass(LivingEntity.class,new Box(a,b).expand(1.2),e->e!=g&&e!=t&&(e instanceof CitizenEntity||e instanceof PlayerEntity p&&!CityStreetLife.wanted(p,g.city())))){
                var c=e.getBoundingBox().getCenter();double k=Math.clamp(c.subtract(a).dotProduct(seg)/Math.max(1e-6,len2),0,1);
                if(c.squaredDistanceTo(a.add(seg.multiply(k)))<1.3*1.3)return false;
            }
            return true;
        }
        /** Um ponto ao lado do alvo, cerca de setenta graus girado a partir deste guarda para o lado dado (para que dois guardas venham por dois lados). */
        private Vec3d flank(LivingEntity t,double r,int s){
            double ax=g.getX()-t.getX(),az=g.getZ()-t.getZ(),d=Math.max(.1,Math.hypot(ax,az));ax/=d;az/=d;
            double cos=.34,sin=.94*s;
            return new Vec3d(t.getX()+(ax*cos-az*sin)*r,t.getY(),t.getZ()+(ax*sin+az*cos)*r);
        }
        /**
         * Recua do inimigo para um chão que realmente existe: direto para trás se houver piso, senão em diagonal para um
         * lado e depois para o outro, na distância inteira e na metade; nunca um passo para fora do adarve ou para dentro de um buraco.
         * Encurralado, o guarda simplesmente fica e luta.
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
     * Abre a porta no caminho de um cidadão e a fecha de novo - atrás do último do povo que está passando, não nos
     * calcanhares do primeiro. O goal de porta do vanilla fecha a porta assim que o próprio mob passou, o que ao anoitecer a bate na cara de
     * todos que voltam para casa atrás dele (cada um então tem que abri-la de novo): um bolo de gente e uma porta batendo.
     */
    static final class Doorway extends DoorInteractGoal {
        private int ticks;
        Doorway(CitizenEntity c){super(c);}
        // Um segundo aberta, como o goal de porta longo do vanilla dá ao próprio mob; depois disso só enquanto a passagem está em uso.
        @Override public boolean shouldContinue(){return ticks<20||ticks<GuardTactics.DOOR_HOLD&&busy();}
        @Override public void start(){ticks=0;setDoorOpen(true);}
        @Override public void stop(){setDoorOpen(false);}
        @Override public void tick(){ticks++;}
        /** Qualquer um da cidade (incluindo este) na porta ou bem junto dela; {@code doorPos} é a metade de cima da porta. */
        private boolean busy(){
            return !mob.getWorld().getEntitiesByClass(CitizenEntity.class,new Box(doorPos).expand(.9,0,.9).stretch(0,-1,0),LivingEntity::isAlive).isEmpty();
        }
    }
    private CitizenGoals(){}
}
