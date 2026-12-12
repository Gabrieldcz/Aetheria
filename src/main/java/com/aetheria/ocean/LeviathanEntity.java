package com.aetheria.ocean;
import com.aetheria.util.CombatRules;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.boss.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.*;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.text.Text;
import net.minecraft.util.math.*;
import net.minecraft.world.*;

/** Encontro aquático com mira fixada, preparações legíveis e magia cortada pelas paredes. Ele circula a presa e escolhe o jato,
 *  a investida ou o redemoinho pela distância, por a presa estar ou não na água e por ela ficar parada ou não (Tactics.leviathanAttack). */
public final class LeviathanEntity extends HostileEntity implements com.aetheria.util.GalleryPose {
    /** A boss never leaves its fight through a portal (as the Ender Dragon and the Wither): Herobrine fell into the
     *  End's exit portal mid-fight on 03/12 and was carried out of the End. */
    @Override public boolean canUsePortals(boolean allowVehicles){return false;}
    @Override protected net.minecraft.sound.SoundEvent getAmbientSound(){return com.aetheria.registry.ModSounds.creature("leviathan","ambient");}
    @Override protected net.minecraft.sound.SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource source){return com.aetheria.registry.ModSounds.creature("leviathan","hurt");}
    @Override protected net.minecraft.sound.SoundEvent getDeathSound(){return com.aetheria.registry.ModSounds.creature("leviathan","death");}

    private static final TrackedData<Integer> ATTACK=DataTracker.registerData(LeviathanEntity.class,TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Long> START=DataTracker.registerData(LeviathanEntity.class,TrackedDataHandlerRegistry.LONG);
    private final ServerBossBar bar=new ServerBossBar(Text.empty(),BossBar.Color.BLUE,BossBar.Style.NOTCHED_6);
    private BlockPos core,home;private Vec3d aim=Vec3d.ZERO,mark=Vec3d.ZERO,chargeFrom=Vec3d.ZERO;private final java.util.Set<java.util.UUID> struck=new java.util.HashSet<>();private int phase=1,cooldown=80,rotation,casts,empty,repeats;private double orbitDir=1;private final com.aetheria.util.Tactics.Stillness still=new com.aetheria.util.Tactics.Stillness();
    public LeviathanEntity(EntityType<? extends HostileEntity> t,World w){super(t,w);setPersistent();setNoGravity(true);experiencePoints=150;}
    /** The whirlpool's radius, fixed when it is chosen: the circle drawn is the circle struck. */
    private int vortexRadius=6;
    public void bind(BlockPos c,BlockPos h){core=c.toImmutable();home=h.toImmutable();}
    public int attack(){return dataTracker.get(ATTACK);}public int phase(){return phase;}public int casts(){return casts;}
    public float animationSeconds(float delta){return (getWorld().getTime()-dataTracker.get(START)+delta)/20F;}
    private boolean galleryPose;
    @Override public void qaPose(int move,int tick){galleryPose=true;dataTracker.set(ATTACK,move);dataTracker.set(START,getWorld().getTime()-tick);}
    @Override protected void initDataTracker(DataTracker.Builder b){super.initDataTracker(b);b.add(ATTACK,0);b.add(START,0L);}
    @Override protected void initGoals(){targetSelector.add(1,new ActiveTargetGoal<>(this,PlayerEntity.class,true));}
    @Override protected int getNextAirUnderwater(int air){return getMaxAir();}
    @Override protected boolean isDisallowedInPeaceful(){return false;}
    @Override public boolean handleFallDamage(float d,float m,DamageSource s){return false;}
    @Override public boolean damage(DamageSource s,float a){return super.damage(s,Math.min(a,getMaxHealth()*.12F));}
    private final com.aetheria.expansion.BossMusicLink music=new com.aetheria.expansion.BossMusicLink("aetheria:music.leviathan_battle");
    private boolean eligible(PlayerEntity p){return p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&squaredDistanceTo(p)<44*44;}
    @Override public void tick(){
        super.tick();setNoGravity(true);if(!(getWorld() instanceof ServerWorld w))return;
        if(galleryPose)return;
        if(!isAlive()){bar.clearPlayers();return;}if(home==null)home=getBlockPos();
        if(w.getTime()%20==0)music.sync(w,this,getTarget() instanceof PlayerEntity t&&eligible(t),this::eligible);
        if(age%20==0)bar.setName(getDisplayName());bar.setPercent(Math.clamp(getHealth()/getMaxHealth(),0,1));
        if(age%5==0)for(var p:w.getPlayers())if(eligible(p)&&(getTarget()!=null||getVisibilityCache().canSee(p)))bar.addPlayer(p);else bar.removePlayer(p);
        if(squaredDistanceTo(Vec3d.ofCenter(home))>27*27){refreshPositionAndAngles(home.getX()+.5,home.getY(),home.getZ()+.5,getYaw(),0);setVelocity(Vec3d.ZERO);dataTracker.set(ATTACK,0);}
        int next=CombatRules.phase(getHealth(),getMaxHealth());if(next>phase){phase=next;cooldown=30;ring(w,getPos(),5);com.aetheria.expansion.BossEffects.nova(w,getPos(),6,com.aetheria.expansion.BossEffects.TIDE);com.aetheria.registry.ModSounds.play(w,getPos(),"boss_roar",SoundCategory.HOSTILE,1.6F,.6F);com.aetheria.registry.ModSounds.play(w,getPos(),"boss_phase",SoundCategory.HOSTILE,1.2F,.8F);}
        var target=getTarget();if(w.getDifficulty()==Difficulty.PEACEFUL||target==null||!target.isAlive()||target instanceof PlayerEntity p&&!eligible(p)){
            setTarget(null);dataTracker.set(ATTACK,0);setVelocity(getVelocity().multiply(.7));if(++empty>600){heal(2);phase=CombatRules.phase(getHealth(),getMaxHealth());}return;
        }empty=0;getLookControl().lookAt(target,12,10);
        if(attack()==0){
            // Circula a presa a nove blocos, subindo e descendo, em vez de estacionar na frente dela; dá meia-volta nas paredes.
            Vec3d delta=target.getPos().add(0,1,0).subtract(getPos());double d=delta.length();
            double bearing=Math.atan2(getZ()-target.getZ(),getX()-target.getX())+.35*orbitDir;
            Vec3d want=d>15?target.getPos().add(0,1,0):target.getPos().add(Math.cos(bearing)*9,1+Math.sin(age*.03)*2,Math.sin(bearing)*9);
            Vec3d to=want.subtract(getPos());
            if(to.length()>1.5)setVelocity(getVelocity().multiply(.6).add(to.normalize().multiply(isTouchingWater()?.07:.025)));
            else setVelocity(getVelocity().multiply(.7));
            if(horizontalCollision&&age%10==0)orbitDir=-orbitDir;
            int camp=still.update(target.getX(),target.getY(),target.getZ(),1);
            if(camp>=com.aetheria.util.Tactics.CAMPING&&cooldown>15)cooldown--;
            if(--cooldown<=0&&getVisibilityCache().canSee(target)){
                int pick=com.aetheria.util.Tactics.leviathanAttack(d,target.isTouchingWater(),camp,true,rotation,repeats,random.nextDouble());
                repeats=pick==rotation?repeats+1:0;rotation=pick;
                dataTracker.set(ATTACK,pick);dataTracker.set(START,w.getTime());mark=target.getPos();aim=target.getEyePos().subtract(getEyePos()).normalize();chargeFrom=getPos();struck.clear();
                vortexRadius=5+phase;if(attack()==3)com.aetheria.expansion.BossEffects.vortex(w,mark,vortexRadius,com.aetheria.expansion.BossEffects.TIDE,40,76);
                com.aetheria.registry.ModSounds.play(w,getPos(),attack()==3?"cue_wave":attack()==2?"creature_charge":"boss_charge_tide",SoundCategory.HOSTILE,1.8F,attack()==2?.6F:.8F);
                for(var p:w.getPlayers(p->eligible(p)&&canSee(p)))p.sendMessage(Text.translatable(switch(attack()){case 1->"message.aetheria.leviathan.jet";case 2->"message.aetheria.leviathan.charge";default->"message.aetheria.leviathan.whirlpool";}),true);
            }return;
        }
        int time=(int)(w.getTime()-dataTracker.get(START));
        if(time<35){setVelocity(getVelocity().multiply(.6));if(attack()==1&&time<20){aim=target.getEyePos().subtract(getEyePos()).normalize();}if(time%4==0)telegraph(w,time);}
        if(attack()==1&&time>=40&&time<=65&&time%5==0)jet(w);
        if(attack()==2&&time==35){aim=mark.add(0,1,0).subtract(getPos()).normalize();setYaw((float)(Math.atan2(-aim.x,aim.z)*180/Math.PI));setBodyYaw(getYaw());}
        if(attack()==2&&time>=35&&time<55){setVelocity(aim.multiply(isTouchingWater()?.65:.2));w.spawnParticles(ParticleTypes.BUBBLE,getX(),getY()+1,getZ(),10,1,.5,1,.02);for(var p:w.getPlayers(p->eligible(p)&&getBoundingBox().expand(.4).intersects(p.getBoundingBox())&&canSee(p)))if(struck.add(p.getUuid())){hit(p,7);com.aetheria.expansion.BossEffects.nova(w,p.getPos(),2,com.aetheria.expansion.BossEffects.TIDE);}}
        if(attack()==3&&time>=40&&time<=70&&time%10==0){
            ring(w,mark,vortexRadius);com.aetheria.expansion.BossEffects.nova(w,mark,vortexRadius,com.aetheria.expansion.BossEffects.TIDE);
            for(var p:w.getPlayers(p->eligible(p)&&p.getPos().squaredDistanceTo(mark)<MathHelper.square(vortexRadius)&&canSee(p))){hit(p,5);Vec3d v=mark.subtract(p.getPos()).normalize();p.addVelocity(v.x*.3,.14,v.z*.3);p.velocityModified=true;}
        }
        if(time>=85){casts++;dataTracker.set(ATTACK,0);cooldown=100-phase*18;}
    }
    private void jet(ServerWorld w){com.aetheria.registry.ModSounds.play(w,getPos(),"water_splash",SoundCategory.HOSTILE,1.2F,.8F);
        Vec3d from=getEyePos(),to=from.add(aim.multiply(25));var hit=w.raycast(new RaycastContext(from,to,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,this));double length=from.distanceTo(hit.getPos());
        com.aetheria.expansion.BossEffects.laser(w,from,hit.getPos(),com.aetheria.expansion.BossEffects.TIDE,0);
        trail(w,aim,length,ParticleTypes.SPLASH);
        for(var p:w.getPlayers(this::eligible)){Vec3d d=p.getBoundingBox().getCenter().subtract(from);double t=d.dotProduct(aim);if(t>0&&t<length&&d.subtract(aim.multiply(t)).lengthSquared()<1.7&&canSee(p))hit(p,4+phase);}
    }
    /** Cada ataque mostra onde vai cair: a faixa do jato quando a mira trava, o caminho da investida, o redemoinho. */
    private void telegraph(ServerWorld w,int time){
        if(attack()==1&&time>=20){Vec3d from=getEyePos(),to=from.add(aim.multiply(25));var hit=w.raycast(new RaycastContext(from,to,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,this));com.aetheria.expansion.BossEffects.laser(w,from,hit.getPos(),com.aetheria.expansion.BossEffects.TIDE,40-time);}
        if(attack()==2){Vec3d dir=mark.add(0,1,0).subtract(chargeFrom).normalize();double reach=isTouchingWater()?13:4.5;Vec3d floor=chargeFrom.add(0,Math.min(0,mark.y-chargeFrom.y),0);com.aetheria.expansion.BossEffects.lane(w,floor,floor.add(dir.multiply(1,0,1).normalize().multiply(reach)),getWidth()/2+.4,com.aetheria.expansion.BossEffects.TIDE,35-time);}
        if(attack()==3&&time%8==0)ring(w,mark,5+phase);
    }
    private void trail(ServerWorld w,Vec3d dir,double length,net.minecraft.particle.SimpleParticleType type){for(double i=1;i<length;i+=1.3){Vec3d p=getEyePos().add(dir.multiply(i));w.spawnParticles(type,p.x,p.y,p.z,2,.1,.1,.1,.01);}}
    private static void ring(ServerWorld w,Vec3d p,double r){for(int i=0;i<48;i++){double a=i*Math.PI/24;w.spawnParticles(ParticleTypes.NAUTILUS,p.x+Math.cos(a)*r,p.y+.4,p.z+Math.sin(a)*r,1,0,0,0,0);}}
    private void hit(PlayerEntity p,float d){p.damage(getDamageSources().indirectMagic(this,this),CombatRules.cappedDamage(d,p.getMaxHealth()));}
    @Override public void onDeath(DamageSource s){bar.clearPlayers();if(getWorld() instanceof ServerWorld sw)music.stop(sw,this,true);if(getWorld() instanceof ServerWorld w&&core!=null&&w.getBlockEntity(core) instanceof TideAltarBlockEntity c)c.defeated(getUuid(),s);super.onDeath(s);}
    @Override public void remove(RemovalReason r){bar.clearPlayers();if(getWorld() instanceof ServerWorld sw)music.stop(sw,this,false);super.remove(r);}
    @Override public void writeCustomDataToNbt(NbtCompound n){super.writeCustomDataToNbt(n);if(core!=null)n.putLong("TideCore",core.asLong());if(home!=null)n.putLong("TideHome",home.asLong());n.putInt("TideCasts",casts);}
    @Override public void readCustomDataFromNbt(NbtCompound n){super.readCustomDataFromNbt(n);core=n.contains("TideCore")?BlockPos.fromLong(n.getLong("TideCore")):null;home=n.contains("TideHome")?BlockPos.fromLong(n.getLong("TideHome")):null;casts=n.getInt("TideCasts");phase=CombatRules.phase(getHealth(),getMaxHealth());dataTracker.set(ATTACK,0);cooldown=80;}
}
