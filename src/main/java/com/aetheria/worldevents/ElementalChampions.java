package com.aetheria.worldevents;

import com.aetheria.Aetheria;
import com.aetheria.character.AbilityFx;
import com.aetheria.expansion.BossEffects;
import com.aetheria.gear.ElementalGear;
import com.aetheria.registry.ModSounds;
import com.aetheria.util.ChampionPoses;
import com.aetheria.util.CombatRules;
import com.aetheria.util.ElementalGearRules;
import com.aetheria.util.HazardZones;
import com.aetheria.wildlife.AetherCreatureEntity;
import com.aetheria.wildlife.CreatureCatalog;
import com.aetheria.worldcontent.ElementalTerrainService;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.Tameable;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The four elemental champions: a body of their own for each element (tools/generate_champion_models.py), with two
 * attacks that are always drawn on the ground before they land and that the body acts out through the warning
 * (com.aetheria.util.ChampionPoses). They are woken by elemental storms (or by an operator), fight whoever they are
 * hunting, and leave the essence of their element when they fall. Underneath they are creatures of the catalogue
 * (AetherCreatureEntity), so they hunt, path and brawl like every other; their species are in no biome's spawn plan,
 * and any body of one of them that enters the world by another door (a spawn egg, /summon) is crowned all the same.
 */
public final class ElementalChampions {
    public enum Element {
        EARTH("earth",0xD9A45B,BossEffects.SAP,BossBar.Color.YELLOW,260,1.35),
        FIRE("fire",0xFF7A2E,BossEffects.FIRE,BossBar.Color.RED,240,1.5),
        WATER("water",0x3F9BFF,BossEffects.TIDE,BossBar.Color.BLUE,240,1.7),
        AIR("air",0xBFF5E0,BossEffects.STORM,BossBar.Color.WHITE,200,1.8);
        /** The element, and the species of the catalogue that is this champion's body (com.aetheria.util.WorldEventRules.CHAMPION_SPECIES). */
        public final String id,species;public final int color,palette;final BossBar.Color bar;final double health,scale;
        Element(String id,int color,int palette,BossBar.Color bar,double health,double scale){this.id=id;this.species=com.aetheria.util.WorldEventRules.CHAMPION_SPECIES.get(id);this.color=color;this.palette=palette;this.bar=bar;this.health=health;this.scale=scale;}
        public static Element of(String id){for(var e:values())if(e.id.equals(id))return e;return null;}
        public static Element ofSpecies(String species){for(var e:values())if(e.species.equals(species))return e;return null;}
    }
    static final String TAG="aetheria_champion";
    /** Ticks between the telegraph and the blow: long enough to walk out of every circle and lane. */
    private static final int WARN=ChampionPoses.WARN;
    private static final class State {
        final UUID id;final Element element;final RegistryKey<World> world;final ServerBossBar bar;long nextA,nextB,expires;boolean engaged;
        State(UUID id,Element element,RegistryKey<World> world,Text name,long expires){this.id=id;this.element=element;this.world=world;this.bar=new ServerBossBar(name,element.bar,BossBar.Style.NOTCHED_10);this.expires=expires;}
    }
    private record Pending(long due,Runnable run){}
    private static final Map<UUID,State> ACTIVE=new HashMap<>();
    private static final List<Pending> PENDING=new ArrayList<>();
    private static MinecraftServer server;

    public static int active(){return ACTIVE.size();}
    public static boolean champion(LivingEntity e){return e instanceof AetherCreatureEntity&&e.getCommandTags().contains(TAG);}

    private static void base(AetherCreatureEntity mob,RegistryEntry<EntityAttribute> attribute,double value){var inst=mob.getAttributeInstance(attribute);if(inst!=null)inst.setBaseValue(value);}
    /**
     * Makes a body of a champion's species the champion: its life, its reach, its name and the tags it is known by.
     * The body is built at the champion's own size, so nothing is scaled any more.
     */
    private static void crown(AetherCreatureEntity mob,Element e){
        base(mob,EntityAttributes.GENERIC_MAX_HEALTH,e.health);mob.setHealth((float)e.health);
        base(mob,EntityAttributes.GENERIC_FOLLOW_RANGE,40);base(mob,EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,.8);
        var attack=mob.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE);if(attack!=null)attack.setBaseValue(Math.max(6,attack.getBaseValue()*1.5));
        mob.setCustomName(Text.translatable("entity.aetheria.champion_"+e.id));mob.setCustomNameVisible(true);mob.setPersistent();
        mob.addCommandTag(TAG);mob.addCommandTag(TAG+"_"+e.id);
    }
    /** Wakes a champion at {@code at} (the air champion a few blocks above it). Null when the species is missing or the spot cannot hold it. */
    public static AetherCreatureEntity spawn(ServerWorld w,BlockPos at,Element e){
        var type=CreatureCatalog.TYPES.get(e.species);if(type==null)return null;
        var mob=type.create(w);if(mob==null)return null;
        mob.refreshPositionAndAngles(at.getX()+.5,at.getY()+(e==Element.AIR?4:0),at.getZ()+.5,w.random.nextFloat()*360,0);
        mob.initialize(w,w.getLocalDifficulty(at),SpawnReason.EVENT,null);
        crown(mob,e);
        if(!w.spawnEntity(mob))return null;
        adopt(mob,e);
        Vec3d c=mob.getPos();
        AbilityFx.pillar(w,c,2.2,e.color,e==Element.FIRE?3:e==Element.WATER?4:0,24);AbilityFx.ring(w,c.add(0,.1,0),6,e.color,20);AbilityFx.shake(w,c,24,14,.8F);
        ModSounds.play(w,c,ModSounds.first("champion_"+e.id,"boss_roar","creature_roar"),SoundCategory.HOSTILE,1.6F,.9F);
        for(var p:w.getPlayers(p->p.squaredDistanceTo(c)<64*64))p.sendMessage(Text.translatable("event.aetheria.champion.wakes",mob.getDisplayName()).formatted(Formatting.GOLD),false);
        Aetheria.LOGGER.info("[WorldEvents] champion {} ({}) woke at {} {} {}",e.id,e.species,at.getX(),at.getY(),at.getZ());
        return mob;
    }
    private static void adopt(AetherCreatureEntity mob,Element e){
        if(ACTIVE.containsKey(mob.getUuid()))return;
        var w=(ServerWorld)mob.getWorld();
        ACTIVE.put(mob.getUuid(),new State(mob.getUuid(),e,w.getRegistryKey(),mob.getDisplayName(),w.getTime()+6000));
    }
    private static void later(int ticks,Runnable run){if(server!=null)PENDING.add(new Pending(server.getTicks()+Math.max(1,ticks),run));}
    /** The body acts the blow out (every client sees the same ticks the warning is drawn on) and the champion calls it in its own voice. */
    private static void announce(ServerWorld w,AetherCreatureEntity mob,Element e,int kind,boolean enraged){
        mob.perform(kind,ChampionPoses.ticks(e.species,kind));
        ModSounds.play(w,mob.getPos(),ModSounds.first("champion_"+e.id,"creature_roar"),SoundCategory.HOSTILE,1.2F,enraged?1.1F:1);
    }

    // ---------------------------------------------------------------- who is struck, and how
    private static boolean prey(AetherCreatureEntity mob,LivingEntity e){
        if(!e.isAlive()||e==mob||champion(e))return false;
        if(e instanceof PlayerEntity p)return !p.isCreative()&&!p.isSpectator();
        return e==mob.getTarget()||e instanceof Tameable pet&&pet.getOwnerUuid()!=null;
    }
    private static List<LivingEntity> within(ServerWorld w,AetherCreatureEntity mob,Vec3d c,double r){
        return w.getEntitiesByClass(LivingEntity.class,new Box(c,c).expand(r,3.5,r),e->prey(mob,e)&&Math.hypot(e.getX()-c.x,e.getZ()-c.z)<=r+e.getWidth()*.5);
    }
    private static List<LivingEntity> along(ServerWorld w,AetherCreatureEntity mob,Vec3d a,Vec3d b,double halfWidth){
        return w.getEntitiesByClass(LivingEntity.class,new Box(a,b).expand(halfWidth+1,3.5,halfWidth+1),
            e->prey(mob,e)&&ElementalGearRules.toSegment(e.getX(),e.getZ(),a.x,a.z,b.x,b.z)<=halfWidth+e.getWidth()*.5);
    }
    /** A champion's blow: never more than a share of a player's life at once, like every creature ability of the mod. */
    private static void hurt(AetherCreatureEntity mob,LivingEntity e,float amount){
        e.damage(mob.getDamageSources().mobAttack(mob),e instanceof PlayerEntity?Math.max(2,CombatRules.cappedDamage(amount,e.getMaxHealth())):amount);
    }
    private static Vec3d flat(Vec3d v){var h=new Vec3d(v.x,0,v.z);return h.lengthSquared()<1e-6?new Vec3d(0,0,1):h.normalize();}
    private static AetherCreatureEntity alive(ServerWorld w,UUID id){return w.getEntity(id) instanceof AetherCreatureEntity m&&m.isAlive()?m:null;}

    // ---------------------------------------------------------------- the attacks
    /** Earth: the ground around the champion heaves. */
    private static void quake(ServerWorld w,AetherCreatureEntity mob,Element e){
        Vec3d c=mob.getPos();double r=5.5;UUID id=mob.getUuid();mob.getNavigation().stop();
        AbilityFx.telegraph(w,c.add(0,.05,0),r,e.color,WARN,6);HazardZones.add(w,c,r,WARN+6,id,true);
        ModSounds.play(w,c,ModSounds.first("creature_charge","boss_charge_root"),SoundCategory.HOSTILE,1.2F,.7F);
        later(WARN,()->{var m=alive(w,id);if(m==null)return;
            for(var v:within(w,m,c,r)){hurt(m,v,8);v.addVelocity(0,.55,0);v.velocityModified=true;v.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,50,1));}
            AbilityFx.ring(w,c.add(0,.1,0),r,e.color,12);AbilityFx.fissure(w,c,c.add(flat(m.getRotationVector()).multiply(r)),1.4,e.color,0,5,16);AbilityFx.shake(w,c,r+10,10,.8F);
            ModSounds.play(w,c,ModSounds.first("earth_quake","stun_crash"),SoundCategory.HOSTILE,1.4F,.8F);});
    }
    /** Earth: stone rises in a ring around the prey (real, temporary blocks when the prey is a player; always given back). */
    private static void cage(ServerWorld w,AetherCreatureEntity mob,Element e,LivingEntity target){
        Vec3d c=target.getPos();UUID id=mob.getUuid();
        AbilityFx.telegraph(w,c.add(0,.05,0),2.8,e.color,WARN,6);HazardZones.add(w,c,2.8,WARN+6,id,true);
        ModSounds.play(w,c,ModSounds.first("earth_wall","earth_quake"),SoundCategory.HOSTILE,1.1F,.9F);
        later(WARN,()->{var m=alive(w,id);if(m==null)return;
            for(var v:within(w,m,c,2.8)){hurt(m,v,5);v.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,60,2));}
            AbilityFx.ring(w,c.add(0,.1,0),2.8,e.color,12);ModSounds.play(w,c,ModSounds.first("rock_impact","stun_crash"),SoundCategory.HOSTILE,1.2F,.9F);
            if(!(target instanceof ServerPlayerEntity owner)||!owner.isAlive()||owner.getWorld()!=w||ElementalTerrainService.protectedArea(w,BlockPos.ofFloored(c)))return;
            int group=ElementalTerrainService.group();
            for(int i=0;i<8;i++){
                double a=i*Math.PI/4;BlockPos column=BlockPos.ofFloored(c.x+Math.cos(a)*2.4,c.y+.5,c.z+Math.sin(a)*2.4);
                // The first free cell over solid ground, within two blocks of the prey's feet.
                BlockPos ground=null;for(int dy=1;dy>=-2;dy--){var p=column.up(dy);if(!w.getBlockState(p.down()).isAir()&&w.getBlockState(p.down()).getFluidState().isEmpty()&&ElementalTerrainService.canRaise(w,p)){ground=p;break;}}
                if(ground==null)continue;
                var stone=ElementalTerrainService.material(w,ground.down());
                for(int h=0;h<2;h++)ElementalTerrainService.raise(owner,ground.up(h),stone,h*3+i,110,12,group,ElementalTerrainService.Kind.PRISON);
            }});
    }
    /** Fire: the ground erupts under up to three of those nearby. */
    private static void eruptions(ServerWorld w,AetherCreatureEntity mob,Element e){
        UUID id=mob.getUuid();var marks=new ArrayList<Vec3d>();
        for(var v:within(w,mob,mob.getPos(),16)){if(marks.size()>=3)break;marks.add(v.getPos());}
        if(marks.isEmpty()&&mob.getTarget()!=null)marks.add(mob.getTarget().getPos());
        for(Vec3d c:marks){AbilityFx.telegraph(w,c.add(0,.05,0),2.6,e.color,WARN,6);HazardZones.add(w,c,2.6,WARN+8,id,true);}
        ModSounds.play(w,mob.getPos(),ModSounds.first("boss_charge_cinder","creature_charge"),SoundCategory.HOSTILE,1.2F,1);
        later(WARN,()->{var m=alive(w,id);if(m==null)return;
            for(Vec3d c:marks){
                for(var v:within(w,m,c,2.6)){hurt(m,v,7);v.setOnFireFor(4);}
                AbilityFx.pillar(w,c,2.2,e.color,3,16);AbilityFx.ring(w,c.add(0,.1,0),2.6,e.color,10);w.spawnParticles(ParticleTypes.LAVA,c.x,c.y+.4,c.z,10,.8,.2,.8,0);
                ModSounds.play(w,c,ModSounds.first("magma_erupt","fire_burst"),SoundCategory.HOSTILE,1.2F,1);
            }
            AbilityFx.shake(w,m.getPos(),18,8,.5F);});
    }
    /** Fire and water: a lane from the champion through its prey, then what the element sends down it. */
    private static void lane(ServerWorld w,AetherCreatureEntity mob,Element e,LivingEntity target,boolean water){
        UUID id=mob.getUuid();Vec3d dir=flat(target.getPos().subtract(mob.getPos())),a=mob.getPos().add(dir.multiply(1.2)),b=a.add(dir.multiply(water?13:10));double half=water?2.1:1.7;
        mob.getNavigation().stop();
        BossEffects.lane(w,a.add(0,.1,0),b.add(0,.1,0),half,e.palette,WARN);
        for(int i=0;i<4;i++)HazardZones.add(w,a.add(b.subtract(a).multiply((i+.5)/4.0)),half+.4,WARN+10,id,true);
        ModSounds.play(w,a,ModSounds.first(water?"boss_charge_tide":"boss_charge_cinder","creature_charge"),SoundCategory.HOSTILE,1.2F,1);
        later(WARN,()->{var m=alive(w,id);if(m==null)return;
            for(var v:along(w,m,a,b,half)){
                if(water){hurt(m,v,6);v.addVelocity(dir.x*.9,.3,dir.z*.9);v.velocityModified=true;v.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,60,1));v.extinguish();}
                else{hurt(m,v,6);v.setOnFireFor(5);}
            }
            if(water){AbilityFx.wave(w,null,a,dir.multiply(.65),half,e.color,0,20);ModSounds.play(w,a,ModSounds.first("wave_crash","water_splash"),SoundCategory.HOSTILE,1.4F,.9F);}
            else{AbilityFx.streak(w,a.add(0,1,0),b.add(0,1,0),1.5,e.color,false,12);for(int i=0;i<10;i++){Vec3d p=a.add(b.subtract(a).multiply(i/9.0));w.spawnParticles(ParticleTypes.FLAME,p.x,p.y+.6,p.z,6,.5,.4,.5,.02);}
                ModSounds.play(w,a,ModSounds.first("flame_torrent","fire_burst"),SoundCategory.HOSTILE,1.4F,.9F);}});
    }
    /** Water: geysers under the prey and beside it throw whoever stands on them into the air. */
    private static void geysers(ServerWorld w,AetherCreatureEntity mob,Element e,LivingEntity target){
        UUID id=mob.getUuid();var marks=new ArrayList<Vec3d>();marks.add(target.getPos());
        for(int i=0;i<2;i++){double a=w.random.nextDouble()*Math.PI*2,d=2.5+w.random.nextDouble()*2.5;marks.add(target.getPos().add(Math.cos(a)*d,0,Math.sin(a)*d));}
        for(Vec3d c:marks){AbilityFx.telegraph(w,c.add(0,.05,0),2.2,e.color,WARN,6);HazardZones.add(w,c,2.2,WARN+8,id,true);}
        later(WARN,()->{var m=alive(w,id);if(m==null)return;
            for(Vec3d c:marks){
                for(var v:within(w,m,c,2.2)){hurt(m,v,4);v.addVelocity(0,1.0,0);v.velocityModified=true;v.extinguish();}
                AbilityFx.pillar(w,c,1.8,e.color,4,18);w.spawnParticles(ParticleTypes.SPLASH,c.x,c.y+.3,c.z,24,.8,.4,.8,.2);
                ModSounds.play(w,c,ModSounds.first("geyser_burst","water_splash"),SoundCategory.HOSTILE,1.2F,1);
            }});
    }
    /** Air: everything near is drawn in, then thrown out. */
    private static void vacuum(ServerWorld w,AetherCreatureEntity mob,Element e){
        UUID id=mob.getUuid();Vec3d c=mob.getPos();double r=9;
        AbilityFx.vortex(w,c.add(0,.1,0),r,e.color,1,WARN+4);AbilityFx.telegraph(w,c.add(0,.05,0),r,e.color,WARN,6);HazardZones.add(w,c,r,WARN+6,id,true);
        ModSounds.play(w,c,ModSounds.first("tornado_howl","wind_gust"),SoundCategory.HOSTILE,1.3F,1);
        for(int t=4;t<WARN;t+=4)later(t,()->{var m=alive(w,id);if(m==null)return;
            for(var v:within(w,m,m.getPos(),r)){Vec3d to=flat(m.getPos().subtract(v.getPos()));v.addVelocity(to.x*.22,0,to.z*.22);v.velocityModified=true;}});
        later(WARN,()->{var m=alive(w,id);if(m==null)return;Vec3d at=m.getPos();
            for(var v:within(w,m,at,r*.6)){hurt(m,v,5);Vec3d out=flat(v.getPos().subtract(at));v.addVelocity(out.x*1.2,.45,out.z*1.2);v.velocityModified=true;}
            AbilityFx.ring(w,at.add(0,.2,0),r*.6,e.color,12);AbilityFx.burst(w,at.add(0,1,0),3,e.color);
            ModSounds.play(w,at,ModSounds.first("vacuum_pop","wind_gust"),SoundCategory.HOSTILE,1.4F,1);});
    }
    /** Air: a funnel walks from the champion through where its prey stood, lifting whoever it touches. */
    private static void tornado(ServerWorld w,AetherCreatureEntity mob,Element e,LivingEntity target){
        UUID id=mob.getUuid();Vec3d dir=flat(target.getPos().subtract(mob.getPos())),from=new Vec3d(mob.getX(),target.getY(),mob.getZ()).add(dir.multiply(1.5)),step=dir.multiply(.3);int life=70;
        BossEffects.lane(w,from.add(0,.1,0),from.add(step.multiply(life)).add(0,.1,0),2,e.palette,16);
        for(int i=0;i<4;i++)HazardZones.add(w,from.add(step.multiply(life*(i+.5)/4.0)),2.6,life+16,id,true);
        later(16,()->{if(alive(w,id)==null)return;AbilityFx.tornado(w,null,from,step,2,e.color,0,life);ModSounds.play(w,from,ModSounds.first("tornado_howl","wind_gust"),SoundCategory.HOSTILE,1.3F,1.1F);});
        var struck=new HashSet<UUID>();
        for(int t=0;t<life;t+=5){int age=t;later(16+t,()->{var m=alive(w,id);if(m==null)return;Vec3d at=from.add(step.multiply(age));
            if(age%20==0)struck.clear();
            for(var v:within(w,m,at,2.2)){v.addVelocity(0,.42,0);v.velocityModified=true;if(struck.add(v.getUuid()))hurt(m,v,3);}});}
    }

    // ---------------------------------------------------------------- the fight
    private static void tick(MinecraftServer s){
        if(!PENDING.isEmpty()){
            long now=s.getTicks();var due=new ArrayList<Pending>();
            for(var it=PENDING.iterator();it.hasNext();){var p=it.next();if(now>=p.due()){due.add(p);it.remove();}}
            for(var p:due)p.run().run();
        }
        if(ACTIVE.isEmpty())return;
        for(var it=ACTIVE.values().iterator();it.hasNext();){
            var state=it.next();var w=s.getWorld(state.world);
            if(w==null){state.bar.clearPlayers();it.remove();continue;}
            var found=w.getEntity(state.id);
            // Its chunk may only be unloaded: the champion is taken up again when it comes back (see init).
            if(!(found instanceof AetherCreatureEntity mob)||!mob.isAlive()){state.bar.clearPlayers();it.remove();continue;}
            long now=w.getTime();
            if(now%10==0){
                state.bar.setPercent(Math.clamp(mob.getHealth()/mob.getMaxHealth(),0,1));
                for(var p:w.getPlayers())if(!p.isSpectator()&&p.squaredDistanceTo(mob)<40*40)state.bar.addPlayer(p);else state.bar.removePlayer(p);
                for(var p:List.copyOf(state.bar.getPlayers()))if(p.getWorld()!=w)state.bar.removePlayer(p);
                // It wears its element: grit, flame, falling water or torn cloud, so it is told from its kind at a glance.
                net.minecraft.particle.ParticleEffect mote=switch(state.element){
                    case EARTH->new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK,net.minecraft.block.Blocks.BASALT.getDefaultState());
                    case FIRE->ParticleTypes.FLAME;case WATER->ParticleTypes.FALLING_WATER;default->ParticleTypes.CLOUD;};
                w.spawnParticles(mote,mob.getX(),mob.getBodyY(.6),mob.getZ(),6,mob.getWidth()*.45,mob.getHeight()*.3,mob.getWidth()*.45,.02);
            }
            var target=mob.getTarget();
            if(target==null||!target.isAlive()||mob.squaredDistanceTo(target)>40*40){
                state.engaged=false;
                // Left alone long enough, it goes back into the element it came from.
                if(now>state.expires&&w.getClosestPlayer(mob,48)==null){
                    AbilityFx.burst(w,mob.getPos().add(0,1,0),3,state.element.color);state.bar.clearPlayers();mob.discard();it.remove();
                }
                continue;
            }
            state.expires=now+3600;
            if(!state.engaged){state.engaged=true;state.nextA=now+50;state.nextB=now+150;}
            boolean enraged=mob.getHealth()<mob.getMaxHealth()*.5F;var e=state.element;
            if(now%40==0)AbilityFx.aura(w,mob,mob.getPos(),1.6*e.scale,e.color,0,40);
            if(now>=state.nextA){
                state.nextA=now+(enraged?130:190)+w.random.nextInt(40);state.nextB=Math.max(state.nextB,now+70);
                com.aetheria.util.QaCounters.bump("champion_"+e.id+"_a");
                announce(w,mob,e,ChampionPoses.SIGNATURE_A,enraged);
                switch(e){case EARTH->quake(w,mob,e);case FIRE->eruptions(w,mob,e);case WATER->lane(w,mob,e,target,true);case AIR->vacuum(w,mob,e);}
            }else if(now>=state.nextB){
                state.nextB=now+(enraged?210:300)+w.random.nextInt(60);state.nextA=Math.max(state.nextA,now+70);
                com.aetheria.util.QaCounters.bump("champion_"+e.id+"_b");
                announce(w,mob,e,ChampionPoses.SIGNATURE_B,enraged);
                switch(e){case EARTH->cage(w,mob,e,target);case FIRE->lane(w,mob,e,target,false);case WATER->geysers(w,mob,e,target);case AIR->tornado(w,mob,e,target);}
            }
        }
    }

    public static void init(){
        ServerTickEvents.END_SERVER_TICK.register(ElementalChampions::tick);
        ServerLifecycleEvents.SERVER_STARTED.register(s->{server=s;ACTIVE.clear();PENDING.clear();});
        ServerLifecycleEvents.SERVER_STOPPED.register(s->{for(var state:ACTIVE.values())state.bar.clearPlayers();ACTIVE.clear();PENDING.clear();server=null;});
        // A champion saved with the world is taken up again when its chunk loads.
        ServerEntityEvents.ENTITY_LOAD.register((entity,world)->{
            if(!(entity instanceof AetherCreatureEntity mob))return;
            if(mob.getCommandTags().contains(TAG)){
                for(var e:Element.values())if(mob.getCommandTags().contains(TAG+"_"+e.id)){adopt(mob,e);return;}
                return;
            }
            // A body of a champion's own species that nothing crowned yet (a spawn egg, /summon): it is the champion all the same.
            var spec=mob.spec();var e=spec==null?null:Element.ofSpecies(spec.id());
            if(e!=null){crown(mob,e);adopt(mob,e);}
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity,source)->{
            if(!champion(entity)||!(entity.getWorld() instanceof ServerWorld w))return;
            var state=ACTIVE.remove(entity.getUuid());if(state!=null)state.bar.clearPlayers();
            Element element=null;for(var e:Element.values())if(entity.getCommandTags().contains(TAG+"_"+e.id))element=e;
            if(element==null)return;
            var essence=ElementalGear.essence(element.id);
            if(essence!=null)entity.dropStack(new ItemStack(essence,ElementalGearRules.championEssences(w.random.nextDouble())));
            ExperienceOrbEntity.spawn(w,entity.getPos(),60);
            // Cooperative clan sharing: nearby clanmates of the victor share discovery, XP, and a bonus essence when fighting together.
            if(source.getAttacker() instanceof ServerPlayerEntity killer){
                var party=com.aetheria.social.Clans.alliesNear(w,killer,48.0);
                for(var ally:party)com.aetheria.exploration.AetheriaAdvancements.onChampionDefeated(ally,element.id);
                if(party.size()>1){
                    for(var ally:party){
                        com.aetheria.wildlife.FieldJournal.observe(ally,element.species,true);
                        com.aetheria.stats.StatsService.set(ally,com.aetheria.stats.StatsAttachment.get(ally).gainXp(45));
                        if(ally!=killer){
                            if(essence!=null&&!ally.giveItemStack(new ItemStack(essence,1)))ally.dropItem(new ItemStack(essence,1),false);
                            ally.sendMessage(Text.translatable("clan.aetheria.shared_credit",entity.getDisplayName()).formatted(Formatting.AQUA),false);
                        }
                    }
                }
            }
            Vec3d c=entity.getPos();AbilityFx.reaction(w,c.add(0,1,0),4,element.color,0);AbilityFx.ring(w,c.add(0,.1,0),7,element.color,24);
            for(var p:w.getPlayers(p->p.squaredDistanceTo(c)<64*64))p.sendMessage(Text.translatable("event.aetheria.champion.falls",entity.getDisplayName()).formatted(Formatting.GOLD),false);
            Aetheria.LOGGER.info("[WorldEvents] champion {} fell",element.id);
        });
    }
    private ElementalChampions(){}
}
