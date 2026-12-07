package com.aetheria.underworld;

import com.aetheria.expansion.BossEffects;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import java.util.*;
import static com.aetheria.util.UnderworldRules.*;

/** O cão do portão, o barqueiro e os dois errantes da superfície. Todo golpe é avisado no chão antes. */
public final class MiniBosses {
    static void sound(ServerWorld w,LivingEntity e,SoundEvent s,float v,float p){w.playSound(null,e.getX(),e.getY(),e.getZ(),s,SoundCategory.HOSTILE,v,p);}
    static Vec3d rotate(Vec3d v,double angle){double c=Math.cos(angle),s=Math.sin(angle);return new Vec3d(v.x*c-v.z*s,0,v.x*s+v.z*c);}

    /** Um salto ao longo de uma faixa avisada, atingindo uma vez o que cruzar. */
    abstract static class Leaper extends UnderworldBoss {
        protected Vec3d aim=new Vec3d(0,0,1);
        protected final Set<UUID> struck=new HashSet<>();
        private int biteCooldown,biteWind;
        private Vec3d biteAim=new Vec3d(0,0,1);
        Leaper(EntityType<? extends HostileEntity> t,World w,BossBar.Color c,String music){super(t,w,c,music);}
        protected void leap(ServerWorld w,int t,int warn,double length,int palette,float damage,double force,PlayerEntity target){
            Vec3d feet=ground(w,getPos());
            if(t==0){face(target);aim=toward(target);struck.clear();BossEffects.lane(w,feet,feet.add(aim.multiply(length)),1.2,palette,warn);}
            if(t==warn){setVelocity(aim.x*1.55,.42,aim.z*1.55);velocityModified=true;}
            if(t>=warn&&t<warn+14)for(var e:victims(w,getPos(),2.2))if(struck.add(e.getUuid())&&strike(e,damage,false,0,null))knock(e,getPos(),force,.4);
        }
        /**
         * A snap at whoever stands at its jaws between moves. It used to bite at once, with no warning, every 26 ticks
         * (the only unwarned blow in the underworld): now the jaws are marked on the ground for 14 ticks with a growl,
         * and it lands only on who is still in front of them.
         */
        @Override protected void between(ServerWorld w,PlayerEntity target,double d){
            if(biteCooldown>0)biteCooldown--;
            if(biteWind>0){
                getNavigation().stop();
                if(--biteWind==0){
                    Vec3d feet=ground(w,getPos());swingHand(net.minecraft.util.Hand.MAIN_HAND);
                    strikeCone(w,feet,biteAim,3.4,.8,5,false,0,null);
                    sound(w,this,SoundEvents.ENTITY_EVOKER_FANGS_ATTACK,1.4F,.6F);biteCooldown=30;
                }
                return;
            }
            if(d<2.8&&biteCooldown<=0){
                face(target);biteAim=toward(target);biteWind=MIN_WARNING;
                Vec3d feet=ground(w,getPos());BossEffects.wedge(w,feet,feet.add(biteAim),3.4,.8,palette(),MIN_WARNING);
                sound(w,this,SoundEvents.ENTITY_WOLF_GROWL,1.4F,.7F);return;
            }
            super.between(w,target,d);
        }
        @Override protected void setMove(int m){if(m!=0)biteWind=0;super.setMove(m);}
    }

    // ---------------------------------------------------------------- Cérbero
    public static final class Cerberus extends Leaper {
        public Cerberus(EntityType<? extends HostileEntity> t,World w){super(t,w,BossBar.Color.RED,"aetheria:music.cerberus_battle");}
        @Override protected int palette(){return BossEffects.FIRE;}
        @Override public boolean isFireImmune(){return true;}
        @Override protected double far(){return 5;}
        @Override protected double near(){return 3.5;}
        @Override protected double speed(){return 1.25;}
        @Override protected int leash(){return 26;}
        @Override protected int chooseMove(ServerWorld w,PlayerEntity p,double d){return cerberusMove(d,still,bossPhase(),lastMove,repeats,random.nextDouble());}
        @Override protected void onEngage(ServerWorld w,PlayerEntity p){title(w,"title");say(w,"intro");sound(w,this,SoundEvents.ENTITY_WOLF_GROWL,2,.5F);}
        @Override protected void onPhase(ServerWorld w,int phase){say(w,"phase"+phase);sound(w,this,SoundEvents.ENTITY_WOLF_HOWL,2,.45F);}
        @Override protected void onDefeat(ServerWorld w){say(w,"defeat");AsphodelCitadel.guardianDefeated(w,this);}
        @Override protected void runMove(ServerWorld w,int move,int t,PlayerEntity target){
            Vec3d feet=ground(w,getPos());
            switch(move){
                case C_POUNCE->{leap(w,t,14,10,BossEffects.FIRE,9,1.1,target);if(t==14)sound(w,this,SoundEvents.ENTITY_RAVAGER_ROAR,1.2F,1.4F);}
                case C_BREATH->{
                    if(t==0){face(target);aim=toward(target);BossEffects.wedge(w,feet,feet.add(aim),8,.55,BossEffects.FIRE,14);sound(w,this,SoundEvents.ENTITY_WOLF_GROWL,2,.6F);}
                    if(t>=14&&t<52){
                        // As três cabeças varrem atrás do alvo, mas devagar: corra atravessando o jato, não ao longo dele.
                        Vec3d want=toward(target);double turn=Math.atan2(aim.x*want.z-aim.z*want.x,aim.dotProduct(want));aim=rotate(aim,Math.clamp(turn,-.06,.06));
                        float yaw=(float)(Math.toDegrees(Math.atan2(aim.z,aim.x))-90);setYaw(yaw);setBodyYaw(yaw);setHeadYaw(yaw);
                        Vec3d mouth=getPos().add(aim.multiply(1.8)).add(0,1.3,0);
                        if(t%4==0){BossEffects.cone(w,mouth,mouth.add(aim.multiply(8)).add(0,-1,0),2.6,BossEffects.FIRE,6);sound(w,this,SoundEvents.ENTITY_BLAZE_SHOOT,.8F,.6F);}
                        w.spawnParticles(ParticleTypes.FLAME,mouth.x,mouth.y,mouth.z,4,.2,.2,.2,.0);
                        for(int i=0;i<3;i++){Vec3d v=aim.multiply(.5+random.nextDouble()*.4).add(random.nextGaussian()*.08,-.04,random.nextGaussian()*.08);w.spawnParticles(ParticleTypes.FLAME,mouth.x,mouth.y,mouth.z,0,v.x,v.y,v.z,1);}
                        if((t-14)%6==0)strikeCone(w,feet,aim,8,.5,3.5F,true,3,null);
                    }
                }
                case C_HOWL->{
                    if(t==0){sound(w,this,SoundEvents.ENTITY_WOLF_HOWL,2.5F,.4F);BossEffects.sigil(w,feet,7,BossEffects.FIRE,14);}
                    if(t==14){
                        strikeArea(w,feet,7,4,true,0,new StatusEffectInstance(StatusEffects.WEAKNESS,80,0));
                        for(var e:victims(w,feet,7)){e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,60,1));knock(e,getPos(),1.3,.3);}
                        BossEffects.ripple(w,feet,9,BossEffects.FIRE,0,10);BossEffects.quake(w,feet,16,12,.7F);
                    }
                }
                case C_PYRES->{
                    if(t==0){
                        var spots=new ArrayList<Vec3d>();for(var p:w.getPlayers(this::eligible))spots.add(ground(w,p.getPos()));
                        for(int i=0;i<2;i++)spots.add(ground(w,target.getPos().add(random.nextGaussian()*4,0,random.nextGaussian()*4)));
                        for(var s:spots){BossEffects.sigil(w,s,2.3,BossEffects.FIRE,24);later(24,()->{strikeArea(w,s,2.3,8,true,4,null);BossEffects.pillar(w,s,1.4,6,BossEffects.FIRE,0);});}
                        sound(w,this,SoundEvents.ITEM_FIRECHARGE_USE,1.4F,.5F);
                    }
                }
                default->{}
            }
        }
        @Override public void tick(){
            super.tick();
            if(getWorld() instanceof ServerWorld w&&isAlive()&&age%6==0){Vec3d f=flat(getRotationVec(1));Vec3d m=getPos().add(f.multiply(1.7)).add(0,1.3,0);w.spawnParticles(ParticleTypes.SMOKE,m.x,m.y,m.z,1,.4,.1,.4,.01);if(random.nextInt(3)==0)w.spawnParticles(ParticleTypes.SMALL_FLAME,m.x,m.y,m.z,1,.5,.1,.5,.01);}
        }
    }

    // ---------------------------------------------------------------- Caronte
    public static final class Charon extends UnderworldBoss {
        private final List<Vec3d> marks=new ArrayList<>();
        private final Set<UUID> struck=new HashSet<>();
        public Charon(EntityType<? extends HostileEntity> t,World w){super(t,w,BossBar.Color.WHITE,"aetheria:music.charon_battle");}
        @Override protected int palette(){return BossEffects.TIDE;}
        @Override public boolean isFireImmune(){return true;}
        @Override protected double far(){return 6;}
        @Override protected double near(){return 4.5;}
        @Override protected double speed(){return .9;}
        @Override protected int leash(){return 26;}
        @Override protected int chooseMove(ServerWorld w,PlayerEntity p,double d){return charonMove(d,hidden,minions(),bossPhase(),lastMove,repeats,random.nextDouble());}
        @Override protected void onEngage(ServerWorld w,PlayerEntity p){title(w,"title");say(w,"intro");sound(w,this,SoundEvents.AMBIENT_SOUL_SAND_VALLEY_MOOD.value(),2,.7F);}
        @Override protected void onPhase(ServerWorld w,int phase){say(w,"phase"+phase);}
        @Override protected void onDefeat(ServerWorld w){say(w,"defeat");AsphodelCitadel.guardianDefeated(w,this);}
        @Override protected void runMove(ServerWorld w,int move,int t,PlayerEntity target){
            Vec3d feet=ground(w,getPos());
            switch(move){
                case K_OAR->{
                    if(t==0){BossEffects.sigil(w,feet,4.8,BossEffects.TIDE,16);sound(w,this,SoundEvents.ENTITY_BOAT_PADDLE_WATER,2,.5F);}
                    if(t==16){strikeArea(w,feet,4.8,9,false,0,null);for(var e:victims(w,feet,5.5))knock(e,getPos(),1.3,.4);BossEffects.nova(w,feet,4.8,BossEffects.TIDE);w.spawnParticles(ParticleTypes.SWEEP_ATTACK,getX(),getY()+1,getZ(),6,2,.2,2,0);sound(w,this,SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,1.4F,.5F);}
                }
                case K_TOLL->{
                    if(t==0){
                        marks.clear();say(w,"toll");
                        for(var p:w.getPlayers(this::eligible)){Vec3d at=ground(w,p.getPos());marks.add(at);BossEffects.sigil(w,at,2,BossEffects.TIDE,36);
                            p.sendMessage(Text.translatable("boss.aetheria.charon.toll_hint").formatted(Formatting.AQUA),true);}
                        sound(w,this,SoundEvents.BLOCK_BELL_RESONATE,1.5F,.6F);
                    }
                    if(t==36)for(var at:marks){
                        BossEffects.pillar(w,at,1.5,7,BossEffects.TIDE,0);
                        for(var e:victims(w,at,2)){
                            if(e instanceof PlayerEntity p&&payToll(p)){w.spawnParticles(ParticleTypes.WAX_ON,p.getX(),p.getY()+1,p.getZ(),12,.3,.5,.3,.1);p.sendMessage(Text.translatable("boss.aetheria.charon.paid").formatted(Formatting.GOLD),true);continue;}
                            strike(e,12,true,0,new StatusEffectInstance(StatusEffects.WITHER,60,0));
                        }
                    }
                }
                case K_STYX->{
                    if(t==0){BossEffects.ripple(w,feet,14,BossEffects.TIDE,14,34);struck.clear();sound(w,this,SoundEvents.AMBIENT_UNDERWATER_ENTER,2,.5F);}
                    if(t>=14){double front=front(t-14,14,34);
                        for(var e:victims(w,feet,15))if(!struck.contains(e.getUuid())&&ripple(Math.sqrt(horizontal(e)),front,e.isOnGround())){struck.add(e.getUuid());strike(e,9,true,0,new StatusEffectInstance(StatusEffects.SLOWNESS,50,1));}}
                }
                case K_SHADES->{
                    if(t==0){BossEffects.vortex(w,feet,3,BossEffects.TIDE,0,30);sound(w,this,SoundEvents.ENTITY_VEX_CHARGE,1.5F,.6F);}
                    if(t==12)for(int i=0;i<2;i++)summon(w,EntityType.VEX,getPos().add(random.nextGaussian()*2,1.5,random.nextGaussian()*2),420,target);
                }
                case K_FERRY->{
                    if(t==0){w.spawnParticles(ParticleTypes.LARGE_SMOKE,getX(),getY()+1,getZ(),24,.4,.8,.4,.02);setInvisible(true);sound(w,this,SoundEvents.ENTITY_ENDERMAN_TELEPORT,1,.6F);}
                    if(t==10){
                        for(int tries=0;tries<12;tries++){double a=random.nextDouble()*Math.PI*2;Vec3d at=ground(w,target.getPos().add(Math.cos(a)*5,0,Math.sin(a)*5));
                            if(w.isSpaceEmpty(this,getBoundingBox().offset(at.subtract(getPos())))&&home!=null&&at.squaredDistanceTo(home.getX(),at.y,home.getZ())<leash()*leash()*.6){requestTeleport(at.x,at.y,at.z);break;}}
                        setInvisible(false);face(target);w.spawnParticles(ParticleTypes.SOUL,getX(),getY()+1,getZ(),20,.4,.8,.4,.04);sound(w,this,SoundEvents.ENTITY_ENDERMAN_TELEPORT,1,.8F);
                    }
                }
                default->{}
            }
        }
        /** Um óbolo no inventário paga o barqueiro: um é cobrado e a marca passa. */
        private static boolean payToll(PlayerEntity p){
            var inv=p.getInventory();
            for(int i=0;i<inv.size();i++){var s=inv.getStack(i);if(s.isOf(UnderworldContent.OBOL)){if(!p.isCreative())s.decrement(1);return true;}}
            return false;
        }
        @Override public void tick(){
            super.tick();
            if(getWorld() instanceof ServerWorld w&&isAlive()&&!isInvisible()&&age%5==0){
                Vec3d side=rotate(flat(getRotationVec(1)),-Math.PI/2).multiply(.6);
                w.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,getX()+side.x,getY()+1.0,getZ()+side.z,1,.05,.05,.05,.003);
                w.spawnParticles(ParticleTypes.ASH,getX(),getY()+.2,getZ(),2,.4,.1,.4,.01);
            }
        }
        @Override protected void reset(ServerWorld w){super.reset(w);marks.clear();struck.clear();}
    }

    // ---------------------------------------------------------------- Matriarca Aracnídea
    public static final class BroodMother extends Leaper {
        public BroodMother(EntityType<? extends HostileEntity> t,World w){super(t,w,BossBar.Color.GREEN,"aetheria:music.brood_battle");}
        @Override protected int palette(){return BossEffects.SAP;}
        @Override protected double far(){return 5;}
        @Override protected double near(){return 3.5;}
        @Override protected double speed(){return 1.3;}
        @Override protected int chooseMove(ServerWorld w,PlayerEntity p,double d){return broodMove(d,minions(),bossPhase(),lastMove,repeats,random.nextDouble());}
        @Override protected void onEngage(ServerWorld w,PlayerEntity p){title(w,"title");say(w,"intro");sound(w,this,SoundEvents.ENTITY_SPIDER_AMBIENT,2,.4F);}
        @Override protected void onPhase(ServerWorld w,int phase){say(w,"phase"+phase);sound(w,this,SoundEvents.ENTITY_SPIDER_AMBIENT,2,.3F);}
        @Override protected void onDefeat(ServerWorld w){say(w,"defeat");}
        @Override protected void runMove(ServerWorld w,int move,int t,PlayerEntity target){
            Vec3d feet=ground(w,getPos());
            switch(move){
                case B_WEB->{
                    if(t==0){face(target);aim=toward(target);BossEffects.lane(w,feet,feet.add(aim.multiply(14)),1.1,BossEffects.BONE,14);sound(w,this,SoundEvents.ENTITY_SPIDER_STEP,2,.5F);}
                    if(t==14){strikeLane(w,feet,feet.add(aim.multiply(14)),1.1,4,false,0,new StatusEffectInstance(StatusEffects.SLOWNESS,70,2));
                        for(double k=0;k<14;k+=.7){Vec3d at=feet.add(aim.multiply(k));w.spawnParticles(ParticleTypes.ITEM_SNOWBALL,at.x,at.y+.8,at.z,2,.2,.2,.2,.01);}}
                }
                case B_POUNCE->leap(w,t,14,9,BossEffects.SAP,8,1,target);
                case B_BROOD->{
                    if(t==0)for(int i=0;i<3;i++){Vec3d at=ground(w,getPos().add(random.nextGaussian()*3,0,random.nextGaussian()*3));BossEffects.sigil(w,at,1.2,BossEffects.SAP,16);int k=i;later(16,()->summon(w,EntityType.CAVE_SPIDER,at,500,target));}
                    if(t==2)sound(w,this,SoundEvents.ENTITY_SILVERFISH_AMBIENT,2,.5F);
                }
                case B_VENOM->{
                    if(t==0){var spots=new ArrayList<Vec3d>();for(var p:w.getPlayers(this::eligible))spots.add(ground(w,p.getPos()));spots.add(ground(w,target.getPos().add(random.nextGaussian()*3,0,random.nextGaussian()*3)));
                        for(var s:spots){BossEffects.sigil(w,s,2.6,BossEffects.SAP,22);later(22,()->{strikeArea(w,s,2.6,5,true,0,new StatusEffectInstance(StatusEffects.POISON,100,0));BossEffects.nova(w,s,2.6,BossEffects.SAP);});}
                        sound(w,this,SoundEvents.ENTITY_SLIME_SQUISH,2,.5F);}
                }
                default->{}
            }
        }
        @Override protected SoundEvent getAmbientSound(){return SoundEvents.ENTITY_SPIDER_AMBIENT;}
        @Override protected SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource s){return SoundEvents.ENTITY_SPIDER_HURT;}
        @Override protected SoundEvent getDeathSound(){return SoundEvents.ENTITY_SPIDER_DEATH;}
        @Override public float getSoundPitch(){return .5F;}
    }

    // ---------------------------------------------------------------- Cavaleiro Sem Cabeça
    public static final class HeadlessKnight extends UnderworldBoss {
        private Vec3d aim=new Vec3d(0,0,1);
        private final Set<UUID> struck=new HashSet<>();
        public HeadlessKnight(EntityType<? extends HostileEntity> t,World w){super(t,w,BossBar.Color.YELLOW,"aetheria:music.headless_battle");}
        @Override protected int palette(){return BossEffects.FIRE;}
        @Override public boolean isFireImmune(){return true;}
        @Override protected double far(){return 6;}
        @Override protected double near(){return 3.5;}
        @Override protected double speed(){return 1.15;}
        @Override protected int chooseMove(ServerWorld w,PlayerEntity p,double d){return knightMove(d,still,bossPhase(),lastMove,repeats,random.nextDouble());}
        @Override protected void onEngage(ServerWorld w,PlayerEntity p){title(w,"title");say(w,"intro");sound(w,this,SoundEvents.ENTITY_HORSE_ANGRY,2,.5F);}
        @Override protected void onDefeat(ServerWorld w){say(w,"defeat");}
        @Override protected void onPhase(ServerWorld w,int phase){say(w,"phase"+phase);}
        @Override protected void runMove(ServerWorld w,int move,int t,PlayerEntity target){
            Vec3d feet=ground(w,getPos());
            switch(move){
                case N_CHARGE->{
                    if(t==0){face(target);aim=toward(target);struck.clear();BossEffects.lane(w,feet,feet.add(aim.multiply(14)),1.3,BossEffects.FIRE,16);sound(w,this,SoundEvents.ENTITY_HORSE_GALLOP,2,.6F);}
                    if(t>=16&&t<32){
                        Vec3d next=getPos().add(aim.multiply(.85));
                        if(w.isSpaceEmpty(this,getBoundingBox().offset(aim.multiply(.85))))setPosition(next.x,getY(),next.z);
                        if(t%2==0)w.spawnParticles(ParticleTypes.FLAME,getX(),getY()+.3,getZ(),4,.3,.1,.3,.02);
                        for(var e:victims(w,getPos(),1.8))if(struck.add(e.getUuid())&&strike(e,10,false,2,null))knock(e,getPos(),1.4,.45);
                    }
                }
                case N_PUMPKINS->{
                    int count=2+bossPhase();
                    if(t==0)sound(w,this,SoundEvents.ENTITY_WITCH_THROW,2,.5F);
                    if(t%6==0&&t/6<count){
                        Vec3d spot=ground(w,t==0?target.getPos().add(target.getVelocity().multiply(10,0,10)):target.getPos().add(random.nextGaussian()*3.5,0,random.nextGaussian()*3.5));
                        BossEffects.comet(w,getPos().add(0,2.5,0),spot,.9,BossEffects.FIRE,10,14);
                        later(24,()->{strikeArea(w,spot,2.4,8,true,3,null);BossEffects.nova(w,spot,2.4,BossEffects.FIRE);w.spawnParticles(ParticleTypes.EXPLOSION,spot.x,spot.y+.4,spot.z,1,0,0,0,0);w.playSound(null,spot.x,spot.y,spot.z,SoundEvents.ENTITY_GENERIC_EXPLODE.value(),SoundCategory.HOSTILE,.7F,1.3F);});
                    }
                }
                case N_CLEAVE->{
                    if(t==0){face(target);aim=toward(target);BossEffects.wedge(w,feet,feet.add(aim),5,1.3,BossEffects.FIRE,16);}
                    if(t==16){strikeCone(w,feet,aim,5,1.3,11,false,0,null);Vec3d at=getPos().add(aim.multiply(2)).add(0,1.2,0);w.spawnParticles(ParticleTypes.SWEEP_ATTACK,at.x,at.y,at.z,3,1,.2,1,0);sound(w,this,SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,1.5F,.5F);BossEffects.quake(w,feet,10,6,.4F);}
                }
                case N_CRY->{
                    if(t==0){BossEffects.sigil(w,feet,4,BossEffects.FIRE,14);BossEffects.ripple(w,feet,8,BossEffects.FIRE,14,8);sound(w,this,SoundEvents.ENTITY_GHAST_SCREAM,2,.4F);}
                    if(t==14){strikeArea(w,feet,4,6,true,2,null);BossEffects.nova(w,feet,4,BossEffects.FIRE);
                        for(var p:w.getPlayers(e->eligible(e)&&e.squaredDistanceTo(this)<8*8)){p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS,80,0),this);p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,50,0),this);}}
                }
                default->{}
            }
        }
        @Override public void tick(){
            super.tick();
            if(getWorld() instanceof ServerWorld w&&isAlive()&&age%3==0)w.spawnParticles(ParticleTypes.FLAME,getX(),getY()+getHeight()*.86,getZ(),1,.08,.05,.08,.01);
        }
        @Override protected SoundEvent getAmbientSound(){return SoundEvents.ENTITY_SKELETON_HORSE_AMBIENT;}
        @Override protected SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource s){return SoundEvents.ENTITY_IRON_GOLEM_HURT;}
        @Override protected SoundEvent getDeathSound(){return SoundEvents.ENTITY_SKELETON_HORSE_DEATH;}
    }
    // ---------------------------------------------------------------- Wendigo
    public static final class Wendigo extends Leaper {
        public Wendigo(EntityType<? extends HostileEntity> t,World w){super(t,w,BossBar.Color.WHITE,"aetheria:music.wendigo_battle");}
        @Override protected int palette(){return BossEffects.FROST;}
        @Override protected double far(){return 5;}
        @Override protected double near(){return 3.5;}
        @Override protected double speed(){return 1.35;}
        @Override protected int chooseMove(ServerWorld w,PlayerEntity p,double d){return wendigoMove(d,still,bossPhase(),lastMove,repeats,random.nextDouble());}
        @Override protected void onEngage(ServerWorld w,PlayerEntity p){title(w,"title");say(w,"intro");sound(w,this,SoundEvents.ENTITY_WARDEN_ROAR,1.2F,1.4F);}
        @Override protected void onDefeat(ServerWorld w){say(w,"defeat");}
        @Override protected void onPhase(ServerWorld w,int phase){say(w,"phase"+phase);}
        private void freeze(LivingEntity e,int ticks){e.setFrozenTicks(Math.max(e.getFrozenTicks(),Math.min(e.getMinFreezeDamageTicks()+ticks,e.getMinFreezeDamageTicks()*3)));}
        @Override protected void runMove(ServerWorld w,int move,int t,PlayerEntity target){
            Vec3d feet=ground(w,getPos());
            switch(move){
                case W_LUNGE->{leap(w,t,14,11,BossEffects.FROST,9,1.1,target);if(t==14)sound(w,this,SoundEvents.ENTITY_RAVAGER_ROAR,1.2F,1.6F);}
                case W_BREATH->{
                    if(t==0){face(target);aim=toward(target);BossEffects.wedge(w,feet,feet.add(aim),7,.5,BossEffects.FROST,14);sound(w,this,SoundEvents.ENTITY_PLAYER_HURT_FREEZE,1.5F,.5F);}
                    if(t>=14&&t<46){
                        Vec3d want=toward(target);double turn=Math.atan2(aim.x*want.z-aim.z*want.x,aim.dotProduct(want));aim=rotate(aim,Math.clamp(turn,-.05,.05));
                        float yaw=(float)(Math.toDegrees(Math.atan2(aim.z,aim.x))-90);setYaw(yaw);setBodyYaw(yaw);setHeadYaw(yaw);
                        Vec3d mouth=getPos().add(aim.multiply(1.2)).add(0,2.6,0);
                        if(t%4==0)BossEffects.cone(w,mouth,mouth.add(aim.multiply(7)).add(0,-2,0),2.4,BossEffects.FROST,6);
                        for(int i=0;i<3;i++){Vec3d v=aim.multiply(.45+random.nextDouble()*.3).add(random.nextGaussian()*.07,-.12,random.nextGaussian()*.07);w.spawnParticles(ParticleTypes.SNOWFLAKE,mouth.x,mouth.y,mouth.z,0,v.x,v.y,v.z,1);}
                        if((t-14)%6==0){strikeCone(w,feet,aim,7,.5,3,true,0,new StatusEffectInstance(StatusEffects.SLOWNESS,40,1));for(var e:victims(w,feet,7))if(e.getPos().subtract(getPos()).dotProduct(aim)>0)freeze(e,60);}
                    }
                }
                case W_HOWL->{
                    if(t==0){sound(w,this,SoundEvents.ENTITY_WOLF_HOWL,2.5F,.35F);BossEffects.sigil(w,feet,6,BossEffects.FROST,14);BossEffects.ripple(w,feet,12,BossEffects.FROST,14,10);}
                    if(t==14){strikeArea(w,feet,6,5,true,0,new StatusEffectInstance(StatusEffects.WEAKNESS,80,0));
                        for(var p:w.getPlayers(e->eligible(e)&&e.squaredDistanceTo(this)<12*12))p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS,80,0),this);
                        BossEffects.ripple(w,feet,8,BossEffects.FROST,0,10);
                        if(minions()<2)for(int i=0;i<2;i++)summon(w,EntityType.STRAY,getPos().add(random.nextGaussian()*4,0,random.nextGaussian()*4),500,target);}
                }
                case W_SPIKES->{
                    if(t==0){var spots=new ArrayList<Vec3d>();for(var p:w.getPlayers(this::eligible))spots.add(ground(w,p.getPos()));for(int i=0;i<2;i++)spots.add(ground(w,target.getPos().add(random.nextGaussian()*4,0,random.nextGaussian()*4)));
                        for(var s:spots){BossEffects.sigil(w,s,2,BossEffects.FROST,22);later(22,()->{strikeArea(w,s,2,8,false,0,new StatusEffectInstance(StatusEffects.SLOWNESS,60,2));BossEffects.pillar(w,s,1.2,4,BossEffects.FROST,0);
                            w.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK,net.minecraft.block.Blocks.PACKED_ICE.getDefaultState()),s.x,s.y+.5,s.z,40,.6,.6,.6,.1);});}
                        sound(w,this,SoundEvents.BLOCK_GLASS_BREAK,1.5F,.5F);}
                }
                default->{}
            }
        }
        @Override protected SoundEvent getAmbientSound(){return SoundEvents.ENTITY_POLAR_BEAR_WARNING;}
        @Override protected SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource s){return SoundEvents.ENTITY_POLAR_BEAR_HURT;}
        @Override protected SoundEvent getDeathSound(){return SoundEvents.ENTITY_POLAR_BEAR_DEATH;}
        @Override public float getSoundPitch(){return .55F;}
    }

    // ---------------------------------------------------------------- Bruxa do Pântano
    public static final class SwampHag extends UnderworldBoss {
        private Vec3d aim=new Vec3d(0,0,1);
        private final Set<UUID> bogged=new HashSet<>();
        public SwampHag(EntityType<? extends HostileEntity> t,World w){super(t,w,BossBar.Color.GREEN,"aetheria:music.hag_battle");}
        @Override protected int palette(){return BossEffects.SAP;}
        @Override protected double far(){return 11;}
        @Override protected double near(){return 7;}
        @Override protected double speed(){return .95;}
        @Override protected int chooseMove(ServerWorld w,PlayerEntity p,double d){return hagMove(d,minions(),getHealth()/getMaxHealth(),bossPhase(),lastMove,repeats,random.nextDouble());}
        @Override protected void onEngage(ServerWorld w,PlayerEntity p){title(w,"title");say(w,"intro");sound(w,this,SoundEvents.ENTITY_WITCH_CELEBRATE,2,.6F);}
        @Override protected void onDefeat(ServerWorld w){say(w,"defeat");}
        @Override protected void onPhase(ServerWorld w,int phase){say(w,"phase"+phase);}
        @Override protected void runMove(ServerWorld w,int move,int t,PlayerEntity target){
            Vec3d feet=ground(w,getPos());
            switch(move){
                case G_HEX->{
                    int count=2+bossPhase();
                    if(t==0)sound(w,this,SoundEvents.ENTITY_WITCH_THROW,2,.6F);
                    if(t%6==0&&t/6<count){
                        Vec3d spot=ground(w,t==0?target.getPos().add(target.getVelocity().multiply(8,0,8)):target.getPos().add(random.nextGaussian()*3,0,random.nextGaussian()*3));
                        var hex=switch(t/6%3){case 0->new StatusEffectInstance(StatusEffects.POISON,80,0);case 1->new StatusEffectInstance(StatusEffects.SLOWNESS,80,1);default->new StatusEffectInstance(StatusEffects.WEAKNESS,100,0);};
                        BossEffects.comet(w,getPos().add(0,2.6,0),spot,.7,BossEffects.SAP,8,14);
                        later(22,()->{strikeArea(w,spot,2.4,5,true,0,hex);BossEffects.nova(w,spot,2.4,BossEffects.SAP);w.spawnParticles(ParticleTypes.WITCH,spot.x,spot.y+.5,spot.z,30,1,.4,1,.05);w.playSound(null,spot.x,spot.y,spot.z,SoundEvents.ENTITY_SPLASH_POTION_BREAK,SoundCategory.HOSTILE,1,1);});
                    }
                }
                case G_CURSE->{
                    if(t==0){face(target);aim=toward(target);BossEffects.lane(w,feet,feet.add(aim.multiply(15)),1,BossEffects.VOID,14);sound(w,this,SoundEvents.ENTITY_EVOKER_CAST_SPELL,1.5F,.7F);}
                    if(t==14){strikeLane(w,feet,feet.add(aim.multiply(15)),1,6,true,0,new StatusEffectInstance(StatusEffects.MINING_FATIGUE,120,1));BossEffects.laser(w,getPos().add(0,1.6,0),feet.add(aim.multiply(15)).add(0,1,0),BossEffects.VOID,0);
                        for(var e:victims(w,feet.add(aim.multiply(7.5)),8))if(UnderworldBoss.segment(e.getPos(),feet,feet.add(aim.multiply(15)))<=1.4)e.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS,120,0),this);}
                }
                case G_FROGS->{
                    if(t==0){BossEffects.vortex(w,feet,3,BossEffects.SAP,0,30);sound(w,this,SoundEvents.ENTITY_FROG_AMBIENT,2,.6F);}
                    if(t==14)for(int i=0;i<2;i++){var slime=summon(w,EntityType.SLIME,getPos().add(random.nextGaussian()*3,0,random.nextGaussian()*3),500,target);if(slime instanceof net.minecraft.entity.mob.SlimeEntity s)s.setSize(2,true);}
                }
                case G_BREW->{
                    if(t==0){sound(w,this,SoundEvents.ENTITY_WITCH_DRINK,2,.8F);w.spawnParticles(ParticleTypes.WITCH,getX(),getY()+2,getZ(),20,.3,.3,.3,.05);}
                    if(t==16){heal(getMaxHealth()*.04F);setInvisible(true);w.spawnParticles(ParticleTypes.LARGE_SMOKE,getX(),getY()+1,getZ(),30,.4,.8,.4,.02);
                        for(int tries=0;tries<12;tries++){double a=random.nextDouble()*Math.PI*2;Vec3d at=ground(w,target.getPos().add(Math.cos(a)*10,0,Math.sin(a)*10));
                            if(w.isSpaceEmpty(this,getBoundingBox().offset(at.subtract(getPos())))&&home!=null&&at.squaredDistanceTo(home.getX(),at.y,home.getZ())<leash()*leash()*.6){requestTeleport(at.x,at.y,at.z);break;}}}
                    if(t==30){setInvisible(false);face(target);w.spawnParticles(ParticleTypes.WITCH,getX(),getY()+1,getZ(),20,.4,.8,.4,.05);sound(w,this,SoundEvents.ENTITY_WITCH_CELEBRATE,1.5F,.8F);}
                }
                case G_BOG->{
                    if(t==0){bogged.clear();BossEffects.ripple(w,feet,12,BossEffects.SAP,14,30);sound(w,this,SoundEvents.BLOCK_MUD_BREAK,2,.5F);}
                    if(t>=14){double front=front(t-14,12,30);
                        for(var e:victims(w,feet,13))if(ripple(Math.sqrt(horizontal(e)),front,e.isOnGround())&&bogged.add(e.getUuid())){strike(e,6,true,0,new StatusEffectInstance(StatusEffects.NAUSEA,100,0));e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,60,2),this);}}
                }
                default->{}
            }
        }
        @Override protected SoundEvent getAmbientSound(){return SoundEvents.ENTITY_WITCH_AMBIENT;}
        @Override protected SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource s){return SoundEvents.ENTITY_WITCH_HURT;}
        @Override protected SoundEvent getDeathSound(){return SoundEvents.ENTITY_WITCH_DEATH;}
        @Override public float getSoundPitch(){return .8F;}
    }

    // ---------------------------------------------------------------- Rei Escorpião
    public static final class ScorpionKing extends UnderworldBoss {
        private Vec3d aim=new Vec3d(0,0,1),under=Vec3d.ZERO;
        private final Set<UUID> gusted=new HashSet<>();
        public ScorpionKing(EntityType<? extends HostileEntity> t,World w){super(t,w,BossBar.Color.YELLOW,"aetheria:music.scorpion_battle");}
        @Override protected int palette(){return BossEffects.STORM;}
        @Override protected double far(){return 5;}
        @Override protected double near(){return 3.5;}
        @Override protected double speed(){return 1.15;}
        @Override protected int chooseMove(ServerWorld w,PlayerEntity p,double d){return scorpionMove(d,still,bossPhase(),lastMove,repeats,random.nextDouble());}
        @Override protected void onEngage(ServerWorld w,PlayerEntity p){title(w,"title");say(w,"intro");sound(w,this,SoundEvents.ENTITY_SPIDER_AMBIENT,2,.3F);}
        @Override protected void onDefeat(ServerWorld w){say(w,"defeat");}
        @Override protected void onPhase(ServerWorld w,int phase){say(w,"phase"+phase);}
        private static net.minecraft.particle.BlockStateParticleEffect sand(){return new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK,net.minecraft.block.Blocks.SAND.getDefaultState());}
        @Override protected void runMove(ServerWorld w,int move,int t,PlayerEntity target){
            Vec3d feet=ground(w,getPos());
            switch(move){
                case S_TAIL->{
                    if(t==0){under=ground(w,target.getPos().add(target.getVelocity().multiply(6,0,6)));face(target);BossEffects.sigil(w,under,1.9,BossEffects.SAP,16);sound(w,this,SoundEvents.ENTITY_SPIDER_STEP,2,.4F);}
                    if(t==16){strikeArea(w,under,1.9,9,false,0,new StatusEffectInstance(StatusEffects.POISON,100,1));BossEffects.pillar(w,under,1,3,BossEffects.SAP,0);sound(w,this,SoundEvents.ENTITY_BEE_STING,2,.5F);}
                }
                case S_CLAWS->{
                    if(t==0){face(target);aim=toward(target);BossEffects.wedge(w,feet,feet.add(aim),4.6,.9,BossEffects.STORM,14);sound(w,this,SoundEvents.ENTITY_SPIDER_AMBIENT,1.6F,.5F);}
                    if(t==14||t==22){strikeCone(w,feet,aim,4.6,.9,t==14?7:9,false,0,null);for(var e:victims(w,feet,5))knock(e,getPos(),.7,.2);sound(w,this,SoundEvents.ENTITY_PLAYER_ATTACK_STRONG,1.4F,.6F);
                        Vec3d at=getPos().add(aim.multiply(2)).add(0,.8,0);w.spawnParticles(ParticleTypes.CRIT,at.x,at.y,at.z,12,.6,.3,.6,.2);}
                }
                case S_BURROW->{
                    if(t==0){setInvisible(true);w.spawnParticles(sand(),getX(),getY()+.3,getZ(),60,1,.3,1,.1);sound(w,this,SoundEvents.BLOCK_SAND_BREAK,2,.5F);}
                    if(t>0&&t<34){if(t%4==0)getNavigation().startMovingTo(target,1.6);if(t%2==0)w.spawnParticles(sand(),getX(),getY()+.1,getZ(),6,.5,.05,.5,.05);}
                    if(t==34){getNavigation().stop();under=ground(w,target.getPos());BossEffects.sigil(w,under,2.6,BossEffects.STORM,14);sound(w,this,SoundEvents.BLOCK_SAND_BREAK,2,.4F);}
                    if(t==48){
                        if(w.isSpaceEmpty(this,getBoundingBox().offset(under.subtract(getPos()))))requestTeleport(under.x,under.y,under.z);
                        setInvisible(false);strikeArea(w,under,2.6,11,false,0,null);for(var e:victims(w,under,3.2)){e.addVelocity(0,.75,0);e.velocityModified=true;}
                        BossEffects.nova(w,under,2.6,BossEffects.STORM);BossEffects.quake(w,under,14,10,.6F);
                        w.spawnParticles(sand(),under.x,under.y+.5,under.z,120,1.5,.8,1.5,.2);
                    }
                }
                case S_STORM->{
                    if(t==0){gusted.clear();BossEffects.ripple(w,feet,10,BossEffects.STORM,14,16);sound(w,this,SoundEvents.ITEM_ELYTRA_FLYING,1.5F,.6F);}
                    if(t>=14&&t<38&&t%3==0)w.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.FALLING_DUST,net.minecraft.block.Blocks.SAND.getDefaultState()),getX(),getY()+1.5,getZ(),40,8,1.5,8,0);
                    // The wall of sand rolls out as its ring does (it struck everyone within 10 at once, the ring at 5).
                    if(t>=14){double front=front(t-14,10,16);
                        for(var e:victims(w,feet,11))if(ripple(Math.sqrt(horizontal(e)),front,e.isOnGround())&&gusted.add(e.getUuid())){strike(e,5,true,0,new StatusEffectInstance(StatusEffects.BLINDNESS,60,0));knock(e,getPos(),.9,.25);}}
                }
                default->{}
            }
        }
        @Override protected SoundEvent getAmbientSound(){return SoundEvents.ENTITY_SPIDER_AMBIENT;}
        @Override protected SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource s){return SoundEvents.ENTITY_TURTLE_HURT;}
        @Override protected SoundEvent getDeathSound(){return SoundEvents.ENTITY_SPIDER_DEATH;}
        @Override public float getSoundPitch(){return .4F;}
    }
    private MiniBosses(){}
}
