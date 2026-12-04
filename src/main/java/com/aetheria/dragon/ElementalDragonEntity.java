package com.aetheria.dragon;

import net.minecraft.entity.*;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.*;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import java.util.UUID;

/**
 * An elemental dragon. Wild: perches at its nest and now and then patrols the sky above it; it takes to the air when a
 * player comes near (or into its nest), circles above them clear of the terrain and picks its move by the situation: a
 * hovering breath, a dive, a strafing run along a warned lane, or landing to fight on foot when its prey hides under
 * cover. Badly hurt once, it breaks off to gather itself before coming back. Brought to its last breath it does not die: it lands, bows its head and waits for
 * the victor to choose (spare it as an ally, or strike the final blow). Tamed: follows its owner on foot or on the wing (see
 * tickAlly), defends them, waits on command, and flies with the owner on its back, steered by where the rider looks.
 */
public final class ElementalDragonEntity extends PathAwareEntity {
    public static final String[] ELEMENTS={"frost","fire","bone","bog","storm","tide","crystal","shadow","verdant","sand"};
    public static final String[] NAMES={"Dragão do Gelo","Dragão de Fogo","Dragão de Ossos","Dragão do Charco","Dragão da Tempestade","Dragão das Marés","Dragão de Cristal","Dragão das Sombras","Dragão da Floresta","Dragão das Areias"};
    private static final TrackedData<Integer> ELEMENT=DataTracker.registerData(ElementalDragonEntity.class,TrackedDataHandlerRegistry.INTEGER);
    /** 0 wild, 1 subdued (waiting for the choice), 2 ally. */
    private static final TrackedData<Integer> STATE=DataTracker.registerData(ElementalDragonEntity.class,TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> FLYING=DataTracker.registerData(ElementalDragonEntity.class,TrackedDataHandlerRegistry.BOOLEAN);
    /** 0 none, 1 breath, 2 dive. */
    private static final TrackedData<Integer> ATTACK=DataTracker.registerData(ElementalDragonEntity.class,TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Long> ATTACK_START=DataTracker.registerData(ElementalDragonEntity.class,TrackedDataHandlerRegistry.LONG);
    private static final TrackedData<Boolean> SADDLED=DataTracker.registerData(ElementalDragonEntity.class,TrackedDataHandlerRegistry.BOOLEAN);
    /** 0 none, 1 iron, 2 gold, 3 diamond: the horse armour the owner fitted. */
    private static final TrackedData<Integer> ARMOR=DataTracker.registerData(ElementalDragonEntity.class,TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> BREATH_CD=DataTracker.registerData(ElementalDragonEntity.class,TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> BREATH_MAX=DataTracker.registerData(ElementalDragonEntity.class,TrackedDataHandlerRegistry.INTEGER);
    private static final net.minecraft.item.Item[] ARMOR_ITEMS={net.minecraft.item.Items.AIR,net.minecraft.item.Items.IRON_HORSE_ARMOR,net.minecraft.item.Items.GOLDEN_HORSE_ARMOR,net.minecraft.item.Items.DIAMOND_HORSE_ARMOR};
    private static final double[] ARMOR_POINTS={0,8,6,14};
    private static final net.minecraft.util.Identifier ARMOR_BONUS=net.minecraft.util.Identifier.of("aetheria","dragon_armor");
    private final ServerBossBar bar=new ServerBossBar(Text.empty(),BossBar.Color.WHITE,BossBar.Style.NOTCHED_12);
    private static final String[] BREATH_SOUNDS={"breath_frost","breath_fire","breath_bone","breath_bog","breath_storm","breath_tide","breath_crystal","breath_shadow","breath_verdant","breath_sand"};
    private UUID owner;
    private int cooldown=60,attackTicks,riderCooldown;
    private double orbit;
    private Vec3d diveFrom=Vec3d.ZERO;
    private final com.aetheria.util.PathThrottle follow=new com.aetheria.util.PathThrottle();
    private static final BossBar.Color[] BAR_COLORS={BossBar.Color.BLUE,BossBar.Color.RED,BossBar.Color.WHITE,BossBar.Color.GREEN,BossBar.Color.YELLOW,BossBar.Color.BLUE,BossBar.Color.PINK,BossBar.Color.PURPLE,BossBar.Color.GREEN,BossBar.Color.YELLOW};

    public ElementalDragonEntity(EntityType<? extends PathAwareEntity> type,World world){super(type,world);experiencePoints=120;setPersistent();}
    public static DefaultAttributeContainer.Builder attributes(){
        return MobEntity.createMobAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH,320).add(EntityAttributes.GENERIC_MOVEMENT_SPEED,.3)
            .add(EntityAttributes.GENERIC_FLYING_SPEED,.6).add(EntityAttributes.GENERIC_ATTACK_DAMAGE,10).add(EntityAttributes.GENERIC_FOLLOW_RANGE,48)
            .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,1).add(EntityAttributes.GENERIC_ARMOR,10).add(EntityAttributes.GENERIC_STEP_HEIGHT,1.5);
    }
    @Override protected void initDataTracker(DataTracker.Builder b){super.initDataTracker(b);b.add(ELEMENT,0);b.add(STATE,0);b.add(FLYING,false);b.add(ATTACK,0);b.add(ATTACK_START,0L);b.add(SADDLED,false);b.add(ARMOR,0);b.add(BREATH_CD,0);b.add(BREATH_MAX,70);}

    public int element(){return Math.floorMod(dataTracker.get(ELEMENT),ELEMENTS.length);}
    public String elementId(){return ELEMENTS[element()];}
    public void setElement(int e){dataTracker.set(ELEMENT,e);}
    public int state(){return dataTracker.get(STATE);}
    public boolean wild(){return state()==0;}
    public boolean subdued(){return state()==1;}
    public boolean ally(){return state()==2;}
    public boolean saddled(){return dataTracker.get(SADDLED);}
    public int armorTier(){return dataTracker.get(ARMOR);}
    private void setArmorTier(int tier){
        dataTracker.set(ARMOR,tier);
        var armor=getAttributeInstance(EntityAttributes.GENERIC_ARMOR);if(armor==null)return;
        armor.removeModifier(ARMOR_BONUS);
        if(tier>0)armor.addPersistentModifier(new net.minecraft.entity.attribute.EntityAttributeModifier(ARMOR_BONUS,ARMOR_POINTS[tier],net.minecraft.entity.attribute.EntityAttributeModifier.Operation.ADD_VALUE));
    }
    public boolean flying(){return dataTracker.get(FLYING);}
    public int attack(){return dataTracker.get(ATTACK);}
    public int breathCooldownLeft(){return dataTracker.get(BREATH_CD);}
    public int breathCooldownMax(){return Math.max(1,dataTracker.get(BREATH_MAX));}
    public float attackSeconds(float delta){return (getWorld().getTime()-dataTracker.get(ATTACK_START)+delta)/20F;}
    public UUID owner(){return owner;}
    @Override public Text getName(){return hasCustomName()?super.getName():Text.translatable("entity.aetheria.dragon_"+elementId());}

    @Override protected void initGoals(){
        goalSelector.add(8,new net.minecraft.entity.ai.goal.LookAroundGoal(this));
    }
    @Override public boolean isFireImmune(){return element()==1||super.isFireImmune();}
    @Override public boolean handleFallDamage(float d,float m,DamageSource s){return false;}
    @Override public int getMaxAir(){return dataTracker!=null&&element()==5?20*600:super.getMaxAir();}
    @Override public boolean cannotDespawn(){return true;}
    @Override protected boolean isDisallowedInPeaceful(){return false;}

    private void setFlying(boolean f){dataTracker.set(FLYING,f);setNoGravity(f);}
    private void begin(int kind){dataTracker.set(ATTACK,kind);dataTracker.set(ATTACK_START,getWorld().getTime());attackTicks=0;}

    @Override public boolean damage(DamageSource source,float amount){
        boolean forced=source.isOf(net.minecraft.entity.damage.DamageTypes.GENERIC_KILL)||source.isOf(net.minecraft.entity.damage.DamageTypes.OUT_OF_WORLD);
        if(subdued()&&!forced)return false;
        if(ally()&&source.getAttacker()!=null&&source.getAttacker().getUuid().equals(owner))return false;
        if(wild()&&!forced&&getHealth()-amount<=getMaxHealth()*.06F){
            super.damage(source,Math.max(0,getHealth()-getMaxHealth()*.06F));
            subdue(source.getAttacker() instanceof ServerPlayerEntity p?p:null);return true;
        }
        if(wild()&&source.getAttacker() instanceof PlayerEntity p&&!p.isCreative())setTarget(p);
        return super.damage(source,amount);
    }

    /** Last breath: it lands where it is, bows and waits. */
    private void subdue(ServerPlayerEntity victor){
        dataTracker.set(STATE,1);endMove();fleeTicks=0;setTarget(null);setFlying(false);getNavigation().stop();
        if(getWorld() instanceof ServerWorld w){
            w.spawnParticles(ParticleTypes.CLOUD,getX(),getY()+1,getZ(),40,1.5,.8,1.5,.05);
            for(var p:w.getPlayers(p->p.squaredDistanceTo(this)<64*64)){
                p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket(10,60,20));
                p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(Text.translatable("entity.aetheria.dragon_"+elementId()).formatted(net.minecraft.util.Formatting.GOLD)));
                p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.SubtitleS2CPacket(Text.translatable("message.aetheria.dragon.yields")));
            }
            playSound(voice("death"),3,.7F);
        }
    }

    public void spare(ServerPlayerEntity p){
        dataTracker.set(STATE,2);owner=p.getUuid();setHealth(getMaxHealth()*.5F);bar.clearPlayers();
        com.aetheria.wildlife.FieldJournal.observe(p,"dragon_"+elementId(),true); // sparing counts as a victory in the bestiary
        com.aetheria.exploration.AetheriaAdvancements.grant(p,"tame_dragon");
        if(getWorld() instanceof ServerWorld w)w.spawnParticles(ParticleTypes.HEART,getX(),getY()+2,getZ(),16,1.4,.8,1.4,0);
        p.sendMessage(Text.translatable("message.aetheria.dragon.tamed",Text.translatable("entity.aetheria.dragon_"+elementId())).formatted(net.minecraft.util.Formatting.GOLD),false);
        com.aetheria.Aetheria.LOGGER.info("[Dragon] spared element={} owner={}",elementId(),p.getName().getString());
    }
    public void slay(ServerPlayerEntity p){
        dataTracker.set(STATE,0);damage(getDamageSources().playerAttack(p),Float.MAX_VALUE);
        if(isAlive())kill();
        com.aetheria.Aetheria.LOGGER.info("[Dragon] slain element={} by={}",elementId(),p.getName().getString());
    }

    @Override protected ActionResult interactMob(PlayerEntity player,Hand hand){
        if(getWorld().isClient())return subdued()||ally()?ActionResult.SUCCESS:ActionResult.PASS;
        if(subdued()&&player instanceof ServerPlayerEntity p){DragonTaming.open(p,this);return ActionResult.SUCCESS;}
        if(ally()&&player.getUuid().equals(owner)&&player.isSneaking()&&player.getStackInHand(hand).isEmpty()){
            // take the armour off first, then the saddle
            if(armorTier()>0){dropStack(new net.minecraft.item.ItemStack(ARMOR_ITEMS[armorTier()]));setArmorTier(0);playSound(net.minecraft.sound.SoundEvents.ENTITY_HORSE_ARMOR,1,.8F);return ActionResult.SUCCESS;}
            if(saddled()){dropStack(new net.minecraft.item.ItemStack(net.minecraft.item.Items.SADDLE));dataTracker.set(SADDLED,false);playSound(net.minecraft.sound.SoundEvents.ENTITY_HORSE_SADDLE,1,.8F);return ActionResult.SUCCESS;}
        }
        if(ally()&&player.getUuid().equals(owner)&&!player.isSneaking()){
            var held=player.getStackInHand(hand);
            // A stick is the one command it knows: wait here, or come along again.
            if(held.isOf(net.minecraft.item.Items.STICK)){stay=!stay;foe=null;getNavigation().stop();
                player.sendMessage(Text.translatable(stay?"message.aetheria.dragon.stay":"message.aetheria.dragon.follow",getName()).formatted(net.minecraft.util.Formatting.GOLD),true);return ActionResult.SUCCESS;}
            if(held.isOf(net.minecraft.item.Items.SADDLE)&&!saddled()){
                if(!player.isCreative())held.decrement(1);dataTracker.set(SADDLED,true);playSound(net.minecraft.sound.SoundEvents.ENTITY_HORSE_SADDLE,1,.8F);return ActionResult.CONSUME;}
            int tier=java.util.Arrays.asList(ARMOR_ITEMS).indexOf(held.getItem());
            if(tier>0&&tier!=armorTier()){
                if(armorTier()>0)dropStack(new net.minecraft.item.ItemStack(ARMOR_ITEMS[armorTier()]));
                if(!player.isCreative())held.decrement(1);setArmorTier(tier);playSound(net.minecraft.sound.SoundEvents.ENTITY_HORSE_ARMOR,1,.8F);return ActionResult.CONSUME;}
            if(!saddled()){player.sendMessage(Text.translatable("message.aetheria.dragon.needs_saddle"),true);return ActionResult.SUCCESS;}
            if(player.getStackInHand(hand).isIn(net.minecraft.registry.tag.ItemTags.MEAT)&&getHealth()<getMaxHealth()){
                if(!player.isCreative())player.getStackInHand(hand).decrement(1);heal(30);
                ((ServerWorld)getWorld()).spawnParticles(ParticleTypes.HEART,getX(),getY()+2,getZ(),4,.6,.4,.6,0);return ActionResult.CONSUME;}
            if(player.startRiding(this))player.sendMessage(Text.translatable("message.aetheria.dragon.breath_hint",Text.keybind("key.aetheria.dragon_breath")),true);
            return ActionResult.SUCCESS;
        }
        return super.interactMob(player,hand);
    }

    // ---------------------------------------------------------------- riding
    @Override public LivingEntity getControllingPassenger(){return ally()&&getFirstPassenger() instanceof PlayerEntity p?p:null;}
    /** Render scale of the rig; the saddle seat below is measured in its model pixels. */
    public static final float MODEL_SCALE=1.2F;
    /** Saddle seat relative to the body pivot (model pixels, y down, -z forward); the body pivot sits 2 px below the rig origin. */
    private static final double SEAT_Y=-12.5,SEAT_Z=-6,BODY_PIVOT_Y=2;
    private float tilt,prevTilt,bank,prevBank,lastBankYaw;
    private boolean bankYawInit;
    /** Body pitch in flight (nose up is negative), smoothed so the renderer, the seat and the rider's lean all agree. */
    public float tilt(float delta){return MathHelper.lerp(delta,prevTilt,tilt);}
    /** Body roll (banking) when turning in flight, in radians. */
    public float bank(float delta){return MathHelper.lerp(delta,prevBank,bank);}
    /** Vertical bob of the body in model pixels: the wingbeat in flight, the breath on the ground. */
    public float bodyBob(float age){
        if(flying()&&!isOnGround()){boolean breathing=attack()==1&&attackSeconds(0)>.8F&&attackSeconds(0)<2.3F;return MathHelper.sin(age*(breathing?.36F:.24F)-1.4F)*1.4F;}
        return MathHelper.sin(age*.07F)*.35F;
    }
    private void updateTilt(){
        prevTilt=tilt;
        prevBank=bank;
        float want=0;
        boolean inAir=flying()&&!isOnGround();
        if(inAir){boolean diving=attack()==2&&attackSeconds(0)>.7F&&attackSeconds(0)<2.2F;want=MathHelper.clamp((float)-getVelocity().y*.9F,-.55F,.45F)+(diving?.35F:0);}
        tilt+=(want-tilt)*.3F;
        if(!bankYawInit){lastBankYaw=getYaw();bankYawInit=true;}
        float dyaw=MathHelper.wrapDegrees(getYaw()-lastBankYaw);
        lastBankYaw=getYaw();
        float wantBank=com.aetheria.util.DragonFlight.targetBank(dyaw,inAir,getVelocity().horizontalLength());
        bank=com.aetheria.util.DragonFlight.smoothBank(bank,wantBank);
    }
    /** The rider sits on the saddle wherever the body puts it: rotated with the flight pitch and lifted with the bob. */
    @Override protected Vec3d getPassengerAttachmentPos(Entity passenger,EntityDimensions dims,float scale){
        double c=Math.cos(tilt),s=Math.sin(tilt),k=MODEL_SCALE/16.0;
        double y=BODY_PIVOT_Y+bodyBob(age)+SEAT_Y*c-SEAT_Z*s,z=SEAT_Y*s+SEAT_Z*c;
        return new Vec3d(0,(24-y)*k,-z*k);
    }
    /** Sits square on the saddle, facing where the dragon faces, instead of twisting with the look. */
    @Override protected void updatePassengerPosition(Entity passenger,PositionUpdater updater){
        super.updatePassengerPosition(passenger,updater);
        if(passenger instanceof LivingEntity l){l.bodyYaw=bodyYaw;l.prevBodyYaw=prevBodyYaw;}
    }
    /** Blocks of free air under the belly, up to {@code max} (more than that reads as max+1). */
    private double clearanceBelow(int max){
        var w=getWorld();var box=getBoundingBox();
        for(int k=1;k<=max;k++)if(!w.isSpaceEmpty(this,box.offset(0,-k,0)))return k-1;
        return max+1;
    }
    @Override public void travel(Vec3d input){
        if(getControllingPassenger() instanceof PlayerEntity rider){
            float forward=rider.forwardSpeed,side=rider.sidewaysSpeed;
            // The body swings toward where the rider looks at a dragon's pace (a wide curve at speed, quick when hovering,
            // quicker on foot) instead of snapping to the mouse; the rider's own head, and the breath, stay free.
            setYaw(com.aetheria.util.DragonFlight.turn(getYaw(),rider.getYaw(),flying(),getVelocity().horizontalLength()));bodyYaw=headYaw=getYaw();setPitch(rider.getPitch()*.5F);
            if(!flying()&&com.aetheria.util.DragonFlight.wantsUp(rider.getPitch(),forward)){setFlying(true);addVelocity(0,.6,0);}
            if(flying()){
                // Thrust follows the dragon's own heading with the rider's pitch, so a turn is flown as an arc; without
                // input it glides and slowly sinks, and holding back hovers.
                Vec3d look=Vec3d.fromPolar(rider.getPitch(),getYaw());
                Vec3d want=look.multiply(Math.max(0,forward)*1.1).add(Vec3d.fromPolar(0,getYaw()-90).multiply(-side*.4));
                Vec3d v=getVelocity().multiply(.9).add(want.multiply(.12)).add(0,forward==0?-.012:0,0);
                // Coming down it flares over the last four blocks instead of meeting the ground at diving speed.
                if(v.y<-.1)v=new Vec3d(v.x,com.aetheria.util.DragonFlight.flare(v.y,clearanceBelow(4)),v.z);
                setVelocity(v);
                move(MovementType.SELF,getVelocity());
                // Wings fold on touchdown with the nose down or the reins slack (the server applies the same rule).
                if(com.aetheria.util.DragonFlight.lands(isOnGround(),rider.getPitch(),forward))setFlying(false);
                return;
            }
            setMovementSpeed((float)getAttributeValue(EntityAttributes.GENERIC_MOVEMENT_SPEED));
            super.travel(new Vec3d(side*.5,0,forward<0?forward*.3:forward));
            return;
        }
        if(flying()){move(MovementType.SELF,getVelocity());setVelocity(getVelocity().multiply(.91));return;}
        super.travel(input);
    }

    // ---------------------------------------------------------------- brain
    @Override public void tick(){
        super.tick();
        updateTilt();
        if(!(getWorld() instanceof ServerWorld w))return;
        if(!isAlive()){bar.clearPlayers();return;}
        // A ridden dragon is moved by its rider's client; the server must agree that it flies (no gravity), or the
        // vanilla anti-flight check would kick the rider for a "floating vehicle".
        if(getControllingPassenger() instanceof PlayerEntity rider){
            if(!flying()&&com.aetheria.util.DragonFlight.takesOff(isOnGround(),rider.getPitch(),rider.forwardSpeed))setFlying(true);
            else if(flying()&&com.aetheria.util.DragonFlight.lands(isOnGround(),rider.getPitch(),rider.forwardSpeed))setFlying(false);
        }
        // A dragon on foot that finds itself under water (or in lava it is not proof against) takes wing instead of
        // walking the bottom until it drowns. The tide dragon is at home there.
        else if(!flying()&&!subdued()&&!hasPassengers()&&(isSubmergedInWater()&&element()!=5||isInLava()&&!isFireImmune())){
            setFlying(true);addVelocity(0,.7,0);getNavigation().stop();if(move==4)endMove();
        }
        if(age%20==0){bar.setName(getName());bar.setColor(BAR_COLORS[element()]);}bar.setPercent(getHealth()/getMaxHealth());
        for(var p:w.getPlayers())if(wild()&&getTarget()==p&&p.squaredDistanceTo(this)<72*72)bar.addPlayer(p);else bar.removePlayer(p);
        if(subdued()){setVelocity(getVelocity().multiply(.5,1,.5));if(age%40==0)w.spawnParticles(particle(),getX(),getY()+1.2,getZ(),3,.8,.4,.8,.01);return;}
        if(ally()){tickAlly(w);return;}
        tickWild(w);
    }

    /** The owner on its back asked for a breath: it answers once the last one has cooled down (15% faster with elemental synergy). */
    public void riderBreath(PlayerEntity rider){
        if(!ally()||getControllingPassenger()!=rider||attack()!=0||riderCooldown>0)return;
        boolean synergy=rider instanceof ServerPlayerEntity sp&&com.aetheria.util.DragonFlight.elementalSynergy(com.aetheria.character.CharacterService.get(sp).vocation(),elementId());
        int cd=com.aetheria.util.DragonFlight.breathCooldown(synergy);
        begin(1);riderCooldown=cd;
        dataTracker.set(BREATH_MAX,cd);dataTracker.set(BREATH_CD,cd);
        if(synergy&&getWorld() instanceof ServerWorld w){
            w.spawnParticles(ParticleTypes.END_ROD,getX(),getY()+1.8,getZ(),14,.9,.6,.9,.08);
            w.spawnParticles(particle(),getX(),getY()+1.8,getZ(),12,.9,.6,.9,.05);
            w.playSound(null,getBlockPos(),net.minecraft.sound.SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,SoundCategory.PLAYERS,.7F,1.35F);
        }
    }
    /** Called by the Horn of Calling to bring an allied dragon safely beside its owner. */
    public boolean summonByHorn(ServerWorld w,ServerPlayerEntity o){
        if(!ally()||!o.getUuid().equals(owner)||stay||hasPassengers())return false;
        if(squaredDistanceTo(o)<64.0){w.spawnParticles(particle(),getX(),getY()+1.6,getZ(),16,.8,.6,.8,.05);return true;}
        boolean ok=teleportNear(w,o,true);
        if(ok){
            w.spawnParticles(ParticleTypes.CLOUD,getX(),getY()+1.2,getZ(),22,1.1,.5,1.1,.05);
            w.spawnParticles(particle(),getX(),getY()+1.6,getZ(),16,.8,.6,.8,.05);
            playSound(voice("ambient"),2.2F,1.1F);
        }
        return ok;
    }

    // ---------------------------------------------------------------- the tame dragon
    private LivingEntity foe;private boolean guardBreath,stay,waiting,settling;private int guardCooldown,biteReady,teleportRetry,noLand;private Vec3d landSpot,waitFrom,flightGoal;
    private long ownerSeenAt=Long.MIN_VALUE/2,riddenAt=Long.MIN_VALUE/2;
    private final com.aetheria.util.Tactics.Stuck walkStuck=new com.aetheria.util.Tactics.Stuck(),fightStuck=new com.aetheria.util.Tactics.Stuck();
    private final com.aetheria.util.DragonFlight.Stall flightStall=new com.aetheria.util.DragonFlight.Stall();
    public boolean staying(){return stay;}
    /** Dry, solid ground with room for the body beside the owner (either side first, then behind, then ahead, then
     *  farther out), or null: it does not come down on water, on a treetop too small for it or on its owner's head. */
    private Vec3d findLanding(ServerWorld w,PlayerEntity o){
        for(double reach:new double[]{4,6.5})for(float turn:new float[]{90,-90,180,0}){
            Vec3d side=Vec3d.fromPolar(0,o.getYaw()+turn).multiply(reach);
            var f=com.aetheria.util.MobSense.footing(w,o.getX()+side.x,o.getY()+2,o.getZ()+side.z,6,true);
            if(f==null||!w.getFluidState(f).isEmpty()||!w.getFluidState(f.down()).isEmpty())continue;
            Vec3d spot=Vec3d.ofBottomCenter(f);
            if(w.isSpaceEmpty(this,getBoundingBox().offset(spot.subtract(getPos()))))return spot;
        }
        return null;
    }
    /**
     * Brought to its owner the safe way: onto dry ground with room for its body near them, else into open air above the
     * terrain over them. Never into rock (it used to be dropped six blocks over the owner's head whatever was there,
     * and suffocated in cave ceilings), never into water. False when there is nowhere: then it is not moved at all.
     * {@code openAir} false asks for the ground beside them only.
     */
    private boolean teleportNear(ServerWorld w,PlayerEntity o,boolean openAir){
        Vec3d spot=com.aetheria.util.MobSense.beside(o,this,7);boolean air=false;
        if(spot==null&&openAir&&!w.getDimension().hasCeiling()){
            int top=w.getTopY(Heightmap.Type.MOTION_BLOCKING,o.getBlockX(),o.getBlockZ());
            Vec3d above=new Vec3d(o.getX(),Math.max(top,o.getY())+4,o.getZ());
            if(w.isChunkLoaded(net.minecraft.util.math.BlockPos.ofFloored(above))&&w.isSpaceEmpty(this,getBoundingBox().offset(above.subtract(getPos())))){spot=above;air=true;}
        }
        if(spot==null)return false;
        getNavigation().stop();setVelocity(Vec3d.ZERO);
        refreshPositionAndAngles(spot.x,spot.y,spot.z,getYaw(),0);setFlying(air);fallDistance=0;
        follow.reset();walkStuck.reset();flightStall.reset();landSpot=null;flightGoal=null;waiting=settling=false;
        return true;
    }
    /**
     * An ally at its owner's side (not told to wait, not carrying anyone) goes with them when they change worlds. One
     * that was being ridden a moment ago is left alone: a dragon flown through a portal is already being moved, rider and
     * all, by the game itself, and moving it a second time from here would leave two of it.
     */
    boolean followsAcross(ServerPlayerEntity p){
        long now=getWorld().getTime();
        return isAlive()&&!isRemoved()&&ally()&&p.getUuid().equals(owner)&&!stay&&!hasPassengers()&&!hasVehicle()&&now-ownerSeenAt<=40&&now-riddenAt>20;
    }
    /** Follows its owner into another world, onto a safe spot beside them; with none to be found it stays where it is. */
    void followAcross(ServerPlayerEntity p,ServerWorld destination){
        Vec3d spot=com.aetheria.util.MobSense.beside(p,this,7);boolean air=false;
        if(spot==null&&!destination.getDimension().hasCeiling()){
            int top=destination.getTopY(Heightmap.Type.MOTION_BLOCKING,p.getBlockX(),p.getBlockZ());
            Vec3d above=new Vec3d(p.getX(),Math.max(top,p.getY())+4,p.getZ());
            if(destination.isChunkLoaded(net.minecraft.util.math.BlockPos.ofFloored(above))&&destination.isSpaceEmpty(this,getBoundingBox().offset(above.subtract(getPos())))){spot=above;air=true;}
        }
        if(spot==null)return;
        foe=null;guardBreath=false;getNavigation().stop();
        if(teleportTo(new net.minecraft.world.TeleportTarget(destination,spot,Vec3d.ZERO,getYaw(),0,net.minecraft.world.TeleportTarget.NO_OP)) instanceof ElementalDragonEntity moved){
            moved.setFlying(air);moved.fallDistance=0;
            com.aetheria.Aetheria.LOGGER.info("[Dragon] {} followed {} to {}",moved.elementId(),p.getName().getString(),destination.getRegistryKey().getValue());
        }
    }
    /**
     * Without a rider it keeps to its owner: it walks when near, takes wing when the owner is far, high, gliding or
     * when its path goes nowhere, flies in behind them clear of trees and cliffs, and lands beside them rather than on
     * top. It turns on whatever hurts its owner or closes on them (never on players), with a breath and its bite. A stick
     * tells it to wait where it is, or to follow again.
     */
    private void tickAlly(ServerWorld w){
        if(riderCooldown>0){riderCooldown--;dataTracker.set(BREATH_CD,riderCooldown);}else if(dataTracker.get(BREATH_CD)!=0)dataTracker.set(BREATH_CD,0);
        if(guardCooldown>0)guardCooldown--;if(biteReady>0)biteReady--;if(teleportRetry>0)teleportRetry--;if(noLand>0)noLand--;
        if(getControllingPassenger() instanceof PlayerEntity rider){ownerSeenAt=riddenAt=w.getTime();waiting=settling=false;flightGoal=null;flightStall.reset();if(attack()==1)riderBreathTick(w,rider);return;}
        if(hasPassengers()){riddenAt=w.getTime();return;}
        if(age%20==0&&getHealth()<getMaxHealth())heal(1);
        var o=owner==null?null:w.getPlayerByUuid(owner);
        if(o==null||o.isSpectator()){guardBreath=false;foe=null;flightGoal=null;if(attack()!=0)begin(0);if(flying())land(w);return;}
        double d=Math.sqrt(squaredDistanceTo(o));
        if(d<48)ownerSeenAt=w.getTime();
        if(guardBreath){guardBreathTick(w,o);return;}
        if(attack()!=0)begin(0);
        if(age%10==0)foe=pickFoe(w,o);
        if(foe!=null&&(!foe.isAlive()||foe.isRemoved()||foe.squaredDistanceTo(o)>32*32||foe.squaredDistanceTo(this)>48*48))foe=null;
        if(foe!=null&&(!stay||foe.squaredDistanceTo(this)<16*16)){waiting=settling=false;flightGoal=null;flightStall.reset();fight(w,foe);return;}
        if(stay){flightGoal=null;settling=false;if(flying())land(w);else getNavigation().stop();return;}
        boolean ownerAir=o.isFallFlying()||o.getAbilities().flying;
        // Coming down because the air led nowhere: straight to the ground under it, and only then does it think again.
        if(settling){
            if(!flying()){settling=false;waiting=true;}
            else if(land(w))return;
            else settling=false; // nothing under it to stand on after all: it keeps the air
        }
        // Settled like that, it waits there instead of taking off into the same roof, until its owner is back under the
        // sky, has gone elsewhere, or has come to it.
        if(waiting&&com.aetheria.util.DragonFlight.stopsWaiting(w.isSkyVisible(o.getBlockPos().up()),waitFrom==null?99:Math.hypot(o.getX()-waitFrom.x,o.getZ()-waitFrom.z),d)){waiting=false;flightStall.reset();walkStuck.reset();}
        if(age%5==0){
            walkStuck.sample(getX(),getZ(),!flying()&&d>7,99);
            // Headway in the air, in three dimensions: hanging at the end of its flight with the owner still far counts as none.
            flightStall.sample(getX(),getY(),getZ(),flying()&&(d>12||flightGoal!=null&&flightGoal.squaredDistanceTo(getPos())>9),Integer.MAX_VALUE);
            // Chosen once and kept while it stays near its owner, so it does not chase the spot round as they turn their head.
            if(flying()&&d<14&&(landSpot==null||landSpot.squaredDistanceTo(o.getPos())>8*8))landSpot=findLanding(w,o);
        }
        if(!flying()||d>=14)landSpot=null;
        switch(com.aetheria.util.DragonFlight.follow(d,o.getY()-getY(),flying(),ownerAir,walkStuck.samples(),flightStall.samples(),landSpot!=null,waiting)){
            case TELEPORT -> {
                // Already over its owner's head (they are under a roof, or deep below): the open air has brought it as
                // near as it can, so only a place on the ground beside them is worth a teleport.
                boolean overhead=Math.hypot(o.getX()-getX(),o.getZ()-getZ())<10;
                if(teleportRetry<=0&&teleportNear(w,o,!overhead))break;
                // Nowhere safe beside them yet: look again in five seconds. Meanwhile it keeps after them on the wing,
                // or comes down and waits where it is when the air leads nowhere.
                if(teleportRetry<=0)teleportRetry=100;
                if(overhead||flightStall.samples()>=com.aetheria.util.DragonFlight.FLIGHT_STUCK){if(flying()||!waiting)settle(w,o);else getNavigation().stop();}
                else flyAfter(w,o,d,ownerAir);
            }
            case FLY -> flyAfter(w,o,d,ownerAir);
            case LAND -> {
                flightGoal=landSpot.add(0,2,0);
                if(Math.hypot(landSpot.x-getX(),landSpot.z-getZ())>2.5)flyToward(flightGoal,.45);else{flightGoal=null;land(w);}
            }
            case HOVER -> {
                flightGoal=null;
                // No landing beside an owner who is under a roof (a tunnel, a house): it cannot join them, so it comes
                // down where it is and waits there rather than beating its wings over the roof all day.
                if(!w.isSkyVisible(o.getBlockPos().up())&&w.getDimension().hasSkyLight()&&!w.getDimension().hasCeiling()){settle(w,o);break;}
                // Nothing to stand on near them in the open (water, a treetop, a spire): it holds the air beside them, low and slow.
                Vec3d at=o.getPos().add(Vec3d.fromPolar(0,o.getYaw()+90).multiply(5)).add(0,4,0);
                if(at.squaredDistanceTo(getPos())>4)flyToward(at,.4);else setVelocity(getVelocity().multiply(.8));
            }
            case SETTLE -> settle(w,o);
            case WALK -> {flightGoal=null;follow.chase(this,o,1.1);}
            case STAY -> {flightGoal=null;getNavigation().stop();}
        }
    }
    /** Follows on the wing: in behind its owner, clear of the terrain in the open, level with them under a roof. */
    private void flyAfter(ServerWorld w,PlayerEntity o,double d,boolean ownerAir){
        if(!flying()){setFlying(true);addVelocity(0,.6,0);}
        walkStuck.reset();follow.reset();waiting=settling=false;
        Vec3d at=o.getPos().add(Vec3d.fromPolar(0,o.getYaw()).multiply(-6)).add(0,ownerAir?2:5,0);
        flightGoal=new Vec3d(at.x,cruiseY(w,at,o.getPos(),3),at.z);
        // Owner out in the open and the dragon under a canopy or a ledge: out through the nearest gap first.
        if(w.isSkyVisible(o.getBlockPos().up()))flyOpen(w,flightGoal,d>30?1:.6);else flyToward(flightGoal,d>30?1:.6);
    }
    /** The air leads nowhere: it comes down where it is (see {@code settling} in tickAlly) and waits for its owner there. */
    private void settle(ServerWorld w,PlayerEntity o){
        waitFrom=o.getPos();flightGoal=null;flightStall.reset();getNavigation().stop();
        if(flying())settling=true;else waiting=true;
    }
    /**
     * Height to fly at toward a point. In the open, the point's own height kept {@code clearance} above the terrain
     * there. Under a roof (a cave, a hall, the whole Nether) the heightmap is the roof itself, and aiming above it pinned
     * the dragon to the ceiling: there it holds the wanted height between the floor and the ceiling measured at
     * {@code anchor}, a place known to be free (its owner, its prey, its nest).
     */
    private double cruiseY(ServerWorld w,Vec3d at,Vec3d anchor,double clearance){
        int top=w.getTopY(Heightmap.Type.MOTION_BLOCKING,MathHelper.floor(at.x),MathHelper.floor(at.z));
        boolean roofed=w.getDimension().hasCeiling()||getY()<top-1&&!w.isSkyVisible(getBlockPos().up(3));
        if(!roofed)return com.aetheria.util.DragonFlight.cruise(at.y,top,clearance,false,Double.NaN,Double.NaN,getHeight());
        int reach=Math.max(4,(int)Math.ceil(at.y-anchor.y)+4);
        return com.aetheria.util.DragonFlight.cruise(at.y,top,clearance,true,anchor.y,anchor.y+1+roomAbove(w,anchor.x,anchor.y+1,anchor.z,reach),getHeight());
    }
    private Vec3d skyExit;private int skyExitAge;
    /**
     * Under a canopy or an overhang with the open sky somewhere near: the nearest place at its own level where its body
     * fits and nothing is overhead, so it flies out from under the roof instead of pressing up against the leaves. Null
     * when it is already under the sky, in a dimension with a ceiling, or no way out lies within twelve blocks. Looked
     * for once a second at most.
     */
    private Vec3d skyExit(ServerWorld w){
        if(w.getDimension().hasCeiling()||w.isSkyVisible(getBlockPos().up(3))){skyExit=null;return null;}
        if(age-skyExitAge<20&&(skyExit==null||skyExit.squaredDistanceTo(getPos())>2.25))return skyExit;
        skyExitAge=age;skyExit=null;
        for(int r=4;r<=12&&skyExit==null;r+=4)for(int i=0;i<8&&skyExit==null;i++){
            double a=i*Math.PI/4;Vec3d at=getPos().add(Math.cos(a)*r,0,Math.sin(a)*r);
            var over=net.minecraft.util.math.BlockPos.ofFloored(at.x,at.y+getHeight()+1,at.z);
            if(w.isChunkLoaded(over)&&w.isSkyVisible(over)&&com.aetheria.util.MobSense.flightRoom(this,at))skyExit=at;
        }
        return skyExit;
    }
    /** {@link #flyToward}, by way of the nearest gap in the roof when it is under one and the sky is where it is going. */
    private void flyOpen(ServerWorld w,Vec3d at,double speed){
        Vec3d exit=skyExit(w);
        flyToward(exit==null?at:exit.add(0,1,0),speed);
    }
    /** Blocks of free air straight above a point (0 when the point itself is in rock), up to {@code max}. */
    private static int roomAbove(ServerWorld w,double x,double y,double z,int max){
        var p=new net.minecraft.util.math.BlockPos.Mutable(MathHelper.floor(x),MathHelper.floor(y),MathHelper.floor(z));
        for(int i=0;i<max;i++){if(!w.getBlockState(p).getCollisionShape(w,p).isEmpty())return i;p.move(0,1,0);}
        return max;
    }
    /** Whoever hurt the owner, whatever the owner is fighting that fights back, or a monster closing on them. */
    private LivingEntity pickFoe(ServerWorld w,PlayerEntity o){
        if(validFoe(o.getAttacker(),o))return o.getAttacker();
        var b=o.getAttacking();if(b!=null&&o.age-o.getLastAttackTime()<100&&validFoe(b,o)&&hostileTo(b,o))return b;
        if(foe!=null)return foe;
        if(age%20==0)for(var m:w.getEntitiesByClass(MobEntity.class,o.getBoundingBox().expand(12),m->m.getTarget()==o&&m.isAlive()))if(validFoe(m,o))return m;
        return null;
    }
    private boolean validFoe(LivingEntity e,PlayerEntity o){
        if(e==null||e==this||!e.isAlive()||e instanceof PlayerEntity||e instanceof ElementalDragonEntity d&&!d.wild())return false;
        if(e instanceof net.minecraft.entity.passive.TameableEntity tame&&o.getUuid().equals(tame.getOwnerUuid()))return false;
        return true;
    }
    private void fight(ServerWorld w,LivingEntity f){
        double d=Math.sqrt(squaredDistanceTo(f));boolean sees=getVisibilityCache().canSee(f);
        getLookControl().lookAt(f,30,30);
        if(guardCooldown<=0&&d>4&&d<15&&sees){guardBreath=true;begin(1);guardCooldown=90;getNavigation().stop();return;}
        // Teeth do not pass through a wall: the bite needs a line to its foe.
        if(d<4.5+getWidth()*.3&&biteReady<=0&&sees){
            f.damage(getDamageSources().mobAttack(this),10);rider(f);com.aetheria.expansion.BossEffects.nova(w,f.getPos(),2,fxPalette());
            playSound(voice("ambient"),2,1.3F);biteReady=30;
        }
        if(flying()){
            Vec3d at=f.getPos().add(flat(getPos().subtract(f.getPos())).multiply(5)).add(0,f.isOnGround()?3:2,0);
            flyToward(at,.7);fightStuck.reset();
            if(noLand<=0&&f.isOnGround()&&d<7&&getY()-f.getY()<3)land(w);
        }else{
            // On foot and getting nowhere for two seconds (a ravine, a wall, a ledge): it takes wing instead of pushing
            // at it for ever, and stays up a few seconds before it tries the ground again.
            boolean stuck=age%5==0&&fightStuck.sample(getX(),getZ(),d>5,com.aetheria.util.Tactics.STUCK_SAMPLES*2);
            if(d>16||f.getY()-getY()>4||stuck){setFlying(true);addVelocity(0,.5,0);fightStuck.reset();if(stuck)noLand=60;}
            else follow.chase(this,f,1.25);
        }
    }
    /**
     * Fire, teeth and claws do not pass through stone: true when a clear line runs from the mouth (or from the eye, when
     * the mouth is pressed against a wall) to the head, the middle or the feet of the victim. Every damaging move asks.
     */
    private boolean reaches(Vec3d from,LivingEntity v){
        var w=getWorld();Vec3d eye=getEyePos();
        Vec3d[] marks={v.getEyePos(),v.getPos().add(0,v.getHeight()*.5,0),v.getPos().add(0,.2,0)};
        for(Vec3d origin:from.squaredDistanceTo(eye)<1e-4?new Vec3d[]{eye}:new Vec3d[]{from,eye})
            for(Vec3d mark:marks)if(w.raycast(new net.minecraft.world.RaycastContext(origin,mark,net.minecraft.world.RaycastContext.ShapeType.COLLIDER,net.minecraft.world.RaycastContext.FluidHandling.NONE,this)).getType()==net.minecraft.util.hit.HitResult.Type.MISS)return true;
        return false;
    }
    /** The ally's breath: aimed at its foe through the wind-up, then committed, and it only burns what is hostile to the owner. */
    private void guardBreathTick(ServerWorld w,PlayerEntity o){
        int t=attackTicks++;
        if(flying())setVelocity(getVelocity().multiply(.7));else getNavigation().stop();
        Vec3d mouth=getPos().add(0,getHeight()*.7,0).add(Vec3d.fromPolar(0,getYaw()).multiply(3.5));
        if(t<16&&foe!=null&&foe.isAlive()){breathDir=foe.getPos().add(0,foe.getHeight()*.5,0).subtract(mouth).normalize();}
        if(breathDir.lengthSquared()<.5){guardBreath=false;begin(0);return;}
        Vec3d dir=breathDir;
        float yaw=(float)(MathHelper.atan2(dir.z,dir.x)*180/Math.PI)-90;setYaw(MathHelper.stepUnwrappedAngleTowards(getYaw(),yaw,8));bodyYaw=headYaw=getYaw();
        if(t==0)playSound(voice("hurt"),4,.7F);
        if(t<16){if(t%4==0)w.spawnParticles(particle(),mouth.x,mouth.y,mouth.z,4,.3,.3,.3,.02);return;}
        if(t<40){
            if((t-16)%3==0)com.aetheria.expansion.BossEffects.cone(w,mouth,mouth.add(dir.multiply(15)),15*Math.sqrt(1-.86*.86)*.8,fxPalette(),t>=37?3:5);
            if(t%6==0)for(var v:w.getEntitiesByClass(LivingEntity.class,getBoundingBox().expand(16),v->v!=this&&v!=o&&v.isAlive()&&hostileTo(v,o))){
                Vec3d to=v.getPos().add(0,v.getHeight()*.5,0).subtract(mouth);
                if(to.length()<15&&to.normalize().dotProduct(dir)>.86&&reaches(mouth,v)){v.damage(getDamageSources().mobAttack(this),7);rider(v);}
            }
            if(t%10==0)com.aetheria.registry.ModSounds.play(w,mouth,BREATH_SOUNDS[element()],SoundCategory.NEUTRAL,2,.8F);
            return;
        }
        guardBreath=false;begin(0);breathDir=Vec3d.ZERO;
    }

    /**
     * Comes down on the solid ground actually under it. The old test read the heightmap, which is the roof wherever there
     * is one (a cave, a hall, the Nether: it folded its wings in mid-air) and the surface of the sea over open water
     * (it folded them there too, sank, and walked the bottom until it drowned). False when there is nothing to stand on
     * within reach: then it holds the air.
     */
    private boolean land(ServerWorld w){
        double floor=floorBelow(w,24);
        if(Double.isNaN(floor)){setVelocity(getVelocity().multiply(.8));return false;}
        // Its belly on a ledge counts as down even when the column under its middle goes on falling away.
        if(getY()-floor>1.5&&!isOnGround())setVelocity(getVelocity().multiply(.8).add(0,-.12,0));else setFlying(false);
        return true;
    }
    /** Top of the first solid block under the body within {@code depth} blocks, or negative infinity when it is simply
     *  higher up than that (it keeps coming down and looks again). NaN when there is nothing to land on: lava first
     *  (unless it is proof against fire), more than a block of water first (the tide dragon lands in the sea as it always
     *  has: for it the water's surface is the floor), or an empty column over the void. */
    private double floorBelow(ServerWorld w,int depth){
        var p=new net.minecraft.util.math.BlockPos.Mutable(getBlockX(),MathHelper.floor(getY()+.5),getBlockZ());int wet=0;
        for(int i=0;i<=depth&&p.getY()>=w.getBottomY();i++){
            var s=w.getBlockState(p);var fluid=s.getFluidState();
            if(fluid.isIn(net.minecraft.registry.tag.FluidTags.LAVA)&&!isFireImmune())return Double.NaN;
            if(fluid.isIn(net.minecraft.registry.tag.FluidTags.WATER)){if(element()==5)return p.getY()+1;if(++wet>1)return Double.NaN;}
            var shape=s.getCollisionShape(w,p);
            if(!shape.isEmpty())return p.getY()+shape.getMax(net.minecraft.util.math.Direction.Axis.Y);
            p.move(0,-1,0);
        }
        return p.getY()<w.getBottomY()||w.getTopY(Heightmap.Type.MOTION_BLOCKING,getBlockX(),getBlockZ())<=w.getBottomY()?Double.NaN:Double.NEGATIVE_INFINITY;
    }
    private int steerTicks;private Vec3d steerTo;
    /**
     * Steers its flight toward a point. Every third tick the way ahead is read with the body's own box
     * ({@link com.aetheria.util.MobSense#flightSteer}): over an obstacle while there is sky above it, else round the freer
     * side, else under it, else back the way it came. It used to know one answer, climb, and so ground itself against
     * every cave roof, overhang and canopy it met.
     */
    private void flyToward(Vec3d at,double speed){
        Vec3d d=at.subtract(getPos());if(d.lengthSquared()<1)return;
        if((age+getId())%3==0){
            Vec3d way=com.aetheria.util.MobSense.flightSteer(this,at,orbitDir>=0?1:-1);
            if(way!=null){steerTo=way;steerTicks=6;}
        }
        Vec3d aim=d;
        if(steerTicks>0&&steerTo!=null){steerTicks--;Vec3d s=steerTo.subtract(getPos());if(s.lengthSquared()>.25)aim=s;}
        Vec3d v=getVelocity().multiply(.85).add(aim.normalize().multiply(speed*.15));
        // Still rubbing against something with no detour chosen: slide up it, but only while there is room overhead.
        if(horizontalCollision&&steerTicks<=0&&com.aetheria.util.MobSense.flightRoom(this,getPos().add(0,1.5,0)))v=new Vec3d(v.x*.6,Math.max(v.y,.28),v.z*.6);
        setVelocity(v);
        float yaw=(float)(MathHelper.atan2(aim.z,aim.x)*180/Math.PI)-90;setYaw(MathHelper.stepUnwrappedAngleTowards(getYaw(),yaw,6));bodyYaw=headYaw=getYaw();
    }
    private static Vec3d flat(Vec3d v){Vec3d f=v.multiply(1,0,1);return f.lengthSquared()<1e-6?new Vec3d(0,0,1):f.normalize();}

    // ---------------------------------------------------------------- the wild dragon
    /** Where it was found: it perches here, patrols the sky above it and defends it. */
    private net.minecraft.util.math.BlockPos nest;
    private boolean patrolling,fled;private int restTicks=300,move,lastMove,airTicks,fleeTicks,biteT,groundSince;private double patrolAngle,orbitDir=1;private float groundHp;
    private final com.aetheria.util.Tactics.Stillness still=new com.aetheria.util.Tactics.Stillness();
    private final com.aetheria.util.Tactics.Stuck groundStuck=new com.aetheria.util.Tactics.Stuck();
    /** Ticks without a line to its prey: while circling, during a breath, on the ground. */
    private int blind,breathBlind,groundBlind;
    /** While positive, the last landing found nothing to bite: it does not land again just to stand on a roof. */
    private int futile;
    /** The breath it gives from the ground at prey it can see but not reach (-1: none under way), and its cooldown. */
    private int groundBreathT=-1,groundBreathReady;private boolean groundEngaged;
    private double orbitLift;
    private final com.aetheria.util.DragonFlight.Stall orbitStall=new com.aetheria.util.DragonFlight.Stall();
    /** Ends the move and takes up the circle again from where it now is, instead of cutting across to wherever the
     *  circle's clock had run on to while it was diving or on the ground. */
    private void endMove(){
        move=0;begin(0);biteT=0;groundBreathT=-1;breathBlind=0;
        var t=getTarget();if(t!=null)orbit=Math.atan2(getZ()-t.getZ(),getX()-t.getX());
    }
    private static boolean prey(Object e){return e instanceof PlayerEntity pl&&!pl.isCreative()&&!pl.isSpectator();}

    private void tickWild(ServerWorld w){
        if(nest==null)nest=getBlockPos();
        var t=getTarget();
        if(!(t instanceof PlayerEntity p)||!p.isAlive()||p.isCreative()||p.isSpectator()||squaredDistanceTo(p)>80*80){
            if(t!=null||move!=0){setTarget(null);endMove();fleeTicks=0;}
            // Wakes for anyone who comes near, and for intruders at its nest even while it is out on patrol.
            var near=w.getClosestPlayer(getX(),getY(),getZ(),28,ElementalDragonEntity::prey);
            if(near==null&&age%10==0){Vec3d n=Vec3d.ofCenter(nest);near=w.getClosestPlayer(n.x,n.y,n.z,36,ElementalDragonEntity::prey);}
            if(near!=null){
                setTarget(near);setFlying(true);addVelocity(0,.8,0);playSound(voice("ambient"),4,.8F);airTicks=0;cooldown=50;still.reset();
                orbit=Math.atan2(getZ()-near.getZ(),getX()-near.getX());blind=0;futile=0;orbitLift=0;orbitStall.reset();return;
            }
            if(getHealth()>=getMaxHealth())fled=false;
            idle(w);
            return;
        }
        if(!flying()&&move!=4){setFlying(true);addVelocity(0,.6,0);}
        airTicks=flying()?airTicks+1:0;
        int camp=still.update(p.getX(),p.getY(),p.getZ(),1);
        float hp=getHealth()/getMaxHealth();
        if(futile>0)futile--;if(groundBreathReady>0)groundBreathReady--;
        if(fleeTicks>0){flee(w,p);return;}
        if(move==0&&com.aetheria.util.Tactics.dragonFlees(hp,fled)){fled=true;fleeTicks=200;playSound(voice("hurt"),4,.5F);return;}
        switch(move){
            case 1 -> {breath(w,p);return;}
            case 2 -> {dive(w,p);return;}
            case 3 -> {strafeRun(w,p);return;}
            case 4 -> {groundFight(w,p);return;}
            default -> {}
        }
        // Circles its prey high and wide, clear of the terrain (and, under a roof or in the Nether, of the ceiling: the
        // heightmap there is the roof, and aiming seven blocks above it used to pin the dragon to the rock). Prey it
        // has no line to is circled lower and closer, to look under whatever hides them.
        boolean sees=getVisibilityCache().canSee(p);blind=sees?0:blind+1;
        orbit+=.025*orbitDir;
        double radius=com.aetheria.util.DragonFlight.orbitRadius(blind);
        Vec3d at=new Vec3d(p.getX()+Math.cos(orbit)*radius,p.getY()+com.aetheria.util.DragonFlight.orbitHeight(blind)+Math.sin(orbit*2)*2+orbitLift,p.getZ()+Math.sin(orbit)*radius);
        flyOpen(w,new Vec3d(at.x,cruiseY(w,at,p.getPos(),7),at.z),.75);
        if(horizontalCollision&&age%20==0)orbitDir=-orbitDir;
        // Wedged for two seconds (a narrow valley, the lip of an overhang): the other way round, and up out of it.
        if(age%5==0&&orbitStall.sample(getX(),getY(),getZ(),true,8)){orbitStall.reset();orbitDir=-orbitDir;orbitLift=8;}
        if(orbitLift>0)orbitLift=Math.max(0,orbitLift-.05);
        getLookControl().lookAt(p,30,30);
        if(--cooldown<=0){
            int floor=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,p.getBlockX(),p.getBlockZ());
            boolean grounded=p.isOnGround()||p.getY()-floor<2.5;
            // "No open sky over them" only means cover where there is a sky: in the Nether (and the End) it is true of
            // everyone always, and the dragon there never used its breath or its strafing run, only its feet.
            boolean sky=w.getDimension().hasSkyLight()&&!w.getDimension().hasCeiling();
            boolean sheltered=!sees||sky&&!w.isSkyVisible(p.getBlockPos().up());
            int m=com.aetheria.util.Tactics.dragonAttack(Math.hypot(p.getX()-getX(),p.getZ()-getZ()),getY()-p.getY(),grounded,sheltered,hp,airTicks,lastMove,random.nextDouble());
            // It does not land twice running on the roof of the same hole, nor in water it would have to wade.
            m=com.aetheria.util.DragonFlight.wildMove(m,futile>0,sees,dryLanding(w,p));
            // Someone standing still under it gets the next pass sooner.
            cooldown=(hp<.5F?50:70)+random.nextInt(40)-(camp>=com.aetheria.util.Tactics.CAMPING?25:0);
            if(m==0){cooldown=30;return;} // nothing worth doing from here: it keeps circling, lower and closer
            move=lastMove=m;attackTicks=0;breathBlind=0;
            switch(m){case 2->{begin(2);diveFrom=getPos();}case 4->{begin(0);groundHp=getHealth();groundStuck.reset();groundBlind=0;groundEngaged=false;groundBreathT=-1;}default->begin(1);}
            attackTicks=0;
        }
    }
    /** Where it would come down to fight on foot is ground, not open water (the tide dragon does not mind). */
    private boolean dryLanding(ServerWorld w,PlayerEntity p){
        if(element()==5||w.getDimension().hasCeiling())return true;
        Vec3d spot=p.getPos().add(flat(getPos().subtract(p.getPos())).multiply(5));
        var top=new net.minecraft.util.math.BlockPos(MathHelper.floor(spot.x),w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,MathHelper.floor(spot.x),MathHelper.floor(spot.z))-1,MathHelper.floor(spot.z));
        return w.getFluidState(top).isEmpty();
    }
    /** Out of a fight: perched at its nest healing, now and then a long patrol circling the sky above its territory. */
    private void idle(ServerWorld w){
        if(age%30==0&&getHealth()<getMaxHealth())heal(patrolling?1:2);
        if(--restTicks<=0){patrolling=!patrolling;restTicks=patrolling?500+random.nextInt(400):800+random.nextInt(900);if(patrolling){setFlying(true);addVelocity(0,.6,0);patrolAngle=Math.atan2(getZ()-nest.getZ(),getX()-nest.getX());}}
        Vec3d home=Vec3d.ofBottomCenter(nest);
        if(patrolling){
            patrolAngle+=.012;
            Vec3d at=home.add(Math.cos(patrolAngle)*22,18,Math.sin(patrolAngle)*22);
            flyOpen(w,new Vec3d(at.x,cruiseY(w,at,home,18),at.z),.45);
            return;
        }
        double away=Math.hypot(home.x-getX(),home.z-getZ());
        if(away>4){if(!flying()){setFlying(true);addVelocity(0,.5,0);}flyToward(home.add(0,Math.min(8,away*.4)+1,0),.5);}
        else if(flying())land(w);
    }
    /** Badly hurt once, it breaks off: high and away on the far side of its prey, gathering strength, then back in. */
    private void flee(ServerWorld w,PlayerEntity p){
        if(--fleeTicks==0){cooldown=15;playSound(voice("ambient"),4,.6F);}
        Vec3d away=flat(getPos().subtract(p.getPos()));
        Vec3d at=p.getPos().add(away.multiply(40)).add(0,26,0);
        flyOpen(w,new Vec3d(at.x,cruiseY(w,at,getPos(),4),at.z),.8);
        if(age%10==0&&getHealth()<getMaxHealth()*.45F)heal(4);
        getLookControl().lookAt(p,30,30);
    }

    private Vec3d runDir=Vec3d.ZERO,runFrom=Vec3d.ZERO;private double runFloor;
    private static final int RUN_WARN=20,RUN_END=58;private static final double RUN_LEN=36,RUN_HALF=2.5;
    /** A strafing run: it lines up, the lane through its prey is warned on the ground, then it sweeps along it low,
     *  breathing down. The lane is fixed when the run starts; the flame only burns inside it, just behind the mouth. */
    private void strafeRun(ServerWorld w,PlayerEntity p){
        int t=attackTicks++;
        if(t==0){
            runDir=flat(p.getPos().subtract(getPos()));runFloor=p.getY();
            runFrom=new Vec3d(getX(),runFloor+.1,getZ()).add(runDir.multiply(3));
            com.aetheria.expansion.BossEffects.lane(w,runFrom,runFrom.add(runDir.multiply(RUN_LEN)),RUN_HALF,fxPalette(),RUN_WARN);
            playSound(voice("hurt"),4,.7F);
        }
        float yaw=(float)(MathHelper.atan2(runDir.z,runDir.x)*180/Math.PI)-90;setYaw(MathHelper.stepUnwrappedAngleTowards(getYaw(),yaw,10));bodyYaw=headYaw=getYaw();
        double speed=t<RUN_WARN?.3:.85,vy=MathHelper.clamp((runFloor+7-getY())*.15,-.45,.3);
        setVelocity(runDir.x*speed,vy,runDir.z*speed);
        if(horizontalCollision&&t>2){endMove();return;}
        if(t>=RUN_WARN&&t<RUN_END){
            Vec3d mouth=getPos().add(0,getHeight()*.5,0).add(runDir.multiply(3)),down=runDir.multiply(.6).add(0,-1,0).normalize();
            if(t%3==0)com.aetheria.expansion.BossEffects.cone(w,mouth,mouth.add(down.multiply(8)),2.4,fxPalette(),5);
            if(t%2==0)for(int i=1;i<=6;i++){Vec3d at=mouth.add(down.multiply(i*1.2));w.spawnParticles(particle(),at.x,at.y,at.z,2,.2*i,.15,.2*i,.02);}
            if(t%6==0){
                double along=getPos().subtract(runFrom).dotProduct(runDir);
                for(var v:w.getPlayers(v->!v.isCreative()&&!v.isSpectator()&&v.isAlive())){
                    Vec3d rel=v.getPos().subtract(runFrom);double a=rel.dotProduct(runDir),side=rel.subtract(runDir.multiply(a)).multiply(1,0,1).length();
                    // The flame comes down from the mouth: a roof over the lane keeps it off whoever stands under it.
                    if(a>=0&&a<=RUN_LEN&&side<RUN_HALF&&a>along-3&&a<along+7&&Math.abs(v.getY()-runFloor)<4&&reaches(mouth,v)){v.damage(getDamageSources().mobAttack(this),5);rider(v);}
                }
            }
            if(t%10==0)com.aetheria.registry.ModSounds.play(w,mouth,BREATH_SOUNDS[element()],SoundCategory.HOSTILE,2,.8F);
            return;
        }
        if(t>=RUN_END)endMove();
    }
    /** Its prey hides under cover or keeps to the ground: it lands beside them and fights on foot, with a warned bite,
     *  until they get away, climb out of reach, hurt it enough, or it has stayed down long enough. */
    private void groundFight(ServerWorld w,PlayerEntity p){
        int t=attackTicks++;
        if(flying()){
            Vec3d spot=p.getPos().add(flat(getPos().subtract(p.getPos())).multiply(5));
            // In the open it comes down on the surface near its prey. Where the heightmap is a ceiling (the Nether) the
            // floor is looked for at the prey's own level: it used to "arrive" at the roof at once and fall out of the air.
            double gy;
            if(w.getDimension().hasCeiling()){var f=com.aetheria.util.MobSense.footing(w,spot.x,p.getY()+2,spot.z,6);gy=f==null?p.getY():f.getY();}
            else gy=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,MathHelper.floor(spot.x),MathHelper.floor(spot.z));
            // It comes in a little above the spot and then straight down onto whatever is really under it, so a bump
            // or a slope beside the spot no longer leaves it hovering there with "no way down".
            double out=Math.hypot(spot.x-getX(),spot.z-getZ());boolean down=isOnGround();
            if(out>4)flyToward(new Vec3d(spot.x,gy+3,spot.z),.6);
            else if(!down){
                double floor=floorBelow(w,16);
                if(Double.isNaN(floor)){if(t>60){futile=400;endMove();}return;} // water, lava or nothing under the spot
                if(getY()-floor>1.5)setVelocity(getVelocity().multiply(.8).add(0,-.14,0));else down=true;
            }
            if(down){setFlying(false);setVelocity(getVelocity().multiply(.3,0,.3));groundSince=t;groundBlind=0;w.spawnParticles(ParticleTypes.CLOUD,getX(),getY()+.2,getZ(),20,1.4,.1,1.4,.03);playSound(voice("ambient"),3,.9F);}
            else if(t>140){futile=400;endMove();} // no way down: not tried again at once
            return;
        }
        getLookControl().lookAt(p,30,30);if(biteReady>0)biteReady--;
        double d=Math.hypot(p.getX()-getX(),p.getZ()-getZ());
        // A breath from the ground, at prey in plain sight that it cannot reach (see below).
        if(groundBreathT>=0){
            getNavigation().stop();
            if(breathStep(w,p,groundBreathT++,true)!=0){groundBreathT=-1;groundBreathReady=120;dataTracker.set(ATTACK,0);}
            return;
        }
        if(biteT>0){
            int k=biteT++;getNavigation().stop();
            if(k==1){breathDir=flat(p.getPos().subtract(getPos()));com.aetheria.expansion.BossEffects.wedge(w,getPos(),getPos().add(breathDir),6.5,Math.acos(.4),fxPalette(),12);
                // the jaw opens on the client 1.6 s into a "dive": back-date it so the bite lands as the jaw snaps
                dataTracker.set(ATTACK,2);dataTracker.set(ATTACK_START,w.getTime()-20);}
            if(k==13){
                for(var v:w.getPlayers(v->!v.isCreative()&&!v.isSpectator()&&v.isAlive())){Vec3d to=v.getPos().subtract(getPos());
                    if(to.multiply(1,0,1).length()<6.5&&Math.abs(to.y)<3&&flat(to).dotProduct(breathDir)>.4&&reaches(getEyePos(),v)){v.damage(getDamageSources().mobAttack(this),11);rider(v);v.takeKnockback(.9,getX()-v.getX(),getZ()-v.getZ());}}
                com.aetheria.expansion.BossEffects.nova(w,getPos().add(breathDir.multiply(4)),2.5,fxPalette());playSound(voice("hurt"),3,1.2F);
            }
            if(k>=24){biteT=0;biteReady=18;dataTracker.set(ATTACK,0);}
            return;
        }
        boolean sees=getVisibilityCache().canSee(p);groundBlind=sees?0:groundBlind+1;
        boolean stuck=t%5==0&&groundStuck.sample(getX(),getZ(),d>6,6);
        // Prey in plain sight in a hole too small for a dragon is not safe there: it is breathed on from the ground,
        // with the same warned, outrunnable cone as in the air (and the same need of a clear line).
        if(com.aetheria.util.DragonFlight.groundBreath(d,sees,groundBreathReady,groundStuck.samples())){
            groundBreathT=0;groundEngaged=true;breathBlind=0;getNavigation().stop();
            dataTracker.set(ATTACK,1);dataTracker.set(ATTACK_START,w.getTime());return;
        }
        // It also leaves when it has had no sight of them for three seconds: it does not sit on the roof of their
        // hole waiting to be shot, and it remembers the landing was for nothing.
        if(com.aetheria.util.DragonFlight.leavesGround(t-groundSince,d,p.getY()-getY()>4&&!p.isOnGround(),getHealth()<groundHp-getMaxHealth()*.12F,stuck,groundBlind)){
            if(!groundEngaged)futile=400;
            setFlying(true);addVelocity(0,.9,0);velocityModified=true;endMove();return;
        }
        if(d<6&&biteReady<=0&&sees){biteT=1;groundEngaged=true;}
        else follow.chase(this,p,1.25);
    }

    /** Spell palette (BossEffects) per element: frost, fire, bone, bog, storm, tide, crystal, shadow, verdant, sand. */
    private static final int[] FX={5,1,7,3,6,2,0,4,3,7};
    public int fxPalette(){return FX[element()];}
    private Vec3d breathDir=Vec3d.ZERO;
    private static final double BREATH_COS=.86,BREATH_REACH=16;
    /** A cone of the dragon's element, telegraphed by a roar, an open jaw and a flickering line to its prey; the dragon
     *  hangs in the air while it breathes. The cone is aimed when the breath starts and then only drifts after its prey,
     *  slower than a player can run, so it can be outpaced. */
    private void breath(ServerWorld w,PlayerEntity p){
        int done=breathStep(w,p,attackTicks++,false);
        if(done==0)return;
        endMove();
        // Cut short because its prey got stone between them: it does not wait out the usual pause, it thinks again.
        if(done==2)cooldown=Math.min(cooldown,25);
    }
    /**
     * One tick of the breath, {@code t} ticks in; in the air it hangs still, on the ground it stands. Returns 0 while it
     * goes on, 1 when it has run its course, 2 when it was cut short: the breath needs a clear line (it used to burn
     * straight through walls and roofs), and after {@link com.aetheria.util.DragonFlight#BREATH_BLIND} ticks without
     * one the dragon stops spending fire on a wall.
     */
    private int breathStep(ServerWorld w,PlayerEntity p,int t,boolean grounded){
        if(grounded)getNavigation().stop();else setVelocity(getVelocity().multiply(.7));
        Vec3d mouth=getPos().add(0,getHeight()*.7,0).add(Vec3d.fromPolar(0,getYaw()).multiply(3));
        breathBlind=reaches(mouth,p)?0:breathBlind+1;
        if(com.aetheria.util.DragonFlight.abortsBreath(breathBlind))return 2;
        Vec3d want=p.getEyePos().subtract(mouth).normalize();
        if(t<16||breathDir.lengthSquared()<.5)breathDir=want;else breathDir=breathDir.lerp(want,.05).normalize();
        Vec3d dir=breathDir;
        float yaw=(float)(MathHelper.atan2(dir.z,dir.x)*180/Math.PI)-90;setYaw(MathHelper.stepUnwrappedAngleTowards(getYaw(),yaw,8));bodyYaw=headYaw=getYaw();
        if(t==0)playSound(voice("hurt"),4,.6F);
        if(t==0||t==8)com.aetheria.expansion.BossEffects.laser(w,mouth,p.getEyePos(),fxPalette(),16-t);
        if(t<16){if(t%4==0)w.spawnParticles(particle(),mouth.x,mouth.y,mouth.z,4,.3,.3,.3,.02);return 0;}
        if(t<46){
            if((t-16)%3==0)com.aetheria.expansion.BossEffects.cone(w,mouth,mouth.add(dir.multiply(BREATH_REACH)),BREATH_REACH*Math.sqrt(1-BREATH_COS*BREATH_COS)*.8,fxPalette(),t>=43?3:5);
            if(t%2==0)for(int i=1;i<=12;i+=2){Vec3d at=mouth.add(dir.multiply(i*1.3));double spread=.15*i;w.spawnParticles(particle(),at.x,at.y,at.z,2,spread,spread,spread,.02);}
            if(t%6==0)for(var victim:w.getPlayers(v->!v.isCreative()&&!v.isSpectator())){
                Vec3d to=victim.getEyePos().subtract(mouth);double dist=to.length();
                if(dist<BREATH_REACH&&to.normalize().dotProduct(dir)>BREATH_COS&&reaches(mouth,victim)){victim.damage(getDamageSources().mobAttack(this),5);rider(victim);}
            }
            if(t%10==0)com.aetheria.registry.ModSounds.play(w,mouth,BREATH_SOUNDS[element()],SoundCategory.HOSTILE,2,.8F);
            return 0;
        }
        return 1;
    }

    /** The same cone as the wild breath, aimed where the rider looks, and it only burns what is hostile. */
    private void riderBreathTick(ServerWorld w,PlayerEntity rider){
        int t=attackTicks++;
        Vec3d dir=rider.getRotationVector();
        Vec3d mouth=getPos().add(0,getHeight()*.7,0).add(Vec3d.fromPolar(0,getYaw()).multiply(3.5));
        if(t==0)playSound(voice("hurt"),4,.7F);
        if(t<16){if(t%4==0)w.spawnParticles(particle(),mouth.x,mouth.y,mouth.z,4,.3,.3,.3,.02);return;}
        if(t<46){
            if((t-16)%3==0)com.aetheria.expansion.BossEffects.cone(w,mouth,mouth.add(dir.multiply(17)),17*Math.sqrt(1-.84*.84)*.8,fxPalette(),t>=43?3:5);
            if(t%2==0)for(int i=1;i<=12;i+=2){Vec3d at=mouth.add(dir.multiply(i*1.3));double spread=.15*i;w.spawnParticles(particle(),at.x,at.y,at.z,2,spread,spread,spread,.02);}
            if(t%6==0)for(var victim:w.getEntitiesByClass(LivingEntity.class,getBoundingBox().expand(18),v->v!=this&&v!=rider&&v.isAlive()&&(hostileTo(v,rider)||v instanceof net.minecraft.server.network.ServerPlayerEntity other&&rider instanceof net.minecraft.server.network.ServerPlayerEntity sp&&com.aetheria.util.AbilityTargets.valid(sp,other)))){
                Vec3d to=victim.getPos().add(0,victim.getHeight()*.5,0).subtract(mouth);double dist=to.length();
                if(dist<17&&to.normalize().dotProduct(dir)>.84&&reaches(mouth,victim)){victim.damage(getDamageSources().mobAttack(this),8);rider(victim);}
            }
            if(t%10==0)com.aetheria.registry.ModSounds.play(w,mouth,BREATH_SOUNDS[element()],SoundCategory.PLAYERS,2,.8F);
            return;
        }
        begin(0);
    }
    private static boolean hostileTo(LivingEntity v,PlayerEntity rider){
        if(v instanceof PlayerEntity)return false;
        if(v instanceof ElementalDragonEntity d)return d.wild();
        if(v instanceof net.minecraft.entity.mob.Monster)return true;
        return v instanceof MobEntity m&&m.getTarget()==rider;
    }

    private void rider(LivingEntity v){
        switch(element()){
            case 0->v.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,60,1));
            case 1->v.setOnFireFor(4);
            case 2->v.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER,60,0));
            case 3->v.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON,80,0));
            case 4->{if(random.nextInt(3)==0){var l=EntityType.LIGHTNING_BOLT.create(getWorld());if(l!=null){l.refreshPositionAfterTeleport(v.getPos());getWorld().spawnEntity(l);}}}
            case 5->v.addVelocity(getRotationVector().multiply(.8).add(0,.3,0));
            case 6->{v.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING,100,0));v.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS,80,0));}
            case 7->{v.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS,80,0));v.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS,60,0));}
            case 8->v.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,40,3)); // roots hold the target in place
            default->{v.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS,40,0));v.addStatusEffect(new StatusEffectInstance(StatusEffects.HUNGER,100,1));}
        }
    }

    /** Pull up, then a steep dive at the target and a bite; the dragon climbs away afterwards. */
    private void dive(ServerWorld w,PlayerEntity p){
        int t=attackTicks++;
        if(t<14){setVelocity(getVelocity().multiply(.8).add(0,.08,0));if(t==0)playSound(voice("ambient"),4,1.2F);return;}
        if(t<44){
            flyToward(p.getPos().add(0,1,0),1.6);
            // The bite needs a line to its prey: a dive at someone under a roof ends against the roof, not through it.
            if(squaredDistanceTo(p)<5*5&&reaches(getEyePos(),p)){
                p.damage(getDamageSources().mobAttack(this),12);rider(p);com.aetheria.expansion.BossEffects.nova(w,p.getPos(),3,fxPalette());
                p.takeKnockback(1.2,getX()-p.getX(),getZ()-p.getZ());
                attackTicks=44;
            }
            return;
        }
        if(t<60){setVelocity(getVelocity().multiply(.9).add(0,.12,0));return;}
        endMove();
    }

    public ParticleEffect particle(){
        return switch(element()){case 0->ParticleTypes.SNOWFLAKE;case 1->ParticleTypes.FLAME;case 2->ParticleTypes.ASH;case 3->ParticleTypes.SNEEZE;case 4->ParticleTypes.ELECTRIC_SPARK;case 5->ParticleTypes.BUBBLE_POP;case 6->ParticleTypes.END_ROD;case 7->ParticleTypes.LARGE_SMOKE;case 8->ParticleTypes.CHERRY_LEAVES;default->ParticleTypes.WHITE_ASH;};
    }

    /** Each element has its own voice (creature.dragon_<element>.*); the shared dragon voice is only a fallback. */
    private SoundEvent voice(String kind){var own=com.aetheria.registry.ModSounds.creature("dragon_"+ELEMENTS[Math.floorMod(element(),ELEMENTS.length)],kind);return own!=null?own:DragonSounds.event(kind);}
    @Override protected SoundEvent getAmbientSound(){return wild()&&getTarget()==null?null:voice("ambient");}
    @Override protected SoundEvent getHurtSound(DamageSource source){return voice("hurt");}
    @Override protected SoundEvent getDeathSound(){return voice("death");}
    @Override protected float getSoundVolume(){return 3;}
    @Override public float getSoundPitch(){return super.getSoundPitch()*new float[]{1.05F,.85F,.95F,.9F,1F,.95F,1.15F,.8F,1F,.9F}[element()];}

    @Override protected void dropLoot(DamageSource source,boolean causedByPlayer){
        super.dropLoot(source,causedByPlayer);
        var drops=switch(element()){
            case 0->new net.minecraft.item.Item[]{net.minecraft.item.Items.BLUE_ICE,net.minecraft.item.Items.DIAMOND};
            case 1->new net.minecraft.item.Item[]{net.minecraft.item.Items.BLAZE_ROD,net.minecraft.item.Items.NETHERITE_SCRAP};
            case 2->new net.minecraft.item.Item[]{net.minecraft.item.Items.BONE_BLOCK,net.minecraft.item.Items.WITHER_SKELETON_SKULL};
            case 3->new net.minecraft.item.Item[]{net.minecraft.item.Items.SLIME_BALL,net.minecraft.item.Items.EMERALD};
            case 4->new net.minecraft.item.Item[]{net.minecraft.item.Items.LIGHTNING_ROD,net.minecraft.item.Items.DIAMOND};
            case 5->new net.minecraft.item.Item[]{net.minecraft.item.Items.HEART_OF_THE_SEA,net.minecraft.item.Items.PRISMARINE_CRYSTALS};
            case 6->new net.minecraft.item.Item[]{net.minecraft.item.Items.AMETHYST_SHARD,net.minecraft.item.Items.DIAMOND};
            case 7->new net.minecraft.item.Item[]{net.minecraft.item.Items.ECHO_SHARD,net.minecraft.item.Items.ENDER_PEARL};
            case 8->new net.minecraft.item.Item[]{net.minecraft.item.Items.GOLDEN_APPLE,net.minecraft.item.Items.EMERALD};
            default->new net.minecraft.item.Item[]{net.minecraft.item.Items.GOLD_INGOT,net.minecraft.item.Items.SNIFFER_EGG};
        };
        for(var item:drops)dropStack(new net.minecraft.item.ItemStack(item,item.getMaxCount()>1?3+random.nextInt(4):1));
        dropStack(new net.minecraft.item.ItemStack(com.aetheria.registry.ModItems.SEMENTE_DE_VIDA,2));
        if(saddled())dropStack(new net.minecraft.item.ItemStack(net.minecraft.item.Items.SADDLE));
        if(armorTier()>0)dropStack(new net.minecraft.item.ItemStack(ARMOR_ITEMS[armorTier()]));
    }

    @Override public void onDeath(DamageSource s){bar.clearPlayers();super.onDeath(s);}
    @Override public void remove(RemovalReason r){bar.clearPlayers();super.remove(r);}
    @Override public void writeCustomDataToNbt(NbtCompound n){super.writeCustomDataToNbt(n);n.putInt("DragonElement",element());n.putInt("DragonState",state());n.putBoolean("DragonFlying",flying());n.putBoolean("DragonSaddled",saddled());n.putInt("DragonArmor",armorTier());n.putBoolean("DragonStay",stay);if(nest!=null)n.putLong("DragonNest",nest.asLong());if(owner!=null)n.putUuid("DragonOwner",owner);}
    @Override public void readCustomDataFromNbt(NbtCompound n){super.readCustomDataFromNbt(n);setElement(n.getInt("DragonElement"));dataTracker.set(STATE,n.getInt("DragonState"));setFlying(n.getBoolean("DragonFlying"));
        // allies spared before saddles existed keep riding: their saddle was implied
        dataTracker.set(SADDLED,n.contains("DragonSaddled")?n.getBoolean("DragonSaddled"):n.getInt("DragonState")==2);setArmorTier(Math.clamp(n.getInt("DragonArmor"),0,3));owner=n.containsUuid("DragonOwner")?n.getUuid("DragonOwner"):null;stay=n.getBoolean("DragonStay");nest=n.contains("DragonNest")?net.minecraft.util.math.BlockPos.fromLong(n.getLong("DragonNest")):null;}
}
