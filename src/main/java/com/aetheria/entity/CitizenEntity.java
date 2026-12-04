package com.aetheria.entity;

import com.aetheria.city.CitizenSchedule;
import com.aetheria.city.CitizenSchedule.Activity;
import com.aetheria.city.CitizenSchedule.Duty;
import com.aetheria.city.CitizenTalk;
import com.aetheria.city.CityStreetLife;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.ai.pathing.PathNodeType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * City folk (city/CityStreetLife keeps each city peopled and tells them where to go). Guards keep a watch - a gate, the
 * inner or outer rounds, the plaza, or rest at the inn - and change it at dawn and dusk; they fight together (archers
 * hold back, swordsmen come round the flanks, the wounded fall back to heal), defend the people and the player, and
 * turn on a player who keeps striking the townsfolk until a fine is paid or time forgives. Townsfolk and merchants live
 * by the day (city/CitizenSchedule): work, lunch, the plaza, the temple, home behind a shut door at night; they flee
 * monsters toward the guards, greet the player, chat with each other and cry their wares. Players cannot hurt them.
 * The thinking runs in mobTick, so util/AiActivation lets it doze when nobody is looking; every check is staggered.
 */
public final class CitizenEntity extends PathAwareEntity {
    public static final String[] KINDS={"guard","merchant","townsfolk_a","townsfolk_b","townsfolk_c","townsfolk_d"};
    private static final TrackedData<Integer> KIND=DataTracker.registerData(CitizenEntity.class,TrackedDataHandlerRegistry.INTEGER);
    /** Index into CitizenLooks: skin, accessories, voice and what they carry; -1 until chosen. */
    private static final TrackedData<Integer> VARIANT=DataTracker.registerData(CitizenEntity.class,TrackedDataHandlerRegistry.INTEGER);
    private String city="";private BlockPos home,door;
    /** The shop this keeper minds (city/Shops), or null: keepers stay behind their counter and trade at a word. */
    private String shop;private int leg,wait,talkTicks,slot=-1;
    // The moment, not saved: where they are headed, how the walk goes, who they talk to, whom they flee or fight.
    private BlockPos dest;private double lastX,lastZ;private int stuck,tries,chatTicks,chatWith=-1,fleeTicks,retreatTicks;
    private String reply;private boolean replyLoud;private java.util.UUID greeted;
    private long greetedAt=-99999,shoutAt,cryAt,homeSearchAt;private CitizenSchedule.Persona persona;
    /** A sentinel's tower (city/CityDefense): where they stand at rest, which tower, its centre on the platform and its radius. */
    private BlockPos post,towerCentre;private int tower=-1,towerRad=2;private SentinelWatch watch;
    // Getting along: a moment's wait for someone coming the other way, the next small talk, where a leg was last given
    // up (twice from one spot means the body is wedged), a run to an alarmed gate, and a foe left to someone who can reach it.
    private int yieldTicks,chatUpIn=-1,wedged;private double wedgeX,wedgeZ;private boolean hurry;
    /** Unreachable foes temporarily skipped by this guard (foe UUID -> overworld expiry tick), supporting multiple simultaneous shuns. */
    private final java.util.Map<java.util.UUID,Long> shunned=new java.util.HashMap<>();

    public CitizenEntity(EntityType<? extends PathAwareEntity> type,World world){super(type,world);setPersistent();
        // Through doorways: home at night, and a monster that slipped into a house is still inside the walls.
        if(getNavigation() instanceof net.minecraft.entity.ai.pathing.MobNavigation nav){nav.setCanPathThroughDoors(true);nav.setCanEnterOpenDoors(true);}
        // Round the fountains and along the quays, not through them.
        setPathfindingPenalty(PathNodeType.WATER,16);setPathfindingPenalty(PathNodeType.WATER_BORDER,4);}
    public static DefaultAttributeContainer.Builder createAttributes(){
        return MobEntity.createMobAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH,40).add(EntityAttributes.GENERIC_MOVEMENT_SPEED,.5)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE,7).add(EntityAttributes.GENERIC_FOLLOW_RANGE,32);
    }
    @Override protected void initDataTracker(DataTracker.Builder b){super.initDataTracker(b);b.add(KIND,2);b.add(VARIANT,-1);}
    @Override protected void initGoals(){
        goalSelector.add(0,new SwimGoal(this));
        goalSelector.add(1,new CitizenGoals.GuardCombat(this));
        // Everyone opens doors now (they go home at night) and shuts them behind - behind the last one through, so the
        // door is not slammed on whoever follows (CitizenGoals.Doorway).
        goalSelector.add(2,new CitizenGoals.Doorway(this));
        goalSelector.add(5,new LookAtEntityGoal(this,PlayerEntity.class,8){@Override public boolean canStart(){return chatTicks<=0&&super.canStart();}});
        goalSelector.add(6,new LookAroundGoal(this){@Override public boolean canStart(){return chatTicks<=0&&super.canStart();}});
        // Struck by a monster, a guard answers; the rest of the targeting is CityStreetLife.pickTarget (mobTick).
        targetSelector.add(1,new RevengeGoal(this){@Override public boolean canStart(){return guard()&&!(getAttacker() instanceof PlayerEntity)&&!(getAttacker() instanceof CitizenEntity)&&super.canStart();}});
    }

    public int kind(){return Math.floorMod(dataTracker.get(KIND),KINDS.length);}
    public String kindId(){return KINDS[kind()];}
    public boolean guard(){return kind()==0;}
    public boolean merchant(){return kind()==1;}
    public String city(){return city;}
    /** A guard's place in the watch roster (CitizenSchedule.guard); older guards take one from their UUID. */
    public int slot(){return slot>=0?slot:Math.floorMod(getUuid().hashCode(),8);}
    public void setSlot(int slot){this.slot=slot;var v=looks();
        equipStack(EquipmentSlot.MAINHAND,archer()?new ItemStack(Items.BOW):v.main()!=null?new ItemStack(net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of(v.main()))):ItemStack.EMPTY);}
    /** Three guards in eight carry a bow and fight from a distance; so does every sentinel on a tower. */
    public boolean archer(){int s=Math.floorMod(slot(),8);return guard()&&(post!=null||s==3||s==5||s==7);}
    /** An archer posted on a watch tower's platform (city/CityDefense): stays up there and shoots what comes near the walls. */
    public boolean sentinel(){return post!=null&&guard();}
    public BlockPos post(){return post;}
    public int towerIndex(){return tower;}
    public BlockPos towerCentre(){return towerCentre;}
    public int towerRadius(){return towerRad;}
    /** Posts this guard on a tower: no knockback (nobody is pushed off the walk), the tower title, a bow. */
    public void station(BlockPos post,int tower,BlockPos centre,int rad){
        this.post=post.toImmutable();this.tower=tower;this.towerCentre=centre.toImmutable();this.towerRad=rad;addCommandTag(com.aetheria.city.CityDefense.SENTINEL_TAG);
        var kb=getAttributeInstance(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE);if(kb!=null)kb.setBaseValue(1);
        equipStack(EquipmentSlot.MAINHAND,new ItemStack(Items.BOW));name();
    }
    /** The tower is gone: down to the ordinary watch. */
    public void relieve(){post=null;towerCentre=null;tower=-1;watch=null;removeCommandTag(com.aetheria.city.CityDefense.SENTINEL_TAG);name();}
    private void name(){
        var v=looks();var keeper=shop==null?null:com.aetheria.city.Shops.Kind.of(shop);
        var reg=shop==null?null:com.aetheria.city.RegionalShops.Kind.of(shop);
        if(sentinel()){setCustomName(Text.literal(CityStreetLife.name(getUuid(),kind(),female())+" · ").append(Text.translatable(female()?"citizen.aetheria.sentinel.female":"citizen.aetheria.sentinel.male",CityStreetLife.cityName(city))));return;}
        if(reg!=null){setCustomName(Text.literal(CityStreetLife.name(getUuid(),kind(),female())+" · ").append(Text.translatable(female()?reg.womanKey:reg.manKey,CityStreetLife.cityName(city))));return;}
        if(com.aetheria.city.CityServices.INNKEEPER_SHOP.equals(shop)){setCustomName(Text.literal(CityStreetLife.name(getUuid(),kind(),female())+" · ").append(Text.translatable(female()?"role.aetheria.innkeeper.f":"role.aetheria.innkeeper.m",CityStreetLife.cityName(city))));return;}
        if(com.aetheria.city.CityServices.BLACKSMITH_SHOP.equals(shop)){setCustomName(Text.literal(CityStreetLife.name(getUuid(),kind(),female())+" · ").append(Text.translatable(female()?"role.aetheria.blacksmith.f":"role.aetheria.blacksmith.m",CityStreetLife.cityName(city))));return;}
        setCustomName(Text.literal(CityStreetLife.name(getUuid(),kind(),female())+" · "+(keeper!=null?(female()?keeper.woman:keeper.man)+" de "+CityStreetLife.cityName(city):CityStreetLife.title(kind(),city,female(),CitizenLooks.trade(v)))));
    }
    public CitizenSchedule.Persona persona(){if(persona==null)persona=CitizenSchedule.Persona.of(getUuid().getLeastSignificantBits()^getUuid().getMostSignificantBits());return persona;}
    public String trade(){return CitizenLooks.trade(looks());}
    public boolean talking(){return talkTicks>0;}
    public boolean retreating(){return retreatTicks>0;}
    /**
     * Business that does not wait for someone to be looking (util/AiActivation never lets it doze): running from a
     * monster, falling back wounded, running to a gate whose bell rings, a shield raised or a bow drawn, a talk under way.
     */
    public boolean urgent(){return fleeTicks>0||retreatTicks>0||hurry||chatTicks>0||talkTicks>0||isUsingItem();}
    /** A foe this guard could not get at (CitizenGoals.GuardCombat): left to the others for a while, unless it strikes the guard. */
    void shun(LivingEntity foe,int ticks){
        long now=getWorld().getTime();
        if(shunned.size()>=16)shunned.entrySet().removeIf(e->now>=e.getValue());
        shunned.put(foe.getUuid(),now+ticks);
    }
    /**
     * The tracked variant; until it arrives (or if a save points past the table) a stand-in of the same role, chosen
     * from the UUID - never null, so the renderer always has a real skin for the player model.
     */
    public CitizenLooks.Variant looks(){var v=CitizenLooks.get(dataTracker.get(VARIANT));return v!=null?v:CitizenLooks.pick(role(),city,getUuid().getLeastSignificantBits()^getUuid().getMostSignificantBits());}
    /** True when the tracked look is missing or belongs to another role (a table regenerated under an old save). */
    private boolean undressed(){var v=CitizenLooks.get(dataTracker.get(VARIANT));if(v==null||!v.role().equals(role()))return true;
        // A guard of another city's colours, unless this city has none of its own (the capital borrows them).
        return v.city()!=null&&!v.city().equals(city)&&CitizenLooks.all().stream().anyMatch(o->o.role().equals(v.role())&&city.equals(o.city()));}
    public boolean female(){var v=looks();return v!=null&&v.female();}
    private String role(){return guard()?"guard":merchant()?"merchant":"townsfolk";}
    /** Chooses this citizen's look (once) and dresses them: no borrowed armour, the city's arms on a guard's shield. */
    private void dress(){
        var v=CitizenLooks.pick(role(),city,getUuid().getLeastSignificantBits()^getUuid().getMostSignificantBits());
        dataTracker.set(VARIANT,v.index());
        for(var slot:EquipmentSlot.values()){equipStack(slot,ItemStack.EMPTY);setEquipmentDropChance(slot,0);}
        if(v.main()!=null)equipStack(EquipmentSlot.MAINHAND,new ItemStack(net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of(v.main()))));
        if(archer())equipStack(EquipmentSlot.MAINHAND,new ItemStack(Items.BOW));
        if("shield".equals(v.off()))equipStack(EquipmentSlot.OFFHAND,shield());
        name();
    }
    private ItemStack shield(){
        var shield=new ItemStack(Items.SHIELD);
        var color=switch(city){case "vidral"->net.minecraft.util.DyeColor.PURPLE;case "forjaluto"->net.minecraft.util.DyeColor.ORANGE;case "mare_vela"->net.minecraft.util.DyeColor.CYAN;case "valcoroa"->net.minecraft.util.DyeColor.BLUE;default->net.minecraft.util.DyeColor.RED;};
        shield.set(net.minecraft.component.DataComponentTypes.BASE_COLOR,color);
        var reg=getWorld().getRegistryManager().get(net.minecraft.registry.RegistryKeys.BANNER_PATTERN);var layers=new net.minecraft.component.type.BannerPatternsComponent.Builder();
        reg.getEntry(net.minecraft.block.entity.BannerPatterns.BORDER).ifPresent(e->layers.add(e,net.minecraft.util.DyeColor.WHITE));
        reg.getEntry(net.minecraft.block.entity.BannerPatterns.CIRCLE).ifPresent(e->layers.add(e,net.minecraft.util.DyeColor.YELLOW));
        shield.set(net.minecraft.component.DataComponentTypes.BANNER_PATTERNS,layers.build());
        return shield;
    }
    /** Into a fight: the night lantern goes away and the shield comes back. */
    void armUp(){if(getOffHandStack().isOf(Items.LANTERN)&&"shield".equals(looks().off()))equipStack(EquipmentSlot.OFFHAND,shield());}
    /** On the night rounds a guard carries a lantern; by day, at rest and in a fight, the shield. */
    private void gear(ServerWorld w){
        if(!"shield".equals(looks().off()))return;
        var d=CityStreetLife.duty(w,this);
        boolean lamp=CitizenSchedule.night(w.getTimeOfDay())&&getTarget()==null&&(d==Duty.PATROL_INNER||d==Duty.PATROL_OUTER);
        if(lamp&&!getOffHandStack().isOf(Items.LANTERN))equipStack(EquipmentSlot.OFFHAND,new ItemStack(Items.LANTERN));
        else if(!lamp&&!getOffHandStack().isOf(Items.SHIELD))equipStack(EquipmentSlot.OFFHAND,shield());
    }
    public BlockPos home(){return home;}
    public String shop(){return shop;}
    /** The front door of the house this citizen sleeps in (CityStreetLife.homeSpot finds it), or null. */
    public BlockPos homeDoor(){return door;}
    public void setHomeDoor(BlockPos door){this.door=door;}
    /** When the next search for a home may run: a city without houses is not scanned every leg. */
    public long homeSearchAt(){return homeSearchAt;}
    public void searchHomeLater(long at){homeSearchAt=at;}
    public void keepShop(String shop){this.shop=shop;addCommandTag("aetheria_shop_"+shop);dress();}
    public void setup(int kind,String city,BlockPos home){
        dataTracker.set(KIND,kind);this.city=city;this.home=home;addCommandTag("aetheria_citizen_"+(kind<2?kindId():"townsfolk"));
        setCustomNameVisible(false);dress();
    }

    @Override public boolean isInvulnerableTo(DamageSource s){
        if(s.isOf(net.minecraft.entity.damage.DamageTypes.GENERIC_KILL)||s.isOf(net.minecraft.entity.damage.DamageTypes.OUT_OF_WORLD))return false;
        if(s.getAttacker() instanceof CitizenEntity)return true; // a stray arrow from the watch
        // Guards can be wounded by monsters (and heal between fights); nobody else can be hurt.
        return !guard()||s.getAttacker() instanceof PlayerEntity||super.isInvulnerableTo(s);
    }
    /** A blow from a player hurts nobody, but the town remembers it (CityStreetLife.crime: warnings, then the guards). */
    @Override public boolean damage(DamageSource s,float amount){
        if(s.getAttacker() instanceof LivingEntity attacker)shunned.remove(attacker.getUuid());
        if(getWorld() instanceof ServerWorld&&isAlive()&&s.getAttacker() instanceof ServerPlayerEntity p&&!p.isSpectator())CityStreetLife.crime(p,this);
        return super.damage(s,amount);
    }
    @Override public boolean canImmediatelyDespawn(double d){return false;}
    // Their own voices (tools/generate_creature_voices.py): a guard's, a man's or a woman's; a soft murmur now and then.
    private String voice(){return guard()?"guard":female()?"citizen_woman":"citizen_man";}
    @Override protected net.minecraft.sound.SoundEvent getAmbientSound(){return talkTicks>0||chatTicks>0||random.nextInt(3)>0||asleep()?null:com.aetheria.registry.ModSounds.creature(voice(),"ambient");}
    @Override protected net.minecraft.sound.SoundEvent getHurtSound(DamageSource s){return com.aetheria.registry.ModSounds.creature(voice(),"hurt");}
    @Override protected net.minecraft.sound.SoundEvent getDeathSound(){return com.aetheria.registry.ModSounds.creature(voice(),"death");}
    @Override public int getMinAmbientSoundDelay(){return 600;}
    @Override protected float getSoundVolume(){return .55F;}
    @Override public float getSoundPitch(){return super.getSoundPitch()*(.92F+Math.floorMod(getUuid().hashCode(),17)/100F);}
    /** A line said aloud: the voice that goes with the words on screen. */
    public void speak(float volume){var s=com.aetheria.registry.ModSounds.creature(voice(),"ambient");if(s!=null)playSound(s,volume,getSoundPitch());}
    /** In bed for the night: at home, behind the door, at an hour for sleep. */
    private boolean asleep(){
        if(guard()||door==null||!(getWorld() instanceof ServerWorld w))return false;
        var a=CityStreetLife.activity(w,this);return (a==Activity.SLEEP||a==Activity.HOME)&&door.getSquaredDistance(getPos())<9;
    }

    @Override public ActionResult interactMob(PlayerEntity player,Hand hand){
        if(hand!=Hand.MAIN_HAND)return ActionResult.PASS;
        if(player instanceof ServerPlayerEntity p){
            // A wanted player gets nothing from the people; a guard listens (Shift+right-click empty-handed pays bail immediately).
            if(!guard()&&CityStreetLife.wanted(p,city)){p.sendMessage(Text.translatable("message.aetheria.city.flee",Text.literal(CityStreetLife.name(getUuid(),kind(),female())).formatted(net.minecraft.util.Formatting.YELLOW)),true);speak(.7F);fleeFrom(p);return ActionResult.SUCCESS;}
            if(guard()&&CityStreetLife.wanted(p,city)){
                if(p.isSneaking()&&p.getMainHandStack().isEmpty()){CityStreetLife.surrenderBail(p,this);return ActionResult.SUCCESS;}
                CityStreetLife.pauseGuards(p.getServerWorld(),city,p);
            }
            talkTicks=200;chatTicks=0;getNavigation().stop();getLookControl().lookAt(player,30,30);
            var keeper=shop==null?null:com.aetheria.city.Shops.Kind.of(shop);
            var reg=shop==null?null:com.aetheria.city.RegionalShops.Kind.of(shop);
            if(keeper!=null){com.aetheria.city.Shops.open(p,this,keeper);speak(.6F);}
            else if(reg!=null){com.aetheria.city.RegionalShops.open(p,reg);speak(.6F);}
            else CityStreetLife.talk(p,this);}
        return ActionResult.SUCCESS;
    }

    @Override public void tick(){
        super.tick();
        if(!(getWorld() instanceof ServerWorld w))return;
        // Citizens from before the new looks get theirs on their first tick; guards made archers get their bows.
        if(age%20==1){if(undressed())dress();else if(archer()&&!getMainHandStack().isOf(Items.BOW))equipStack(EquipmentSlot.MAINHAND,new ItemStack(Items.BOW));}
        if(talkTicks>0){talkTicks--;getNavigation().stop();var l=w.getClosestPlayer(this,6);if(l!=null)getLookControl().lookAt(l,30,30);}
        // Guards mend between fights, faster when they have fallen back to do it.
        if(guard()&&age%20==0&&getHealth()<getMaxHealth()&&(getTarget()==null||retreatTicks>0))heal(retreatTicks>0?2:1);
    }

    @Override protected void mobTick(){
        super.mobTick();
        if(!(getWorld() instanceof ServerWorld w)||talkTicks>0)return;
        int phase=age+getId();
        if(chatTicks>0){chat(w);return;}
        if(sentinel()){if(watch==null)watch=new SentinelWatch(this);watch.tick(w,phase);return;}
        if(guard()){if(guardThink(w,phase))return;}
        else if(fleeTicks>0||phase%10==0){if(fleeTicks>0)fleeTicks--;if(phase%10==0&&watchOut(w))return;if(fleeTicks>0)return;}
        // Every phase test here is on a multiple of four (or halves cleanly, like the tens): a dozing citizen only thinks
        // when phase%4==0 (util/AiActivation), and a test such as phase%100==50 would then never come true.
        if(phase%20==0)unstick(w);
        if(phase%20==0&&greet(w))return;
        if(phase%100==0&&(merchant()||shop!=null))cry(w);
        if(chatUpIn<0)chatUpIn=1+Math.floorMod(getId()*37,100);
        if(--chatUpIn<=0){chatUpIn=100;if(!guard())chatUp(w);}
        walk(w);
    }

    // ---------------------------------------------------------------- the guard's watch

    /** True while fighting or falling back (nothing else to do this tick). */
    private boolean guardThink(ServerWorld w,int phase){
        var t=getTarget();
        if(t!=null&&!CitizenGoals.valid(this,t)){setTarget(null);t=null;}
        if(retreatTicks>0){
            retreatTicks--;if(getHealth()>=getMaxHealth()*.7F)retreatTicks=0;
            else{if(phase%40==0||getNavigation().isIdle())fallBack(w);return true;}
        }
        if(phase%10==0){
            // Any foes this guard could not reach recently are skipped so reachable threats are never masked behind them.
            long now=w.getTime();
            if(!shunned.isEmpty())shunned.entrySet().removeIf(e->now>=e.getValue());
            var best=CityStreetLife.pickTarget(w,this,shunned.keySet());
            // A new foe, or one that is attacking someone while the current one is not.
            if(best!=null&&best!=t&&(t==null||CityStreetLife.attacking(best)&&!CityStreetLife.attacking(t))){
                setTarget(best);dest=null;
                if(t==null&&!(best instanceof PlayerEntity))CityStreetLife.rally(w,this,best,2);
            }
        }
        if(getTarget()!=null)return true;
        if(phase%40==0)gear(w);
        if(phase%20==0)holdGate(w);
        return false;
    }
    /** Badly hurt: drink, shout for cover, and fall back on the nearest comrade (CitizenGoals.GuardCombat calls it). */
    void retreat(LivingEntity from){
        if(!(getWorld() instanceof ServerWorld w)||retreatTicks>0)return;
        retreatTicks=400;setTarget(null);clearActiveItem();heal(6);
        playSound(net.minecraft.sound.SoundEvents.ENTITY_GENERIC_DRINK,.8F,1);
        CityStreetLife.say(w,this,CitizenTalk.retreat(w.getTime()+getId()),20,true);
        CityStreetLife.rally(w,this,from,2);fallBack(w);
    }
    private void fallBack(ServerWorld w){
        var g=CityStreetLife.nearestGuard(w,this,32);var to=g!=null?g.getBlockPos():CityStreetLife.plaza(w,this);
        if(to!=null)getNavigation().startMovingTo(to.getX()+.5,to.getY(),to.getZ()+.5,.8);
    }
    /** A gate guard with monsters outside: hold the gateway behind the shield, facing them, rather than run out. */
    private void holdGate(ServerWorld w){
        if(CityStreetLife.duty(w,this)!=Duty.GATE||!getNavigation().isIdle())return;
        var m=CityStreetLife.nearThreat(w,this,12);
        if(m!=null){face(m.getX(),m.getZ());if(getOffHandStack().isOf(Items.SHIELD)&&!isUsingItem())setCurrentHand(Hand.OFF_HAND);}
        else if(isUsingItem())clearActiveItem();
    }

    // ---------------------------------------------------------------- the people's day

    /** Monsters (or a wanted player) close by: run - to a guard, indoors, or just away. True when fleeing. */
    private boolean watchOut(ServerWorld w){
        LivingEntity from=CityStreetLife.nearThreat(w,this,9);boolean monster=from!=null;
        if(from==null){var p=w.getClosestPlayer(this,6);if(p!=null&&!p.isSpectator()&&CityStreetLife.wanted(p,city))from=p;}
        if(from==null)return false;
        flee(w,from,monster);return true;
    }
    public void fleeFrom(LivingEntity from){if(getWorld() instanceof ServerWorld w&&!guard())flee(w,from,false);}
    private void flee(ServerWorld w,LivingEntity from,boolean monster){
        fleeTicks=60;dest=null;chatTicks=0;wait=40;BlockPos to=null;
        if(monster){
            var g=CityStreetLife.nearestGuard(w,this,24);if(g!=null&&g.squaredDistanceTo(from)>16)to=g.getBlockPos();
            if(w.getTime()>=shoutAt){shoutAt=w.getTime()+200;CityStreetLife.say(w,this,CitizenTalk.help(w.getTime()+getId()),16,true);CityStreetLife.rally(w,this,from,2);}
        }
        if(to==null){var in=CityStreetLife.homeSpot(w,this,true);
            if(in!=null&&in.getSquaredDistance(getPos())<28*28&&in.getSquaredDistance(from.getPos())>squaredDistanceTo(from))to=in;}
        // Just away, but onto ground that is there: not off a quay, a wall-walk or into the moat.
        for(int i=0;i<3&&to==null;i++){var v=net.minecraft.entity.ai.NoPenaltyTargeting.findFrom(this,12,5,from.getPos());
            if(v!=null&&com.aetheria.util.MobSense.footing(w,v.x,v.y,v.z,2,true)!=null)to=BlockPos.ofFloored(v);}
        if(to!=null)getNavigation().startMovingTo(to.getX()+.5,to.getY(),to.getZ()+.5,.75);
    }
    /** A player close by, not greeted lately: stop, turn and say hello (a guard salutes). */
    private boolean greet(ServerWorld w){
        var p=w.getClosestPlayer(this,5);
        if(p==null||p.isSpectator()||asleep()||CityStreetLife.wanted(p,city))return false;
        long now=w.getTime();if(p.getUuid().equals(greeted)&&now<greetedAt+3600||!canSee(p))return false;
        greeted=p.getUuid();greetedAt=now;
        boolean spoke;
        if(p instanceof ServerPlayerEntity sp){
            String ctxKey=CitizenTalk.contextualGreetKey(kind(),getUuid().getLeastSignificantBits()+now/1200,CityStreetLife.playerContext(w,city,sp));
            spoke=ctxKey!=null
                ?CityStreetLife.sayText(w,this,Text.translatable(ctxKey,com.aetheria.city.CityDiscovery.displayName(city)),6,false)
                :CityStreetLife.say(w,this,CitizenTalk.greet(kind(),w.getTimeOfDay(),getUuid().getLeastSignificantBits()+now/24000,city),6,false);
        }else{
            spoke=CityStreetLife.say(w,this,CitizenTalk.greet(kind(),w.getTimeOfDay(),getUuid().getLeastSignificantBits()+now/24000,city),6,false);
        }
        if(!spoke)return false;
        getNavigation().stop();wait=Math.max(wait,30);getLookControl().lookAt(p,30,30);
        return true;
    }
    /** A merchant at the stall calls out the wares when someone walks by. */
    private void cry(ServerWorld w){
        long now=w.getTime();if(now<cryAt||CityStreetLife.activity(w,this)!=Activity.WORK)return;
        if(home!=null&&home.getSquaredDistance(getPos())>36||w.getClosestPlayer(this,12)==null)return;
        cryAt=now+400+random.nextInt(400);
        if(CityStreetLife.say(w,this,CitizenTalk.merchantCall(city,now+getId()),12,false))swingHand(Hand.MAIN_HAND);
    }
    /** Two idle townsfolk side by side strike up a little talk (only where someone could overhear it). */
    private void chatUp(ServerWorld w){
        if(random.nextInt(3)>0||!getNavigation().isIdle()||fleeTicks>0)return;
        var a=CityStreetLife.activity(w,this);
        if(a==Activity.SLEEP||a==Activity.HOME||a==Activity.WAKE||merchant()&&a==Activity.WORK||w.getClosestPlayer(this,24)==null)return;
        var others=w.getEntitiesByClass(CitizenEntity.class,getBoundingBox().expand(4,1,4),o->o!=this&&!o.guard()&&o.chatTicks<=0&&o.talkTicks<=0&&o.fleeTicks<=0&&o.getNavigation().isIdle()&&o.shop==null);
        if(others.isEmpty())return;
        var o=others.get(random.nextInt(others.size()));var lines=CitizenTalk.smallTalk(city,w.getTime()^getUuid().getMostSignificantBits());
        chatTicks=o.chatTicks=110;chatWith=o.getId();o.chatWith=getId();getNavigation().stop();o.getNavigation().stop();
        o.reply=lines[1];o.replyLoud=CityStreetLife.say(w,this,lines[0],10,false);speak(.5F);
    }
    private void chat(ServerWorld w){
        chatTicks--;var o=w.getEntityById(chatWith);
        if(!(o instanceof CitizenEntity c)||!c.isAlive()||c.chatTicks<=0&&chatTicks>10){chatTicks=0;reply=null;return;}
        getLookControl().lookAt(o,30,30);
        if(reply!=null&&chatTicks<=65){if(replyLoud)CityStreetLife.say(w,this,reply,10,true);speak(.5F);reply=null;}
        if(chatTicks%25==0&&random.nextInt(3)==0)swingHand(Hand.MAIN_HAND); // talking with the hands
        if(chatTicks<=0)wait=20+random.nextInt(40);
    }

    // ---------------------------------------------------------------- walking

    private void walk(ServerWorld w){
        if(!getNavigation().isIdle())return;
        boolean alarm=guard()&&CityStreetLife.alarmed(w,this);hurry=alarm;
        // Letting someone by in a narrow way (readWay): a moment's pause, then on.
        if(yieldTicks>0){yieldTicks--;return;}
        // A path that fell short (too far to plan in one go, a door in the way): carry on before pausing.
        if(dest!=null&&tries<4&&dest.getSquaredDistance(getPos())>9){tries++;go(w,dest,speed(w,alarm));return;}
        if(wait>0&&!alarm){wait--;settle(w);return;}
        var next=CityStreetLife.next(w,this,leg++);
        if(next==null)return;
        // Indoors by their own door (the night, a bell): those who share a house each take a corner of the room, not
        // the one cell behind the door, where they used to heap up and hold the doorway.
        if(!guard()&&door!=null&&next.getSquaredDistance(door)<=9&&w.isChunkLoaded(next)&&!w.isSkyVisible(next))next=restCell(w,next);
        dest=next;tries=0;stuck=0;go(w,next,speed(w,alarm));
        var a=guard()?null:CityStreetLife.activity(w,this);
        // A pause between legs: a post is held, a round has short stops; townsfolk linger, merchants mind the stall.
        wait=guard()?switch(CityStreetLife.duty(w,this)){case GATE->120+random.nextInt(120);case PLAZA->60+random.nextInt(80);case REST->80+random.nextInt(160);default->30+random.nextInt(40);}
            :a==Activity.SLEEP||a==Activity.HOME?200:merchant()&&a==Activity.WORK?60+random.nextInt(120):40+random.nextInt(160);
    }
    private double speed(ServerWorld w,boolean alarm){
        if(alarm)return .85;if(guard())return .55;
        var a=CityStreetLife.activity(w,this);return a==Activity.ERRAND||a==Activity.HOME&&CitizenSchedule.night(w.getTimeOfDay())?.52:.45;
    }
    private void go(ServerWorld w,BlockPos to,double speed){
        if(isUsingItem())clearActiveItem(); // the shield comes down to walk
        // Far off and nobody watching: be there, instead of planning a long path no one will see walked.
        if(to.getSquaredDistance(getPos())>40*40&&w.isChunkLoaded(to)&&unseen(w)){requestTeleport(to.getX()+.5,to.getY(),to.getZ()+.5);return;}
        if(to.getSquaredDistance(getPos())>2.25)getNavigation().startMovingTo(to.getX()+.5,to.getY(),to.getZ()+.5,speed);
    }
    /** Standing about: make room when crowded, a gate guard faces out, folk in the evening plaza face its middle. */
    private void settle(ServerWorld w){
        if((age+getId())%40!=0)return;
        // Nobody stands about in a doorway: the door would be shut on them and the next one could not pass.
        if(doorAt(w,getBlockPos())&&leaveDoorway(w))return;
        var crowd=w.getEntitiesByClass(CitizenEntity.class,getBoundingBox().expand(.5,0,.5),o->o!=this&&o.chatTicks<=0);
        if(!crowd.isEmpty()){var o=crowd.get(0);double dx=getX()-o.getX(),dz=getZ()-o.getZ(),d=Math.hypot(dx,dz);
            if(d<.05){dx=random.nextGaussian();dz=random.nextGaussian();d=Math.max(.1,Math.hypot(dx,dz));}
            // Making room, but not by backing into the doorway.
            if(doorAt(w,BlockPos.ofFloored(getX()+dx/d*1.8,getY(),getZ()+dz/d*1.8))){double t=dx;dx=-dz;dz=t;}
            getNavigation().startMovingTo(getX()+dx/d*1.8,getY(),getZ()+dz/d*1.8,.4);return;}
        var c=CityStreetLife.plaza(w,this);if(c==null||random.nextInt(2)==0)return;
        if(guard()){if(CityStreetLife.duty(w,this)==Duty.GATE&&!isUsingItem())face(2*getX()-c.getX(),2*getZ()-c.getZ());}
        else{var a=CityStreetLife.activity(w,this);if((a==Activity.EVENING||a==Activity.FESTA)&&c.getSquaredDistance(getPos())<16*16)face(c.getX()+.5,c.getZ()+.5);}
    }
    private void face(double x,double z){float yaw=(float)(Math.atan2(z-getZ(),x-getX())*180/Math.PI)-90;setYaw(yaw);setBodyYaw(yaw);setHeadYaw(yaw);}
    private static boolean doorAt(ServerWorld w,BlockPos p){return w.getBlockState(p).getBlock() instanceof net.minecraft.block.DoorBlock;}
    /** A cell to stand in: two blocks of room on a solid floor, not a doorway. */
    private static boolean standable(ServerWorld w,BlockPos p){
        return w.isChunkLoaded(p)&&w.getBlockState(p).getCollisionShape(w,p).isEmpty()&&w.getBlockState(p.up()).getCollisionShape(w,p.up()).isEmpty()
            &&!w.getBlockState(p.down()).getCollisionShape(w,p.down()).isEmpty()&&w.getFluidState(p).isEmpty()&&!doorAt(w,p);
    }
    /** Out of the doorway to the cell beside it that lies toward where this citizen was going (or any free one). */
    private boolean leaveDoorway(ServerWorld w){
        BlockPos here=getBlockPos(),best=null;double bd=Double.MAX_VALUE;
        for(var d:net.minecraft.util.math.Direction.Type.HORIZONTAL){
            var q=here.offset(d);if(!standable(w,q))continue;
            double score=dest==null?0:q.getSquaredDistance(dest);if(best==null||score<bd){best=q;bd=score;}
        }
        return best!=null&&getNavigation().startMovingTo(best.getX()+.5,best.getY(),best.getZ()+.5,.45);
    }
    /**
     * This citizen's own place in the room behind their door: the free floor reached from {@code in} without leaving
     * the roof (at most three blocks off), sorted the same way for everyone, and one cell of it picked by UUID, the
     * next free one if somebody already stands there. The cells against the door itself are left as the way in.
     */
    private BlockPos restCell(ServerWorld w,BlockPos in){
        if(!standable(w,in))return in;
        var seen=new java.util.HashSet<BlockPos>();var queue=new java.util.ArrayDeque<BlockPos>();var room=new java.util.ArrayList<BlockPos>();
        queue.add(in);seen.add(in);
        while(!queue.isEmpty()&&seen.size()<48){
            var p=queue.poll();
            if(p.getManhattanDistance(door)>1)room.add(p);
            for(var d:net.minecraft.util.math.Direction.Type.HORIZONTAL){
                var q=p.offset(d);
                if(Math.abs(q.getX()-in.getX())>3||Math.abs(q.getZ()-in.getZ())>3||!seen.add(q))continue;
                if(standable(w,q)&&!w.isSkyVisible(q))queue.add(q);
            }
        }
        if(room.size()<2)return in;
        room.sort(java.util.Comparator.comparingLong(BlockPos::asLong));
        int first=Math.floorMod(getUuid().hashCode()>>>5,room.size());
        for(int i=0;i<room.size();i++){
            var cell=room.get((first+i)%room.size());
            if(w.getEntitiesByClass(CitizenEntity.class,new net.minecraft.util.math.Box(cell),o->o!=this&&o.isAlive()).isEmpty())return cell;
        }
        return room.get(first);
    }
    /**
     * Once a second on the move (GuardTactics.wedge): the first second without progress the way is read (someone coming
     * the other way, a step to hop, something to walk round); then the leg is planned afresh; still stuck with nobody
     * watching, a step to the goal; watched, the leg is given up after eight seconds instead of pushing at the wall.
     */
    private void unstick(ServerWorld w){
        if(getNavigation().isIdle()||dest==null){stuck=0;lastX=getX();lastZ=getZ();return;}
        double moved=Math.abs(getX()-lastX)+Math.abs(getZ()-lastZ);lastX=getX();lastZ=getZ();
        if(moved>.4){stuck=0;return;}
        stuck++;
        switch(com.aetheria.util.GuardTactics.wedge(stuck,stuck>=6&&w.isChunkLoaded(dest)&&unseen(w))){
            case READ -> readWay(w);
            case REPATH -> {var j=dest.add(random.nextInt(3)-1,0,random.nextInt(3)-1);getNavigation().stop();getNavigation().startMovingTo(j.getX()+.5,j.getY(),j.getZ()+.5,guard()?.6:.5);}
            case JUMP_AHEAD -> {requestTeleport(dest.getX()+.5,dest.getY(),dest.getZ()+.5);getNavigation().stop();stuck=0;wedged=0;}
            case ABANDON -> abandon(w);
            default -> {}
        }
    }
    /** What is in the way of a citizen who has stopped making progress, and the plain answer to it. */
    private void readWay(ServerWorld w){
        var path=getNavigation().getCurrentPath();
        Vec3d to=path!=null&&!path.isFinished()?path.getNodePosition(this):Vec3d.ofBottomCenter(dest);
        double dx=to.x-getX(),dz=to.z-getZ(),l=Math.hypot(dx,dz);
        if(l<.05){dx=dest.getX()+.5-getX();dz=dest.getZ()+.5-getZ();l=Math.max(.05,Math.hypot(dx,dz));}
        final double fx=dx/l,fz=dz/l;double pace=guard()?.6:.5;int side=(getId()&1)==0?1:-1;
        // Someone of the town right ahead: round one who is standing still; face to face with one who is walking, the
        // one with the higher id waits a moment and lets the other by.
        var ahead=w.getEntitiesByClass(CitizenEntity.class,getBoundingBox().expand(1.1,.5,1.1),o->o!=this&&o.isAlive()&&(o.getX()-getX())*fx+(o.getZ()-getZ())*fz>.2);
        if(!ahead.isEmpty()){
            var o=ahead.get(0);
            if(o.getNavigation().isIdle())com.aetheria.util.MobSense.detour(this,dest.getX()+.5,dest.getZ()+.5,side,pace);
            else if(com.aetheria.util.GuardTactics.yields(getId(),o.getId())){getNavigation().stop();yieldTicks=12+random.nextInt(12);tries=Math.max(0,tries-1);stuck=0;}
            return;
        }
        switch(com.aetheria.util.MobSense.ahead(this,fx,fz)){
            case NONE -> {}
            case STEP -> {if(isOnGround()&&com.aetheria.util.MobSense.headroom(this,1.25))getJumpControl().setActive();}
            default -> com.aetheria.util.MobSense.detour(this,dest.getX()+.5,dest.getZ()+.5,side,pace);
        }
    }
    /** The leg is given up. Twice from one spot means the body itself is wedged (a stair corner, behind a parapet): it is set on the nearest free floor a step away. */
    private void abandon(ServerWorld w){
        getNavigation().stop();dest=null;wait=0;stuck=0;
        double dx=getX()-wedgeX,dz=getZ()-wedgeZ;
        if(dx*dx+dz*dz<4)wedged++;else{wedged=1;wedgeX=getX();wedgeZ=getZ();}
        if(wedged<com.aetheria.util.GuardTactics.WEDGED_LEGS)return;
        wedged=0;
        for(int ring=1;ring<=2;ring++)for(int i=0;i<8;i++){
            double a=i*Math.PI/4+(getId()&7)*.3;
            var at=com.aetheria.util.MobSense.footing(w,getX()+Math.cos(a)*ring*1.2,getY(),getZ()+Math.sin(a)*ring*1.2,1,true);
            if(at==null||Math.abs(at.getY()-getBlockY())>1||doorAt(w,at))continue;
            Vec3d free=Vec3d.ofBottomCenter(at);
            if(w.isSpaceEmpty(this,getBoundingBox().offset(free.subtract(getPos())))){requestTeleport(free.x,free.y,free.z);return;}
        }
    }
    /** No player near, nor looking this way: a jump to the goal is not seen. */
    private boolean unseen(ServerWorld w){
        for(var p:w.getPlayers()){
            if(p.isSpectator())continue;double d2=p.squaredDistanceTo(this);
            if(d2<32*32)return false;
            if(d2<160*160){var look=p.getRotationVec(1F);var eye=p.getEyePos();double dx=getX()-eye.x,dy=getBodyY(.5)-eye.y,dz=getZ()-eye.z;
                if(look.x*dx+look.y*dy+look.z*dz>.2*Math.sqrt(d2))return false;}
        }
        return true;
    }

    @Override public void writeCustomDataToNbt(NbtCompound n){super.writeCustomDataToNbt(n);n.putInt("CitizenKind",kind());n.putString("CitizenCity",city);if(home!=null)n.putLong("CitizenHome",home.asLong());n.putInt("CitizenLeg",leg);n.putInt("CitizenVariant",dataTracker.get(VARIANT));var look=CitizenLooks.get(dataTracker.get(VARIANT));if(look!=null)n.putString("CitizenLook",look.id());if(shop!=null)n.putString("CitizenShop",shop);
        if(slot>=0)n.putInt("CitizenSlot",slot);if(door!=null)n.putLong("CitizenDoor",door.asLong());
        if(post!=null){n.putLong("SentinelPost",post.asLong());n.putInt("SentinelTower",tower);n.putLong("SentinelCentre",towerCentre.asLong());n.putInt("SentinelRadius",towerRad);}}
    @Override public void readCustomDataFromNbt(NbtCompound n){super.readCustomDataFromNbt(n);dataTracker.set(KIND,n.getInt("CitizenKind"));city=n.getString("CitizenCity");
        home=n.contains("CitizenHome")?BlockPos.fromLong(n.getLong("CitizenHome")):null;leg=n.getInt("CitizenLeg");
        // The id wins over the index: indices shift whenever tools/generate_citizens.py adds variants.
        var look=CitizenLooks.byId(n.getString("CitizenLook"));
        if(look!=null)dataTracker.set(VARIANT,look.index());else if(n.contains("CitizenVariant"))dataTracker.set(VARIANT,n.getInt("CitizenVariant"));
        shop=n.contains("CitizenShop")?n.getString("CitizenShop"):null;
        slot=n.contains("CitizenSlot")?n.getInt("CitizenSlot"):-1;door=n.contains("CitizenDoor")?BlockPos.fromLong(n.getLong("CitizenDoor")):null;
        if(n.contains("SentinelPost")){post=BlockPos.fromLong(n.getLong("SentinelPost"));tower=n.getInt("SentinelTower");towerCentre=BlockPos.fromLong(n.getLong("SentinelCentre"));towerRad=n.getInt("SentinelRadius");}}
}
