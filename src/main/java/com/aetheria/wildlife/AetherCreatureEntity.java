package com.aetheria.wildlife;

import net.minecraft.entity.*;
import net.minecraft.entity.ai.control.FlightMoveControl;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.ai.pathing.*;
import net.minecraft.entity.boss.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.*;
import net.minecraft.entity.effect.*;
import net.minecraft.entity.mob.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.text.Text;
import net.minecraft.util.math.*;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.*;
import com.aetheria.entity.EchoBoltEntity;
import com.aetheria.entity.ModEntities;
import com.aetheria.util.MobSense;
import com.aetheria.util.Tactics;
import java.util.EnumSet;
import java.util.Set;

/** Independent creature AI with family-specific movement and readable attacks. */
public final class AetherCreatureEntity extends PathAwareEntity {
    private static final TrackedData<Boolean> CASTING=DataTracker.registerData(AetherCreatureEntity.class,TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Boolean> RESTING=DataTracker.registerData(AetherCreatureEntity.class,TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Integer> ACTION=DataTracker.registerData(AetherCreatureEntity.class,TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Long> ACTION_STARTED=DataTracker.registerData(AetherCreatureEntity.class,TrackedDataHandlerRegistry.LONG);
    private static final TrackedData<Integer> ACTION_DURATION=DataTracker.registerData(AetherCreatureEntity.class,TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> TAMED=DataTracker.registerData(AetherCreatureEntity.class,TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Boolean> SADDLED=DataTracker.registerData(AetherCreatureEntity.class,TrackedDataHandlerRegistry.BOOLEAN);
    /** Creatures that accept a rider once tamed with their food and saddled: food items, then a speed multiplier. */
    public record Mount(Set<String> foods,float speed){}
    public static final java.util.Map<String,Mount> MOUNTS=java.util.Map.of(
        "rune_ibex",new Mount(Set.of("minecraft:wheat","minecraft:apple"),1.25F),
        "aurora_reindeer",new Mount(Set.of("minecraft:wheat","minecraft:sweet_berries"),1.3F),
        "moose",new Mount(Set.of("minecraft:wheat","minecraft:hay_block"),1.1F),
        "bison",new Mount(Set.of("minecraft:wheat","minecraft:hay_block"),1.05F),
        "elephant",new Mount(Set.of("minecraft:hay_block","minecraft:sugar_cane"),.9F),
        "rhinoceros",new Mount(Set.of("minecraft:hay_block","minecraft:wheat"),1.1F),
        "grizzly_bear",new Mount(Set.of("minecraft:salmon","minecraft:cod","minecraft:sweet_berries"),1.05F),
        "tiger",new Mount(Set.of("minecraft:beef","minecraft:porkchop","minecraft:mutton"),1.3F),
        "frost_beast",new Mount(Set.of("minecraft:mutton","minecraft:beef"),1.15F),
        "warped_toad",new Mount(Set.of("minecraft:warped_fungus"),1.2F));
    private java.util.UUID owner;
    public boolean tamed(){return dataTracker.get(TAMED);}
    public boolean saddled(){return dataTracker.get(SADDLED);}
    public Mount mount(){return spec()==null?null:MOUNTS.get(spec().id());}
    private LivingEntity meleeTarget;private long meleeDue=-1,meleeReady,nextHunt,meleeStart;private int moisture=300;
    private CombatGoal combat;
    /** On the wing in a fight: 0 no, 1 circling or climbing away, 2 in the stoop (see {@link Tactics#WING_PUSH}). */
    private int stoop;
    @Override protected float getOffGroundSpeed(){
        if(stoop>0&&getControllingPassenger()==null){var s=spec();if(s!=null&&s.flying())return stoop==2?Tactics.STOOP_PUSH:Tactics.WING_PUSH;}
        return super.getOffGroundSpeed();
    }
    /** One line about what this creature is doing right now: which goals run, whether it is moving, where its fight stands. Read by the isolated QA only. */
    public String qaState(){
        var running=new StringBuilder();
        for(var g:goalSelector.getGoals())if(g.isRunning())running.append(g.getGoal().getClass().getSimpleName()).append(' ');
        var t=getTarget();var s=spec();
        return (s==null?"?":s.id())+" resting="+resting()+" goals=["+running.toString().trim()+"] nav="+(getNavigation().isIdle()?"idle":"moving")+" hold="+holdTicks
            +" vel="+Math.round(getVelocity().length()*100)/100.0+" ground="+isOnGround()+" target="+(t==null?"none":Math.round(distanceTo(t)*10)/10.0+" dy="+Math.round((getY()-t.getY())*10)/10.0+" sees="+getVisibilityCache().canSee(t))
            +" melee="+(meleeTarget!=null)+" meleeReadyIn="+Math.max(0,meleeReady-getWorld().getTime())+" windup="+windup+(combat==null?"":" "+combat.qa())+qaRoute();
    }
    /** Where its path stands and what its body is doing about it (QA: a swimmer or a walker that "moves" without moving). */
    private String qaRoute(){
        var path=getNavigation().getCurrentPath();
        String route=path==null?"none":path.getCurrentNodeIndex()+"/"+path.getLength()+(path.isFinished()?"":" node="+path.getCurrentNodePos().toShortString().replace(", ","/"))+(path.getEnd()==null?"":" end="+path.getEnd().x+"/"+path.getEnd().y+"/"+path.getEnd().z);
        return " path="+route+" bump="+(horizontalCollision?"h":"")+(verticalCollision?"v":"")+" pos="+Math.round(getX()*10)/10.0+"/"+Math.round(getY()*10)/10.0+"/"+Math.round(getZ()*10)/10.0
            +" yaw="+Math.round(getYaw())+" pitch="+Math.round(getPitch())+" fwd="+Math.round(forwardSpeed*100)/100.0+" up="+Math.round(upwardSpeed*100)/100.0;
    }
    /** The line a wound-up blow is committed to (set halfway through the windup), and the ticks left of the lunge behind it. */
    private Vec3d meleeAim;private int meleeLunge;private boolean meleeStruck;
    /**
     * A steering waypoint held for a few ticks. A move control only pushes during the tick a move is asked of it (the
     * navigation re-asks every tick; a direct order does not), so a waypoint chosen by the probes four times a second
     * would otherwise act for one tick in five. {@link #tick} repeats the order until it runs out or is replaced.
     */
    private Vec3d holdTo=Vec3d.ZERO;private int holdTicks;private double holdSpeed;
    private void hold(double x,double y,double z,double speed,int ticks){holdTo=new Vec3d(x,y,z);holdSpeed=speed;holdTicks=ticks;getMoveControl().moveTo(x,y,z,speed);}
    /** Prey it gave up on because it could not be reached: not hunted again for a while, unless it strikes first. */
    private LivingEntity ignored;private long ignoreUntil;
    public boolean resting(){return dataTracker.get(RESTING);}
    /** Server: ticks a flyer stays landed after choosing to perch on the ground. */
    private int perch;
    private int cooldown=60,windup=0,slam;private Vec3d mark=Vec3d.ZERO,castFrom=Vec3d.ZERO;private int previousPhase=1;
    private ServerBossBar bar;
    // ---- tactics: pursuit, the pack, fear and the daily round (decided a few times a second, see CombatGoal/WaryGoal)
    private final com.aetheria.util.PathThrottle chase=new com.aetheria.util.PathThrottle();
    private final Tactics.Stuck stuck=new Tactics.Stuck();
    private Tactics.Role roleCache;
    private Tactics.Role role(){var r=roleCache;if(r==null)roleCache=r=Tactics.role(spec().ability());return r;}
    private int harassed,retreatCooldown,dodgeReady,fearTicks,herdSize;private long rallyReady,grudgeUntil,drankDay=-1;
    private LivingEntity lastTarget,grudge;private Vec3d fearFrom;private double herdX=Double.NaN,herdY,herdZ;private BlockPos waterSpot;
    private static final Set<String> HUNTERS=Set.of("predator","raptor","ambush","predatory_fish","night_hunter"),
        HERDS=Set.of("songbird","fish","sky_fish","grazer","pollinator","forager");
    private int spellsCast;
    public int spellsCast(){return spellsCast;}
    public AetherCreatureEntity(EntityType<? extends PathAwareEntity> type,World world){
        super(type,world);
        var s=spec();
        if(s!=null && s.flying()){moveControl=new FlightMoveControl(this,(int)Math.clamp(20/Math.max(.5F,s.width()),6,20),true);setNoGravity(true);}
        if(s!=null && s.aquatic()){
            moveControl=new net.minecraft.entity.ai.control.AquaticMoveControl(this,(int)Math.clamp(60/Math.max(.5F,s.width()),8,85),10,.12F,.06F,ecology().airBreather());
            // Water is home, not a hazard: without this every block of it cost a swimmer what it costs a land animal, the
            // search spread evenly in all directions and ran out before it had gone round a reef, a wreck or a pool's ledge.
            setPathfindingPenalty(net.minecraft.entity.ai.pathing.PathNodeType.WATER,0);
            // The plain look control levels the body's pitch on every tick, and a swimmer steers up and down by its pitch:
            // with it no swimmer of the mod could rise or dive faster than a tenth of a block a second, and one whose path
            // led two blocks up circled underneath the spot until it gave up (measured: a shark turning for nine seconds
            // below its goal at pitch 0). The game's own swimmers use this control, which only levels a body that is idle.
            lookControl=new net.minecraft.entity.ai.control.YawAdjustingLookControl(this,10);
        }
        if(ecology()!=null&&ecology().medium().equals("lava")){moveControl=new FlightMoveControl(this,14,true);setNoGravity(true);}
        if(s!=null && s.elite()){experiencePoints=35;bar=new ServerBossBar(getName(),BossBar.Color.PURPLE,BossBar.Style.NOTCHED_10);}
        else experiencePoints=s!=null&&s.hostile()?7:0;
        nextHunt=world.getTime()+2400+random.nextInt(2400);
        if(ecology()!=null&&ecology().airBreather())setAir(getMaxAir());
    }
    /** The type never changes, so the catalog entries are looked up once (they are read many times per tick). */
    private CreatureCatalog.Spec specCache;private EcologyCatalog.Profile profileCache;
    public CreatureCatalog.Spec spec(){var s=specCache;if(s==null)specCache=s=CreatureCatalog.spec(getType());return s;}
    @Override public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason reason, EntityData data) {
        var initialized = super.initialize(world, difficulty, reason, data);
        if (com.aetheria.util.DevelopmentChecks.enabled("aetheria.ecologyPopulationSmokeTest"))
            com.aetheria.audit.EcologyNaturalSpawnSmokeTest.trackInitialization(this, reason);
        return initialized;
    }
    public EcologyCatalog.Profile ecology(){var p=profileCache;if(p==null){var s=spec();if(s==null)return null;profileCache=p=EcologyCatalog.profile(s.id());}return p;}
    public boolean casting(){return dataTracker.get(CASTING);}
    public int action(){return dataTracker.get(ACTION);}
    public int actionDuration(){return dataTracker.get(ACTION_DURATION);}
    public float actionAge(float delta){return Math.max(0,getWorld().getTime()-dataTracker.get(ACTION_STARTED)+delta);}
    public boolean meleeVisual(){return action()==1&&actionAge(0)<actionDuration();}
    private void action(int kind,int duration){dataTracker.set(ACTION_STARTED,getWorld().getTime());dataTracker.set(ACTION_DURATION,duration);dataTracker.set(ACTION,kind);}
    /** A blow that something outside the creature drives (the signature attacks of worldevents.ElementalChampions): synced like its own actions, so the body can act it out. */
    public void perform(int kind,int duration){if(!getWorld().isClient())action(kind,duration);}
    @Override protected void initDataTracker(DataTracker.Builder builder){super.initDataTracker(builder);builder.add(CASTING,false);builder.add(RESTING,false);builder.add(ACTION,0);builder.add(ACTION_STARTED,0L);builder.add(ACTION_DURATION,0);builder.add(TAMED,false);builder.add(SADDLED,false);}
    @Override protected EntityNavigation createNavigation(World world){
        var s=CreatureCatalog.spec(getType());
        if(s!=null && s.flying()){var n=new BirdNavigation(this,world);n.setCanSwim(true);n.setCanEnterOpenDoors(true);return n;}
        if(s!=null && s.aquatic())return EcologyCatalog.profile(s.id()).airBreather()?new BreachingNavigation(this,world):new ReachSwimNavigation(this,world);
        var n=new MobNavigation(this,world);if(s!=null&&EcologyCatalog.profile(s.id()).amphibious())n.setCanSwim(true);return n;
    }
    @Override protected void initGoals(){
        var s=CreatureCatalog.spec(getType());
        if(s==null||!s.aquatic())goalSelector.add(0,new SwimGoal(this));
        if(s!=null&&EcologyCatalog.profile(s.id()).airBreather())goalSelector.add(0,new BreatheAirGoal(this){@Override public boolean canStart(){return getAir()<getMaxAir()/3;}});
        goalSelector.add(1,combat=new CombatGoal());
        goalSelector.add(5,new RoamGoal());
        if(s!=null&&s.role().equals("passive"))goalSelector.add(2,new WaryGoal());
        if(s==null||!s.aquatic()&&!s.flying()){goalSelector.add(6,new LookAtEntityGoal(this,PlayerEntity.class,8));goalSelector.add(7,new LookAroundGoal(this));}
        // Prey that breaks the line of sight is remembered for seven seconds (CombatGoal hunts the last place it was seen)
        // instead of vanilla's three seconds of knowing exactly where it is.
        if(s!=null && s.hostile())targetSelector.add(2,new ActiveTargetGoal<>(this,PlayerEntity.class,10,true,false,p-> p instanceof PlayerEntity player && !player.isCreative() && !p.isSpectator()&&huntsPlayers()&&!tamed()&&!(p==ignored&&getWorld().getTime()<ignoreUntil)).setMaxTimeWithoutVisibility(Tactics.Memory.SEARCH_TICKS+40));
        if(s!=null && !s.role().equals("passive"))targetSelector.add(1,new RevengeGoal(this).setMaxTimeWithoutVisibility(Tactics.Memory.SEARCH_TICKS+40));
        if(s!=null && s.role().equals("passive")){
            goalSelector.add(2,new EscapeDangerGoal(this,1.4));
            goalSelector.add(3,new TemptGoal(this,1.05,this::isFood,false));
        }
        if(s!=null&&!s.hostile()&&!s.role().equals("passive"))goalSelector.add(4,new TemptGoal(this,1,this::isFood,false));
        if(s!=null&&Set.of("predator","raptor","ambush","predatory_fish","night_hunter").contains(ecology().ecology()))targetSelector.add(4,new ActiveTargetGoal<>(this,AetherCreatureEntity.class,160,true,false,e->e!=this&&e instanceof AetherCreatureEntity prey&&prey.spec().role().equals("passive")&&prey.getWidth()<getWidth()*.8F&&prey.getHeight()<getHeight()*1.2F&&getWorld().getTime()>=nextHunt&&!resting()));
    }
    public static boolean canSpawn(EntityType<AetherCreatureEntity> type,ServerWorldAccess level,SpawnReason reason,BlockPos pos,Random random){
        var s=CreatureCatalog.spec(type);if(s==null)return false;
        var world=level.toServerWorld();
        boolean natural=reason==SpawnReason.NATURAL||reason==SpawnReason.CHUNK_GENERATION;
        // The density roll is the cheapest rejection, so it runs before any biome lookup.
        if(natural){int density=world.getGameRules().getInt(EcologyPopulation.DENSITY);if(density<100&&random.nextInt(100)>=density)return false;}
        var p=EcologyCatalog.profile(s.id());var biome=world.getBiome(pos).getKey().map(k->EcologyCatalog.biome(k.getValue())).orElse(null);
        boolean underground=biome!=null&&biome.underground()||pos.getY()<world.getSeaLevel()&&level.getLightLevel(LightType.SKY,pos)==0;
        boolean fixed=world.getDimension().hasFixedTime();boolean active=EcologyCatalog.activity(p,world.isNight(),fixed,underground)&&(!s.hostile()||fixed||underground||world.isNight());
        boolean free=level.getBlockState(pos).getCollisionShape(level,pos).isEmpty()&&(s.height()<1||level.getBlockState(pos.up()).getCollisionShape(level,pos.up()).isEmpty());
        int limit=world.getRegistryKey()==World.NETHER?15:7;
        boolean allowed=EcologyRules.allowed(s.hostile(),level.getDifficulty()==Difficulty.PEACEFUL,p.medium(),p.amphibious(),level.getFluidState(pos).isIn(net.minecraft.registry.tag.FluidTags.WATER),level.getFluidState(pos).isIn(net.minecraft.registry.tag.FluidTags.LAVA),level.getBlockState(pos.down()).isSolidBlock(level,pos.down()),free,active,level.getLightLevel(LightType.BLOCK,pos),limit);
        if(!allowed||s.elite()&&random.nextInt(4)!=0)return false;
        // Surface monsters of the overworld need real darkness, like zombies: no spawning beside torches or under a bright sky.
        if(natural&&s.hostile()&&world.getRegistryKey()==World.OVERWORLD&&!net.minecraft.entity.mob.HostileEntity.isSpawnDark(level,pos,random))return false;
        // The entity query comes last, after every cheap habitat check has passed.
        return !natural||EcologyPopulation.hasCapacity(world,pos,s.hostile());
    }
    @Override public boolean canSpawn(WorldView world){
        var profile=ecology();
        if(profile==null)return super.canSpawn(world);
        var fluid=world.getFluidState(getBlockPos());
        boolean water=fluid.isIn(net.minecraft.registry.tag.FluidTags.WATER);
        boolean lava=fluid.isIn(net.minecraft.registry.tag.FluidTags.LAVA);
        // MobEntity's default final gate forbids every fluid. These creatures
        // already pass the shared habitat/activity/cap restrictions above, but
        // also need the fluid-compatible final gate used by native water mobs.
        if(profile.medium().equals("water")||profile.medium().equals("lava")||profile.amphibious()&&water){
            boolean habitat=profile.medium().equals("lava") ? lava : water;
            return habitat&&world.isSpaceEmpty(this)&&world.doesNotIntersectEntities(this);
        }
        return super.canSpawn(world);
    }
    private boolean huntsPlayers(){return spec()!=null&&(spec().elite()||com.aetheria.worldevents.ElementalChampions.champion(this)||grudge!=null&&grudge==getTarget()&&getWorld().getTime()<grudgeUntil||getWorld().getDimension().hasFixedTime()||getWorld().isNight()||getY()<getWorld().getSeaLevel()&&getWorld().getLightLevel(LightType.SKY,getBlockPos())==0);}
    private boolean isFood(net.minecraft.item.ItemStack stack){return ecology()!=null&&stack.isOf(net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of(ecology().food())));}
    @Override protected net.minecraft.util.ActionResult interactMob(PlayerEntity player,net.minecraft.util.Hand hand){
        var mount=mount();var stack=player.getStackInHand(hand);
        if(mount!=null){
            boolean food=mount.foods().contains(net.minecraft.registry.Registries.ITEM.getId(stack.getItem()).toString());
            boolean mine=tamed()&&player.getUuid().equals(owner);
            if(!tamed()&&food&&getTarget()==null){
                if(getWorld().isClient())return net.minecraft.util.ActionResult.SUCCESS;
                if(!player.isCreative())stack.decrement(1);
                var w=(ServerWorld)getWorld();
                if(random.nextInt(3)==0){
                    dataTracker.set(TAMED,true);owner=player.getUuid();setPersistent();setTarget(null);heal(getMaxHealth());
                    w.spawnParticles(ParticleTypes.HEART,getX(),getY()+getHeight(),getZ(),8,.4,.3,.4,0);
                    playSound(SoundEvents.ENTITY_PLAYER_LEVELUP,.6F,1.4F);
                    player.sendMessage(Text.translatable("message.aetheria.creature.tamed",getType().getName()).formatted(net.minecraft.util.Formatting.GREEN),true);
                }else w.spawnParticles(ParticleTypes.SMOKE,getX(),getY()+getHeight(),getZ(),6,.3,.2,.3,.01);
                return net.minecraft.util.ActionResult.CONSUME;
            }
            if(mine&&!saddled()&&stack.isOf(Items.SADDLE)){
                if(getWorld().isClient())return net.minecraft.util.ActionResult.SUCCESS;
                if(!player.isCreative())stack.decrement(1);dataTracker.set(SADDLED,true);
                playSound(SoundEvents.ENTITY_HORSE_SADDLE,1,1);return net.minecraft.util.ActionResult.CONSUME;
            }
            if(mine&&food&&getHealth()<getMaxHealth()){
                if(getWorld().isClient())return net.minecraft.util.ActionResult.SUCCESS;
                if(!player.isCreative())stack.decrement(1);heal(6);
                ((ServerWorld)getWorld()).spawnParticles(ParticleTypes.HEART,getX(),getY()+getHeight(),getZ(),2,.2,.2,.2,0);
                return net.minecraft.util.ActionResult.CONSUME;
            }
            if(mine&&saddled()&&!player.isSneaking()&&!hasPassengers()){
                if(!getWorld().isClient())player.startRiding(this);
                return net.minecraft.util.ActionResult.success(getWorld().isClient());
            }
        }
        if(spec()!=null&&!spec().hostile()&&getTarget()==null&&isFood(player.getStackInHand(hand))){
            if(getWorld().isClient())return net.minecraft.util.ActionResult.SUCCESS;
            if(player instanceof ServerPlayerEntity p&&FieldJournal.sample(p,this)){
                if(!p.isCreative())p.getStackInHand(hand).decrement(1);heal(3);action(3,30);
                ((ServerWorld)getWorld()).spawnParticles(ParticleTypes.HEART,getX(),getY()+getHeight(),getZ(),3,.2,.2,.2,0);
                return net.minecraft.util.ActionResult.CONSUME;
            }
        }
        return super.interactMob(player,hand);
    }
    @Override public int getMaxAir(){var p=ecology();return p!=null&&p.airBreather()?2400:super.getMaxAir();}
    @Override protected int getNextAirOnLand(int air){return ecology()!=null&&ecology().airBreather()?getMaxAir():super.getNextAirOnLand(air);}
    @Override public boolean tryAttack(Entity entity){
        if(!(getWorld() instanceof ServerWorld world)||!(entity instanceof LivingEntity target)||ecology()==null)return super.tryAttack(entity);
        if(meleeTarget!=null||windup>0||world.getTime()<meleeReady||!target.isAlive())return false;
        meleeTarget=target;meleeStart=world.getTime();meleeDue=meleeStart+ecology().windup();meleeReady=world.getTime()+Math.max(24,ecology().attackTicks());meleeAim=null;meleeLunge=0;action(1,ecology().attackTicks());
        getLookControl().lookAt(target,30,30);var cue=EcologyContent.sound(ecology().ambientSound());if(cue!=null)playSound(cue,.35F,1.1F);return true;
    }
    /** Blocks between the edge of this body's reach and the prey (negative inside it); 3D for wings and fins. */
    private double meleeGap(LivingEntity target){
        var s=spec();double dx=target.getX()-getX(),dz=target.getZ()-getZ();
        double dist=s.flying()||s.aquatic()?getBoundingBox().getCenter().distanceTo(target.getBoundingBox().getCenter()):Math.hypot(dx,dz);
        return Tactics.meleeGap(dist,getWidth(),target.getWidth());
    }
    /** Lands the wound-up blow if the prey is inside it and on the side the mob committed to. */
    private boolean landMelee(LivingEntity target){
        var s=spec();double dx=target.getX()-getX(),dz=target.getZ()-getZ(),flat=Math.hypot(dx,dz);
        double dot=meleeAim==null||flat<1e-4?1:(meleeAim.x*dx+meleeAim.z*dz)/flat;
        boolean free=s.flying()||s.aquatic();
        if(!(free?meleeGap(target)<=.25&&dot>=-.15:Tactics.meleeLands(meleeGap(target),dot,target.getY()-getY(),getHeight()))||!canSee(target)||!super.tryAttack(target))return false;
        if(Set.of("venom","sting").contains(s.ability()))target.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON,50,0));
        if(Set.of("ram","charge").contains(s.ability()))target.takeKnockback(.35,getX()-target.getX(),getZ()-target.getZ());
        meleeStruck=true;com.aetheria.util.QaCounters.bump("melee_hit");return true;
    }
    private void endMelee(ServerWorld world,boolean early){
        meleeTarget=null;meleeDue=-1;meleeAim=null;meleeLunge=0;
        // Prey that slipped clean away costs only a moment: the mob is back on its heels instead of finishing a bite at nothing.
        if(early){meleeReady=Math.min(meleeReady,world.getTime()+8);if(action()==1)dataTracker.set(ACTION,0);}
    }
    /**
     * A blow in three acts (see {@link Tactics#windup}): while it winds up the mob keeps turning with its prey and keeps
     * closing, halfway it commits to a line, and on the hit tick it lands the blow or throws itself along that line to
     * cover a short gap, striking within the next few ticks if that brought the prey into reach. A step back no longer
     * breaks the attack, a sidestep after the commit still does, and prey that ran clean out of it ends the swing early.
     */
    private void meleeTick(ServerWorld world){
        if(meleeTarget==null)return;
        var target=meleeTarget;var s=spec();
        if(!target.isAlive()||target.isRemoved()||target.getWorld()!=getWorld()){endMelee(world,true);return;}
        double gap=meleeGap(target);
        if(meleeLunge>0){if(landMelee(target)||--meleeLunge==0)endMelee(world,false);return;}
        long now=world.getTime();double dx=target.getX()-getX(),dz=target.getZ()-getZ(),flat=Math.hypot(dx,dz);
        switch(Tactics.windup((int)(now-meleeStart),Math.max(1,ecology().windup()),gap)){
            case CANCEL -> {endMelee(world,true);com.aetheria.util.QaCounters.bump("melee_cancel");return;}
            case TRACK -> {getLookControl().lookAt(target,30,30);if(gap>0)getMoveControl().moveTo(target.getX(),s.flying()||s.aquatic()?target.getBodyY(.5):target.getY(),target.getZ(),.8);else getNavigation().stop();}
            case COMMIT -> {
                getNavigation().stop();
                if(meleeAim==null)meleeAim=flat<1e-4?Vec3d.fromPolar(0,getYaw()):new Vec3d(dx/flat,0,dz/flat);
                getLookControl().lookAt(getX()+meleeAim.x*4,target.getEyeY(),getZ()+meleeAim.z*4,30,30);
            }
        }
        if(now<meleeDue)return;
        if(meleeAim==null)meleeAim=flat<1e-4?Vec3d.fromPolar(0,getYaw()):new Vec3d(dx/flat,0,dz/flat);
        if(landMelee(target)){endMelee(world,false);return;}
        double leap=Tactics.lunge(gap,getWidth(),role()==Tactics.Role.POUNCER);
        if(leap<=0){endMelee(world,false);return;}
        if(s.flying()||s.aquatic()){
            Vec3d to=target.getBoundingBox().getCenter().subtract(getBoundingBox().getCenter());to=to.lengthSquared()<1e-6?meleeAim:to.normalize();
            setVelocity(getVelocity().multiply(.3).add(to.multiply(Math.min(.8,leap*.16+.12))));
        }else{
            // Never over a cliff or into lava after its prey: without a landing it simply misses.
            if(!isOnGround()||MobSense.footing(world,getX()+meleeAim.x*(leap+.6),getY(),getZ()+meleeAim.z*(leap+.6),2)==null){endMelee(world,false);return;}
            double v=Math.min(.95,leap*.3+.08);setVelocity(meleeAim.x*v,.2,meleeAim.z*v);
        }
        velocityModified=true;meleeLunge=5;com.aetheria.util.QaCounters.bump("melee_lunge");
    }
    /** Hovering flyers and drifting swimmers keep their heading; tiny jitters must not swing the body around. */
    @Override protected float turnHead(float bodyRotation,float headRotation){
        var s=spec();
        if(s!=null&&(s.flying()||s.aquatic())&&getVelocity().horizontalLengthSquared()<.006&&getTarget()==null)return headRotation;
        return super.turnHead(bodyRotation,headRotation);
    }
    // ---- riding: the owner steers with the usual movement keys; obstacles one block high are climbed automatically.
    @Override public LivingEntity getControllingPassenger(){return saddled()&&getFirstPassenger() instanceof PlayerEntity p?p:super.getControllingPassenger();}
    @Override protected void tickControlled(PlayerEntity rider,Vec3d input){
        super.tickControlled(rider,input);
        setRotation(rider.getYaw(),rider.getPitch()*.5F);prevYaw=bodyYaw=headYaw=getYaw();
        if(horizontalCollision&&isOnGround())jump();
    }
    @Override protected Vec3d getControlledMovementInput(PlayerEntity rider,Vec3d input){
        float f=rider.forwardSpeed;if(f<0)f*=.35F;return new Vec3d(rider.sidewaysSpeed*.5F,0,f);
    }
    @Override protected float getSaddledSpeed(PlayerEntity rider){var m=mount();return (float)getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED)*(m==null?1:m.speed());}
    @Override public boolean canBeLeashed(){return tamed()||super.canBeLeashed();}
    @Override public boolean cannotDespawn(){return tamed()||super.cannotDespawn();}
    @Override protected void dropInventory(){super.dropInventory();if(saddled())dropItem(Items.SADDLE);}
    @Override public void travel(Vec3d input){
        var p=ecology();if(p!=null&&(isTouchingWater()&&(spec().aquatic()||p.amphibious())||isInLava()&&p.medium().equals("lava"))){
            updateVelocity(.025F,input);move(MovementType.SELF,getVelocity());setVelocity(getVelocity().multiply(.9));return;
        }
        super.travel(input);
    }
    @Override public boolean handleFallDamage(float distance,float multiplier,DamageSource source){return spec()!=null&&spec().flying()?false:super.handleFallDamage(distance,multiplier,source);}
    @Override public boolean isFireImmune(){return ecology()!=null&&ecology().fireImmune()||super.isFireImmune();}
    @Override protected SoundEvent getAmbientSound(){
        var p=ecology();if(p!=null){var sound=EcologyContent.sound(p.ambientSound());if(sound!=null)return sound;if(p.mundane())return null;}
        return fallbackVoice("ambient");
    }
    @Override protected SoundEvent getHurtSound(DamageSource source){var p=ecology();if(p!=null){var sound=EcologyContent.sound(p.hurtSound());if(sound!=null)return sound;}return fallbackVoice("hurt");}
    /** Every species has its own calls in the ecology catalog; this only covers a profile left without one, with a mod voice by size. */
    private SoundEvent fallbackVoice(String kind){
        var p=ecology();
        String mob=p!=null&&p.medium().equals("water")?"leviathan":spec().flying()?"songbird":spec().height()<.8?"echo_familiar":spec().hostile()?"minotaur":"crystal_deer";
        return com.aetheria.registry.ModSounds.creature(mob,kind);
    }
    @Override public float getSoundPitch(){return super.getSoundPitch()*(spec().height()>2?.8F:spec().height()<.8?1.3F:1F);}
    @Override protected SoundEvent getDeathSound(){var p=ecology();if(p!=null){var sound=EcologyContent.sound(p.deathSound());if(sound!=null)return sound;}return fallbackVoice("death");}
    @Override public int getMinAmbientSoundDelay(){return 400;}
    @Override protected float getSoundVolume(){return spec()!=null&&spec().height()<.7?.4F:.65F;}
    @Override public void tick(){
        super.tick();var s=spec();if(s==null)return;
        if(getControllingPassenger()!=null){setTarget(null);getNavigation().stop();if(!getWorld().isClient())getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_STEP_HEIGHT).setBaseValue(1.1);}
        else if(tamed()&&!getWorld().isClient())getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_STEP_HEIGHT).setBaseValue(.6);
        // Lava grazers and lava swimmers both need neutral buoyancy while immersed.
        // The Laviathan is flagged as aquatic for its body plan, but its medium is lava;
        // exempting every aquatic model here let vanilla gravity pull it out of its habitat.
        if(ecology().medium().equals("lava"))setNoGravity(isInLava());
        // Flyers keep gravity off only while airborne and awake; a perched bird stands on the ground for a while.
        if(s.flying()&&perch>0&&!getWorld().isClient()){perch--;if(getTarget()!=null||hurtTime>0||fearTicks>0)perch=0;else getNavigation().stop();}
        if(s.flying())setNoGravity(!(resting()||perch>0)||getWorld().getBiome(getBlockPos()).matchesKey(net.minecraft.world.biome.BiomeKeys.THE_VOID));
        if(s.aquatic()){
            if(isTouchingWater()||isInLava()&&ecology().medium().equals("lava")){moisture=300;if(!ecology().airBreather())setAir(getMaxAir());}
            else if(--moisture<=0&&age%20==0)damage(getDamageSources().dryOut(),2);
        }
        if(!(getWorld() instanceof ServerWorld world))return;
        if(action()!=0&&actionAge(0)>=actionDuration())dataTracker.set(ACTION,0);
        meleeTick(world);
        if(holdTicks>0){holdTicks--;if(getControllingPassenger()==null&&meleeTarget==null)getMoveControl().moveTo(holdTo.x,holdTo.y,holdTo.z,holdSpeed);}
        if(getTarget() instanceof AetherCreatureEntity prey&&!prey.isAlive()){heal(4);nextHunt=world.getTime()+4800+random.nextInt(2400);setTarget(null);}
        if(harassed>0)harassed--;if(fearTicks>0)fearTicks--;if(retreatCooldown>0)retreatCooldown--;if(dodgeReady>0)dodgeReady--;
        // A hunter that finds its quarry calls the rest of its pack in; they keep a grudge even by day.
        var tgt=getTarget();
        if(tgt!=lastTarget){lastTarget=tgt;if(tgt!=null&&s.hostile()&&!tamed()&&world.getTime()>=rallyReady)callPack(world,tgt);}
        boolean rest=!s.hostile()&&getTarget()==null&&hurtTime==0&&fearTicks<=0&&(!ecology().airBreather()||getAir()>=getMaxAir()/3)&&!EcologyCatalog.activity(ecology(),world.isNight(),world.getDimension().hasFixedTime(),getY()<world.getSeaLevel()&&world.getLightLevel(LightType.SKY,getBlockPos())==0);
        dataTracker.set(RESTING,rest);
        if(rest){holdTicks=0;getNavigation().stop();if(s.flying()&&!hasNoGravity()){if(!isOnGround())setVelocity(getVelocity().multiply(.8).add(0,-.02,0));}else setVelocity(getVelocity().multiply(.3));}
        if(!rest&&getTarget()==null&&action()==0&&age%100==getId()%100&&random.nextInt(5)==0&&isOnGround()&&Set.of("grazer","forager","amphibian","scavenger").contains(ecology().ecology()))action(3,40);
        if(getTarget()==null&&!rest&&fearTicks<=0&&age%80==getId()%80&&!tamed()&&getControllingPassenger()==null)herdAndRoutine(world);
        if(s.hostile()&&world.getDifficulty()==Difficulty.PEACEFUL){discard();return;}
        if(getTarget() instanceof PlayerEntity p&&!huntsPlayers()&&getAttacker()!=p)setTarget(null);
        if(s.elite() && bar!=null){
            bar.setPercent(Math.clamp(getHealth()/getMaxHealth(),0,1));
            if(age%5==0)for(var p:world.getPlayers())if(isAlive()&&!p.isSpectator()&&p.squaredDistanceTo(this)<32*32&&getVisibilityCache().canSee(p))bar.addPlayer(p);else bar.removePlayer(p);
            int phase=com.aetheria.util.CombatRules.phase(getHealth(),getMaxHealth());
            if(phase>previousPhase){previousPhase=phase;cooldown=30;world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,getX(),getY()+1,getZ(),35,1,1,1,.05);com.aetheria.expansion.BossEffects.nova(world,getPos(),4,palette(s.ability()));com.aetheria.registry.ModSounds.play(world,getPos(),"creature_roar",SoundCategory.HOSTILE,1.2F,.8F);com.aetheria.registry.ModSounds.play(world,getPos(),"boss_phase",SoundCategory.HOSTILE,.9F,1.2F);}
        }
        if(age%15==0 && (s.ability().equals("glow")||s.ability().equals("heal")))world.spawnParticles(ParticleTypes.END_ROD,getX(),getY()+.3,getZ(),2,.3,.3,.3,.01);
        if(s.ability().equals("heal") && age%100==0){
            for(var p:world.getPlayers(p->p.squaredDistanceTo(this)<36 && p.isAlive()))if(p.getHealth()<p.getMaxHealth()){p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION,60,0));world.spawnParticles(ParticleTypes.HEART,p.getX(),p.getY()+1.5,p.getZ(),2,.3,.2,.3,0);}
        }
        // A leap lands a few ticks after it is released: its blow falls on the warned circle then, not at take-off.
        if(slam>0&&--slam==0)strike(world,s);
        if(getTarget()==null || !getTarget().isAlive()||ecology().mundane()){dataTracker.set(CASTING,false);windup=0;return;}
        if(windup>0){
            getNavigation().stop();setVelocity(getVelocity().multiply(.3));if(windup%6==0)telegraph(world,s);
            if(--windup==0){release(world,s);dataTracker.set(CASTING,false);cooldown=(s.elite()?75:130)-previousPhase*10;}
        // The cast waits, ready, until the range suits it: a leap needs room, bolts need distance, a slam needs closeness.
        }else if(meleeTarget==null&&(cooldown=Math.max(0,cooldown-1))<=0&&Tactics.castFits(role(),Math.sqrt(squaredDistanceTo(getTarget())))&&getVisibilityCache().canSee(getTarget())){
            mark=getTarget().getPos();castFrom=getPos();windup=s.elite()?35:28;dataTracker.set(CASTING,true);
            action(2,windup+18);telegraph(world,s);
            com.aetheria.registry.ModSounds.play(world,getPos(),"creature_charge",SoundCategory.HOSTILE,1,s.elite()?.8F:1);
        }
    }
    private static final Set<String> BOLTS=Set.of("arcane","feathers","fire","frost"),LEAPS=Set.of("leap","charge","burrow");
    private static final int LEAP_LAND=8;
    private static final double STRIKE_RADIUS=3;
    /** Spell palette (BossEffects) for an ability's element. */
    static int palette(String ability){return switch(ability){case "fire"->1;case "tide"->2;case "roots","venom","sting"->3;case "gaze"->4;case "frost","mist"->5;case "gust","glow","heal"->6;case "feathers","quake","ram","charge","leap","burrow"->7;default->0;};}
    /** What the cast will hit, shown for the whole wind-up (re-sent so late arrivals see it): the bolts' lanes, or the
     *  circle at the committed mark, which for a leap stays up until it lands. */
    private void telegraph(ServerWorld w,CreatureCatalog.Spec s){
        int pal=palette(s.ability()),left=Math.max(1,windup);
        if(BOLTS.contains(s.ability())){
            int count=s.elite()?3:1;Vec3d from=castFrom,d=mark.subtract(from).multiply(1,0,1);if(d.lengthSquared()<1e-4)return;d=d.normalize();
            for(int i=0;i<count;i++){Vec3d dir=d.rotateY((i-(count-1)*.5F)*.17F);com.aetheria.expansion.BossEffects.lane(w,from.add(dir.multiply(1)),from.add(dir.multiply(Math.max(4,Math.min(22,Math.sqrt(from.squaredDistanceTo(mark))+3)))),.4,pal,left);}
        }else com.aetheria.expansion.BossEffects.sigil(w,mark,STRIKE_RADIUS,pal,left+(LEAPS.contains(s.ability())?LEAP_LAND:0));
        w.spawnParticles(s.ability().equals("fire")?ParticleTypes.FLAME:s.ability().equals("frost")?ParticleTypes.SNOWFLAKE:ParticleTypes.ENCHANT,getX(),getY()+getHeight()*.8,getZ(),3,.2,.3,.2,.02);
    }
    private void release(ServerWorld w,CreatureCatalog.Spec s){
        var target=getTarget();if(target==null)return;
        spellsCast++;
        String ability=s.ability();
        if(ability.equals("arcane")||ability.equals("feathers")||ability.equals("fire")||ability.equals("frost")){
            int count=s.elite()?3:1;
            for(int i=0;i<count;i++){
                EchoBoltEntity bolt=ModEntities.ECHO_BOLT.create(w);if(bolt==null)continue;
                bolt.setOwner(this);bolt.configureSchool(ability);bolt.setPosition(getX(),getY()+getHeight()*.75,getZ());
                // Along the warned lanes: at the committed mark (chest height), not at wherever the target went.
                Vec3d direction=mark.add(0,1.2,0).subtract(bolt.getPos()).rotateY((i-(count-1)*.5F)*.17F).normalize();
                bolt.setVelocity(direction.x,direction.y,direction.z,.65F,0);w.spawnEntity(bolt);
            }
        }
        if(LEAPS.contains(ability)){
            Vec3d dash=mark.subtract(getPos()).multiply(1,0,1);dash=dash.lengthSquared()<1e-4?Vec3d.ZERO:dash.normalize().multiply(Math.min(.85,dash.length()/LEAP_LAND*.9));
            // Never leaps off a cliff or into lava after its prey: over a bad landing it rears in place, the blow still falls on the mark.
            if(!s.flying()&&!s.aquatic()&&MobSense.footing(w,getX()+dash.x*LEAP_LAND,getY(),getZ()+dash.z*LEAP_LAND,4)==null)dash=Vec3d.ZERO;
            setVelocity(dash.x,.38,dash.z);velocityModified=true;
            slam=LEAP_LAND;return;
        }
        // A bolt is its own hit: no second, instant blow at the mark while it is still in the air.
        if(BOLTS.contains(ability)){com.aetheria.registry.ModSounds.play(w,getPos(),com.aetheria.registry.ModSounds.creature(ability),SoundCategory.HOSTILE,1.1F,s.elite()?.85F:1);return;}
        strike(w,s);
    }
    /** The blow on the warned circle at {@code mark}. */
    private void strike(ServerWorld w,CreatureCatalog.Spec s){
        String ability=s.ability();
        com.aetheria.expansion.BossEffects.nova(w,mark,STRIKE_RADIUS,palette(ability));
        // Everything on the other side of its fight that stands in the circle, not only players: guards and townsfolk,
        // summoned companions, tamed pets, allied dragons, its prey and its rivals. Never its own kind or its pack.
        for(var p:w.getEntitiesByClass(LivingEntity.class,new Box(mark,mark).expand(STRIKE_RADIUS,3,STRIKE_RADIUS),e->strikes(e)&&e.getPos().squaredDistanceTo(mark)<STRIKE_RADIUS*STRIKE_RADIUS&&canSee(e))){
            if(ability.equals("gaze")){
                Vec3d toUs=getEyePos().subtract(p.getEyePos()).normalize();if(p.getRotationVec(1).dotProduct(toUs)<.45)continue;
            }
            float amount=s.elite()?6:3;
            p.damage(getDamageSources().mobAttack(this),p instanceof PlayerEntity?com.aetheria.util.CombatRules.cappedDamage(amount,p.getMaxHealth()):amount);
            switch(ability){
                case "fire" -> p.setOnFireFor(3);
                case "frost","roots","gaze" -> p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,70,1));
                case "venom" -> p.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON,60,0));
                case "gust","quake","tide" -> {Vec3d push=p.getPos().subtract(getPos()).normalize().multiply(.6);p.addVelocity(push.x,.45,push.z);p.velocityModified=true;}
                case "mist" -> p.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS,40,0));
            }
        }
        w.spawnParticles(ability.equals("fire")?ParticleTypes.FLAME:ability.equals("frost")?ParticleTypes.SNOWFLAKE:ParticleTypes.POOF,mark.x,mark.y+.5,mark.z,16,1.5,.4,1.5,.05);
        com.aetheria.registry.ModSounds.play(w,mark,com.aetheria.registry.ModSounds.creature(ability),SoundCategory.HOSTILE,1.1F,s.elite()?.85F:1);
    }
    /**
     * Who a special blow hurts. Its prey always; for a hostile creature also everyone its kind is at war with (players,
     * citizens and their guards, travellers, merchants, golems, anyone's pets and companions, allied dragons, smaller
     * animals a hunter would eat, anything that is fighting it). Never its own species, never a pack mate set on the same
     * prey, never the owner of a tamed mount. A neutral animal only hurts what it is fighting.
     */
    private boolean strikes(LivingEntity e){
        if(e==this||!e.isAlive()||e.isSpectator()||e.isInvulnerable()||e==getControllingPassenger())return false;
        if(e instanceof PlayerEntity p)return !p.isCreative()&&!(tamed()&&p.getUuid().equals(owner))&&(spec().hostile()||e==getTarget()||e==getAttacker());
        if(e==getTarget())return true;
        boolean fightsMe=e instanceof MobEntity m&&m.getTarget()==this;
        if(e instanceof AetherCreatureEntity other){
            if(other.getType()==getType())return false;
            if(fightsMe)return true;
            if(getTarget()!=null&&other.getTarget()==getTarget())return false;
            return spec().hostile()&&other.spec()!=null&&other.spec().role().equals("passive")&&HUNTERS.contains(ecology().ecology());
        }
        if(tamed()||!spec().hostile())return fightsMe;
        return fightsMe||e instanceof com.aetheria.entity.CitizenEntity||e instanceof com.aetheria.entity.TravelerEntity||e instanceof net.minecraft.entity.passive.MerchantEntity
            ||e instanceof net.minecraft.entity.passive.GolemEntity||e instanceof net.minecraft.entity.passive.TameableEntity pet&&pet.getOwnerUuid()!=null
            ||e instanceof com.aetheria.dragon.ElementalDragonEntity dragon&&dragon.owner()!=null;
    }
    private void clearAction(){meleeTarget=null;meleeDue=-1;meleeAim=null;meleeLunge=0;windup=0;slam=0;dataTracker.set(ACTION,0);dataTracker.set(CASTING,false);}
    /** A vacuum, a veil of silence: a blow or a cast that was winding up is lost (elites and bosses keep theirs). */
    public void interrupt(){
        if(getWorld().isClient()||spec()==null||spec().elite()||getMaxHealth()>=com.aetheria.util.AbilityMath.BOSS_HEALTH_THRESHOLD)return;
        if(meleeTarget!=null)endMelee((ServerWorld)getWorld(),true);
        if(windup>0){windup=0;cooldown=Math.max(cooldown,50);dataTracker.set(CASTING,false);if(action()==2)dataTracker.set(ACTION,0);}
        getNavigation().stop();
    }
    @Override public boolean onKilledOther(ServerWorld world,LivingEntity other){
        if(other instanceof AetherCreatureEntity){heal(4);nextHunt=world.getTime()+4800+random.nextInt(2400);}
        return super.onKilledOther(world,other);
    }
    @Override public void onDeath(DamageSource source){clearAction();if(bar!=null)bar.clearPlayers();super.onDeath(source);}
    @Override public void remove(RemovalReason reason){meleeTarget=null;if(bar!=null)bar.clearPlayers();super.remove(reason);}
    @Override public void writeCustomDataToNbt(NbtCompound n){super.writeCustomDataToNbt(n);n.putInt("AetherPhase",previousPhase);n.putLong("AetherNextHunt",nextHunt);n.putInt("AetherMoisture",Math.max(0,moisture));n.putBoolean("AetherTamed",tamed());n.putBoolean("AetherSaddled",saddled());if(owner!=null)n.putUuid("AetherOwner",owner);}
    @Override public void readCustomDataFromNbt(NbtCompound n){super.readCustomDataFromNbt(n);dataTracker.set(TAMED,n.getBoolean("AetherTamed"));dataTracker.set(SADDLED,n.getBoolean("AetherSaddled"));owner=n.containsUuid("AetherOwner")?n.getUuid("AetherOwner"):null;previousPhase=Math.max(1,n.getInt("AetherPhase"));cooldown=60;clearAction();meleeReady=0;nextHunt=n.contains("AetherNextHunt")?n.getLong("AetherNextHunt"):getWorld().getTime()+2400;moisture=n.contains("AetherMoisture")?Math.clamp(n.getInt("AetherMoisture"),0,300):300;}
    // ---------------------------------------------------------------- tactics
    @Override public boolean damage(DamageSource source,float amount){
        boolean took=super.damage(source,amount);
        if(took&&getWorld() instanceof ServerWorld w&&spec()!=null&&source.getAttacker() instanceof LivingEntity attacker&&attacker!=this&&attacker.isAlive()){
            // Shot from afar: the next beats close the distance (or find cover, for a frail caster).
            if(source.getSource()!=attacker&&squaredDistanceTo(attacker)>49)harassed=80;
            if(spec().role().equals("passive"))alarmHerd(w,attacker.getPos());
            else if(!tamed()&&w.getTime()>=rallyReady)callPack(w,attacker);
        }
        return took;
    }
    /** Pack mates of the same species within 16 blocks join the fight on the same target. */
    private void callPack(ServerWorld w,LivingEntity target){
        if(target instanceof PlayerEntity p&&(p.isCreative()||p.isSpectator()))return;
        rallyReady=w.getTime()+60;
        for(var e:w.getEntitiesByClass(AetherCreatureEntity.class,getBoundingBox().expand(16),e->e!=this&&e.isAlive()&&e.getType()==getType()&&e.getTarget()==null&&!e.tamed()&&!e.isAiDisabled()&&e.getControllingPassenger()==null)){
            e.grudge=target;e.grudgeUntil=w.getTime()+400;e.rallyReady=w.getTime()+60;e.setTarget(target);
        }
    }
    /** The herd bolts together: every mate within 12 blocks flees from the same place. */
    private void alarmHerd(ServerWorld w,Vec3d from){
        fearFrom=from;fearTicks=Math.max(fearTicks,60);
        for(var e:w.getEntitiesByClass(AetherCreatureEntity.class,getBoundingBox().expand(12),e->e!=this&&e.isAlive()&&e.getType()==getType()&&!e.tamed()&&e.fearTicks<=0)){e.fearFrom=from;e.fearTicks=60;}
    }
    /** The daily round outside a fight: keep with the herd, drink at dawn and dusk, gather before resting. */
    private void herdAndRoutine(ServerWorld w){
        var s=spec();var p=ecology();
        var routine=Tactics.routine(w.getTimeOfDay(),p.activity(),w.getDimension().hasFixedTime());
        if(HERDS.contains(p.ecology())||p.groupMax()>=3){
            var mates=w.getEntitiesByClass(AetherCreatureEntity.class,getBoundingBox().expand(12),e->e!=this&&e.getType()==getType()&&e.isAlive()&&!e.tamed());
            herdSize=mates.size();
            if(herdSize==0)herdX=Double.NaN;
            else{double x=0,y=0,z=0;for(var e:mates){x+=e.getX();y+=e.getY();z+=e.getZ();}herdX=x/herdSize;herdY=y/herdSize;herdZ=z/herdSize;}
            double spread=routine==Tactics.Routine.GATHER?2.5:5.5;
            double hx=herdX-getX(),hz=herdZ-getZ();
            if(herdSize>0&&getNavigation().isIdle()&&hx*hx+hz*hz>spread*spread){
                double jx=herdX+random.nextGaussian()*1.5,jz=herdZ+random.nextGaussian()*1.5;
                // The herd's own height, not this animal's: a mate up on the ridge is not asked to walk on air, and one
                // down in the valley is reached by a real path instead of the shortest way off the cliff.
                if(s.flying()||s.aquatic()){double jy=s.flying()?Math.max(getY(),herdY):herdY;if(MobSense.open(w,new Vec3d(jx,jy,jz),s.aquatic()))getNavigation().startMovingTo(jx,jy,jz,.8);}
                else if(p.medium().equals("lava"))lavaMove(jx,herdY,jz,.8);
                else if(Math.abs(herdY-getY())<=12)MobSense.walkTo(this,jx,herdY,jz,.8);
                return;
            }
        }
        if(routine==Tactics.Routine.DRINK&&!s.aquatic()&&!s.flying()&&p.medium().equals("land")&&!s.hostile()&&drankDay!=w.getTimeOfDay()/24000&&getNavigation().isIdle())drink(w);
    }
    /** Walks to water seen within ten blocks and drinks at its edge (the graze clip); at most once per dawn or dusk. */
    private void drink(ServerWorld w){
        if(waterSpot==null||!w.getFluidState(waterSpot).isIn(net.minecraft.registry.tag.FluidTags.WATER)){
            waterSpot=null;
            for(int i=0;i<10&&waterSpot==null;i++){var q=getBlockPos().add(random.nextInt(21)-10,random.nextInt(5)-3,random.nextInt(21)-10);
                if(w.isChunkLoaded(q)&&w.getFluidState(q).isIn(net.minecraft.registry.tag.FluidTags.WATER)&&w.getBlockState(q.up()).isAir()&&MobSense.bank(w,q)!=null)waterSpot=q.toImmutable();}
            if(waterSpot==null)return;
        }
        if(squaredDistanceTo(Vec3d.ofCenter(waterSpot))<2.6*2.6+getWidth()){getNavigation().stop();getLookControl().lookAt(waterSpot.getX()+.5,waterSpot.getY()+.7,waterSpot.getZ()+.5);action(3,50);drankDay=w.getTimeOfDay()/24000;waterSpot=null;}
        else{
            // It drinks from the bank: the walk ends on dry ground beside the water, not on the water's surface.
            var bank=MobSense.bank(w,waterSpot);
            if(bank==null||!getNavigation().startMovingTo(bank.getX()+.5,bank.getY(),bank.getZ()+.5,.9))waterSpot=null;
        }
    }
    /** What scares grazing prey: a sprinting player (anyone, for the small and skittish), or a hunter on the prowl. */
    private Entity threat(){
        var w=getWorld();boolean skittish=getWidth()<.8F;
        for(var p:w.getPlayers()){
            if(p.isSpectator()||p.isCreative())continue;
            double r=Tactics.wariness(p.isSprinting(),p.isSneaking(),isFood(p.getMainHandStack())||isFood(p.getOffHandStack()),skittish);
            if(r>0&&p.squaredDistanceTo(this)<r*r)return p;
        }
        var hunters=w.getEntitiesByClass(AetherCreatureEntity.class,getBoundingBox().expand(10),e->e!=this&&e.isAlive()&&!e.tamed()&&e.spec()!=null&&(e.getTarget()==this||e.spec().hostile()&&!e.resting()&&HUNTERS.contains(e.ecology().ecology())));
        return hunters.isEmpty()?null:hunters.getFirst();
    }
    /** Moves toward a point the way this body moves: walkers only onto safe ground, flyers through open air, swimmers in water. */
    private boolean moveTo(double x,double y,double z,double speed){
        var s=spec();
        if(ecology().medium().equals("lava"))return lavaMove(x,y,z,speed);
        if(s.flying()){
            // Past foliage, cliff faces and low ceilings: a steered waypoint first, the path only when the way is open.
            Vec3d goal=new Vec3d(x,y,z),way=MobSense.flightSteer(this,goal,getId()%2==0?1:-1);
            if(way!=null){if(!MobSense.flightRoom(this,way))return false;getNavigation().stop();hold(way.x,way.y,way.z,speed,6);return true;}
            holdTicks=0;
            return MobSense.open(getWorld(),goal,false)&&getNavigation().startMovingTo(x,y,z,speed);
        }
        if(s.aquatic())return MobSense.open(getWorld(),new Vec3d(x,y,z),true)&&getNavigation().startMovingTo(x,y,z,speed);
        return MobSense.walkTo(this,x,z,speed);
    }
    /**
     * Things that live in lava have no pathfinder for it: instead of swimming blind in a straight line into the netherrack,
     * five probes of the lava ahead choose the heading (round a wall, under or over a ledge) and the move stays in the fluid.
     */
    private static final int LAVA_HOLD=14;
    private boolean lavaMove(double x,double y,double z,double speed){
        Vec3d d=new Vec3d(x-getX(),y-getY(),z-getZ());if(d.lengthSquared()<1)return false;
        var lava=net.minecraft.registry.tag.FluidTags.LAVA;
        float heading=(float)(MathHelper.atan2(d.z,d.x)*57.29577951308232)-90F;double look=Math.max(2,getWidth()*1.5);
        double[] steer=isInLava()?MobSense.swimSteer(this,heading,look,getId()%2==0?1:-1,lava):null;
        Vec3d goal=new Vec3d(x,y,z);
        if(steer!=null){
            goal=getPos().add(Vec3d.fromPolar(0,heading+(float)steer[0]).multiply(look+1)).add(0,steer[1],0);
            if(!MobSense.fluidRoom(this,goal,lava))return false; // walled in on every side: stay put this beat
        }
        // Held past the next look ahead: a wander asks again every ten ticks (goals think every other tick), and a push
        // that ran out after eight ended the swim before it began, so lava dwellers drifted a quarter block at a time.
        hold(goal.x,goal.y,goal.z,speed,LAVA_HOLD);return true;
    }
    /**
     * Fights like its kind instead of walking straight in: casters hold their range and back off, pouncers circle at
     * leaping distance, brawlers dance around their prey between bites, a pack closes from several sides with its
     * brawlers in front and its casters behind them, and wings circle, stoop and climb away. Prey that breaks the line of
     * sight is hunted at the last place it was seen and then lost. Hurt and alone it breaks off to cover or its herd, a
     * shot from afar makes it charge, it sidesteps shots and drawn bows, walks out of burning pools, breaks or vaults a
     * conjured wall, and when it goes nowhere for a second it reads what is in the way and goes round, and gives up prey
     * it truly cannot reach. Decides every five ticks.
     */
    private final class CombatGoal extends Goal {
        private int think,beats,allies,slot,front,back,strafeSide=1,strafeFlip,retreatTicks,lurked,failures,unreachable,hazard,flightTicks,smash,vaulted;
        private double frontBearing,bestDist;private boolean forcedRetreat;
        private Tactics.Stance stance=Tactics.Stance.PRESS;private Vec3d cover;private BlockPos wall;
        private Tactics.Flight flight=Tactics.Flight.CIRCLE;private final Tactics.Memory memory=new Tactics.Memory();
        String qa(){return "stance="+stance+" flight="+flight+"/"+flightTicks+" memory="+memory.state()+" failures="+failures+" unreachable="+unreachable;}
        CombatGoal(){setControls(EnumSet.of(Control.MOVE,Control.LOOK));}
        @Override public boolean canStart(){var t=getTarget();return t!=null&&t.isAlive()&&getControllingPassenger()==null&&!(t instanceof PlayerEntity p&&(p.isCreative()||p.isSpectator()));}
        @Override public boolean shouldContinue(){return canStart();}
        @Override public boolean shouldRunEveryTick(){return true;}
        @Override public void start(){
            think=0;beats=0;lurked=0;failures=0;unreachable=0;hazard=0;smash=0;vaulted=0;wall=null;bestDist=Double.MAX_VALUE;chase.reset();stuck.reset();memory.reset();
            flight=Tactics.Flight.CIRCLE;flightTicks=0;stance=Tactics.Stance.PRESS;meleeStruck=false;
            // Prey it had given up on struck first: it does not charge the same wall again, it gets out of the line of fire.
            forcedRetreat=getTarget()!=null&&getTarget()==ignored&&getWorld().getTime()<ignoreUntil;
            if(forcedRetreat){stance=Tactics.Stance.RETREAT;retreatTicks=0;var s=spec();cover=s.flying()||s.aquatic()?null:MobSense.cover(AetherCreatureEntity.this,getTarget(),8);}
        }
        @Override public void stop(){holdTicks=0;stoop=0;getNavigation().stop();chase.reset();if(stance==Tactics.Stance.RETREAT)retreatCooldown=300;stance=Tactics.Stance.PRESS;smash=0;wall=null;}
        /** Drops prey it cannot see or cannot reach, and does not pick the same one up again for a while unless it strikes first. */
        private void giveUp(LivingEntity t,int ignoreTicks){
            if(ignoreTicks>0){ignored=t;ignoreUntil=getWorld().getTime()+ignoreTicks;}
            com.aetheria.util.QaCounters.bump(ignoreTicks>0?"disengage":"memory_lost");
            if(grudge==t)grudge=null;
            setTarget(null);getNavigation().stop();
        }
        @Override public void tick(){
            var t=getTarget();if(t==null||!(getWorld() instanceof ServerWorld w))return;
            if(smash>0){smashTick(w);return;}
            // Steam in the eyes (a Vaporização cloud): blinded, it only knows what is within arm's reach.
            boolean sees=getVisibilityCache().canSee(t)&&!(hasStatusEffect(StatusEffects.BLINDNESS)&&squaredDistanceTo(t)>9);
            if(sees)getLookControl().lookAt(t,30,30);
            if(meleeTarget!=null||windup>0)return; // committed to a blow or a cast
            if(sees&&(isInAttackRange(t)||meleeGap(t)<=.35&&Math.abs(t.getY()-getY())<getHeight()+.6)&&tryAttack(t))return;
            if(--think>0)return;
            think=5;beats++;
            var s=spec();var role=role();
            double d=Math.sqrt(squaredDistanceTo(t));
            boolean hit=meleeStruck;meleeStruck=false;
            if(hit||d<bestDist-1.5){bestDist=d;failures=0;unreachable=0;}
            // ---- what it knows: prey out of sight is hunted where it was last seen, never where it really is
            if(memory.update(sees,t.getX(),t.getY(),t.getZ(),5)==Tactics.Memory.State.LOST){giveUp(t,0);return;}
            // ---- where it stands: out of a burning pool, a cloud of acid, a warned circle
            if(leaveHazard(w,t,s,role))return;
            if(!sees){
                // A wall conjured across its line of sight hides the prey, not the way to it: wings go over it and the
                // heavy bring it down on the way to where the prey was last seen.
                if(memory.known()&&memory.state()==Tactics.Memory.State.TRACKING){double[] g=memory.goal(slot);if(conjured(w,new Vec3d(g[0],g[1],g[2]),s,role))return;}
                search(s);stuckCheck(t,s,d);return;
            }
            if(beats%4==1)pack(w,t);
            float hp=getHealth()/getMaxHealth(),thp=t.getHealth()/Math.max(1,t.getMaxHealth());
            if(dodgeReady<=0&&!s.aquatic()&&random.nextFloat()<(s.elite()||role==Tactics.Role.POUNCER?.35F:role==Tactics.Role.CASTER?.3F:.15F)&&MobSense.dodge(AetherCreatureEntity.this,t)){dodgeReady=50;return;}
            // ---- a conjured wall across the way: over it, through it, or round it
            if(conjured(w,t.getPos(),s,role))return;
            // ---- prey that cannot be reached: hold the range, prowl below, or leave it
            if(failures>=3)unreachable+=5;
            var reach=Tactics.unreachable(role,failures,true,unreachable);
            if(reach==Tactics.Unreachable.DISENGAGE){giveUp(t,240);return;}
            Tactics.Stance next;
            if(stance==Tactics.Stance.RETREAT&&(Tactics.keepRetreating(retreatTicks,hp)||forcedRetreat&&retreatTicks<100))next=stance;
            else if(forcedRetreat){giveUp(t,240);return;}
            else{
                next=Tactics.packStance(role,Tactics.stance(role,d,hp,thp,allies,s.elite(),w.getTime()>=meleeReady),front,back);
                if(next==Tactics.Stance.RETREAT&&retreatCooldown>0)next=Tactics.Stance.PRESS;
                // Pelted from range: a caster that is hurt ducks behind something, everyone else charges the archer.
                if(harassed>0&&next!=Tactics.Stance.RETREAT)next=role==Tactics.Role.CASTER&&hp<.5F&&retreatCooldown<=0?Tactics.Stance.RETREAT:role==Tactics.Role.CASTER?next:Tactics.Stance.PRESS;
                if(next!=Tactics.Stance.RETREAT&&(reach==Tactics.Unreachable.HOLD_RANGE||reach==Tactics.Unreachable.CIRCLE&&next==Tactics.Stance.PRESS))next=Tactics.Stance.STRAFE;
            }
            if(next!=stance){
                if(next==Tactics.Stance.RETREAT){retreatTicks=0;cover=s.flying()||s.aquatic()?null:MobSense.cover(AetherCreatureEntity.this,t,6);if(!tamed())callPack(w,t);}
                if(stance==Tactics.Stance.RETREAT)retreatCooldown=300;
                stance=next;chase.reset();
            }
            // Wings that bite do not hover in their victim's face: circle, stoop, climb away.
            if(s.flying()&&stance!=Tactics.Stance.RETREAT&&(role==Tactics.Role.BRAWLER||role==Tactics.Role.POUNCER)){wing(w,t,hit);stuckCheck(t,s,d);return;}
            boolean hunter=HUNTERS.contains(ecology().ecology());
            switch(stance){
                case PRESS -> {
                    double speed=harassed>0?1.3:1.12;
                    if(hunter&&harassed<=0&&hurtTime==0){
                        boolean seen=t instanceof PlayerEntity p?p.getRotationVec(1).dotProduct(getPos().subtract(p.getEyePos()).normalize())>.5:d<6;
                        speed=Tactics.stalkSpeed(d,seen,ecology().ecology().equals("ambush"),lurked);
                        if(speed==0){lurked+=5;getNavigation().stop();return;}
                    }
                    if(allies>0&&d>5&&!s.flying()&&!s.aquatic()){
                        double[] p=Tactics.around(t.getX(),t.getZ(),getX(),getZ(),Math.min(d-1.5,5),Tactics.flankAngle(slot,allies+1));
                        if(MobSense.walkTo(AetherCreatureEntity.this,p[0],p[1],speed))break;
                    }
                    chase.chase(AetherCreatureEntity.this,t,speed);
                }
                case STRAFE -> {
                    // A caster behind a front line slides round until its lane is clear of its own pack's backs.
                    int open=front>0&&role==Tactics.Role.CASTER?Tactics.openAngle(Math.atan2(getZ()-t.getZ(),getX()-t.getX()),frontBearing):0;
                    if(open!=0){strafeSide=open;strafeFlip=10;}
                    else if(--strafeFlip<=0){strafeSide=-strafeSide;strafeFlip=12+random.nextInt(12);}
                    double r=role==Tactics.Role.BRAWLER?Math.max(2.8,getWidth()+1.6):Tactics.holdRange(role,front);
                    double[] p=Tactics.orbit(t.getX(),t.getZ(),getX(),getZ(),r,.55,strafeSide);
                    if(!moveTo(p[0],t.getY()+(s.flying()?(role==Tactics.Role.CASTER?3.5:1.5):0),p[1],.95)){strafeSide=-strafeSide;strafeFlip=12;if(reach==Tactics.Unreachable.KEEP)chase.chase(AetherCreatureEntity.this,t,1);}
                }
                case KITE -> {
                    double[] p=Tactics.orbit(t.getX(),t.getZ(),getX(),getZ(),Tactics.maxRange(role),.35,strafeSide);
                    if(!moveTo(p[0],t.getY()+(s.flying()?4:0),p[1],1.2))chase.chase(AetherCreatureEntity.this,t,1.12); // cornered: it fights
                }
                case RETREAT -> {
                    retreatTicks+=5;
                    if(cover!=null&&squaredDistanceTo(cover)>2.5){if(getNavigation().isIdle())getNavigation().startMovingTo(cover.x,cover.y,cover.z,1.3);}
                    else if(getNavigation().isIdle()){
                        Vec3d away=getPos().subtract(t.getPos()).multiply(1,0,1);away=away.lengthSquared()<1e-4?new Vec3d(1,0,0):away.normalize();
                        Vec3d goal=!Double.isNaN(herdX)&&herdSize>0?new Vec3d(herdX,herdY,herdZ):getPos().add(away.multiply(12));
                        if(s.flying()||s.aquatic())moveTo(goal.x,getY()+(s.flying()?4:0),goal.z,1.3);
                        else{Vec3d to=NoPenaltyTargetingHelper.away(AetherCreatureEntity.this,t.getPos(),goal);if(to!=null)getNavigation().startMovingTo(to.x,to.y,to.z,1.3);}
                    }
                }
            }
            stuckCheck(t,s,d);
        }
        /** Counts the pack on the same prey: this mob's flank slot, who stands in front (the biters) and who shoots from behind. */
        private void pack(ServerWorld w,LivingEntity t){
            int n=0,k=0,f=0,b=0;double fx=0,fz=0;
            for(var e:w.getEntitiesByClass(AetherCreatureEntity.class,getBoundingBox().expand(16),e->e!=AetherCreatureEntity.this&&e.isAlive()&&e.getTarget()==t)){
                n++;if(e.getId()<getId())k++;
                if(e.role()==Tactics.Role.CASTER)b++;
                else if(e.squaredDistanceTo(t)<49){f++;fx+=e.getX()-t.getX();fz+=e.getZ()-t.getZ();}
            }
            allies=n;slot=k;front=f;back=b;frontBearing=f>0?Math.atan2(fz,fx):0;
        }
        /** Out of sight: to the last sighting, then onward along the way the prey was heading; at the end of the trail it stops and looks about. */
        private void search(CreatureCatalog.Spec s){
            double[] g=memory.goal(slot);double dx=g[0]-getX(),dz=g[2]-getZ();
            boolean tracking=memory.state()==Tactics.Memory.State.TRACKING;com.aetheria.util.QaCounters.bump("memory_search");
            if(dx*dx+dz*dz<6.25){
                if(tracking){memory.arrived();return;}
                getNavigation().stop();double a=beats*.9;getLookControl().lookAt(getX()+Math.cos(a)*6,getEyeY(),getZ()+Math.sin(a)*6,20,20);return;
            }
            boolean moving=s.flying()||s.aquatic()||ecology().medium().equals("lava")?moveTo(g[0],g[1]+(s.flying()?1.5:0),g[2],1.1)
                :MobSense.walkTo(AetherCreatureEntity.this,g[0],g[1],g[2],1.15)||getNavigation().startMovingTo(g[0],g[1],g[2],1.15);
            if(!moving&&tracking)memory.arrived();
            getLookControl().lookAt(g[0],g[1]+1,g[2],30,30);
        }
        /** Burning pools, acid, thorn beds and (for the clever) warned circles are walked out of when a free way out exists. */
        private boolean leaveHazard(ServerWorld w,LivingEntity t,CreatureCatalog.Spec s,Tactics.Role role){
            if(!com.aetheria.util.HazardZones.any()){hazard=0;return false;}
            var zone=com.aetheria.util.HazardZones.at(w,getX(),getY(),getZ(),getWidth()/2);
            if(zone==null){hazard=0;return false;}
            hazard+=5;
            if(zone.telegraph()&&!Tactics.readsTelegraph(s.elite(),role,getId(),zone.id()))return false;
            if(!Tactics.leavesHazard(false,false,getMaxHealth()>=com.aetheria.util.AbilityMath.BOSS_HEALTH_THRESHOLD,hazard))return false;
            if(s.flying()||s.aquatic()||ecology().medium().equals("lava")){
                double[] out=Tactics.exitPoint(getX(),getZ(),zone.x(),zone.z(),zone.radius(),getWidth()/2+1.5,t.getX(),t.getZ());
                return moveTo(out[0],s.flying()?zone.y()+4.5:getY(),out[1],1.3);
            }
            boolean left=MobSense.leave(AetherCreatureEntity.this,zone,t,1.35);if(left)com.aetheria.util.QaCounters.bump("hazard_leave");
            return left;
        }
        /** A conjured wall between it and its prey: wings and leapers go over, the heavy break it down in plain sight, the rest go round. */
        private boolean conjured(ServerWorld w,Vec3d goal,CreatureCatalog.Spec s,Tactics.Role role){
            if(com.aetheria.worldcontent.ElementalTerrainService.active()==0){wall=null;return false;}
            if(vaulted>0){vaulted-=5;return false;}
            if(wall==null||!com.aetheria.worldcontent.ElementalTerrainService.isTemp(w,wall))wall=MobSense.conjuredBetween(AetherCreatureEntity.this,goal,3.2);
            if(wall==null)return false;
            int height=MobSense.conjuredHeight(w,wall);
            switch(Tactics.wallMove(s.flying(),Tactics.heavy(getWidth(),getHeight(),getMaxHealth(),s.elite()),role==Tactics.Role.POUNCER,height,MobSense.headroom(AetherCreatureEntity.this,height+1.2))){
                case SMASH -> {
                    smash=Tactics.SMASH_WINDUP;getNavigation().stop();action(2,Tactics.SMASH_WINDUP+12);
                    com.aetheria.expansion.BossEffects.sigil(w,Vec3d.ofBottomCenter(wall),1.8,palette(s.ability()),Tactics.SMASH_WINDUP);
                    com.aetheria.registry.ModSounds.play(w,getPos(),"creature_charge",SoundCategory.HOSTILE,1,.7F);return true;
                }
                case VAULT -> {
                    if(s.flying()){Vec3d over=Vec3d.ofBottomCenter(wall).add(0,height+1.5,0);getNavigation().stop();hold(over.x,over.y,over.z,1.2,16);vaulted=20;return true;}
                    Vec3d to=Vec3d.ofCenter(wall).subtract(getPos()).multiply(1,0,1);double l=to.length();
                    if(!isOnGround()||l>3.2)return false; // runs up to it first
                    to=l<1e-4?Vec3d.fromPolar(0,getYaw()):to.multiply(1/l);
                    getNavigation().stop();setVelocity(to.x*.5,Tactics.vaultSpeed(height),to.z*.5);velocityModified=true;vaulted=30;wall=null;com.aetheria.util.QaCounters.bump("wall_vault");return true;
                }
                default -> {return false;} // the pathfinder walks round a real block; a closed ring is the stuck check's business
            }
        }
        /** The heavy blow that brings a conjured wall down, after rearing back in plain sight for {@link Tactics#SMASH_WINDUP} ticks. */
        private void smashTick(ServerWorld w){
            getNavigation().stop();
            if(wall==null||!com.aetheria.worldcontent.ElementalTerrainService.isTemp(w,wall)){smash=0;wall=null;return;}
            getLookControl().lookAt(wall.getX()+.5,wall.getY()+.5,wall.getZ()+.5,30,30);
            if(--smash>0)return;
            var s=spec();float blow=s.elite()||getMaxHealth()>=com.aetheria.util.AbilityMath.BOSS_HEALTH_THRESHOLD?40:14;int broken=0;
            for(BlockPos p:BlockPos.iterate(wall.add(-1,-2,-1),wall.add(1,3,1)))if(com.aetheria.worldcontent.ElementalTerrainService.damage(w,p,blow))broken++;
            Vec3d at=Vec3d.ofCenter(wall);
            com.aetheria.expansion.BossEffects.nova(w,at.add(0,-.4,0),2.2,palette(s.ability()));
            com.aetheria.registry.ModSounds.play(w,at,"stun_crash",SoundCategory.HOSTILE,1.2F,.7F);com.aetheria.registry.ModSounds.play(w,at,"earth_quake",SoundCategory.HOSTILE,1,.9F);
            // Whoever sheltered right behind it is showered with the rubble.
            if(broken>0)for(var e:w.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(2.4),e->strikes(e))){
                e.damage(getDamageSources().mobAttack(AetherCreatureEntity.this),e instanceof PlayerEntity?com.aetheria.util.CombatRules.cappedDamage(4,e.getMaxHealth()):4);
                Vec3d push=e.getPos().subtract(getPos()).multiply(1,0,1);if(push.lengthSquared()>1e-4){push=push.normalize().multiply(.7);e.addVelocity(push.x,.35,push.z);e.velocityModified=true;}
            }
            if(broken>0)com.aetheria.util.QaCounters.bump("wall_smash");
            wall=null;meleeReady=Math.max(meleeReady,w.getTime()+12);
        }
        /** Wings: circle above, stoop when the bite is ready, climb away after it, steering past foliage and rock all the while. */
        private void wing(ServerWorld w,LivingEntity t,boolean struck){
            double above=getY()-t.getY(),h=Math.hypot(t.getX()-getX(),t.getZ()-getZ());
            var next=Tactics.flight(flight,flightTicks,h,above,w.getTime()>=meleeReady,struck);
            if(next!=flight){flight=next;flightTicks=0;chase.reset();}else flightTicks+=5;
            stoop=flight==Tactics.Flight.DIVE?2:1;
            Vec3d goal;double speed=1.1;
            switch(flight){
                case DIVE -> {goal=t.getPos().add(0,t.getHeight()*.6,0);speed=1.45;}
                case RECOVER -> {
                    Vec3d away=getPos().subtract(t.getPos()).multiply(1,0,1);away=away.lengthSquared()<1e-4?Vec3d.fromPolar(0,getYaw()):away.normalize();
                    goal=new Vec3d(getX()+away.x*6,t.getY()+5.5,getZ()+away.z*6);speed=1.25;
                }
                default -> {
                    if(--strafeFlip<=0){strafeSide=-strafeSide;strafeFlip=20+random.nextInt(20);}
                    double[] p=Tactics.orbit(t.getX(),t.getZ(),getX(),getZ(),5.5,.6,strafeSide);goal=new Vec3d(p[0],t.getY()+4.5,p[1]);
                }
            }
            if(flight==Tactics.Flight.DIVE&&MobSense.flightSteer(AetherCreatureEntity.this,goal,strafeSide)==null)chase.chase(AetherCreatureEntity.this,t,speed);
            else if(!moveTo(goal.x,goal.y,goal.z,speed)){strafeSide=-strafeSide;if(flight!=Tactics.Flight.DIVE)flightTicks+=10;}
        }
        /** Going nowhere for a second: read what is in the way, then hop it, leap the gap or walk round; count the failures. */
        private void stuckCheck(LivingEntity t,CreatureCatalog.Spec s,double d){
            boolean trying=!getNavigation().isIdle()||stance==Tactics.Stance.PRESS&&d>3;
            if(!stuck.sample(getX(),getZ(),trying,Tactics.STUCK_SAMPLES))return;
            stuck.reset();chase.reset();
            if(s.flying()||s.aquatic()||ecology().medium().equals("lava")){getNavigation().stop();strafeSide=-strafeSide;failures++;return;}
            var way=MobSense.unstick(AetherCreatureEntity.this,t,strafeSide);com.aetheria.util.QaCounters.bump("unstick_"+way.name().toLowerCase(java.util.Locale.ROOT));
            switch(way){
                case LEAPT -> {}
                case CONJURED -> {wall=MobSense.conjuredBetween(AetherCreatureEntity.this,t.getPos(),4);failures++;}
                case BOXED -> {failures+=2;strafeSide=-strafeSide;}
                default -> {failures++;strafeSide=-strafeSide;}
            }
        }
    }
    /** Grazing prey watches for sprinting players and prowling hunters and bolts, the herd with it. */
    private final class WaryGoal extends Goal {
        private int ticks,scan;private Vec3d from;
        WaryGoal(){setControls(EnumSet.of(Control.MOVE));}
        @Override public boolean canStart(){
            if(tamed()||hasPassengers()||isLeashed()||!(getWorld() instanceof ServerWorld w))return false;
            if(fearTicks>0&&fearFrom!=null){from=fearFrom;return true;}
            // Goal selection runs every other tick (or every fourth while dormant): a countdown, not an age modulo.
            if(--scan>0)return false;
            scan=10;
            var threat=threat();if(threat==null)return false;
            from=threat.getPos();
            // In a pond, a river or a tank there may be nowhere to bolt to: then it goes on as it was instead of
            // standing frozen with the controls in its fins for as long as the hunter idles nearby.
            if((spec().flying()||spec().aquatic())&&!run())return false;
            alarmHerd(w,from);return true;
        }
        @Override public void start(){ticks=0;run();}
        private boolean run(){
            var s=spec();
            double[] dir=Tactics.fleeDirection(getX(),getZ(),from.x,from.z,herdX,herdZ,!Double.isNaN(herdX)&&herdSize>0);
            Vec3d goal=getPos().add(dir[0]*12,0,dir[1]*12);
            if(s.flying()||s.aquatic()){
                for(double[] way:Tactics.escapes(dir[0],dir[1]))if(moveTo(getX()+way[0],getY()+(s.flying()?4:0),getZ()+way[1],1.35))return true;
                return false;
            }
            // Only onto safe ground: a frightened herd does not run off a cliff, into lava or out into deep water.
            Vec3d to=NoPenaltyTargetingHelper.away(AetherCreatureEntity.this,from,goal);
            return to!=null&&getNavigation().startMovingTo(to.x,to.y,to.z,1.35);
        }
        @Override public void tick(){if(++ticks%20==0&&getNavigation().isIdle()&&fearTicks>0)run();}
        @Override public boolean shouldContinue(){return ticks<100&&(fearTicks>0||!getNavigation().isIdle());}
        @Override public void stop(){fearFrom=null;getNavigation().stop();}
    }
    /** Vanilla's no-penalty targeting, kept to safe footing: toward a goal point if one fits, else simply away from the threat. */
    private static final class NoPenaltyTargetingHelper {
        static Vec3d away(PathAwareEntity m,Vec3d threat,Vec3d goal){
            boolean dry=!m.isTouchingWater();
            for(int i=0;i<4;i++){
                Vec3d to=i<2?net.minecraft.entity.ai.NoPenaltyTargeting.findTo(m,16,7,goal,Math.PI/2.5):net.minecraft.entity.ai.NoPenaltyTargeting.findFrom(m,16,7,threat);
                if(to!=null&&MobSense.footing(m.getWorld(),to.x,to.y,to.z,2,dry)!=null)return to;
            }
            return null;
        }
    }
    private final class RoamGoal extends Goal {
        private Vec3d destination;private boolean landing;
        private int stuck,steer,beat;private double best;
        RoamGoal(){setControls(EnumSet.of(Control.MOVE));}
        private int reach(){return (int)(8+Math.max(0,spec().width()-1)*6)*(spec().aquatic()||spec().flying()?2:1);}
        private boolean lava(){return ecology().medium().equals("lava");}
        @Override public boolean canStart(){
            // Flyers never hang still in the air: once a flight ends the next one starts almost at once (unless perched).
            // Swimmers drift on after a short pause too: a fish or a shark hanging motionless for seconds between two swims reads as stuck.
            if(spec()==null||getTarget()!=null||casting()||resting()||hasPassengers()||perch>0||random.nextInt(spec().flying()&&!isOnGround()?4:spec().aquatic()?Tactics.SWIM_PAUSE:35)!=0)return false;
            var s=spec();var w=getWorld();
            landing=s.flying()&&random.nextInt(4)==0;
            // Under a canopy or a cave roof a flyer keeps to its own layer instead of aiming through the leaves at the sky.
            boolean covered=s.flying()&&!w.isSkyVisible(getBlockPos().up());
            for(int attempt=0;attempt<8;attempt++){
                // A herd wanders around its own middle, so the group drifts together instead of scattering.
                boolean herd=herdSize>0&&!Double.isNaN(herdX);
                BlockPos origin=herd?BlockPos.ofFloored(herdX,s.aquatic()||s.habitat().equals("cave")||lava()?herdY:getY(),herdZ):getBlockPos();
                int r=reach();BlockPos p=origin.add(random.nextInt(2*r+1)-r,0,random.nextInt(2*r+1)-r);
                if(s.aquatic()||lava()){
                    // A pond, a river, a lava pocket: when the far point is rock or shore, a nearer one the same way will do,
                    // so a swimmer in small water keeps swimming instead of waiting for a lucky throw of the dice.
                    int dx=p.getX()-origin.getX(),dz=p.getZ()-origin.getZ(),dy=random.nextInt(7)-3;BlockPos found=null;
                    for(double k:Tactics.SWIM_SHORTER){
                        BlockPos q=origin.add((int)Math.round(dx*k),(int)Math.round(dy*Math.min(1,k*2)),(int)Math.round(dz*k));
                        if(q.getSquaredDistance(getBlockPos())<Math.pow(Math.max(2,s.width()*1.5),2))break;
                        if(w.isChunkLoaded(q)&&w.getFluidState(q).isIn(lava()?net.minecraft.registry.tag.FluidTags.LAVA:net.minecraft.registry.tag.FluidTags.WATER)){found=q;break;}
                    }
                    if(found==null)continue;
                    destination=Vec3d.ofCenter(found);return true;
                }
                if(p.getSquaredDistance(getBlockPos())<Math.pow(Math.max(3,s.width()*2),2))continue;
                if(!w.isChunkLoaded(p))continue;
                if(s.aquatic()||lava())p=p.add(0,random.nextInt(7)-3,0);
                else if(s.habitat().equals("cave")||covered&&!landing)p=p.add(0,random.nextInt(5)-2,0);
                // Wings clear the treetops (leaves count); a landing bird may settle on the canopy itself.
                else p=w.getTopPosition(s.flying()?Heightmap.Type.MOTION_BLOCKING:Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,p).up(s.flying()&&!landing?4+random.nextInt(9):0);
                if(landing&&w.getBlockState(p.down()).getCollisionShape(w,p.down()).isEmpty())continue;
                if(!s.flying()&&!s.aquatic()&&!lava()&&!w.getBlockState(p.down()).isSolidBlock(w,p.down()))continue;
                if(lava()?!w.getFluidState(p).isIn(net.minecraft.registry.tag.FluidTags.LAVA):s.aquatic()?!w.getFluidState(p).isIn(net.minecraft.registry.tag.FluidTags.WATER):!w.isAir(p))continue;
                if(s.flying()&&!MobSense.flightRoom(AetherCreatureEntity.this,Vec3d.ofCenter(p)))continue;
                destination=Vec3d.ofCenter(p);return true;
            }return false;
        }
        @Override public void start(){stuck=0;steer=0;beat=0;best=Double.MAX_VALUE;go();}
        private void go(){
            if(lava())lavaMove(destination.x,destination.y,destination.z,1);
            else if(spec().flying()){
                Vec3d way=MobSense.flightSteer(AetherCreatureEntity.this,destination,getId()%2==0?1:-1);
                if(way!=null&&MobSense.flightRoom(AetherCreatureEntity.this,way)){steer=8;getNavigation().stop();hold(way.x,way.y,way.z,1,8);}
                else if(steer<=0||getNavigation().isIdle()){steer=0;holdTicks=0;getNavigation().startMovingTo(destination.x,destination.y,destination.z,1);}
            }else{
                boolean way=getNavigation().startMovingTo(destination.x,destination.y,destination.z,1);
                if(spec().aquatic())com.aetheria.util.QaCounters.bump(way?"swim_way":"swim_no_way");
            }
        }
        @Override public void tick(){
            double d=squaredDistanceTo(destination);
            if(d<best-1){best=d;stuck=0;}else stuck++;
            if(steer>0)steer--;
            // A few times a second the way ahead is probed again: round the foliage, round the basalt.
            if((spec().flying()||lava())&&++beat%5==0)go();
            // Flyers carry momentum: call it arrived a little early instead of orbiting the exact point.
            double arrive=spec().flying()?Math.max(3,spec().width()*1.5):Math.max(1.5,spec().width());
            if(d<arrive*arrive){stuck=999;if(spec().flying())setVelocity(getVelocity().multiply(.4));if(landing)perch=100+random.nextInt(200);}
        }
        @Override public void stop(){stuck=0;steer=0;holdTicks=0;best=Double.MAX_VALUE;getNavigation().stop();}
        @Override public boolean shouldContinue(){
            // A wing that has made no headway for two seconds picks somewhere else rather than orbiting one block; a swimmer
            // gets three (it used to press on for eight, the walkers' allowance, nose against a ledge).
            if(stuck>(spec().flying()?40:spec().aquatic()?Tactics.SWIM_STUCK:80))return false;
            return (lava()?holdTicks>0:steer>0||holdTicks>0||!getNavigation().isIdle())&&getTarget()==null&&!resting();
        }
    }
}
