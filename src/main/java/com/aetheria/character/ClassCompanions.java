package com.aetheria.character;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.*;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.registry.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import java.util.*;

/** Summoned allies are capped and temporary; persisted leftovers are removed on load. */
public final class ClassCompanions {
    public static final EntityType<Companion> ECHO=type("echo_familiar");
    public static final EntityType<Companion> GROVE=type("grove_companion");
    private record Active(UUID owner,net.minecraft.registry.RegistryKey<net.minecraft.world.World> world,UUID entity,long expires){}
    private static final Map<UUID,Active> ACTIVE=new HashMap<>();
    private static EntityType<Companion> type(String id){return Registry.register(Registries.ENTITY_TYPE,Identifier.of("aetheria",id),EntityType.Builder.create(Companion::new,SpawnGroup.CREATURE).dimensions(.85F,1.1F).maxTrackingRange(4).build());}
    public static final class Companion extends WolfEntity {
        public Companion(EntityType<? extends WolfEntity> t,net.minecraft.world.World w){super(t,w);}
        @Override public boolean canBreedWith(net.minecraft.entity.passive.AnimalEntity other){return false;}
        @Override public boolean isBreedingItem(net.minecraft.item.ItemStack stack){return false;}
        @Override public boolean canImmediatelyDespawn(double distance){return false;}
        // A spectral familiar or a little walking sapling, never a dog: their own calls, no barks, whines or pants.
        private String voice(){return getType()==ECHO?"echo_familiar":"grove_companion";}
        @Override protected net.minecraft.sound.SoundEvent getAmbientSound(){return com.aetheria.registry.ModSounds.creature(voice(),"ambient");}
        @Override protected net.minecraft.sound.SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource s){return com.aetheria.registry.ModSounds.creature(voice(),"hurt");}
        @Override protected net.minecraft.sound.SoundEvent getDeathSound(){return com.aetheria.registry.ModSounds.creature(voice(),"death");}
        @Override protected void playStepSound(net.minecraft.util.math.BlockPos pos,net.minecraft.block.BlockState state){}
        /** Not a pet: a click neither sits it down (a seated summon just watches its owner die), feeds it nor dyes a collar. */
        @Override public net.minecraft.util.ActionResult interactMob(net.minecraft.entity.player.PlayerEntity player,net.minecraft.util.Hand hand){return net.minecraft.util.ActionResult.PASS;}
    }
    private record Focus(int entity,long tick){}
    /** Owner -> the last thing one of the owner's abilities hit: what the companions go for first. */
    private static final Map<UUID,Focus> FOCUS=new HashMap<>();
    private static final Map<UUID,com.aetheria.util.Tactics.Stuck> STUCK=new HashMap<>();
    static void focus(ServerPlayerEntity owner,LivingEntity target){if(!ACTIVE.isEmpty())FOCUS.put(owner.getUuid(),new Focus(target.getId(),owner.getServerWorld().getTime()));}
    /**
     * Twice a second a companion picks its fight the way a good hound does: what its owner is striking, then whoever
     * struck its owner, then whoever is hunting either of them, then the nearest hostile, and only something it can
     * see or path to. With nothing to fight it walks at heel, steps out from under its owner's feet and crosshair, and
     * is brought back to safe ground beside them when it is stranded more than 22 blocks away or stuck on the way.
     */
    private static void think(ServerWorld w,ServerPlayerEntity p,Companion e){
        long now=w.getTime();var focus=FOCUS.get(p.getUuid());
        LivingEntity struck=focus!=null&&now-focus.tick()<200&&w.getEntityById(focus.entity()) instanceof LivingEntity l&&l.isAlive()?l:null;
        if(struck==null&&p.getAttacking()!=null&&p.age-p.getLastAttackTime()<200)struck=p.getAttacking();
        LivingEntity attacker=p.getAttacker()!=null&&p.age-p.getLastAttackedTime()<200?p.getAttacker():null;
        var ranked=new ArrayList<Map.Entry<LivingEntity,Double>>();
        for(var v:w.getEntitiesByClass(LivingEntity.class,p.getBoundingBox().expand(16,8,16),v->v!=e&&v.isAlive()&&com.aetheria.util.AbilityTargets.valid(p,v))){
            var spec=com.aetheria.wildlife.CreatureCatalog.spec(v.getType());boolean hostile=v instanceof net.minecraft.entity.mob.HostileEntity||spec!=null&&spec.hostile();
            boolean hunts=v instanceof net.minecraft.entity.mob.MobEntity m&&(m.getTarget()==p||m.getTarget()==e);
            double score=com.aetheria.util.Tactics.companionScore(v==struck,v==attacker,hunts,hostile,e.distanceTo(v),p.distanceTo(v),true);
            if(score>0)ranked.add(Map.entry(v,score));
        }
        ranked.sort((a,b)->Double.compare(b.getValue(),a.getValue()));
        LivingEntity best=null;
        for(int i=0;i<ranked.size()&&i<3&&best==null;i++){
            var v=ranked.get(i).getKey();
            if(v==e.getTarget()||e.canSee(v))best=v;
            else{var path=e.getNavigation().findPathTo(v,0);if(path!=null&&path.reachesTarget())best=v;}
        }
        var stuck=STUCK.computeIfAbsent(e.getUuid(),k->new com.aetheria.util.Tactics.Stuck());
        double dist=e.distanceTo(p);
        if(best!=null&&dist<=22){if(e.getTarget()!=best){e.setTarget(best);com.aetheria.util.QaCounters.bump("companion_target");}stuck.reset();return;}
        if(e.getTarget()!=null&&(!e.getTarget().isAlive()||!com.aetheria.util.AbilityTargets.valid(p,e.getTarget())||best==null&&!e.canSee(e.getTarget())))e.setTarget(null);
        boolean fighting=e.getTarget()!=null;
        var look=p.getRotationVec(1).multiply(1,0,1);var to=e.getPos().subtract(p.getPos()).multiply(1,0,1);
        double dot=look.lengthSquared()<1e-6||to.lengthSquared()<1e-6?0:look.normalize().dotProduct(to.normalize());
        var walk=p.getVelocity().multiply(1,0,1);if(walk.lengthSquared()>.004&&to.lengthSquared()>1e-6)dot=Math.max(dot,walk.normalize().dotProduct(to.normalize()));
        stuck.sample(e.getX(),e.getZ(),dist>6,Integer.MAX_VALUE);
        switch(com.aetheria.util.Tactics.heel(dist,fighting,com.aetheria.util.Tactics.inTheWay(dist,dot),stuck.samples())){
            case TELEPORT -> {
                var spot=com.aetheria.util.MobSense.beside(p,e,4);if(spot==null)break;
                w.spawnParticles(net.minecraft.particle.ParticleTypes.POOF,e.getX(),e.getBodyY(.5),e.getZ(),8,.3,.3,.3,.02);
                e.setTarget(null);e.getNavigation().stop();e.refreshPositionAndAngles(spot.x,spot.y,spot.z,e.getYaw(),0);e.fallDistance=0;stuck.reset();
                w.spawnParticles(net.minecraft.particle.ParticleTypes.POOF,spot.x,spot.y+.5,spot.z,8,.3,.3,.3,.02);
            }
            case ASIDE -> {
                // Behind the owner and off to one side: out of the crosshair and out from under the feet.
                var f=look.lengthSquared()<1e-6?new net.minecraft.util.math.Vec3d(0,0,1):look.normalize();
                var spot=p.getPos().subtract(f.multiply(1.8)).add(new net.minecraft.util.math.Vec3d(-f.z,0,f.x).multiply(e.getId()%2==0?1.6:-1.6));
                com.aetheria.util.MobSense.walkTo(e,spot.x,spot.z,1.25);
            }
            case FOLLOW -> {if(e.getNavigation().isIdle())e.getNavigation().startMovingTo(p,1.15);}
            default -> {}
        }
    }
    public static void summon(ServerPlayerEntity p,CharacterCatalog.Ability a,int count){summon(p,a,count,400,0);}
    /** duration in ticks; bonus adds to the companion's bite ("Elo Profundo"). */
    public static void summon(ServerPlayerEntity p,CharacterCatalog.Ability a,int count,int duration,int bonus){
        long current=ACTIVE.values().stream().filter(v->v.owner().equals(p.getUuid())).count();
        for(int i=0;i<count&&current<2;i++,current++){
            var type=a.owner().equals("necromancer")?ECHO:GROVE;var e=type.create(p.getWorld());if(e==null)continue;
            var spawn=p.getPos().add((i==0?1:-1)*1.3,0,1.3);e.refreshPositionAndAngles(spawn.x,spawn.y,spawn.z,p.getYaw(),0);if(!p.getServerWorld().isSpaceEmpty(e))continue;
            e.setOwner(p);e.setTamed(true,true);e.setCustomName(Text.translatable(a.owner().equals("necromancer")?"entity.aetheria.companion.echo_of":"entity.aetheria.companion.of",p.getName()));e.setPersistent();e.setInvulnerable(false);
            e.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(18);e.setHealth(18);e.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE).setBaseValue(Math.min(5,a.power())+bonus);
            ACTIVE.put(e.getUuid(),new Active(p.getUuid(),p.getWorld().getRegistryKey(),e.getUuid(),p.getServerWorld().getTime()+duration));
            if(!p.getWorld().spawnEntity(e))ACTIVE.remove(e.getUuid());
        }
    }
    public static void tick(net.minecraft.server.MinecraftServer server){
        for(var it=ACTIVE.values().iterator();it.hasNext();){var a=it.next();var w=server.getWorld(a.world());var p=server.getPlayerManager().getPlayer(a.owner());var entity=w==null?null:w.getEntity(a.entity());
            if(!(entity instanceof Companion e)){STUCK.remove(a.entity());it.remove();continue;}
            if(p==null||!p.isAlive()||p.getWorld()!=w||w.getTime()>a.expires()){e.discard();STUCK.remove(a.entity());it.remove();continue;}
            if((e.age+e.getId())%10==0)think(w,p,e);
        }
        if(ACTIVE.isEmpty()&&!FOCUS.isEmpty())FOCUS.clear();
    }
    public static void dismiss(ServerPlayerEntity p){FOCUS.remove(p.getUuid());for(var it=ACTIVE.values().iterator();it.hasNext();){var a=it.next();if(a.owner().equals(p.getUuid())){var w=p.getServer().getWorld(a.world());var e=w==null?null:w.getEntity(a.entity());if(e!=null)e.discard();STUCK.remove(a.entity());it.remove();}}}
    public static void init(){for(var t:List.of(ECHO,GROVE))FabricDefaultAttributeRegistry.register(t,WolfEntity.createWolfAttributes());
        ServerEntityEvents.ENTITY_LOAD.register((e,w)->{if(e instanceof Companion&&!ACTIVE.containsKey(e.getUuid()))e.discard();});ServerLifecycleEvents.SERVER_STOPPED.register(s->{ACTIVE.clear();FOCUS.clear();STUCK.clear();});
    }
    private ClassCompanions(){}
}
