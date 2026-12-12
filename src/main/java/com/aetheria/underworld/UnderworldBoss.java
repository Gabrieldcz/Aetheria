package com.aetheria.underworld;

import com.aetheria.expansion.BossEffects;
import com.aetheria.expansion.BossMusicLink;
import com.aetheria.util.BossEncounterRules;
import com.aetheria.util.UnderworldRules;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.data.*;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.World;
import java.util.*;

/**
 * Motor compartilhado dos bosses do Submundo e dos mini bosses errantes: um golpe comprometido e telegrafado de cada vez
 * (todo perigo é desenhado no chão antes de acertar), três fases, uma coleira até onde ele despertou, vida escalada pelos
 * jogadores presentes, o teto de 12% do reino para qualquer golpe isolado que ele recebe e o teto de 45% para qualquer golpe que ele causa.
 * As subclasses escolhem o golpe de acordo com a luta e o executam tick a tick.
 */
public abstract class UnderworldBoss extends HostileEntity implements com.aetheria.util.GalleryPose {
    /** A boss never leaves its fight through a portal (as the Ender Dragon and the Wither): Herobrine fell into the
     *  End's exit portal mid-fight on 03/12 and was carried out of the End. */
    @Override public boolean canUsePortals(boolean allowVehicles){return false;}
    private static final TrackedData<Integer> MOVE=DataTracker.registerData(UnderworldBoss.class,TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Long> MOVE_START=DataTracker.registerData(UnderworldBoss.class,TrackedDataHandlerRegistry.LONG);
    private static final TrackedData<Integer> PHASE=DataTracker.registerData(UnderworldBoss.class,TrackedDataHandlerRegistry.INTEGER);
    protected final ServerBossBar bar;
    protected final List<Entity> owned=new ArrayList<>();
    private final Map<UUID,Integer> ownedUntil=new HashMap<>();
    private final BossMusicLink music;
    protected BlockPos home;
    protected int cooldown=60,moveTick,combatTicks,participants=1,lastMove,repeats,still,hidden,transition;
    protected boolean engaged;
    /** Pausa extra somada uma vez depois do golpe atual (um conjuro interrompido deixa o boss exposto). */
    protected int stagger;
    /** Quantas vezes este boss já tinha sido derrotado quando foi chamado de novo (0 na primeira luta). */
    protected int rematch;
    public void setRematch(int level){rematch=Math.clamp(level,0,5);}
    public int rematch(){return rematch;}
    private Vec3d lastTargetPos=Vec3d.ZERO;
    private int idle;
    private record Later(int at,Runnable run){}
    private final List<Later> later=new ArrayList<>();
    /** Executa {@code run} depois de {@code ticks} (cometas caindo, bombas, erupções); descartado se a luta reiniciar. */
    protected void later(int ticks,Runnable run){later.add(new Later(age+Math.max(1,ticks),run));}
    private void runLater(){
        if(later.isEmpty())return;
        var due=new ArrayList<Later>();later.removeIf(l->{if(l.at()<=age){due.add(l);return true;}return false;});
        for(var l:due)l.run().run();
    }
    protected final com.aetheria.util.PathThrottle chase=new com.aetheria.util.PathThrottle();
    protected int strafe=1;
    protected UnderworldBoss(EntityType<? extends HostileEntity> type,World world,BossBar.Color color,String music){
        super(type,world);experiencePoints=mini()?120:400;setPersistent();
        bar=new ServerBossBar(Text.empty(),color,BossBar.Style.NOTCHED_6);this.music=new BossMusicLink(music);
    }
    private String id;private Boolean mini;
    /** Caminho no registro (hades, cerberus, ...), consultado uma vez: as regras o leem várias vezes por tick. */
    public final String bossId(){if(id==null)id=net.minecraft.registry.Registries.ENTITY_TYPE.getId(getType()).getPath();return id;}
    /** Tudo, exceto os finais do arco (Hades, Zeus, Cronos), é mini boss. */
    public boolean mini(){if(mini==null)mini=!UnderworldRules.finale(bossId());return mini;}
    /** Até que distância de casa ele persegue antes de voltar andando e se curar. */
    protected int leash(){return 30;}
    protected abstract int chooseMove(ServerWorld w,PlayerEntity target,double distance);
    protected abstract void runMove(ServerWorld w,int move,int t,PlayerEntity target);
    /** Paleta de efeitos para as formas deste boss (BossEffects). */
    protected abstract int palette();
    /** Chamado quando a fase sobe (2, depois 3). */
    protected void onPhase(ServerWorld w,int phase){}
    /** Chamado uma vez quando a luta começa. */
    protected void onEngage(ServerWorld w,PlayerEntity target){}
    /** Entre golpes: aproximar e circular. Padrão: perseguir além de {@code far()}, circular em {@code near()}. */
    protected void between(ServerWorld w,PlayerEntity target,double d){
        if(age%5!=0)return;
        if(d>far()){chase.chase(this,target,speed());recover(target);return;}
        chase.reset();stuck.reset();
        if(random.nextInt(12)==0)strafe=-strafe;
        double[] at=com.aetheria.util.Tactics.orbit(target.getX(),target.getZ(),getX(),getZ(),near(),.5,strafe);
        if(home!=null&&Vec3d.ofBottomCenter(home).squaredDistanceTo(at[0],home.getY(),at[1])>(leash()-6)*(leash()-6)||!com.aetheria.util.MobSense.walkTo(this,at[0],at[1],speed()*.85))strafe=-strafe;
        getLookControl().lookAt(target,30,30);
    }
    private final com.aetheria.util.Tactics.Stuck stuck=new com.aetheria.util.Tactics.Stuck();
    /**
     * Perseguindo sem sair do lugar por um segundo e meio (uma coluna entre os dois, um canto do salão, a beira do
     * fosso): ele lê o que está no caminho, sobe um degrau ou contorna e, se estiver encurralado, dá alguns passos de volta para o
     * meio da arena para sair da pedra. Só apoio dos pés, a pé: nenhum golpe, tempo ou dano depende disso, e ele
     * não atravessa nada que já não pudesse atravessar andando.
     */
    private void recover(PlayerEntity target){
        if(!stuck.sample(getX(),getZ(),true,com.aetheria.util.GuardTactics.BOSS_STUCK_SAMPLES))return;
        stuck.reset();chase.reset();
        Vec3d to=target.getPos().subtract(getPos());
        if(com.aetheria.util.MobSense.ahead(this,to.x,to.z)==com.aetheria.util.MobSense.Obstacle.STEP&&isOnGround()&&com.aetheria.util.MobSense.headroom(this,1.25))getJumpControl().setActive();
        else if(!com.aetheria.util.MobSense.detour(this,target.getX(),target.getZ(),strafe,speed())&&home!=null){
            double[] u=com.aetheria.util.GuardTactics.unwedge(getX(),getZ(),home.getX()+.5,home.getZ()+.5,target.getX(),target.getZ(),strafe);
            com.aetheria.util.MobSense.walkTo(this,getX()+u[0]*4,getZ()+u[1]*4,speed());
        }
        strafe=-strafe;
    }
    protected double far(){return 7;}
    protected double near(){return 4;}
    protected double speed(){return 1;}

    public int move(){return dataTracker.get(MOVE);}
    public int bossPhase(){return dataTracker.get(PHASE);}
    /** Segundos desde o início do golpe atual (cliente e servidor leem o mesmo relógio). */
    public float moveSeconds(float delta){return (getWorld().getTime()-dataTracker.get(MOVE_START)+delta)/20F;}
    public boolean engaged(){return engaged;}
    @Override protected void initDataTracker(DataTracker.Builder b){super.initDataTracker(b);b.add(MOVE,0);b.add(MOVE_START,0L);b.add(PHASE,1);}
    @Override protected void initGoals(){
        goalSelector.add(0,new SwimGoal(this));
        goalSelector.add(5,new LookAtEntityGoal(this,PlayerEntity.class,32));goalSelector.add(6,new LookAroundGoal(this));
        // Só um jogador atrai a sua ira. A luta é só com jogadores (tick() recua para qualquer outra coisa), então um
        // companheiro invocado, um lobo domado ou um golem que o mordesse virava o "alvo" e reiniciava todo o
        // encontro enquanto o bicho vivesse: o boss simplesmente ficava parado. As mordidas deles ainda machucam; só não distraem.
        targetSelector.add(1,new RevengeGoal(this){@Override public boolean canStart(){return getAttacker() instanceof PlayerEntity&&super.canStart();}});
        targetSelector.add(2,new ActiveTargetGoal<>(this,PlayerEntity.class,false));
    }
    @Override public boolean tryAttack(Entity target){return false;} // todo golpe é um movimento avisado
    @Override protected boolean isDisallowedInPeaceful(){return false;}
    @Override public boolean cannotDespawn(){return true;}
    @Override public boolean canImmediatelyDespawn(double distance){return false;}
    protected boolean eligible(PlayerEntity p){return p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&p.squaredDistanceTo(this)<48*48;}

    @Override public boolean damage(DamageSource source,float amount){
        boolean forced=source.isOf(DamageTypes.GENERIC_KILL)||source.isOf(DamageTypes.OUT_OF_WORLD);
        if(!forced&&transition>0)return false;
        if(!forced&&source.getAttacker() instanceof UnderworldBoss)return false;
        return super.damage(source,BossEncounterRules.incomingDamage(amount,getMaxHealth(),forced));
    }
    @Override public void tick(){
        super.tick();
        if(!(getWorld() instanceof ServerWorld w))return;
        if(!isAlive()){cleanup();bar.clearPlayers();return;}
        if(home==null)home=getBlockPos();
        if(age%20==0){bar.setName(getDisplayName().copy().formatted(Formatting.GOLD));music.sync(w,this,engaged,this::eligible);}
        bar.setPercent(Math.clamp(getHealth()/getMaxHealth(),0,1));
        if(age%5==0)for(var p:w.getPlayers())if(eligible(p)&&(engaged||getVisibilityCache().canSee(p)))bar.addPlayer(p);else bar.removePlayer(p);
        tickOwned(w);runLater();
        if(w.getDifficulty()==Difficulty.PEACEFUL){setTarget(null);if(engaged)reset(w);return;}
        if(squaredDistanceTo(Vec3d.ofBottomCenter(home))>leash()*leash()){
            requestTeleport(home.getX()+.5,home.getY(),home.getZ()+.5);setTarget(null);reset(w);return;
        }
        if(!(getTarget() instanceof PlayerEntity p)||!eligible(p)){
            setTarget(null);if(engaged)reset(w);
            if(++idle>200&&age%20==0)heal(getMaxHealth()*.02F);
            return;
        }
        idle=0;
        if(!engaged){
            engaged=true;combatTicks=0;cooldown=40;participants=Math.max(1,w.getPlayers(this::eligible).size());
            float fraction=getHealth()/getMaxHealth();
            getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(UnderworldRules.health(bossId())*BossEncounterRules.healthScale(participants)*UnderworldRules.rematchHealth(rematch));
            setHealth(getMaxHealth()*fraction);
            onEngage(w,p);
        }
        combatTicks++;
        still=p.getPos().squaredDistanceTo(lastTargetPos)<.04?still+1:0;lastTargetPos=p.getPos();
        hidden=getVisibilityCache().canSee(p)?0:hidden+1;
        int phase=UnderworldRules.phase(getHealth(),getMaxHealth());
        if(phase>bossPhase()){
            dataTracker.set(PHASE,phase);transition=30;setMove(0);setInvisible(false);getNavigation().stop();
            BossEffects.nova(w,getPos(),6,palette());BossEffects.quake(w,getPos(),24,14,.7F);onPhase(w,phase);
        }
        if(transition>0){transition--;getNavigation().stop();return;}
        double d=Math.sqrt(horizontal(p));
        int m=move();
        if(m!=0){
            getNavigation().stop();
            runMove(w,m,moveTick,p);
            if(++moveTick>=UnderworldRules.length(bossId(),m)){setMove(0);setInvisible(false);cooldown=UnderworldRules.recovery(bossPhase(),combatTicks,mini())+stagger;stagger=0;}
            return;
        }
        if(--cooldown<=0&&(hidden<60||!mini())){
            int next=chooseMove(w,p,d);
            repeats=next==lastMove?repeats+1:0;lastMove=next;
            setMove(next);moveTick=0;getNavigation().stop();runMove(w,next,moveTick++,p);
            return;
        }
        between(w,p,d);
    }
    /** QA only ({@code /aetheria underworld cover}): starts a move now, aimed at whoever is the target this tick. */
    /** QA only (character/BossGallery): shows move {@code m} as if it began {@code tick} ticks ago, without running it. */
    @Override public void qaPose(int m,int tick){dataTracker.set(MOVE,m);dataTracker.set(MOVE_START,getWorld().getTime()-tick);}
    public void qaStart(int m){setMove(m);moveTick=0;cooldown=0;getNavigation().stop();}
    protected void setMove(int m){dataTracker.set(MOVE,m);dataTracker.set(MOVE_START,getWorld().getTime());}
    protected double horizontal(Entity e){double dx=e.getX()-getX(),dz=e.getZ()-getZ();return dx*dx+dz*dz;}
    protected Vec3d flat(Vec3d v){Vec3d f=new Vec3d(v.x,0,v.z);return f.lengthSquared()<1e-6?new Vec3d(0,0,1):f.normalize();}
    protected Vec3d toward(Entity e){return flat(e.getPos().subtract(getPos()));}
    protected void face(Entity e){double dx=e.getX()-getX(),dz=e.getZ()-getZ();float yaw=(float)(Math.toDegrees(Math.atan2(dz,dx))-90);setYaw(yaw);setBodyYaw(yaw);setHeadYaw(yaw);}
    /** Chão sob um ponto (o bloco sólido mais alto até 6 abaixo), para efeitos e lacaios. */
    protected Vec3d ground(ServerWorld w,Vec3d at){
        var pos=BlockPos.ofFloored(at.x,at.y+2,at.z);
        for(int i=0;i<10;i++){if(!w.getBlockState(pos.down()).getCollisionShape(w,pos.down()).isEmpty()&&w.getBlockState(pos).getCollisionShape(w,pos).isEmpty())return new Vec3d(at.x,pos.getY()+.05,at.z);pos=pos.down();}
        return new Vec3d(at.x,at.y+.05,at.z);
    }

    // ---------------------------------------------------------------- auxiliares de dano
    /** Quem um golpe pode atingir: os jogadores na luta e qualquer criatura que não esteja do lado do boss. */
    protected boolean victim(LivingEntity e){
        if(e==this||!e.isAlive()||owned.contains(e)||e instanceof UnderworldBoss||e instanceof com.aetheria.entity.StoryNpcEntity||e.isInvulnerable())return false;
        if(e instanceof PlayerEntity p)return eligible(p);
        return !(e instanceof HostileEntity)&&!(e instanceof net.minecraft.entity.decoration.ArmorStandEntity);
    }
    protected List<LivingEntity> victims(ServerWorld w,Vec3d center,double radius){
        return w.getEntitiesByClass(LivingEntity.class,new Box(center,center).expand(radius,4,radius),e->victim(e)&&e.getPos().squaredDistanceTo(center.x,e.getY(),center.z)<=radius*radius&&Math.abs(e.getY()-center.y)<4);
    }
    /** Um golpe escalado e limitado. Segundos de fogo e um efeito curto vão junto quando informados. */
    private int impactAge=-1;
    /** The sound of a blow landing, by boss and by kind (magic or physical). */
    protected String impactSound(boolean magic){
        return switch(bossId()){
            case "zeus"->magic?"spark_zap":"hit_heavy";
            case "cerberus"->magic?"fire_burst":"strike_bite";
            case "medusa","brood_mother"->magic?"poison_hiss":"strike_bite";
            case "headless_knight"->magic?"fire_burst":"hit_blade";
            case "wendigo"->magic?"frost_shatter":"strike_claw";
            case "swamp_hag"->magic?"poison_hiss":"strike_thud";
            case "scorpion_king"->magic?"poison_hiss":"strike_sting";
            case "cronos"->magic?"boss_impact_astral":"hit_heavy";
            default->magic?"boss_impact_void":"hit_heavy";
        };
    }
    // The bosses that had only the generic hostile hurt and death sounds; the others keep their own overrides.
    @Override protected net.minecraft.sound.SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource s){
        return switch(bossId()){case "hades"->net.minecraft.sound.SoundEvents.ENTITY_WITHER_HURT;case "zeus"->net.minecraft.sound.SoundEvents.ENTITY_EVOKER_HURT;case "cronos"->net.minecraft.sound.SoundEvents.ENTITY_RAVAGER_HURT;
            case "medusa"->net.minecraft.sound.SoundEvents.ENTITY_DROWNED_HURT;case "cerberus"->net.minecraft.sound.SoundEvents.ENTITY_WOLF_HURT;case "charon"->net.minecraft.sound.SoundEvents.ENTITY_WITHER_SKELETON_HURT;default->super.getHurtSound(s);};
    }
    @Override protected net.minecraft.sound.SoundEvent getDeathSound(){
        return switch(bossId()){case "hades"->net.minecraft.sound.SoundEvents.ENTITY_WITHER_DEATH;case "zeus"->net.minecraft.sound.SoundEvents.ENTITY_EVOKER_DEATH;case "cronos"->net.minecraft.sound.SoundEvents.ENTITY_RAVAGER_DEATH;
            case "medusa"->net.minecraft.sound.SoundEvents.ENTITY_DROWNED_DEATH;case "cerberus"->net.minecraft.sound.SoundEvents.ENTITY_WOLF_DEATH;case "charon"->net.minecraft.sound.SoundEvents.ENTITY_WITHER_SKELETON_DEATH;default->super.getDeathSound();};
    }
    @Override public float getSoundPitch(){
        return switch(bossId()){case "hades","cronos"->.6F;case "zeus"->.7F;case "cerberus"->.55F;case "charon"->.75F;default->super.getSoundPitch();};
    }
    protected boolean strike(LivingEntity e,float base,boolean magic,int fireSeconds,StatusEffectInstance rider){
        // Golpes físicos são em grande parte absorvidos pela armadura (magia não): batem mais forte para que um jogador equipado ainda os sinta.
        float damage=base*BossEncounterRules.damageScale(participants,combatTicks)*UnderworldRules.rematchDamage(rematch)*UnderworldRules.blowScale(magic,mini());
        if(e instanceof PlayerEntity p)damage=Math.min(damage,p.getMaxHealth()*.45F);
        boolean took=e.damage(magic?getDamageSources().indirectMagic(this,this):getDamageSources().mobAttack(this),damage);
        // Where a blow lands it is heard (once a tick, however many it strikes).
        if(took&&e instanceof PlayerEntity&&age!=impactAge&&getWorld() instanceof ServerWorld sw){impactAge=age;com.aetheria.registry.ModSounds.play(sw,e.getPos(),impactSound(magic),net.minecraft.sound.SoundCategory.HOSTILE,.9F,.9F+random.nextFloat()*.2F);}
        if(took&&fireSeconds>0)e.setOnFireFor(fireSeconds);
        if(took&&rider!=null)e.addStatusEffect(new StatusEffectInstance(rider));
        return took;
    }
    protected int strikeArea(ServerWorld w,Vec3d center,double radius,float base,boolean magic,int fire,StatusEffectInstance rider){
        int n=0;for(var e:victims(w,center,radius))if(strike(e,base,magic,fire,rider))n++;return n;
    }
    /**
     * Blows that travel from where they start (lanes, sweeps, the chain) stop at stone: the columns of the hall and the
     * temple and the hour stones of the vault are cover from them, as their arenas promise. What falls from above
     * (comets, the soul rain, the judgement) and what rolls along the floor (ripples) is not stopped (F5).
     */
    protected boolean exposed(ServerWorld w,Vec3d from,LivingEntity e){return clearLine(w,from.add(0,1.1,0),e);}
    protected boolean clearLine(ServerWorld w,Vec3d a,LivingEntity e){
        Vec3d b=e.getPos().add(0,Math.min(1.1,e.getHeight()*.6),0);
        return w.raycast(new net.minecraft.world.RaycastContext(a,b,net.minecraft.world.RaycastContext.ShapeType.COLLIDER,net.minecraft.world.RaycastContext.FluidHandling.NONE,this)).getType()==net.minecraft.util.hit.HitResult.Type.MISS;
    }
    /** Strikes along a ground lane a..b within {@code half} blocks of its axis (not behind cover, see {@link #exposed}). */
    protected int strikeLane(ServerWorld w,Vec3d a,Vec3d b,double half,float base,boolean magic,int fire,StatusEffectInstance rider){
        Vec3d mid=a.add(b).multiply(.5);double len=a.distanceTo(b);int n=0;
        for(var e:victims(w,mid,len/2+half+1))if(segment(e.getPos(),a,b)<=half+e.getWidth()/2&&exposed(w,a,e)&&strike(e,base,magic,fire,rider))n++;
        return n;
    }
    /** Atinge dentro de um setor no chão, do boss em direção a {@code dir}. */
    protected int strikeCone(ServerWorld w,Vec3d apex,Vec3d dir,double reach,double halfAngle,float base,boolean magic,int fire,StatusEffectInstance rider){
        Vec3d f=flat(dir);int n=0;double cos=Math.cos(halfAngle);
        for(var e:victims(w,apex,reach+1)){Vec3d to=e.getPos().subtract(apex);Vec3d h=new Vec3d(to.x,0,to.z);double len=h.length();
            if(len<=reach+e.getWidth()/2&&(len<1||h.normalize().dotProduct(f)>=cos)&&(len<1.5||exposed(w,apex,e))&&strike(e,base,magic,fire,rider))n++;}
        return n;
    }
    static double segment(Vec3d p,Vec3d a,Vec3d b){
        double ax=a.x,az=a.z,bx=b.x-ax,bz=b.z-az,px=p.x-ax,pz=p.z-az;double len=bx*bx+bz*bz;
        double t=len<1e-6?0:Math.clamp((px*bx+pz*bz)/len,0,1);double dx=px-bx*t,dz=pz-bz*t;return Math.sqrt(dx*dx+dz*dz);
    }
    protected void knock(LivingEntity e,Vec3d from,double strength,double up){
        Vec3d d=flat(e.getPos().subtract(from)).multiply(strength);e.addVelocity(d.x,up,d.z);e.velocityModified=true;
    }

    // ---------------------------------------------------------------- lacaios
    /** Invoca um lacaio seu: ele luta pelo boss, não dropa nada e some depois de {@code lifetime} ticks ou junto com o boss. */
    protected MobEntity summon(ServerWorld w,EntityType<? extends MobEntity> type,Vec3d at,int lifetime,PlayerEntity target){
        var e=type.create(w);if(e==null)return null;
        Vec3d g=ground(w,at);e.refreshPositionAndAngles(g.x,g.y,g.z,random.nextFloat()*360,0);
        e.addCommandTag("aetheria_minion");e.setPersistent();
        if(!w.isSpaceEmpty(e))return null;
        e.initialize(w,w.getLocalDifficulty(e.getBlockPos()),SpawnReason.MOB_SUMMONED,null);
        for(var slot:EquipmentSlot.values())e.setEquipmentDropChance(slot,0);
        e.setTarget(target);
        if(!w.spawnEntity(e))return null;
        owned.add(e);ownedUntil.put(e.getUuid(),age+lifetime);
        w.spawnParticles(net.minecraft.particle.ParticleTypes.SOUL_FIRE_FLAME,g.x,g.y+.5,g.z,14,.3,.6,.3,.02);
        return e;
    }
    protected int minions(){owned.removeIf(e->!e.isAlive());return owned.size();}
    private void tickOwned(ServerWorld w){
        if(age%10!=0)return;
        owned.removeIf(e->{
            boolean gone=!e.isAlive()||ownedUntil.getOrDefault(e.getUuid(),0)<age;
            if(gone&&e.isAlive()){w.spawnParticles(net.minecraft.particle.ParticleTypes.SMOKE,e.getX(),e.getY()+.6,e.getZ(),8,.2,.4,.2,.01);e.discard();}
            if(gone)ownedUntil.remove(e.getUuid());
            return gone;
        });
    }
    private void cleanup(){for(var e:owned)if(e.isAlive())e.discard();owned.clear();ownedUntil.clear();}
    protected void reset(ServerWorld w){engaged=false;stagger=0;later.clear();setMove(0);moveTick=0;cooldown=60;transition=0;setInvisible(false);music.stop(w,this,false);cleanup();getNavigation().stop();}
    /** Falas ditas a todos na luta (chat e barra de ação). */
    protected void say(ServerWorld w,String key){
        var line=Text.translatable("boss.aetheria."+bossId()+"."+key);
        for(var p:w.getPlayers(this::eligible))p.sendMessage(getDisplayName().copy().formatted(Formatting.DARK_RED).append(Text.literal(": ").formatted(Formatting.GRAY)).append(line.copy().formatted(Formatting.GRAY)),false);
    }
    protected void title(ServerWorld w,String subtitleKey){
        for(var p:w.getPlayers(this::eligible)){
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket(10,50,20));
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(getDisplayName().copy().formatted(Formatting.GOLD)));
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.SubtitleS2CPacket(Text.translatable("boss.aetheria."+bossId()+"."+subtitleKey)));
        }
    }
    @Override public void onDeath(DamageSource s){
        // A vitória (falas, títulos, história) só numa derrota de verdade em luta, nunca por um /kill num salão vazio.
        if(getWorld() instanceof ServerWorld w){boolean won=engaged||s.getAttacker() instanceof PlayerEntity;music.stop(w,this,won);if(won)onDefeat(w);}
        cleanup();bar.clearPlayers();super.onDeath(s);
    }
    protected void onDefeat(ServerWorld w){}
    /** Uma revanche vencida paga mais: rolagens extras da mesma loot table, mais um baú bônus garantido de nível alto na revanche >= 3. */
    @Override protected void dropLoot(net.minecraft.entity.damage.DamageSource source,boolean causedByPlayer){
        // Loot is for a fight: a boss that dies in an empty hall (a /kill, lava with no one near) leaves nothing (F5).
        if(!engaged&&!causedByPlayer)return;
        super.dropLoot(source,causedByPlayer);
        if(causedByPlayer){
            for(int i=0;i<UnderworldRules.rematchBonusRolls(rematch);i++)super.dropLoot(source,true);
            if(rematch>=3&&getWorld() instanceof ServerWorld w){
                dropStack(new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND,rematch-1));
                dropStack(new net.minecraft.item.ItemStack(net.minecraft.item.Items.ECHO_SHARD,rematch-2));
                var gems=new net.minecraft.item.Item[]{com.aetheria.gear.GemGear.RUBY,com.aetheria.gear.GemGear.SAPPHIRE,com.aetheria.gear.GemGear.TOPAZ};
                dropStack(new net.minecraft.item.ItemStack(gems[Math.floorMod(getUuid().hashCode()+rematch,gems.length)],rematch>=5?3:2));
                if(rematch>=5){
                    dropStack(new net.minecraft.item.ItemStack(net.minecraft.item.Items.GOLDEN_APPLE,2));
                    dropStack(new net.minecraft.item.ItemStack(net.minecraft.item.Items.EXPERIENCE_BOTTLE,12));
                }
                for(var p:w.getPlayers(pl->pl.squaredDistanceTo(this)<48*48)){
                    p.sendMessage(Text.translatable("message.aetheria.rematch.tier_bonus",rematch).formatted(Formatting.GOLD),false);
                }
            }
        }
    }
    @Override public void remove(RemovalReason r){cleanup();bar.clearPlayers();super.remove(r);}
    @Override public void onStartedTrackingBy(net.minecraft.server.network.ServerPlayerEntity p){super.onStartedTrackingBy(p);}
    @Override public void onStoppedTrackingBy(net.minecraft.server.network.ServerPlayerEntity p){super.onStoppedTrackingBy(p);bar.removePlayer(p);}
    @Override protected void updatePostDeath(){
        super.updatePostDeath();
        if(getWorld() instanceof ServerWorld w)w.spawnParticles(net.minecraft.particle.ParticleTypes.SOUL,getX(),getY()+getHeight()*.5,getZ(),8,.5,getHeight()*.4,.5,.04);
    }
    @Override public void writeCustomDataToNbt(NbtCompound n){super.writeCustomDataToNbt(n);if(home!=null)n.putLong("UnderworldHome",home.asLong());n.putInt("UnderworldRematch",rematch);}
    @Override public void readCustomDataFromNbt(NbtCompound n){super.readCustomDataFromNbt(n);if(n.contains("UnderworldHome"))home=BlockPos.fromLong(n.getLong("UnderworldHome"));rematch=n.getInt("UnderworldRematch");}
}
