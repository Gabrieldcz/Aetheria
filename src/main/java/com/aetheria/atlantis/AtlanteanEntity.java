package com.aetheria.atlantis;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.ai.pathing.PathNodeType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.*;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Um cidadão de Atlântida. Percorre as cúpulas numa rotina de dia/noite (AtlantisPeople), pensando no máximo duas vezes por segundo e
 * nem isso enquanto ninguém o vê (util/AiActivation); nunca traça caminho para a água nem pelas eclusas. Os guardas
 * combatem qualquer hostil que entre na cidade; ninguém pode ser ferido por um jogador. Mercadores negociam com uma palavra, a oráculo
 * guarda uma tarefa, a rainha a recompensa.
 */
public final class AtlanteanEntity extends PathAwareEntity {
 private int blow;private net.minecraft.entity.LivingEntity struck;
 public enum Role{GUARD,SCHOLAR,MERCHANT,CITIZEN,ORACLE,QUEEN}
 private static final TrackedData<Integer> ROLE=DataTracker.registerData(AtlanteanEntity.class,TrackedDataHandlerRegistry.INTEGER);
 private static final TrackedData<Integer> VARIANT=DataTracker.registerData(AtlanteanEntity.class,TrackedDataHandlerRegistry.INTEGER);
 private String slot="",shop;private BlockPos origin,spot;private int leg,wait,talkTicks,wet;

 public AtlanteanEntity(EntityType<? extends PathAwareEntity> type,World world){
  super(type,world);setPersistent();
  setPathfindingPenalty(PathNodeType.WATER,-1);setPathfindingPenalty(PathNodeType.WATER_BORDER,8);
  // As portas das eclusas ficam abertas; atravessar uma o levaria para o mar.
  setPathfindingPenalty(PathNodeType.DOOR_OPEN,-1);setPathfindingPenalty(PathNodeType.WALKABLE_DOOR,-1);setPathfindingPenalty(PathNodeType.DOOR_WOOD_CLOSED,-1);setPathfindingPenalty(PathNodeType.DOOR_IRON_CLOSED,-1);
 }
 public static DefaultAttributeContainer.Builder createAttributes(){
  return MobEntity.createMobAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH,40).add(EntityAttributes.GENERIC_MOVEMENT_SPEED,.5)
   .add(EntityAttributes.GENERIC_ATTACK_DAMAGE,8).add(EntityAttributes.GENERIC_FOLLOW_RANGE,64);
 }
 @Override protected void initDataTracker(DataTracker.Builder b){super.initDataTracker(b);b.add(ROLE,Role.CITIZEN.ordinal());b.add(VARIANT,-1);}
 @Override protected void initGoals(){
  goalSelector.add(0,new SwimGoal(this));
  goalSelector.add(1,new MeleeAttackGoal(this,1.15,true){
   @Override public boolean canStart(){return guard()&&super.canStart();}
   // The trident is swung now and lands as the arm comes through (GuardTactics.BLOW_DELAY), not on the tick it starts to move.
   @Override protected void attack(net.minecraft.entity.LivingEntity target){
    if(!canAttack(target))return;
    // One more than the delay: the count runs down later in this same tick (tickMovement), and landed on the second tick (DelayedBlowTest).
    resetCooldown();swingHand(Hand.MAIN_HAND);blow=com.aetheria.util.GuardTactics.BLOW_DELAY+1;struck=target;com.aetheria.util.QaCounters.bump("guard_swing");
    if(getWorld() instanceof ServerWorld w)com.aetheria.registry.ModSounds.play(w,getPos().add(0,1.2,0),"cast_slash",net.minecraft.sound.SoundCategory.NEUTRAL,.5F,.95F);
   }
  });
  goalSelector.add(5,new LookAtEntityGoal(this,PlayerEntity.class,8));
  goalSelector.add(6,new LookAroundGoal(this));
  targetSelector.add(1,new RevengeGoal(this){@Override public boolean canStart(){return guard()&&super.canStart();}});
  targetSelector.add(2,new ActiveTargetGoal<>(this,HostileEntity.class,10,true,false,e->guard()&&getWorld() instanceof ServerWorld w&&AtlantisSite.inside(w,e.getX(),e.getY(),e.getZ())));
 }
 public Role role(){var all=Role.values();return all[Math.floorMod(dataTracker.get(ROLE),all.length)];}
 public boolean guard(){return role()==Role.GUARD;}
 public String slot(){return slot;}
 public String shop(){return shop;}
 public AtlanteanLooks.Variant looks(){var v=AtlanteanLooks.get(dataTracker.get(VARIANT));return v!=null?v:AtlanteanLooks.pick(role().name().toLowerCase(java.util.Locale.ROOT),getUuid().getLeastSignificantBits());}
 public boolean female(){return looks().female();}

 /** Isolated QA only (character/DelayedBlowTest): a guard standing where it was made. */
 public void qaGuard(){setup(Role.GUARD,"qa",getBlockPos(),getBlockPos(),null);}
 void setup(Role role,String slot,BlockPos origin,BlockPos spot,String shop){
  dataTracker.set(ROLE,role.ordinal());this.slot=slot;this.origin=origin;this.spot=spot;this.shop=shop;
  addCommandTag("aetheria_atlantis");addCommandTag("atlantis_slot_"+slot);dress();
 }
 private void dress(){
  var v=AtlanteanLooks.pick(role().name().toLowerCase(java.util.Locale.ROOT),getUuid().getLeastSignificantBits()^getUuid().getMostSignificantBits());
  dataTracker.set(VARIANT,v.index());
  for(var s:EquipmentSlot.values()){equipStack(s,ItemStack.EMPTY);setEquipmentDropChance(s,0);}
  if(v.main()!=null)equipStack(EquipmentSlot.MAINHAND,new ItemStack(Registries.ITEM.get(Identifier.of(v.main()))));
  setCustomName(Text.literal(AtlantisPeople.name(getUuid(),role(),v.female())+" · ").append(AtlantisPeople.title(role(),v.female(),shop)));
  setCustomNameVisible(role()==Role.QUEEN||role()==Role.ORACLE);
 }

 @Override public boolean isInvulnerableTo(DamageSource s){
  if(s.isOf(net.minecraft.entity.damage.DamageTypes.GENERIC_KILL)||s.isOf(net.minecraft.entity.damage.DamageTypes.OUT_OF_WORLD))return false;
  return !guard()||s.getAttacker() instanceof PlayerEntity||super.isInvulnerableTo(s);
 }
 @Override public boolean canImmediatelyDespawn(double d){return false;}
 private String voice(){return guard()?"guard":female()?"citizen_woman":"citizen_man";}
 @Override protected net.minecraft.sound.SoundEvent getAmbientSound(){return talkTicks>0||random.nextInt(3)>0?null:com.aetheria.registry.ModSounds.creature(voice(),"ambient");}
 @Override protected net.minecraft.sound.SoundEvent getHurtSound(DamageSource s){return com.aetheria.registry.ModSounds.creature(voice(),"hurt");}
 @Override protected net.minecraft.sound.SoundEvent getDeathSound(){return com.aetheria.registry.ModSounds.creature(voice(),"death");}
 @Override public int getMinAmbientSoundDelay(){return 700;}
 @Override protected float getSoundVolume(){return .5F;}
 // Um pouco mais alto e mais luminoso que o povo da superfície.
 @Override public float getSoundPitch(){return super.getSoundPitch()*(1.06F+Math.floorMod(getUuid().hashCode(),13)/100F);}

 @Override public ActionResult interactMob(PlayerEntity player,Hand hand){
  if(hand!=Hand.MAIN_HAND)return ActionResult.PASS;
  if(player instanceof ServerPlayerEntity p){
   talkTicks=200;getNavigation().stop();getLookControl().lookAt(player,30,30);
   var kind=shop==null?null:AtlantisShops.Kind.of(shop);
   if(kind!=null){AtlantisShops.open(p,kind);playSound(com.aetheria.registry.ModSounds.creature(voice(),"ambient"),.6F,getSoundPitch());}
   else{if(role()==Role.ORACLE)Atlantis.oracleErrand(p);if(role()==Role.QUEEN)Atlantis.royalGift(p);AtlantisPeople.talk(p,this);}
  }
  return ActionResult.SUCCESS;
 }

 @Override public void tick(){
  super.tick();
  if(getWorld().isClient){
   // A oráculo e a rainha cintilam; todos soltam uma bolha de vez em quando.
   if((role()==Role.ORACLE||role()==Role.QUEEN)&&age%3==0)getWorld().addParticle(role()==Role.ORACLE?ParticleTypes.GLOW:ParticleTypes.END_ROD,getParticleX(.6),getRandomBodyY(),getParticleZ(.6),0,.02,0);
   return;
  }
  if(!(getWorld() instanceof ServerWorld w))return;
  if(blow>0&&--blow==0){
   var foe=struck;struck=null;double reach=com.aetheria.util.GuardTactics.BLOW_REACH;
   if(foe!=null&&foe.isAlive()&&isAlive()&&com.aetheria.util.GuardTactics.reaches(getBoundingBox(),foe.getBoundingBox(),reach,.6)&&tryAttack(foe))
    com.aetheria.registry.ModSounds.play(w,foe.getPos().add(0,foe.getHeight()*.6,0),"hit_blade",net.minecraft.sound.SoundCategory.NEUTRAL,.7F,.9F+getRandom().nextFloat()*.15F);
  }
  if(age%20==1&&AtlanteanLooks.get(dataTracker.get(VARIANT))==null)dress();
  // Arrastado para uma bacia ou para fora de uma eclusa: de volta ao seu lugar, como a magia da cidade manda.
  if(age%20==7){wet=isSubmergedInWater()?wet+1:0;if(wet>=3&&spot!=null){refreshPositionAndAngles(spot.getX()+.5,spot.getY(),spot.getZ()+.5,getYaw(),0);getNavigation().stop();wet=0;}}
  if(talkTicks>0){talkTicks--;getNavigation().stop();if(talkTicks%10==0){var l=w.getClosestPlayer(this,6);if(l!=null)getLookControl().lookAt(l,30,30);}return;}
  if(guard()&&getTarget()==null&&age%20==0&&getHealth()<getMaxHealth())heal(1);
  if(getTarget()!=null||(age+getId())%10!=0||!getNavigation().isIdle()||origin==null)return;
  if(com.aetheria.util.AiActivation.dormant(this))return;
  if(wait>0){wait-=10;return;}
  var next=AtlantisPeople.next(this,w,leg++);
  if(next==null)return;
  double tx=origin.getX()+next[0]+.5,tz=origin.getZ()+next[1]+.5;
  if(squaredDistanceTo(tx,getY(),tz)>2.5)getNavigation().startMovingTo(tx,origin.getY()+1,tz,role()==Role.GUARD?.55:.45);
  wait=switch(role()){case GUARD->40+random.nextInt(60);case MERCHANT,QUEEN,ORACLE->200+random.nextInt(200);default->60+random.nextInt(200);};
 }

 @Override public void writeCustomDataToNbt(NbtCompound n){
  super.writeCustomDataToNbt(n);n.putInt("AtlRole",role().ordinal());n.putString("AtlSlot",slot);n.putInt("AtlLeg",leg);
  var look=AtlanteanLooks.get(dataTracker.get(VARIANT));if(look!=null)n.putString("AtlLook",look.id());
  if(origin!=null)n.putLong("AtlOrigin",origin.asLong());if(spot!=null)n.putLong("AtlSpot",spot.asLong());if(shop!=null)n.putString("AtlShop",shop);
 }
 @Override public void readCustomDataFromNbt(NbtCompound n){
  super.readCustomDataFromNbt(n);dataTracker.set(ROLE,n.getInt("AtlRole"));slot=n.getString("AtlSlot");leg=n.getInt("AtlLeg");
  var look=AtlanteanLooks.byId(n.getString("AtlLook"));if(look!=null)dataTracker.set(VARIANT,look.index());
  origin=n.contains("AtlOrigin")?BlockPos.fromLong(n.getLong("AtlOrigin")):null;spot=n.contains("AtlSpot")?BlockPos.fromLong(n.getLong("AtlSpot")):null;
  shop=n.contains("AtlShop")?n.getString("AtlShop"):null;
 }
}
