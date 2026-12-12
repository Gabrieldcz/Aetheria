package com.aetheria.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.world.World;

/**
 * Espreitador das Raizes: zumbi adaptado para a Regiao 1.
 *
 * <p>Mais lento e mais resistente que o zumbi vanilla, e nao queima ao sol — ele vive
 * na sombra da mata. Reaproveita o modelo vanilla com textura de casca.</p>
 */
public class RootStalkerEntity extends ZombieEntity {
    @Override protected net.minecraft.sound.SoundEvent getAmbientSound(){return com.aetheria.registry.ModSounds.creature("root_stalker","ambient");}
    @Override protected net.minecraft.sound.SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource source){return com.aetheria.registry.ModSounds.creature("root_stalker","hurt");}
    @Override protected net.minecraft.sound.SoundEvent getDeathSound(){return com.aetheria.registry.ModSounds.creature("root_stalker","death");}


    /** True enquanto ele se ergue e chama as raízes, para que o cliente possa tocar a preparação. */
    private static final net.minecraft.entity.data.TrackedData<Boolean> ROOTING=net.minecraft.entity.data.DataTracker.registerData(RootStalkerEntity.class,net.minecraft.entity.data.TrackedDataHandlerRegistry.BOOLEAN);
    /**
     * Ticks into its bite, 0 for none. The vanilla zombie deals its damage on the tick its arm starts to move; the
     * stalker draws back with its palps spread for {@link #BITE_WINDUP} ticks, and the damage falls on the tick its
     * head arrives (client/model/WildAnimations draws it from this same count).
     */
    private static final net.minecraft.entity.data.TrackedData<Integer> BITE=net.minecraft.entity.data.DataTracker.registerData(RootStalkerEntity.class,net.minecraft.entity.data.TrackedDataHandlerRegistry.INTEGER);
    public static final int BITE_WINDUP=8,BITE_TICKS=18;
    /**
     * Blocks between the boxes the head reaches. As a box widened by 1.5 it reached 2.1 along a diagonal; at a gap of 1.5
     * prey walking off for the seven ticks of the windup (1.5 blocks) was still bitten 10 times in 12. Bites start
     * within .35 of the prey (DelayedBlowTest, 12/12/2026), so 1 still takes prey that stands.
     */
    public static final double BITE_REACH=1;
    private net.minecraft.entity.Entity biteTarget;
    @Override protected void initDataTracker(net.minecraft.entity.data.DataTracker.Builder builder){super.initDataTracker(builder);builder.add(ROOTING,false);builder.add(BITE,0);}
    public boolean rooting(){return dataTracker.get(ROOTING);}
    public float biteTicks(float delta){int bite=dataTracker.get(BITE);return bite==0?0:bite+delta;}
    @Override public boolean tryAttack(net.minecraft.entity.Entity target){
        if(!(getWorld() instanceof net.minecraft.server.world.ServerWorld world)||dataTracker.get(BITE)>0)return false;
        biteTarget=target;dataTracker.set(BITE,1);
        com.aetheria.registry.ModSounds.play(world,getPos().add(0,.6,0),com.aetheria.registry.ModSounds.first("strike_snarl_medium","creature_charge"),net.minecraft.sound.SoundCategory.HOSTILE,.8F,1.15F);
        return true;
    }
    /**
     * Drawn back for the bite, the stalker holds still until its head comes down: it no longer keeps closing while the
     * palps are open, so prey that walks off during the windup gets clear (measured by character/DelayedBlowTest).
     */
    @Override protected boolean isImmobile(){int bite=dataTracker.get(BITE);return super.isImmobile()||bite>0&&bite<BITE_WINDUP;}
    /** QA (character/StrikeShow): bites at nothing, to be photographed. */
    public void qaBite(){biteTarget=null;dataTracker.set(BITE,1);}
    /** The bite under way: the air two ticks before it lands, then the damage if its prey is still in front of it. */
    private void biteTick(net.minecraft.server.world.ServerWorld world){
        int bite=dataTracker.get(BITE);if(bite==0)return;
        if(bite==BITE_WINDUP-2)com.aetheria.registry.ModSounds.play(world,getPos().add(0,.6,0),com.aetheria.registry.ModSounds.first("strike_swing","wind_gust"),net.minecraft.sound.SoundCategory.HOSTILE,.6F,1.1F);
        if(bite==BITE_WINDUP){
            var prey=biteTarget;biteTarget=null;
            // A step back is still caught (the head is thrown most of a block); out of its reach or behind a wall it snaps at air.
            if(prey!=null&&prey.isAlive()&&isAlive()&&com.aetheria.util.GuardTactics.reaches(getBoundingBox(),prey.getBoundingBox(),BITE_REACH,.8)&&getVisibilityCache().canSee(prey)&&super.tryAttack(prey))
                com.aetheria.registry.ModSounds.play(world,prey.getPos().add(0,prey.getHeight()*.5,0),com.aetheria.registry.ModSounds.first("strike_bite","hit_heavy"),net.minecraft.sound.SoundCategory.HOSTILE,.9F,1F);
        }
        dataTracker.set(BITE,bite>=BITE_TICKS?0:bite+1);
    }

    public RootStalkerEntity(EntityType<? extends ZombieEntity> entityType, World world) {
        super(entityType, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return ZombieEntity.createZombieAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 30.0)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 5.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.21)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 32.0)
                .add(EntityAttributes.GENERIC_ARMOR, 2.0);
    }

    @Override
    public boolean burnsInDaylight() {
        return false;
    }
    private int sporeCooldown=100,rootWindup=0,dodgeReady;private long rallyReady;private net.minecraft.entity.LivingEntity lastTarget;
    private final com.aetheria.util.Tactics.Stuck stuck=new com.aetheria.util.Tactics.Stuck();
    private static final double ROOT_REACH=4;
    @Override public void tick() {
        super.tick();
        if(!(getWorld() instanceof net.minecraft.server.world.ServerWorld world))return;
        dataTracker.set(ROOTING,rootWindup>0);
        biteTick(world);
        var target=getTarget();
        // A matilha caça junta: quem encontra uma presa chama os espreitadores ao redor; um tiro é desviado de vez em
        // quando; um espreitador que não sai do lugar pula, salta o vão ou dá um passo para o lado.
        if(target!=lastTarget){lastTarget=target;if(target!=null&&world.getTime()>=rallyReady){rallyReady=world.getTime()+60;com.aetheria.util.MobSense.rally(this,RootStalkerEntity.class,target,16,e->true);}}
        if(target!=null&&rootWindup==0&&age%5==0){
            if(dodgeReady<=age&&com.aetheria.util.MobSense.dodge(this,target,.3))dodgeReady=age+50;
            // Um segundo sem sair do lugar (antes eram dois): lê o que está no caminho, pula, salta o vão ou contorna.
            else if(stuck.sample(getX(),getZ(),squaredDistanceTo(target)>9,com.aetheria.util.Tactics.STUCK_SAMPLES)){stuck.reset();com.aetheria.util.MobSense.unstick(this,target,(getId()+age/5&1)==0?1:-1);}
        }
        if(target==null){rootWindup=0;return;}
        boolean sees=getVisibilityCache().canSee(target);
        if(rootWindup>0){
            // Um golpe de raízes anunciado vai até o fim: um tick com um tronco de árvore entre eles o cancelava, e o
            // tick seguinte o recomeçava (círculo, rachadura e tudo). Quem estiver atrás de uma parede quando ele cair é poupado.
            getNavigation().stop();
            if(age%6==0)world.spawnParticles(net.minecraft.particle.ParticleTypes.SPORE_BLOSSOM_AIR,getX(),getY()+1,getZ(),2,.5,.6,.5,.01); // essas partículas vivem 25-50 s: poucas rendem bastante
            if(--rootWindup==0){
                com.aetheria.expansion.BossEffects.nova(world,getPos(),ROOT_REACH,com.aetheria.expansion.BossEffects.SAP);
                if(sees&&squaredDistanceTo(target)<ROOT_REACH*ROOT_REACH){target.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SLOWNESS,40,0));
                    target.damage(getDamageSources().mobAttack(this),3);}
                sporeCooldown=120;
            }
        }else if(!sees){return;
        }else if(--sporeCooldown<=0 && squaredDistanceTo(target)<25){rootWindup=25;
            // As raízes respondem ao redor dele, até onde alcançam: o círculo anunciado é o atingido.
            com.aetheria.expansion.BossEffects.sigil(world,getPos(),ROOT_REACH,com.aetheria.expansion.BossEffects.SAP,25);com.aetheria.registry.ModSounds.play(world,getPos(),"thorn_crack",net.minecraft.sound.SoundCategory.HOSTILE,.9F,.8F);}
    }
}
