package com.aetheria.lair;

import net.minecraft.entity.*;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.*;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Os chefes da floresta. Minotauro (kind 0): uma investida anunciada em linha reta (ele se atordoa numa parede), um golpe
 * de machado à frente e uma pisada de casco que solta um anel de onda de choque que dá para pular. Naja (kind 1): um cone de veneno, uma
 * mordida com bote e uma varrida de cauda em volta dos anéis. Sineiro da Cripta (kind 2): toca o sino nas costas (um anel que dá para pular e que
 * desacelera), brande a marreta, fisga e arrasta com a corrente e, abaixo de 60% de vida, levanta carniçais da cripta. Todos ficam no
 * covil e se reiniciam quando ninguém luta com eles. Os golpes são escolhidos pela situação (Tactics.beastAttack): distância, visão, um
 * alvo que fica parado num só lugar, invocações já em campo e nunca o mesmo golpe três vezes seguidas.
 */
public final class BeastBossEntity extends HostileEntity implements com.aetheria.util.GalleryPose {
    /** A boss never leaves its fight through a portal (as the Ender Dragon and the Wither): Herobrine fell into the
     *  End's exit portal mid-fight on 03/12 and was carried out of the End. */
    @Override public boolean canUsePortals(boolean allowVehicles){return false;}
    private final com.aetheria.util.PathThrottle chase=new com.aetheria.util.PathThrottle();
    public static final String[] KINDS={"minotaur","naja","bellringer","abyss"};
    public static final String[] NAMES={"Minotauro da Mata Fechada","Naja do Labirinto","Sineiro da Cripta","Vigia das Profundezas"};
    private static final TrackedData<Integer> KIND=DataTracker.registerData(BeastBossEntity.class,TrackedDataHandlerRegistry.INTEGER);
    /** 0 parado, 1 investida/cuspida/badalada, 2 varrida/mordida/marreta, 3 pisada/cauda/corrente, 4 levantar os mortos (Sineiro). */
    private static final TrackedData<Integer> ATTACK=DataTracker.registerData(BeastBossEntity.class,TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Long> ATTACK_START=DataTracker.registerData(BeastBossEntity.class,TrackedDataHandlerRegistry.LONG);
    private final ServerBossBar bar=new ServerBossBar(Text.empty(),BossBar.Color.RED,BossBar.Style.NOTCHED_10);
    /** The lairs' own theme (F5: the beasts fought in silence). */
    private final com.aetheria.expansion.BossMusicLink music=new com.aetheria.expansion.BossMusicLink("aetheria:music.lair_battle");
    private BlockPos home;private long lair;
    private int cooldown=60,t,stun;private Vec3d dir=Vec3d.ZERO;private double ring;
    private final com.aetheria.util.Tactics.Stillness still=new com.aetheria.util.Tactics.Stillness();
    private final com.aetheria.util.Tactics.Stuck stuck=new com.aetheria.util.Tactics.Stuck();
    private int lastPick,repeats,blind,think,strafeSide=1,strafeFlip;private boolean chained;

    public BeastBossEntity(EntityType<? extends HostileEntity> type,World world){super(type,world);experiencePoints=200;setPersistent();}
    public static DefaultAttributeContainer.Builder attributes(){
        return HostileEntity.createHostileAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH,420).add(EntityAttributes.GENERIC_MOVEMENT_SPEED,.28)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE,9).add(EntityAttributes.GENERIC_FOLLOW_RANGE,40).add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,.95)
            .add(EntityAttributes.GENERIC_ARMOR,8).add(EntityAttributes.GENERIC_STEP_HEIGHT,1.2);
    }
    @Override protected void initDataTracker(DataTracker.Builder b){super.initDataTracker(b);b.add(KIND,0);b.add(ATTACK,0);b.add(ATTACK_START,0L);}
    public int kind(){return Math.floorMod(dataTracker.get(KIND),KINDS.length);}
    public String kindId(){return KINDS[kind()];}
    public void setup(int kind,BlockPos home,long lair){dataTracker.set(KIND,kind);this.home=home;this.lair=lair;
        if(kind==1){getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(360);getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED).setBaseValue(.22);}
        if(kind==2){getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(380);getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED).setBaseValue(.24);}
        if(kind==3){getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(460);getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED).setBaseValue(.23);}
        setHealth(getMaxHealth());}
    public long lair(){return lair;}
    public int attack(){return dataTracker.get(ATTACK);}
    public float attackTicks(float delta){return getWorld().getTime()-dataTracker.get(ATTACK_START)+delta;}
    @Override public Text getName(){return hasCustomName()?super.getName():Text.translatable("entity.aetheria.beast_"+KINDS[kind()]);}
    @Override protected void initGoals(){
        goalSelector.add(8,new net.minecraft.entity.ai.goal.LookAtEntityGoal(this,PlayerEntity.class,24));
        // Só um jogador atrai a ira dele: a luta é só com jogadores (tick() recua para qualquer outra coisa), então um
        // companheiro, um lobo domado ou um golem que o mordesse virava o "alvo", e a fera largava o golpe e
        // se curava enquanto o bicho vivesse. As mordidas deles ainda doem; só não distraem.
        targetSelector.add(1,new net.minecraft.entity.ai.goal.RevengeGoal(this){@Override public boolean canStart(){return getAttacker() instanceof PlayerEntity&&super.canStart();}});
        targetSelector.add(2,new net.minecraft.entity.ai.goal.ActiveTargetGoal<>(this,PlayerEntity.class,false));
    }
    @Override public boolean tryAttack(Entity e){return false;}
    @Override public boolean cannotDespawn(){return true;}
    @Override protected boolean isDisallowedInPeaceful(){return false;}
    /** Paleta de feitiços por fera: a fúria do Minotauro, o veneno da Naja, as almas do Sineiro, a água profunda do Vigia. */
    private int fx(){return switch(kind()){case 1->com.aetheria.expansion.BossEffects.SAP;case 2->com.aetheria.expansion.BossEffects.VOID;case 3->com.aetheria.expansion.BossEffects.TIDE;default->com.aetheria.expansion.BossEffects.FIRE;};}
    private Vec3d flat(Vec3d v){Vec3d f=v.multiply(1,0,1);return f.lengthSquared()<1e-6?new Vec3d(0,0,1):f.normalize();}
    private void begin(int a){dataTracker.set(ATTACK,a);dataTracker.set(ATTACK_START,getWorld().getTime());t=0;}
    /** QA (character/StrikeShow): stands still and acts out one of its attacks, with nothing struck, to be photographed. */
    private boolean qaPose;
    public void qaShow(int attack){qaPose=true;begin(attack);}
    @Override public void qaPose(int move,int tick){qaPose=true;begin(move);dataTracker.set(ATTACK_START,getWorld().getTime()-tick);}
    private boolean eligible(PlayerEntity p){return p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&squaredDistanceTo(p)<40*40;}

    @Override public void tick(){
        super.tick();
        if(!(getWorld() instanceof ServerWorld w)||!isAlive()){bar.clearPlayers();return;}
        if(qaPose)return;
        if(home==null)home=getBlockPos();
        bar.setName(getName());bar.setPercent(getHealth()/getMaxHealth());bar.setColor(kind()==0?BossBar.Color.RED:kind()==1?BossBar.Color.GREEN:kind()==3?BossBar.Color.BLUE:BossBar.Color.PURPLE);
        for(var p:w.getPlayers())if(eligible(p)&&getTarget()==p)bar.addPlayer(p);else bar.removePlayer(p);
        if(w.getTime()%20==0)music.sync(w,this,getTarget() instanceof PlayerEntity t&&eligible(t),this::eligible);
        if(squaredDistanceTo(Vec3d.ofCenter(home))>26*26){refreshPositionAndAngles(home.getX()+.5,home.getY(),home.getZ()+.5,getYaw(),0);setTarget(null);}
        if(!(getTarget() instanceof PlayerEntity p)||!eligible(p)){setTarget(null);begin(0);if(age%20==0&&getHealth()<getMaxHealth())heal(4);return;}
        still.update(p.getX(),p.getY(),p.getZ(),1);
        if(stun>0){stun--;getNavigation().stop();if(stun%5==0)w.spawnParticles(ParticleTypes.CRIT,getX(),getY()+getHeight()+.3,getZ(),4,.4,.1,.4,0);return;}
        switch(attack()){
            case 1->{if(kind()==0)charge(w,p);else if(kind()==1)spit(w,p);else if(kind()==3)lure(w,p);else toll(w);return;}
            case 2->{if(kind()==0)sweep(w,p,4.5F,12);else if(kind()==1)lunge(w,p);else if(kind()==3)crush(w,p);else sweep(w,p,4F,11);return;}
            case 3->{if(kind()==0)stomp(w);else if(kind()==1)tail(w);else if(kind()==3)torrent(w,p);else chain(w,p);return;}
            case 4->{if(kind()==3)callDeep(w,p);else raise(w,p);return;}
            default->{}
        }
        getLookControl().lookAt(p,30,30);
        double d=Math.sqrt(squaredDistanceTo(p));float hp=getHealth()/getMaxHealth();
        int camp=still.ticks();
        boolean sees=getVisibilityCache().canSee(p);blind=sees?0:blind+1;
        // No último terço, de vez em quando um golpe terminado é encadeado direto no próximo.
        if(chained){chained=false;if(hp<.33F&&random.nextFloat()<.35F)cooldown=Math.min(cooldown,8);}
        if(--think<=0){think=8;position(p,d);}
        if(--cooldown<=0){
            int helpers=kind()==2?ghouls(w).size():kind()==3?called(w).size():0;
            int pick=com.aetheria.util.Tactics.beastAttack(kind(),d,hp,camp,sees,helpers,lastPick,repeats,random.nextDouble());
            repeats=pick==lastPick?repeats+1:0;lastPick=pick;chained=true;
            begin(pick);dir=p.getPos().subtract(getPos()).multiply(1,0,1).normalize();
            cooldown=com.aetheria.util.Tactics.beastRecovery(hp,camp>=com.aetheria.util.Tactics.CAMPING)+random.nextInt(20);
            playSound(sound("ambient"),2.5F,kind()==0?.8F:kind()==3?.9F:1.1F);
            com.aetheria.registry.ModSounds.play(w,getPos(),cue(pick),SoundCategory.HOSTILE,1.6F,kind()==0?.75F:kind()==3?.85F:1F);
        }
    }
    /**
     * Entre golpes, uma fera não fica parada: ela se aproxima e, uma vez no seu alcance, ronda a presa (a
     * Naja mantém distância e recua quando cercada). Fora de vista, ela se move para voltar a ver; sem sair do lugar, ela pula,
     * salta o vão ou dá um passo para o lado.
     */
    private void position(PlayerEntity p,double d){
        // Depois de um golpe de perto, o Minotauro recua até a distância de investida, para que a investida tenha espaço.
        double keep=kind()==1?7.5:kind()==0?(lastPick==2||lastPick==3?7:3.8):3.2,reach=keep+1.5;
        boolean moving;
        if(blind>10||d>reach){chase.chase(this,p,1);moving=true;}
        else if(cooldown>12){
            if(--strafeFlip<=0){strafeSide=-strafeSide;strafeFlip=6+random.nextInt(6);}
            double[] at=com.aetheria.util.Tactics.orbit(p.getX(),p.getZ(),getX(),getZ(),keep,.5,strafeSide);
            moving=com.aetheria.util.MobSense.walkTo(this,at[0],at[1],kind()==1&&d<4.5?1.05:.7);
            if(!moving){strafeSide=-strafeSide;getNavigation().stop();}
            chase.reset();
        }else{getNavigation().stop();chase.reset();moving=false;}
        if(stuck.sample(getX(),getZ(),moving&&d>3,5)){
            stuck.reset();chase.reset();
            // Lê o que está no caminho e contorna pelo lado que já está rondando; preso contra um pilar ou num
            // canto sem saída, alguns passos de volta para o meio do covil o tiram da pedra.
            if(com.aetheria.util.MobSense.unstick(this,p,strafeSide)==com.aetheria.util.MobSense.Unstuck.BOXED&&home!=null){
                double[] u=com.aetheria.util.GuardTactics.unwedge(getX(),getZ(),home.getX()+.5,home.getZ()+.5,p.getX(),p.getZ(),strafeSide);
                com.aetheria.util.MobSense.walkTo(this,getX()+u[0]*4,getZ()+u[1]*4,1);
            }
            strafeSide=-strafeSide;
        }
    }
    /** The wind-up of each move, told apart by ear (they all played the idle growl). */
    private String cue(int pick){
        return switch(kind()*10+pick){
            case 1,12->"creature_charge";case 2,22,32->"strike_snarl_large";case 3->"cue_wave";
            case 11->"poison_hiss";case 13->"strike_snarl_medium";
            case 21->"bell_toll";case 23->"chain_rattle";case 24->"cue_summon";
            case 31->"abyss_pulse";case 33->"cue_wave";case 34->"cue_summon";
            default->"creature_roar";
        };
    }
    private void charge(ServerWorld w,PlayerEntity p){
        int k=t++;getNavigation().stop();
        if(k==0)com.aetheria.expansion.BossEffects.lane(w,getPos().add(dir.multiply(1.2)),getPos().add(dir.multiply(24)),1.1,fx(),22);
        if(k<22){ // raspa o chão, abaixa os chifres
            setYaw((float)(MathHelper.atan2(dir.z,dir.x)*180/Math.PI)-90);bodyYaw=headYaw=getYaw();
            if(k%4==0)w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,w.getBlockState(getBlockPos().down())),getX(),getY()+.1,getZ(),8,.6,.1,.6,.1);
            return;
        }
        if(k<52){
            setVelocity(dir.multiply(.85).add(0,getVelocity().y,0));velocityModified=true;
            for(var v:w.getPlayers(this::eligible))if(v.getBoundingBox().intersects(getBoundingBox().expand(.6))){v.damage(getDamageSources().mobAttack(this),14);v.takeKnockback(1.6,-dir.x,-dir.z);v.addVelocity(0,.4,0);com.aetheria.expansion.BossEffects.nova(w,v.getPos(),2.5,fx());begin(0);return;}
            if(horizontalCollision){stun=50;begin(0);com.aetheria.registry.ModSounds.play(w,getPos(),"stun_crash",SoundCategory.HOSTILE,2,.9F);w.spawnParticles(ParticleTypes.EXPLOSION,getX(),getY()+1.5,getZ(),2,.4,.4,.4,0);com.aetheria.expansion.BossEffects.nova(w,getPos(),4,com.aetheria.expansion.BossEffects.BONE);}
            return;
        }
        begin(0);
    }

    /** Preparação, depois um arco de dano à frente (machado do Minotauro). */
    private void sweep(ServerWorld w,PlayerEntity p,float reach,float damage){
        int k=t++;getNavigation().stop();getLookControl().lookAt(p,30,30);
        // O arco é fixado quando o golpe começa: a cunha avisada é exatamente onde a lâmina cai.
        if(k==0){dir=flat(p.getPos().subtract(getPos()));com.aetheria.expansion.BossEffects.wedge(w,getPos(),getPos().add(dir),reach,Math.acos(.35),fx(),14);}
        if(k==14){
            Vec3d f=dir;
            for(int i=-3;i<=3;i++){Vec3d a=getPos().add(f.rotateY(i*.3F).multiply(reach*.8)).add(0,1,0);w.spawnParticles(ParticleTypes.SWEEP_ATTACK,a.x,a.y,a.z,1,0,0,0,0);}
            for(var v:w.getPlayers(this::eligible)){Vec3d to=v.getPos().subtract(getPos());if(to.length()<reach&&to.multiply(1,0,1).normalize().dotProduct(f)>.35){v.damage(getDamageSources().mobAttack(this),damage);v.takeKnockback(.8,getX()-v.getX(),getZ()-v.getZ());}}
            com.aetheria.registry.ModSounds.play(w,getPos(),"hit_heavy",SoundCategory.HOSTILE,1.6F,.8F);
        }
        if(k>=26)begin(0);
    }

    /** Pisada: um anel que se expande pelo chão; pule por cima dele. */
    private void stomp(ServerWorld w){
        int k=t++;getNavigation().stop();
        if(k==0)com.aetheria.expansion.BossEffects.ripple(w,getPos(),1+.45*30,fx(),16,30);
        if(k==16){ring=1;com.aetheria.registry.ModSounds.play(w,getPos(),"earth_quake",SoundCategory.HOSTILE,2,.7F);com.aetheria.expansion.BossEffects.quake(w,getPos(),16,6,.8F);}
        if(k>16&&k<46){
            ring+=.45;
            if(k%2==0)for(int i=0;i<36;i++){double a=i*Math.PI/18;w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,w.getBlockState(getBlockPos().down())),getX()+Math.cos(a)*ring,getY()+.1,getZ()+Math.sin(a)*ring,1,0,.1,0,0);}
            for(var v:w.getPlayers(this::eligible)){double d=Math.hypot(v.getX()-getX(),v.getZ()-getZ());if(Math.abs(d-ring)<.6&&v.isOnGround()){v.damage(getDamageSources().mobAttack(this),9);v.addVelocity(0,.5,0);v.velocityModified=true;}}
        }
        if(k>=46)begin(0);
    }

    private void spit(ServerWorld w,PlayerEntity p){
        int k=t++;getNavigation().stop();getLookControl().lookAt(p,30,30);
        Vec3d mouth=getPos().add(0,getHeight()*.85,0).add(getRotationVector().multiply(1.5));
        // Mirado uma vez, no início: o jato cobre a cunha avisada e não segue quem sai dela.
        if(k==0){dir=p.getEyePos().subtract(mouth).normalize();com.aetheria.expansion.BossEffects.wedge(w,getPos(),getPos().add(flat(dir)),13,Math.acos(.88),fx(),14);}
        Vec3d aim=dir;
        if(k>=14&&k<34&&(k-14)%4==0)com.aetheria.expansion.BossEffects.cone(w,mouth,mouth.add(aim.multiply(12)),2.6,fx(),6);
        if(k<14){if(k%3==0)w.spawnParticles(ParticleTypes.ITEM_SLIME,mouth.x,mouth.y,mouth.z,3,.2,.2,.2,.02);return;}
        if(k<34){
            // Só bolhas de slime: os esporos duram meio minuto e se acumulavam às centenas.
            if(k%2==0)for(int i=1;i<=10;i++){Vec3d a=mouth.add(aim.multiply(i*1.2));w.spawnParticles(ParticleTypes.ITEM_SLIME,a.x,a.y,a.z,2,.08*i,.08*i,.08*i,.01);}
            // The game drops a repeat hit inside its 10-tick hurt window, so only every other pulse wounds (k=15 and 25):
            // that is the damage the lair rounds measured; the pulses between keep the poison fresh.
            if(k%5==0)for(var v:w.getPlayers(this::eligible)){Vec3d to=v.getEyePos().subtract(mouth);if(to.length()<13&&to.normalize().dotProduct(aim)>.88){if(k%10==5)v.damage(getDamageSources().mobAttack(this),4);v.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON,100,1));}}
            if(k==14)com.aetheria.registry.ModSounds.play(w,mouth,"poison_hiss",SoundCategory.HOSTILE,2,.8F);
            return;
        }
        begin(0);
    }

    private void lunge(ServerWorld w,PlayerEntity p){
        int k=t++;
        if(k==0){dir=flat(p.getPos().subtract(getPos()));com.aetheria.expansion.BossEffects.lane(w,getPos(),getPos().add(dir.multiply(9)),1.4,fx(),14);}
        if(k<14){getNavigation().stop();getLookControl().lookAt(p,30,30);return;}
        if(k==14){setVelocity(dir.multiply(1.1).add(0,.25,0));velocityModified=true;}
        if(k>14&&k<26)for(var v:w.getPlayers(this::eligible))if(v.squaredDistanceTo(this)<3.5*3.5){v.damage(getDamageSources().mobAttack(this),11);v.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON,60,0));com.aetheria.expansion.BossEffects.nova(w,v.getPos(),2,fx());begin(0);return;}
        if(k>=32)begin(0);
    }

    private void tail(ServerWorld w){
        int k=t++;getNavigation().stop();
        if(k==0)com.aetheria.expansion.BossEffects.wedge(w,getPos(),getPos().add(getRotationVector()),5,Math.PI,fx(),16);
        if(k==16){
            for(int i=0;i<40;i+=2){double a=i*Math.PI/20;w.spawnParticles(ParticleTypes.SWEEP_ATTACK,getX()+Math.cos(a)*4,getY()+.6,getZ()+Math.sin(a)*4,1,0,0,0,0);}
            for(var v:w.getPlayers(this::eligible))if(v.squaredDistanceTo(this)<5*5&&v.getY()<getY()+1.5){v.damage(getDamageSources().mobAttack(this),9);v.takeKnockback(1.5,getX()-v.getX(),getZ()-v.getZ());}
            com.aetheria.registry.ModSounds.play(w,getPos(),"wind_gust",SoundCategory.HOSTILE,1.6F,.7F);
        }
        if(k>=28)begin(0);
    }

    /** Sineiro: ergue a marreta sobre o ombro e bate no sino das costas; a badalada corre pelo chão. */
    private void toll(ServerWorld w){
        int k=t++;getNavigation().stop();
        if(k==0)com.aetheria.expansion.BossEffects.ripple(w,getPos(),1+.5*31,fx(),18,31);
        if(k==18){ring=1;com.aetheria.expansion.BossEffects.nova(w,getPos(),4,fx());
            com.aetheria.registry.ModSounds.play(w,getPos(),"bell_toll",SoundCategory.HOSTILE,3,.9F);
            
            for(var v:w.getPlayers(this::eligible))if(v.squaredDistanceTo(this)<14*14)v.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS,50,0));}
        if(k>18&&k<50){
            ring+=.5;
            if(k%2==0)for(int i=0;i<40;i++){double a=i*Math.PI/20;w.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,getX()+Math.cos(a)*ring,getY()+.15,getZ()+Math.sin(a)*ring,1,0,.02,0,0);}
            for(var v:w.getPlayers(this::eligible)){double d=Math.hypot(v.getX()-getX(),v.getZ()-getZ());
                if(Math.abs(d-ring)<.6&&v.isOnGround()){v.damage(getDamageSources().mobAttack(this),8);v.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,60,1));v.addVelocity(0,.4,0);v.velocityModified=true;}}
        }
        if(k>=50)begin(0);
    }

    /** Sineiro: lança a corrente em quem vê, fisga e arrasta até seus pés. Saia da linha. */
    private void chain(ServerWorld w,PlayerEntity p){
        int k=t++;getNavigation().stop();
        if(k==0){getLookControl().lookAt(p,30,30);dir=p.getEyePos().subtract(getEyePos()).normalize();}
        Vec3d hand=getPos().add(0,getHeight()*.6,0);
        if(k==0)com.aetheria.expansion.BossEffects.lane(w,getPos().add(flat(dir)),getPos().add(flat(dir).multiply(15)),.7,fx(),16);
        if(k<16){if(k%3==0)w.spawnParticles(ParticleTypes.SOUL,hand.x,hand.y,hand.z,2,.2,.2,.2,.01);return;}
        if(k==16){
            var chainBit=new net.minecraft.particle.ItemStackParticleEffect(ParticleTypes.ITEM,new net.minecraft.item.ItemStack(net.minecraft.item.Items.CHAIN));
            for(int i=1;i<=28;i++){Vec3d a=hand.add(dir.multiply(i*.55));w.spawnParticles(chainBit,a.x,a.y,a.z,1,0,0,0,0);}
            com.aetheria.registry.ModSounds.play(w,getPos(),"chain_rattle",SoundCategory.HOSTILE,2,.8F);
            for(var v:w.getPlayers(this::eligible)){Vec3d to=v.getEyePos().subtract(hand);
                if(to.length()<15&&to.normalize().dotProduct(dir)>.93&&canSee(v)){
                    v.damage(getDamageSources().mobAttack(this),6);com.aetheria.expansion.BossEffects.nova(w,v.getPos(),1.6,fx());
                    Vec3d pull=getPos().subtract(v.getPos()).multiply(1,0,1).normalize().multiply(Math.min(2.2,to.length()*.16));
                    v.setVelocity(pull.x,.45,pull.z);v.velocityModified=true;}}
        }
        if(k>=28)begin(0);
    }

    /** Sineiro: com os dois braços erguidos, os mortos da cripta respondem ao sino. */
    private void raise(ServerWorld w,PlayerEntity p){
        int k=t++;getNavigation().stop();
        if(k==0)com.aetheria.expansion.BossEffects.sigil(w,getPos(),3.5,fx(),30);
        if(k<30){if(k%2==0)w.spawnParticles(ParticleTypes.SOUL,getX(),getY()+.2,getZ(),6,2.5,.1,2.5,.03);if(k==2)com.aetheria.registry.ModSounds.play(w,getPos(),"shadow_drain",SoundCategory.HOSTILE,2,.6F);return;}
        if(k==30){
            var type=net.minecraft.registry.Registries.ENTITY_TYPE.get(net.minecraft.util.Identifier.of("aetheria","crypt_ghoul"));
            for(int i=0;i<3;i++){double a=i*Math.PI*2/3+random.nextFloat();
                var at=BlockPos.ofFloored(getX()+Math.cos(a)*3,getY(),getZ()+Math.sin(a)*3);
                if(!w.getBlockState(at).getCollisionShape(w,at).isEmpty()||!w.getBlockState(at.up()).getCollisionShape(w,at.up()).isEmpty())continue;
                var g=type.create(w);if(g==null)continue;
                g.refreshPositionAndAngles(at.getX()+.5,at.getY(),at.getZ()+.5,random.nextFloat()*360,0);
                if(g instanceof net.minecraft.entity.mob.MobEntity m)m.setTarget(p);
                g.addCommandTag("aetheria_crypt_raised");
                w.spawnEntity(g);
                w.spawnParticles(ParticleTypes.SCULK_SOUL,at.getX()+.5,at.getY()+.5,at.getZ()+.5,10,.3,.5,.3,.02);com.aetheria.expansion.BossEffects.pillar(w,Vec3d.ofBottomCenter(at),.9,3,fx(),0);}
        }
        if(k>=40)begin(0);
    }
    // ---------------------------------------------------------------- Vigia das Profundezas
    /** A isca brilha: quem estiver olhando para ela quando estoura fica ofuscado e é puxado. Desvie o olhar. */
    private void lure(ServerWorld w,PlayerEntity p){
        int k=t++;getNavigation().stop();getLookControl().lookAt(p,30,30);
        Vec3d bulb=getPos().add(0,getHeight()+.6,0).add(getRotationVector().multiply(1,0,1).normalize().multiply(1.4));
        if(k<24){if(k%2==0)w.spawnParticles(ParticleTypes.GLOW,bulb.x,bulb.y,bulb.z,3+k/4,.15,.15,.15,.01);if(k==2)com.aetheria.registry.ModSounds.play(w,bulb,"abyss_pulse",SoundCategory.HOSTILE,2,1.2F);return;}
        if(k==24){
            w.spawnParticles(ParticleTypes.FLASH,bulb.x,bulb.y,bulb.z,1,0,0,0,0);com.aetheria.expansion.BossEffects.nova(w,getPos(),5,com.aetheria.expansion.BossEffects.STORM);w.spawnParticles(ParticleTypes.GLOW_SQUID_INK,bulb.x,bulb.y,bulb.z,40,.6,.6,.6,.15);
            com.aetheria.registry.ModSounds.play(w,bulb,"abyss_pulse",SoundCategory.HOSTILE,3,.7F);
            for(var v:w.getPlayers(this::eligible)){Vec3d to=bulb.subtract(v.getEyePos());if(to.length()>16)continue;
                if(v.getRotationVec(1).dotProduct(to.normalize())>.55){
                    v.damage(getDamageSources().mobAttack(this),7);v.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS,50,0));v.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,60,1));
                    Vec3d pull=to.multiply(1,0,1).normalize().multiply(Math.min(1.6,to.length()*.14));v.setVelocity(pull.x,.25,pull.z);v.velocityModified=true;}}
        }
        if(k>=34)begin(0);
    }
    /** Uma garra se fecha à frente dele: dano pesado, e uma perna presa deixa você lento. */
    private void crush(ServerWorld w,PlayerEntity p){
        int k=t++;getNavigation().stop();getLookControl().lookAt(p,30,30);
        if(k==0){dir=flat(p.getPos().subtract(getPos()));com.aetheria.expansion.BossEffects.wedge(w,getPos(),getPos().add(dir),4.6,Math.acos(.4),fx(),14);}
        if(k==14){
            Vec3d f=dir;
            for(int i=-2;i<=2;i++){Vec3d a=getPos().add(f.rotateY(i*.3F).multiply(3.4)).add(0,1,0);w.spawnParticles(ParticleTypes.BUBBLE_POP,a.x,a.y,a.z,6,.2,.2,.2,.05);}
            for(var v:w.getPlayers(this::eligible)){Vec3d to=v.getPos().subtract(getPos());if(to.length()<4.6&&to.multiply(1,0,1).normalize().dotProduct(f)>.4){
                v.damage(getDamageSources().mobAttack(this),13);v.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,80,2));}}
            com.aetheria.registry.ModSounds.play(w,getPos(),"stun_crash",SoundCategory.HOSTILE,1.6F,1.3F);
        }
        if(k>=26)begin(0);
    }
    /** Ele bebe o mar que carrega nas guelras e o cospe numa torrente em linha: saia do caminho. */
    private void torrent(ServerWorld w,PlayerEntity p){
        int k=t++;getNavigation().stop();
        Vec3d mouth=getPos().add(0,getHeight()*.72,0).add(getRotationVector().multiply(1.6));
        if(k==0){getLookControl().lookAt(p,30,30);dir=p.getEyePos().subtract(mouth).normalize();}
        if(k==0)com.aetheria.expansion.BossEffects.lane(w,getPos().add(flat(dir)),getPos().add(flat(dir).multiply(13)),1.2,fx(),20);
        if(k>=18&&k<40&&(k-18)%4==0)com.aetheria.expansion.BossEffects.cone(w,mouth,mouth.add(dir.multiply(12)),1.5,fx(),6);
        if(k<18){if(k%2==0)w.spawnParticles(ParticleTypes.BUBBLE_COLUMN_UP,mouth.x,mouth.y,mouth.z,6,.3,.3,.3,.05);if(k==4)com.aetheria.registry.ModSounds.play(w,mouth,"cue_wave",SoundCategory.HOSTILE,1.6F,.8F);return;}
        if(k<40){
            if(k%2==0)for(int i=1;i<=14;i++){Vec3d a=mouth.add(dir.multiply(i*.9));w.spawnParticles(ParticleTypes.SPLASH,a.x,a.y,a.z,6,.15,.15,.15,.1);w.spawnParticles(ParticleTypes.BUBBLE_POP,a.x,a.y,a.z,2,.1,.1,.1,.02);}
            if(k%6==0)com.aetheria.registry.ModSounds.play(w,mouth,"water_splash",SoundCategory.HOSTILE,1.8F,.7F);
            if(k%4==0)for(var v:w.getPlayers(this::eligible)){Vec3d to=v.getPos().add(0,1,0).subtract(mouth);
                // Wounds at k=20 and 32 only, the two pulses that land past the game's 10-tick hurt window; every pulse pushes.
                if(to.length()<13&&to.normalize().dotProduct(dir)>.92){if((k-20)%12==0)v.damage(getDamageSources().mobAttack(this),3);Vec3d push=dir.multiply(1,0,1).normalize().multiply(.9);v.addVelocity(push.x,.15,push.z);v.velocityModified=true;}}
            return;
        }
        begin(0);
    }
    /** Abaixo de metade da vida, ele chama os guardiões afogados do santuário para fora da escuridão. */
    private void callDeep(ServerWorld w,PlayerEntity p){
        int k=t++;getNavigation().stop();
        if(k==0)com.aetheria.expansion.BossEffects.vortex(w,getPos(),4,fx(),30,40);
        if(k<30){if(k%2==0)w.spawnParticles(ParticleTypes.NAUTILUS,getX(),getY()+2,getZ(),8,2.5,1,2.5,.2);if(k==2)com.aetheria.registry.ModSounds.play(w,getPos(),"abyss_pulse",SoundCategory.HOSTILE,2.5F,.5F);return;}
        if(k==30)for(int i=0;i<2;i++){double a=i*Math.PI+random.nextFloat();
            var at=BlockPos.ofFloored(getX()+Math.cos(a)*3.5,getY(),getZ()+Math.sin(a)*3.5);
            if(!w.getBlockState(at).getCollisionShape(w,at).isEmpty()||!w.getBlockState(at.up()).getCollisionShape(w,at.up()).isEmpty())continue;
            var d=net.minecraft.entity.EntityType.DROWNED.create(w);if(d==null)continue;
            d.refreshPositionAndAngles(at.getX()+.5,at.getY(),at.getZ()+.5,random.nextFloat()*360,0);d.setTarget(p);d.addCommandTag("aetheria_abyss_called");
            d.equipStack(net.minecraft.entity.EquipmentSlot.MAINHAND,new net.minecraft.item.ItemStack(net.minecraft.item.Items.TRIDENT));d.setEquipmentDropChance(net.minecraft.entity.EquipmentSlot.MAINHAND,0);
            w.spawnEntity(d);w.spawnParticles(ParticleTypes.BUBBLE_COLUMN_UP,at.getX()+.5,at.getY()+.5,at.getZ()+.5,20,.3,.6,.3,.05);com.aetheria.expansion.BossEffects.pillar(w,Vec3d.ofBottomCenter(at),1,4,fx(),0);}
        if(k>=40)begin(0);
    }
    private java.util.List<Entity> called(ServerWorld w){return w.getOtherEntities(this,getBoundingBox().expand(28),e->e.isAlive()&&e.getCommandTags().contains("aetheria_abyss_called"));}
    private java.util.List<Entity> ghouls(ServerWorld w){return w.getOtherEntities(this,getBoundingBox().expand(24),e->e.isAlive()&&e.getCommandTags().contains("aetheria_crypt_raised"));}

    private SoundEvent sound(String kind){return com.aetheria.registry.ModSounds.creature(kindId(),kind);}
    @Override protected SoundEvent getAmbientSound(){return sound("ambient");}
    @Override protected SoundEvent getHurtSound(DamageSource s){return sound("hurt");}
    @Override protected SoundEvent getDeathSound(){return sound("death");}
    @Override protected float getSoundVolume(){return 2;}

    @Override public void onDeath(DamageSource s){
        bar.clearPlayers();
        if(getWorld() instanceof ServerWorld w){
            BeastLairs.defeated(w,lair);music.stop(w,this,false);
            for(var p:w.getPlayers(p->p.squaredDistanceTo(this)<48*48)){p.playSoundToPlayer(com.aetheria.expansion.RealmBosses.VICTORY,SoundCategory.MUSIC,1,1);
                p.sendMessage(Text.translatable(kind()==2?"message.aetheria.beast.defeated_bell":kind()==3?"message.aetheria.beast.defeated_abyss":"message.aetheria.beast.defeated",Text.translatable("entity.aetheria.beast_"+KINDS[kind()])).formatted(net.minecraft.util.Formatting.GOLD),false);}
            dropStack(new net.minecraft.item.ItemStack(com.aetheria.registry.ModItems.SEMENTE_DE_VIDA,4));
            dropStack(new net.minecraft.item.ItemStack(kind()==0?net.minecraft.item.Items.DIAMOND_AXE:kind()==1?net.minecraft.item.Items.TOTEM_OF_UNDYING:kind()==3?net.minecraft.item.Items.HEART_OF_THE_SEA:net.minecraft.item.Items.BELL));
            if(kind()==3){dropStack(new net.minecraft.item.ItemStack(net.minecraft.item.Items.NAUTILUS_SHELL,3));for(var d:called(w))d.kill();}
            if(kind()==2){dropStack(new net.minecraft.item.ItemStack(net.minecraft.item.Items.ECHO_SHARD,2));for(var g:ghouls(w))g.kill();}
            dropStack(new net.minecraft.item.ItemStack(net.minecraft.item.Items.EMERALD,8+random.nextInt(8)));
        }
        super.onDeath(s);
    }
    @Override public void remove(RemovalReason r){bar.clearPlayers();if(getWorld() instanceof ServerWorld sw)music.stop(sw,this,false);super.remove(r);}
    @Override public void writeCustomDataToNbt(NbtCompound n){super.writeCustomDataToNbt(n);n.putInt("BeastKind",kind());n.putLong("BeastLair",lair);if(home!=null)n.putLong("BeastHome",home.asLong());}
    @Override public void readCustomDataFromNbt(NbtCompound n){super.readCustomDataFromNbt(n);dataTracker.set(KIND,n.getInt("BeastKind"));lair=n.getLong("BeastLair");home=n.contains("BeastHome")?BlockPos.fromLong(n.getLong("BeastHome")):null;}
}
