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
import net.minecraft.util.math.Vec3d;

/** Aliados invocados são limitados e temporários; sobras persistidas são removidas ao carregar. */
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
        // Um familiar espectral ou uma pequena muda andante, nunca um cachorro: sons próprios, sem latidos, ganidos ou ofegos.
        private String voice(){return getType()==ECHO?"echo_familiar":"grove_companion";}
        @Override protected net.minecraft.sound.SoundEvent getAmbientSound(){return com.aetheria.registry.ModSounds.creature(voice(),"ambient");}
        @Override protected net.minecraft.sound.SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource s){return com.aetheria.registry.ModSounds.creature(voice(),"hurt");}
        @Override protected net.minecraft.sound.SoundEvent getDeathSound(){return com.aetheria.registry.ModSounds.creature(voice(),"death");}
        @Override protected void playStepSound(net.minecraft.util.math.BlockPos pos,net.minecraft.block.BlockState state){}
        /** Não é um pet: um clique não o faz sentar (uma invocação sentada só assiste o dono morrer), não o alimenta nem tinge uma coleira. */
        @Override public net.minecraft.util.ActionResult interactMob(net.minecraft.entity.player.PlayerEntity player,net.minecraft.util.Hand hand){return net.minecraft.util.ActionResult.PASS;}
    }
    private record Focus(int entity,long tick){}
    /** Dono -> a última coisa que uma das habilidades do dono atingiu: o que os companheiros atacam primeiro. */
    private static final Map<UUID,Focus> FOCUS=new HashMap<>();
    private static final Map<UUID,com.aetheria.util.Tactics.Stuck> STUCK=new HashMap<>();
    static void focus(ServerPlayerEntity owner,LivingEntity target){if(!ACTIVE.isEmpty())FOCUS.put(owner.getUuid(),new Focus(target.getId(),owner.getServerWorld().getTime()));}
    /**
     * Duas vezes por segundo um companheiro escolhe sua luta como um bom cão de caça: o que o dono está golpeando, depois quem
     * golpeou o dono, depois quem está caçando algum dos dois, depois o hostil mais próximo, e só algo que ele consiga
     * ver ou alcançar por caminho. Sem nada para lutar ele anda junto, sai de baixo dos pés e da mira do dono, e
     * é trazido de volta para um chão seguro ao lado dele quando fica isolado a mais de 22 blocos ou preso no caminho.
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
                // Atrás do dono e um pouco para o lado: fora da mira e fora de baixo dos pés.
                var f=look.lengthSquared()<1e-6?new net.minecraft.util.math.Vec3d(0,0,1):look.normalize();
                var spot=p.getPos().subtract(f.multiply(1.8)).add(new net.minecraft.util.math.Vec3d(-f.z,0,f.x).multiply(e.getId()%2==0?1.6:-1.6));
                com.aetheria.util.MobSense.walkTo(e,spot.x,spot.z,1.25);
            }
            case FOLLOW -> {if(e.getNavigation().isIdle())e.getNavigation().startMovingTo(p,1.15);}
            default -> {}
        }
    }
    public static List<Vec3d> summon(ServerPlayerEntity p,CharacterCatalog.Ability a,int count){return summon(p,a,count,400,0);}
    /** Where companions may stand up, in order: ahead to either hand of where the caster looks, then beside, behind, further ahead. */
    static List<Vec3d> spots(ServerPlayerEntity p){
        Vec3d look=p.getRotationVector();Vec3d f=new Vec3d(look.x,0,look.z);f=f.lengthSquared()<1e-4?new Vec3d(0,0,1):f.normalize();Vec3d side=new Vec3d(-f.z,0,f.x);
        double[][] at={{1.3,1.3},{1.3,-1.3},{2.2,0},{0,1.6},{0,-1.6},{-1.4,1.3},{-1.4,-1.3},{3,1.5},{3,-1.5}};
        var out=new ArrayList<Vec3d>();for(var k:at)out.add(p.getPos().add(f.multiply(k[0])).add(side.multiply(k[1])));return out;
    }
    /** duration in ticks; bonus adds to the companion's bite ("Elo Profundo"). Returns where the new ones stood up; null when the call renewed the two already out. */
    public static List<Vec3d> summon(ServerPlayerEntity p,CharacterCatalog.Ability a,int count,int duration,int bonus){
        long current=ACTIVE.values().stream().filter(v->v.owner().equals(p.getUuid())).count();
        // Already two at your side: the call renews them (whole again, the time starts over) instead of going unanswered.
        if(current>=2){long until=p.getServerWorld().getTime()+duration;
            for(var e:List.copyOf(ACTIVE.entrySet()))if(e.getValue().owner().equals(p.getUuid())){var v=e.getValue();ACTIVE.put(e.getKey(),new Active(v.owner(),v.world(),v.entity(),Math.max(v.expires(),until)));
                if(p.getServerWorld().getEntity(v.entity()) instanceof LivingEntity living){living.setHealth(living.getMaxHealth());AbilityFx.burst(p.getServerWorld(),living.getBoundingBox().getCenter(),.9,a.owner().equals("necromancer")?0xB98AFF:0x9BE07A);}}
            return null;}
        // F2: a blocked spot no longer spends a place: the next free one round the caster is tried instead.
        var stood=new ArrayList<Vec3d>();var spots=spots(p);int next=0;
        for(int i=0;i<count&&current<2;i++,current++){
            var type=a.owner().equals("necromancer")?ECHO:GROVE;var e=type.create(p.getWorld());if(e==null)continue;
            Vec3d spawn=null;
            while(next<spots.size()){var at=spots.get(next++);e.refreshPositionAndAngles(at.x,at.y,at.z,p.getYaw(),0);if(p.getServerWorld().isSpaceEmpty(e)){spawn=at;break;}}
            if(spawn==null)break;
            e.setOwner(p);e.setTamed(true,true);e.setCustomName(Text.translatable(a.owner().equals("necromancer")?"entity.aetheria.companion.echo_of":"entity.aetheria.companion.of",p.getName()));e.setPersistent();e.setInvulnerable(false);
            e.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(18);e.setHealth(18);e.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE).setBaseValue(/* Balance 14/12: the bite follows the caster's power with its attribute and talents (it used the bare catalog power), still held to 5. */Math.min(5,ClassCombat.power(p,a))+bonus);
            ACTIVE.put(e.getUuid(),new Active(p.getUuid(),p.getWorld().getRegistryKey(),e.getUuid(),p.getServerWorld().getTime()+duration));
            if(!p.getWorld().spawnEntity(e))ACTIVE.remove(e.getUuid());else stood.add(spawn);
        }
        return stood;
    }
    public static void tick(net.minecraft.server.MinecraftServer server){
        for(var it=ACTIVE.values().iterator();it.hasNext();){var a=it.next();var w=server.getWorld(a.world());var p=server.getPlayerManager().getPlayer(a.owner());var entity=w==null?null:w.getEntity(a.entity());
            if(!(entity instanceof Companion e)){STUCK.remove(a.entity());it.remove();continue;}
            if(p==null||!p.isAlive()||p.getWorld()!=w||w.getTime()>a.expires()){e.discard();STUCK.remove(a.entity());it.remove();continue;}
            if((e.age+e.getId())%10==0)think(w,p,e);
        }
        if(ACTIVE.isEmpty()&&!FOCUS.isEmpty())FOCUS.clear();
    }
    /** QA: where this player's companions stand now. */
    static List<Vec3d> standing(ServerPlayerEntity p){var out=new ArrayList<Vec3d>();for(var a:ACTIVE.values())if(a.owner().equals(p.getUuid())&&p.getServerWorld().getEntity(a.entity()) instanceof LivingEntity e)out.add(e.getPos());return out;}
    public static void dismiss(ServerPlayerEntity p){FOCUS.remove(p.getUuid());for(var it=ACTIVE.values().iterator();it.hasNext();){var a=it.next();if(a.owner().equals(p.getUuid())){var w=p.getServer().getWorld(a.world());var e=w==null?null:w.getEntity(a.entity());if(e!=null)e.discard();STUCK.remove(a.entity());it.remove();}}}
    public static void init(){for(var t:List.of(ECHO,GROVE))FabricDefaultAttributeRegistry.register(t,WolfEntity.createWolfAttributes());
        ServerEntityEvents.ENTITY_LOAD.register((e,w)->{if(e instanceof Companion&&!ACTIVE.containsKey(e.getUuid()))e.discard();});ServerLifecycleEvents.SERVER_STOPPED.register(s->{ACTIVE.clear();FOCUS.clear();STUCK.clear();});
    }
    private ClassCompanions(){}
}
