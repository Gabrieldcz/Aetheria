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
    @Override protected void initDataTracker(net.minecraft.entity.data.DataTracker.Builder builder){super.initDataTracker(builder);builder.add(ROOTING,false);}
    public boolean rooting(){return dataTracker.get(ROOTING);}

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
        var target=getTarget();
        // A matilha caça junta: quem encontra uma presa chama os espreitadores ao redor; um tiro é desviado de vez em
        // quando; um espreitador que não sai do lugar pula, salta o vão ou dá um passo para o lado.
        if(target!=lastTarget){lastTarget=target;if(target!=null&&world.getTime()>=rallyReady){rallyReady=world.getTime()+60;com.aetheria.util.MobSense.rally(this,RootStalkerEntity.class,target,16,e->true);}}
        if(target!=null&&rootWindup==0&&age%5==0){
            if(dodgeReady<=age&&random.nextFloat()<.15F&&com.aetheria.util.MobSense.dodge(this,target))dodgeReady=age+50;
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
