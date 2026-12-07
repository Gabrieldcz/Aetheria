package com.aetheria.expansion;

import com.aetheria.entity.ModEntities;
import com.aetheria.util.BossEncounterRules;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.*;
import net.minecraft.entity.mob.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.*;
import java.util.*;

/** Padrões comprometidos e avisados, com ciclo de vida limitado e pertencente ao encontro. */
public final class RealmBossEntity extends HostileEntity {
    /** A boss never leaves its fight through a portal (as the Ender Dragon and the Wither): Herobrine fell into the
     *  End's exit portal mid-fight on 03/12 and was carried out of the End. */
    @Override public boolean canUsePortals(boolean allowVehicles){return false;}
    private static final TrackedData<Integer> ATTACK=DataTracker.registerData(RealmBossEntity.class,TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Long> START=DataTracker.registerData(RealmBossEntity.class,TrackedDataHandlerRegistry.LONG);
    /** O ciclo aéreo de Herobrine (GROUND, RISE, AIR, FALL, LANDING) e seu gesto de provocação, cada um com seu tick de início. */
    private static final TrackedData<Integer> FLIGHT=DataTracker.registerData(RealmBossEntity.class,TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Long> FLIGHT_START=DataTracker.registerData(RealmBossEntity.class,TrackedDataHandlerRegistry.LONG);
    private static final TrackedData<Integer> TAUNT=DataTracker.registerData(RealmBossEntity.class,TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Long> TAUNT_START=DataTracker.registerData(RealmBossEntity.class,TrackedDataHandlerRegistry.LONG);
    /** A entrada pousa primeiro no pilar do End (o cliente posiciona o cume e o salto a partir dele). */
    private static final TrackedData<Boolean> PILLAR=DataTracker.registerData(RealmBossEntity.class,TrackedDataHandlerRegistry.BOOLEAN);
    public static final int GROUND=0,RISE=1,AIR=2,FALL=3,LANDING=4;
    /** Gestos de provocação: braços cruzados, dedo chamando, risada, dar de ombros, costas viradas, limpar o ombro. */
    public static final int TAUNT_CROSS=1,TAUNT_BECKON=2,TAUNT_LAUGH=3,TAUNT_SHRUG=4,TAUNT_BACK=5,TAUNT_BRUSH=6;
    private final ServerBossBar bar=new ServerBossBar(Text.empty(),BossBar.Color.PURPLE,BossBar.Style.NOTCHED_10);
    private final BossEncounterRules.Deck deck=new BossEncounterRules.Deck();
    private final java.util.Random shuffle=new java.util.Random();
    private final List<Entity> owned=new ArrayList<>();
    private final Map<UUID,Integer> minionExpiry=new HashMap<>();
    private BlockPos home;
    private Vec3d mark=Vec3d.ZERO,beam=Vec3d.ZERO,safe=Vec3d.ZERO;
    private int phase=1,cooldown=70,resetTicks,casts,elapsed,windup,combatTicks,participants=1,arenaTicks,nextArena=BossEncounterRules.ARENA_COOLDOWN_TICKS;
    private BossEncounterRules.Pattern pattern=new BossEncounterRules.Pattern(1,1);
    private int arenaPhase=1;
    private double tideAngle;
    private record RootMark(Vec3d at,int erupt){}
    private final List<RootMark> rootMarks=new ArrayList<>();
    private boolean engaged;
    private int transition,finalCasts,blinkTicks,blinkCooldown=120;
    private Vec3d blinkTo=Vec3d.ZERO;
    private final Set<String> stable=new HashSet<>();
    private int airCastsLeft,groundTicks,tauntCooldown=60,mockCooldown,dodgeReady;
    private double orbitAngle,orbitDir=1,floorY;
    private Vec3d fallFrom=Vec3d.ZERO,fallTo=Vec3d.ZERO,riseFrom=Vec3d.ZERO;
    private final Map<String,Integer> lastLine=new HashMap<>();
    private final com.aetheria.util.PathThrottle chase=new com.aetheria.util.PathThrottle();
    private static final BossBar.Color[] BAR_COLORS={BossBar.Color.PURPLE,BossBar.Color.RED,BossBar.Color.BLUE,BossBar.Color.GREEN,BossBar.Color.PINK};
    private boolean idleReset;
    /** Ticks restantes da descida pelo céu do End (0 = no chão). */
    private int descent;
    private Vec3d landing=Vec3d.ZERO;
    /** Onde a entrada começa quando o pilar do End o leva para cima (null: ele desce do céu em vez disso). */
    private Vec3d perch;
    public static final int DESCENT=600,DESCENT_HEIGHT=72,PERCH_DROP=34;
    /** Entrada pelo pilar, como frações da descida: no cume, agachado na borda, saltando para dentro do santuário. */
    public static final float PERCH_ARRIVE=.40F,PERCH_CROUCH=.86F,PERCH_LEAP=.94F;
    public boolean pillarEntrance(){return dataTracker.get(PILLAR);}
    public boolean descending(){return descent>0;}
    /** Progresso 0..1 da descida, para o renderer e a música. */
    public float descentProgress(){
        // O cliente nunca vê o contador da descida; em vez disso, lê o mesmo relógio a partir do início do ataque.
        if(getWorld().isClient())return attack()==10?Math.clamp(animationSeconds(0)*20F/DESCENT,0,1):1;
        return descent<=0?1:1-descent/(float)DESCENT;
    }
    /** A luz em volta de Herobrine vai muito além do corpo; continue desenhando-o enquanto qualquer parte dela estiver na tela. */
    @Override public Box getVisibilityBoundingBox(){return finalBoss()?getBoundingBox().expand(9):super.getVisibilityBoundingBox();}
    public boolean finalBoss(){return getType()==RealmBosses.HEROBRINE;}
    private int currentPhase(){return finalBoss()?com.aetheria.util.FinalEncounterRules.phase(getHealth(),getMaxHealth()):BossEncounterRules.phase(getHealth(),getMaxHealth());}
    private boolean seal(int n){return stable.contains(com.aetheria.util.FinalEncounterRules.CHAPTERS.get(n+1));}
    private void speak(ServerWorld w,String line){for(var p:w.getPlayers(this::eligible)){p.sendMessage(Text.literal("Herobrine: "+line));p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket(5,40,15));p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(Text.translatable("message.aetheria.herobrine.phase",phase)));p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.SubtitleS2CPacket(Text.literal(line)));}com.aetheria.Aetheria.LOGGER.info("[Final] phase={} line={}",phase,line);}
    /** Os guardiões se apresentam uma vez por combate: o nome como título, o epíteto do selo como subtítulo. */
    private static final int PHASE_HOLD=30;
    private int phaseHold;private boolean announced;
    /** The line under the screen as a guardian changes phase (boss.aetheria.<id>.phase2/3). */
    private void phaseLine(ServerWorld w){
        var line=Text.translatable("boss.aetheria."+net.minecraft.registry.Registries.ENTITY_TYPE.getId(getType()).getPath()+".phase"+phase).formatted(net.minecraft.util.Formatting.GOLD);
        for(var p:w.getPlayers(this::eligible)){p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket(5,40,15));p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(Text.empty()));p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.SubtitleS2CPacket(line));}
    }
    /** The blast of this boss's element (Herobrine's is the void's; element() is 0 for him, the Sentinela's). */
    private String impactSound(){return com.aetheria.registry.ModSounds.bossImpact(finalBoss()?4:element());}
    private void announce(ServerWorld w){
        String epithet=new String[]{"O céu que não esquece","A forja que não se apaga","A maré que não devolve","A raiz que não solta","O eco que não termina"}[element()];
        for(var p:w.getPlayers(this::eligible)){p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket(10,50,20));p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(getDisplayName().copy().formatted(net.minecraft.util.Formatting.GOLD)));p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.SubtitleS2CPacket(Text.literal(epithet)));}
    }
    /** Ele lê a luta (distância, alguém parado, um arqueiro, alguém escondido, quem está fraco) em vez de sortear; a
     *  assinatura da fase ainda volta a cada terceiro lançamento quando couber. */
    private int finalAttack(PlayerEntity p){
        boolean signatureTurn=finalCasts++%3==0;
        int minions=(int)owned.stream().filter(e->e instanceof MobEntity&&e.isAlive()).count();
        int a=com.aetheria.util.Tactics.herobrineAttack(Math.sqrt(horizontalDistance(p)),still.ticks(),ranged(p),hiddenTicks,getHealth()/getMaxHealth(),p.getHealth()/p.getMaxHealth(),minions,phase,com.aetheria.util.FinalEncounterRules.signature(phase),signatureTurn,lastAttack,repeats,random.nextDouble());
        repeats=a==lastAttack?repeats+1:0;lastAttack=a;return a;
    }
    private double horizontalDistance(Entity e){double dx=e.getX()-getX(),dz=e.getZ()-getZ();return dx*dx+dz*dz;}
    private static boolean ranged(PlayerEntity p){for(var stack:new net.minecraft.item.ItemStack[]{p.getMainHandStack(),p.getOffHandStack()})if(stack.getItem() instanceof net.minecraft.item.RangedWeaponItem||stack.getItem() instanceof net.minecraft.item.TridentItem)return true;return false;}
    private int hiddenTicks,recentHits,lastHitAt=-999,counters,lastAttack,repeats,flipCooldown,groundThink;
    private Vec3d airVel=Vec3d.ZERO;

    private int damagePattern;
    /** Os bosses sempre podem ser atingidos enquanto lançam poderes (inclusive padrões de arena e lançamentos aéreos de Herobrine). */
    /** F5: during a pattern or an arena warning a blow lands at a fifth (BossEncounterRules.warded); Herobrine too, until his arena warning ends and never in a transition. */
    public boolean warded(){return finalBoss()?transition==0&&BossEncounterRules.warded(engaged,attack(),arenaTicks,com.aetheria.util.FinalEncounterRules.arenaWardEnd()):BossEncounterRules.warded(engaged,attack(),arenaTicks);}
    private int wardRing=-99;
    /**
     * The middle of the arena. The seal guardians stand 8 blocks north of their sanctuary's centre when they appear
     * (city/SealSanctuaries), and until F5 their arenas were drawn around that spot, which left the south of the
     * sanctuary out of reach of every arena; now they are drawn around the sanctuary itself.
     */
    private Vec3d arenaCenter(){
        Vec3d h=Vec3d.ofBottomCenter(home);
        for(String tag:getCommandTags())if(tag.startsWith("aetheria_seal_"))return h.add(0,0,8);
        return h;
    }
    private int arenaAfter(int ticks){return finalBoss()?BossEncounterRules.nextArenaTick(ticks):BossEncounterRules.nextRealmArenaTick(ticks);}
    private String musicEvent=defaultMusic();
    /** Cada guardião tem seu próprio tema; o NBT RealmMusic ainda pode sobrescrevê-lo. */
    private String defaultMusic(){return finalBoss()?"aetheria:music.final_1":"aetheria:music."+new String[]{"sentinel_battle","archon_battle","tide_battle","root_battle","void_battle"}[element()];}
    private final Set<UUID> musicAudience=new HashSet<>();
    public RealmBossEntity(EntityType<? extends HostileEntity> type,World world){super(type,world);experiencePoints=100;setPersistent();}
    public boolean fire(){return getType()==RealmBosses.CINDER;}
    /** 0 Sentinela, 1 Arconte, 2 Maré, 3 Raiz, 4 Vazio (o boss final informa 0). */
    public int element(){var t=getType();return t==RealmBosses.CINDER?1:t==RealmBosses.TIDE?2:t==RealmBosses.ROOT?3:t==RealmBosses.VOID?4:0;}
    /** Paleta de efeitos: 0 arcano, 1 fogo, 2 maré, 3 seiva; Vazio reaproveita o violeta arcano. */
    public int palette(){int e=element();return e==4?0:e;}
    /** Paleta renderizada por frame (SpellFx): o dourado celeste da Sentinela, o fogo do Arconte, a maré de Maré, a seiva de Raiz, o vazio de Vazio. */
    public int fxPalette(){if(finalBoss())return BossEffects.VOID;return switch(element()){case 1->BossEffects.FIRE;case 2->BossEffects.TIDE;case 3->BossEffects.SAP;case 4->BossEffects.VOID;default->BossEffects.STORM;};}
    /** Um círculo de perigo avisado: Herobrine mantém seus anéis planos, os guardiões desenham o círculo rúnico do seu elemento. */
    private void zone(ServerWorld w,Vec3d at,double radius,int warning){BossEffects.sigil(w,at,radius,fxPalette(),warning);}
    private int laserPalette(){return fxPalette();}
    /** Só o Arconte usa o rig e os clipes licenciados de mago; a Sentinela usa o do despertador; os guardiões dos selos têm modelos originais. */
    public boolean magusRig(){return fire();}
    public int attack(){return dataTracker.get(ATTACK);}
    public float animationSeconds(float delta){return (getWorld().getTime()-dataTracker.get(START)+delta)/20F;}
    public int casts(){return casts;}
    public int phase(){return phase;}
    public boolean engaged(){return engaged;}
    public int transientCount(){return (int)owned.stream().filter(Entity::isAlive).count();}
    public int combatTicks(){return combatTicks;}
    @Override protected void initDataTracker(DataTracker.Builder b){super.initDataTracker(b);b.add(ATTACK,0);b.add(START,0L);b.add(FLIGHT,GROUND);b.add(FLIGHT_START,0L);b.add(TAUNT,0);b.add(TAUNT_START,0L);b.add(PILLAR,false);}
    public int flight(){return dataTracker.get(FLIGHT);}
    /** Ticks (com o tick parcial) desde que o estado de voo atual começou. */
    public float flightTicks(float delta){return getWorld().getTime()-dataTracker.get(FLIGHT_START)+delta;}
    public int taunt(){return dataTracker.get(TAUNT);}
    public float tauntTicks(float delta){return getWorld().getTime()-dataTracker.get(TAUNT_START)+delta;}
    public boolean airborne(){int f=flight();return f==RISE||f==AIR;}
    @Override protected void initGoals(){
        goalSelector.add(0,new SwimGoal(this));
        goalSelector.add(5,new LookAtEntityGoal(this,PlayerEntity.class,32));goalSelector.add(6,new LookAroundGoal(this));
        // Só um jogador atrai sua ira: a luta é só com jogadores (tick() reinicia o encontro para qualquer outra coisa),
        // então um companheiro, um lobo domado ou um golem que o atingisse virava o "alvo" e reiniciava a luta inteira
        // enquanto o bicho vivesse. Os golpes deles ainda acertam; só não o distraem.
        targetSelector.add(1,new RevengeGoal(this){@Override public boolean canStart(){return getAttacker() instanceof PlayerEntity&&super.canStart();}});
        targetSelector.add(2,new ActiveTargetGoal<>(this,PlayerEntity.class,false));
    }
    @Override protected SoundEvent getAmbientSound(){return com.aetheria.registry.ModSounds.creature(finalBoss()?"herobrine":"guardian","ambient");}
    @Override protected SoundEvent getHurtSound(DamageSource source){return com.aetheria.registry.ModSounds.creature(finalBoss()?"herobrine":"guardian","hurt");}
    @Override protected SoundEvent getDeathSound(){return com.aetheria.registry.ModSounds.creature(finalBoss()?"herobrine":"guardian","death");}
    @Override public float getSoundPitch(){return super.getSoundPitch()*(finalBoss()?1:new float[]{1.05F,.9F,.95F,.85F,.8F}[element()]);}
    @Override public int getMinAmbientSoundDelay(){return 240;}
    @Override public boolean isFireImmune(){return fire()||super.isFireImmune();}
    @Override protected boolean isDisallowedInPeaceful(){return false;}
    @Override public boolean tryAttack(Entity target){return false;} // Todos os golpes pertencem ao combo avisado.
    @Override public boolean damage(DamageSource source,float amount){
        boolean forced=source.isOf(net.minecraft.entity.damage.DamageTypes.GENERIC_KILL)||source.isOf(net.minecraft.entity.damage.DamageTypes.OUT_OF_WORLD);
        if(!forced&&descent>0)return false;
        boolean ward=!forced&&warded()&&source.getAttacker() instanceof PlayerEntity;
        if(ward&&age-wardRing>=8&&getWorld() instanceof ServerWorld w){
            // The blow glances off the ward: it is heard and seen, so a fifth of the damage never reads as a missed hit.
            wardRing=age;w.playSound(null,getX(),getY()+1,getZ(),net.minecraft.sound.SoundEvents.ITEM_SHIELD_BLOCK,SoundCategory.HOSTILE,.9F,1.35F);
            w.spawnParticles(ParticleTypes.ENCHANTED_HIT,getX(),getY()+1.3,getZ(),10,.5,.6,.5,.15);
            // In the air Herobrine scoffs at the blow (his aerial casts were untouchable until November).
            if(finalBoss()&&airborne()&&mockCooldown<=0&&source.getAttacker() instanceof PlayerEntity p){w.spawnParticles(ParticleTypes.END_ROD,getX(),getY()+1.1,getZ(),6,.4,.6,.4,.05);mock(w,"air",p);}
        }
        boolean took=super.damage(source,BossEncounterRules.incomingDamage(BossEncounterRules.wardedDamage(amount,ward),getMaxHealth(),forced));
        if(took&&finalBoss()&&!forced&&flight()==GROUND&&source.getAttacker() instanceof PlayerEntity){if(combatTicks-lastHitAt>50)recentHits=0;recentHits++;lastHitAt=combatTicks;}
        // No chão ele deixa que o acertem e responde com desprezo: limpa o ombro, solta uma fala sobre o golpe.
        if(took&&finalBoss()&&!forced&&flight()==GROUND&&attack()==0&&source.getAttacker() instanceof PlayerEntity p&&getWorld() instanceof ServerWorld w&&random.nextFloat()<.22F){
            if(taunt()==0)gesture(TAUNT_BRUSH);
            if(mockCooldown<=0)mock(w,"hit",p);
        }
        return took;
    }
    private boolean eligible(PlayerEntity p){return p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&p.squaredDistanceTo(this)<48*48;}
    @Override public void tick(){
        super.tick();if(!(getWorld() instanceof ServerWorld w))return;
        if(!isAlive()){cleanup();bar.clearPlayers();return;}
        if(descent>0){descend(w);return;}
        if(home==null){home=getBlockPos();if(finalBoss()&&getCommandTags().contains("aetheria_final")&&!getCommandTags().contains("aetheria_end")){var site=com.aetheria.city.SealSanctuaries.region(getServer(),6);if(site!=null)home=new BlockPos(site.x(),site.y()+1,site.z());}}
        // O nome e a cor raramente mudam e o público é atualizado quatro vezes por segundo: nada de Text ou raycasts por tick.
        // Six notches tell the HUD the bar has three phases, twenty that it has four (client/hud/BossBars).
        if(age%20==0){bar.setName(getDisplayName());bar.setColor(BAR_COLORS[element()]);bar.setStyle(finalBoss()?BossBar.Style.NOTCHED_20:BossBar.Style.NOTCHED_6);}
        bar.setPercent(Math.clamp(getHealth()/getMaxHealth(),0,1));
        // Once the fight is on, the bar stays while the player takes cover (it used to vanish behind every pillar).
        if(age%5==0)for(var p:w.getPlayers())if(eligible(p)&&(engaged||getVisibilityCache().canSee(p)))bar.addPlayer(p);else bar.removePlayer(p);
        if(w.getDifficulty()==Difficulty.PEACEFUL){setTarget(null);resetEncounter();return;}
        if(finalBoss()){if(mockCooldown>0)mockCooldown--;glide(w);}
        if(squaredDistanceTo(Vec3d.ofCenter(home))>28*28){if(finalBoss())land();refreshPositionAndAngles(home.getX()+.5,home.getY(),home.getZ()+.5,getYaw(),0);setTarget(null);resetEncounter();return;}
        var target=getTarget();
        // With others still in the fight, losing one foe turns the boss to the next instead of starting over (F5).
        if(engaged&&(!(target instanceof PlayerEntity gone)||!eligible(gone))){var other=w.getClosestPlayer(getX(),getY(),getZ(),32,e->e instanceof PlayerEntity q&&eligible(q));if(other!=null){setTarget(other);target=other;}}
        if(!(target instanceof PlayerEntity p)||!eligible(p)){
            // Reinicia uma vez ao perder o alvo, não a cada tick ocioso (o reinício percorre todos os jogadores por causa da música).
            setTarget(null);if(!idleReset||airborne()){resetEncounter();idleReset=true;}
            if(++resetTicks>600){heal(4);phase=currentPhase();}
            return;
        }
        resetTicks=0;idleReset=false;
        if(finalBoss()){still.update(p.getX(),p.getY(),p.getZ(),1);if(getVisibilityCache().canSee(p))hiddenTicks=0;else hiddenTicks++;if(flipCooldown>0)flipCooldown--;}
        if(!engaged){
            engaged=true;if(finalBoss())musicEvent="aetheria:music.final_"+phase;combatTicks=0;arenaTicks=0;nextArena=arenaAfter(0);
            participants=Math.max(1,w.getPlayers(this::eligible).size());
            float fraction=getHealth()/getMaxHealth();
            getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue((finalBoss()?840:BossEncounterRules.guardianHealth(element()))*BossEncounterRules.healthScale(participants));
            setHealth(getMaxHealth()*fraction);
            if(finalBoss()){stable.clear();for(var player:w.getPlayers(this::eligible))for(String chapter:com.aetheria.util.FinalEncounterRules.CHAPTERS)if(com.aetheria.quests.QuestDataAttachment.get(player).isClaimed(chapter))stable.add(chapter);speak(w,"Eu lhes ofereci um mundo sem perda.");
                // Primeiro um breve olhar para eles, de braços cruzados, antes de alçar voo.
                groundTicks=com.aetheria.util.FinalEncounterRules.groundWindow(phase)-70;if(flight()==GROUND)gesture(TAUNT_CROSS);}
            else if(!announced){announced=true;announce(w);}
        }
        combatTicks++;
        if(finalBoss()&&combatTicks%12==0){var at=getPos().add(0,1.1,0);com.aetheria.network.CombatEffectPayload.send(w,3,at,at,.85,3,0,18);}
        if(finalBoss()&&transition>0){getNavigation().stop();if(transition%4==0)w.spawnParticles(ParticleTypes.REVERSE_PORTAL,getX(),getY()+1.2,getZ(),12,.6,1,.6,.08);if(--transition==0)dataTracker.set(ATTACK,0);return;}
        if(finalBoss()){
            if(combatTicks%5==0)w.spawnParticles(ParticleTypes.SMOKE,getX(),getY()+.1,getZ(),2,.25,.05,.25,.01);
            if(blinkCooldown>0)blinkCooldown--;
            // Passo Sombrio: um teleporte avisado e inofensivo que encurta a distância em vez de uma longa caminhada.
            if(blinkTicks>0&&flight()!=GROUND)blinkTicks=0;
            if(blinkTicks>0){getNavigation().stop();w.spawnParticles(ParticleTypes.LARGE_SMOKE,blinkTo.x,blinkTo.y+.6,blinkTo.z,4,.3,.6,.3,.01);
                if(--blinkTicks==0){w.spawnParticles(ParticleTypes.LARGE_SMOKE,getX(),getY()+1,getZ(),24,.4,.9,.4,.02);refreshPositionAndAngles(blinkTo.x,blinkTo.y,blinkTo.z,getYaw(),getPitch());com.aetheria.registry.ModSounds.play(w,getPos(),"boss_blink",SoundCategory.HOSTILE,1.4F,.8F);}
                return;}
        }
        if(warded()&&combatTicks%8==0)com.aetheria.network.CombatEffectPayload.send(w,5,getPos().add(0,1.5,0),getPos().add(0,1.5,0),finalBoss()?1.35:2.1,palette(),0,10);
        if(combatTicks%20==1)syncMusic(w);
        for(var it=owned.iterator();it.hasNext();){var e=it.next();if(!e.isAlive()||minionExpiry.containsKey(e.getUuid())&&combatTicks>=minionExpiry.get(e.getUuid())){e.discard();minionExpiry.remove(e.getUuid());it.remove();}}
        int next=currentPhase();
        if(next>phase){phase=next;if(finalBoss()){dataTracker.set(ATTACK,9);dataTracker.set(START,w.getTime());arenaTicks=0;transition=40;blinkTicks=0;phaseOmen(w);cooldown=24;musicEvent="aetheria:music.final_"+phase;syncMusic(w);speak(w,switch(phase){case 2->"Memória recusa meu silêncio.";case 3->"Os vivos ainda escolhem a maré.";default->"Então carreguem o peso do amanhã.";});return;}com.aetheria.registry.ModSounds.play(w,getPos(),"boss_roar",SoundCategory.HOSTILE,1.4F,.85F);BossEffects.nova(w,getPos(),7,fxPalette());BossEffects.shockwave(w,getPos(),7,palette());
            // F5: the phase is a beat of its own; a pattern already warned still lands (a warning never lies), then the pause.
            com.aetheria.registry.ModSounds.play(w,getPos(),"boss_phase",SoundCategory.HOSTILE,1.6F,1F);phaseLine(w);if(attack()==0)cooldown=Math.max(cooldown,PHASE_HOLD);else phaseHold=PHASE_HOLD;}
        // Os pulsos de arena são enfileirados entre os padrões, nunca sobrepostos a um combo.
        if(attack()!=0){
            getNavigation().stop();setVelocity(getVelocity().multiply(.15,1,.15));
            getLookControl().lookAt(mark.x,mark.y+1,mark.z,15,15);
            elapsed++;
            if(elapsed<windup&&elapsed%4==0)warning(w);
            if(elapsed==windup){release(w);casts++;}
            if(attack()==2&&!finalBoss())for(int k=0;k<3;k++)if(elapsed==BossEncounterRules.beamLock(k,windup))lockBeam(w,k);
            if(attack()==2&&(elapsed==windup+14||elapsed==windup+28))beam(w);
            if(attack()==1&&elapsed==windup+22){impact(w,mark,4.6,8);}
            if(attack()==3&&elapsed==windup+22){wave(w,true);}
            if(attack()==5){int gap=pattern.phase()>=3?14:18;for(int i=1;i<pattern.comboHits();i++)if(elapsed==windup+gap*i)combo(w,i);}
            if(finalBoss()&&attack()==7&&elapsed==windup+20)cross(w,true);
            if(finalBoss()&&attack()==8){int gap=com.aetheria.util.FinalEncounterRules.silenceGap(phase);int hits=com.aetheria.util.FinalEncounterRules.silenceHits(phase);for(int i=1;i<hits;i++)if(elapsed==windup+gap*i){impact(w,mark,com.aetheria.util.FinalEncounterRules.silenceRadius(phase,seal(1)),com.aetheria.util.FinalEncounterRules.silenceDamage(phase),8);BossEffects.pillar(w,mark,1.2,9,BossEffects.VOID,0);if(i<hits-1)BossEffects.sigil(w,mark,com.aetheria.util.FinalEncounterRules.silenceRadius(phase,seal(1)),BossEffects.VOID,gap);}}
            if(elapsed>=windup+(attack()==5?pattern.comboHits()*(pattern.phase()==3?14:18):attack()==2?44:attack()==1||attack()==3||attack()>=7?42:20)){
                dataTracker.set(ATTACK,0);cooldown=Math.max(BossEncounterRules.recovery(phase,combatTicks),phaseHold);phaseHold=0;
            }
            return;
        }
        if(arenaTicks>0){arena(w);return;}
        if(finalBoss()&&cycle(w,p))return;
        if(combatTicks>=nextArena){nextArena=arenaAfter(combatTicks)+120;if(finalBoss())airCastsLeft--;beginArena(w);return;}
        if(!finalBoss()){guardianTick(w,p);return;}
        // Um alvo escondido continua sendo caçado: depois de um tempo fora de vista ele lança o que não precisa de linha (teleguiados, o meteoro, vex).
        if(--cooldown<=0&&(canSee(target)||hiddenTicks>30)&&squaredDistanceTo(target)<32*32){airCastsLeft--;begin(w,finalAttack(p),target);}
        else if(flight()==GROUND&&blinkCooldown<=0&&squaredDistanceTo(target)>12*12&&blinkSpot(w,target))shadowStep(w);
        else if(!airborne()&&(!canSee(target)||squaredDistanceTo(target)>16))chase.chase(this,target,.9);
    }
    private final com.aetheria.util.Tactics.Stillness still=new com.aetheria.util.Tactics.Stillness();
    private final com.aetheria.util.Tactics.Stuck stuck=new com.aetheria.util.Tactics.Stuck();
    private int strafeSide=1,think;
    /**
     * Guardiões dos selos entre os padrões: o saco ainda distribui todos os padrões, mas na ordem que convém ao momento (nada de combo
     * à distância, nada de feixe sem linha, o meteoro para um alvo que fica parado). Quem fica parado também recebe o próximo padrão
     * mais cedo. Fora de vista, o guardião se move para voltar a ver; à vista, ele ronda o inimigo em vez de ficar parado.
     */
    private void guardianTick(ServerWorld w,PlayerEntity target){
        int camp=still.update(target.getX(),target.getY(),target.getZ(),1);
        boolean sees=getVisibilityCache().canSee(target);double d=Math.sqrt(squaredDistanceTo(target));
        cooldown-=camp>=com.aetheria.util.Tactics.CAMPING?2:1;
        if(cooldown<=0&&sees&&d<32){begin(w,deck.next(shuffle,a->com.aetheria.util.Tactics.guardianFits(a,d,true,camp)),target);return;}
        if(--think>0)return;
        think=8;
        boolean moving=true;
        if(!sees||d>9)chase.chase(this,target,.9);
        else if(d<4.5){getNavigation().stop();chase.reset();moving=false;}
        else{
            if(random.nextInt(8)==0)strafeSide=-strafeSide;
            double[] at=com.aetheria.util.Tactics.orbit(target.getX(),target.getZ(),getX(),getZ(),6,.5,strafeSide);
            if(Vec3d.ofBottomCenter(home).squaredDistanceTo(at[0],home.getY(),at[1])>20*20||!com.aetheria.util.MobSense.walkTo(this,at[0],at[1],.7)){strafeSide=-strafeSide;moving=false;}
            chase.reset();
        }
        if(stuck.sample(getX(),getZ(),moving&&d>3,5)){
            stuck.reset();chase.reset();
            // Lê o que está no caminho e contorna pelo lado para onde já está rondando; preso contra um pilar ou num
            // canto do santuário sem como contornar, alguns passos para trás rumo ao meio o tiram da pedra.
            if(com.aetheria.util.MobSense.unstick(this,target,strafeSide)==com.aetheria.util.MobSense.Unstuck.BOXED&&home!=null){
                double[] u=com.aetheria.util.GuardTactics.unwedge(getX(),getZ(),home.getX()+.5,home.getZ()+.5,target.getX(),target.getZ(),strafeSide);
                com.aetheria.util.MobSense.walkTo(this,getX()+u[0]*4,getZ()+u[1]*4,.9);
            }
            strafeSide=-strafeSide;
        }
    }
    // ---------------------------------------------------------------- o ciclo aéreo de Herobrine
    private void shadowStep(ServerWorld w){blinkTicks=14;blinkCooldown=160;com.aetheria.registry.ModSounds.play(w,blinkTo,"cave_omen",SoundCategory.HOSTILE,1.1F,1.4F);com.aetheria.registry.ModSounds.play(w,blinkTo,"boss_charge_void",SoundCategory.HOSTILE,1.1F,1.3F);}
    private void setFlight(int f){dataTracker.set(FLIGHT,f);dataTracker.set(FLIGHT_START,getWorld().getTime());}
    private void gesture(int g){dataTracker.set(TAUNT,g);dataTracker.set(TAUNT_START,getWorld().getTime());tauntCooldown=com.aetheria.util.FinalEncounterRules.TAUNT_TICKS+120+random.nextInt(100);}
    private int tauntLength(){return taunt()==TAUNT_BACK?com.aetheria.util.FinalEncounterRules.TAUNT_TICKS+24:com.aetheria.util.FinalEncounterRules.TAUNT_TICKS;}
    /** De volta aos pés: gravidade ligada, e a janela no chão (a chance dos jogadores) conta a partir de {@code into}. */
    private void land(int into){setFlight(GROUND);setNoGravity(false);groundTicks=into;fallDistance=0;counters=0;recentHits=0;airVel=Vec3d.ZERO;stuck.reset();}
    private void land(){land(0);}
    /** Onde começam as formas presas ao chão (onda, arcos do combo, anéis): debaixo dele enquanto voa. */
    private Vec3d floorPos(){int f=flight();return f==GROUND||f==LANDING?getPos():new Vec3d(getX(),floorY,getZ());}
    /** In the End the fight stays off the exit portal (FinalEncounterRules.EXIT_CLEAR); anywhere else the point is kept. */
    private Vec3d clearOfExitPortal(Vec3d at){
        if(getWorld().getRegistryKey()!=net.minecraft.world.World.END)return at;
        double[] p=com.aetheria.util.FinalEncounterRules.clearOfExitPortal(at.x,at.z);return new Vec3d(p[0],at.y,p[1]);
    }
    private double floorUnder(ServerWorld w,Vec3d at){
        var hit=w.raycast(new RaycastContext(at.add(0,.5,0),at.add(0,-24,0),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,this));
        return hit.getType()==HitResult.Type.MISS?floorY:hit.getPos().y;
    }
    /** Vira na direção do alvo no máximo {@code max} graus por tick: ele gira, não estala. */
    private void turnTo(Entity target,float max){
        float want=(float)(Math.toDegrees(Math.atan2(target.getZ()-getZ(),target.getX()-getX()))-90);
        float yaw=com.aetheria.util.Tactics.turn(getYaw(),want,max);setYaw(yaw);setBodyYaw(yaw);setHeadYaw(yaw);
    }
    private void face(Entity target){
        float yaw=(float)(Math.toDegrees(Math.atan2(target.getZ()-getZ(),target.getX()-getX()))-90);
        setYaw(yaw);setBodyYaw(yaw);setHeadYaw(yaw);
    }
    /** O ritmo de Herobrine: no chão e vulnerável, sobe ao ar para lançar enquanto plana, depois uma descida lenta. */
    private boolean cycle(ServerWorld w,PlayerEntity target){
        int f=flight();
        if(tauntCooldown>0)tauntCooldown--;
        if(dodgeReady>0)dodgeReady--;
        if(taunt()!=0&&tauntTicks(0)>=tauntLength())dataTracker.set(TAUNT,0);
        if(f==LANDING||f==RISE||f==FALL){getNavigation().stop();return true;}
        if(f==AIR){
            // Nunca fica preso lá em cima: se os lançamentos não puderem ser feitos (sem linha de visão), ele desce mesmo assim.
            if((flightTicks(0)>300||hiddenTicks>80)&&attack()==0&&arenaTicks==0)airCastsLeft=0;
            // Terminou de lançar: uma fala de desdém e depois a descida lenta que finalmente deixa que revidem.
            if(airCastsLeft<=0&&attack()==0){if(--cooldown<=0){beginFall();mock(w,"fall",target);}return true;}
            return false;
        }
        if(++groundTicks>=com.aetheria.util.FinalEncounterRules.groundWindow(phase)&&taunt()==0){beginRise(w,target);return true;}
        if(taunt()!=0){getNavigation().stop();if(taunt()!=TAUNT_BACK)turnTo(target,12);return true;}
        // Só provoca quando os jogadores lhe dão espaço: nunca enquanto alguém está colado nele.
        if(tauntCooldown<=0&&groundTicks>24&&squaredDistanceTo(target)>4.5*4.5&&squaredDistanceTo(target)<14*14&&canSee(target)){
            gesture(pickTaunt());if(random.nextFloat()<.75F)mock(w,"ground",target);getNavigation().stop();return true;
        }
        if(mockCooldown<=0&&target.getHealth()<target.getMaxHealth()*.3F&&random.nextFloat()<.03F)mock(w,"weak",target);
        double d=Math.sqrt(horizontalDistance(target));
        // Pressionado no chão, ele responde: alguns golpes rápidos e ele contra-ataca com o combo (de perto) ou a onda,
        // avisados como sempre. Uma vez por janela no chão (duas a partir da fase 3), para que a janela continue sendo a chance dos jogadores.
        if(combatTicks-lastHitAt>50)recentHits=0;
        if(recentHits>=com.aetheria.util.Tactics.HEROBRINE_PUNISH_HITS&&counters<(phase>=3?2:1)&&d<10){
            recentHits=0;counters++;if(mockCooldown<=0)mock(w,"hit",target);
            if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.bossBattleQa"))com.aetheria.Aetheria.LOGGER.info("[BossQA] herobrine counter d={} attack={}",String.format("%.1f",d),d<5.5?5:3);begin(w,d<5.5?5:3,target);return true;}
        // Fora de vista por um tempo, ou longe: ele atravessa as sombras até onde possa vê-los de novo.
        if(blinkCooldown<=0&&(hiddenTicks>40||d>12)&&blinkSpot(w,target)){shadowStep(w);return true;}
        if(--groundThink>0)return true;
        groundThink=6;
        // Flechas e arcos puxados são lidos e esquivados; depois ele mantém distância de duelista, rondando em vez de ficar parado.
        if(dodgeReady<=0&&com.aetheria.util.MobSense.dodge(this,target,.6)){
            // The cue: shadow left hanging where he stood and a sharp note, so it is seen that he read the shot; then he cannot do it again for a while.
            dodgeReady=70;w.spawnParticles(net.minecraft.particle.ParticleTypes.LARGE_SMOKE,getX(),getBodyY(.5),getZ(),14,.3,.6,.3,.01);
            com.aetheria.registry.ModSounds.play(w,getPos(),"cave_omen",SoundCategory.HOSTILE,.7F,1.8F);return true;
        }
        if(d>7){chase.chase(this,target,.85);}
        else if(d<2.6){Vec3d back=getPos().subtract(target.getPos()).multiply(1,0,1);if(back.lengthSquared()>1e-4){back=back.normalize().multiply(3);com.aetheria.util.MobSense.walkTo(this,getX()+back.x,getZ()+back.z,.9);}chase.reset();}
        else{
            if(random.nextInt(10)==0)strafeSide=-strafeSide;
            double[] at=com.aetheria.util.Tactics.orbit(target.getX(),target.getZ(),getX(),getZ(),4.5,.45,strafeSide);
            if(Vec3d.ofBottomCenter(home).squaredDistanceTo(at[0],home.getY(),at[1])>20*20||!com.aetheria.util.MobSense.walkTo(this,at[0],at[1],.75))strafeSide=-strafeSide;
            getLookControl().lookAt(target,30,30);chase.reset();
        }
        // Desencalhe na perseguição a pé: se bloqueado por pilares ou degraus do santuário ao perseguir/duelar a pé, passo sombrio ou desvio para sair.
        if(stuck.sample(getX(),getZ(),d>3.5,4)){
            stuck.reset();chase.reset();
            if(blinkCooldown<=0&&blinkSpot(w,target)){shadowStep(w);return true;}
            if(com.aetheria.util.MobSense.unstick(this,target,strafeSide)==com.aetheria.util.MobSense.Unstuck.BOXED&&home!=null){
                double[] u=com.aetheria.util.GuardTactics.unwedge(getX(),getZ(),home.getX()+.5,home.getZ()+.5,target.getX(),target.getZ(),strafeSide);
                com.aetheria.util.MobSense.walkTo(this,getX()+u[0]*4,getZ()+u[1]*4,.95);
            }
            strafeSide=-strafeSide;
        }
        return true;
    }
    private int lastTaunt;
    private int pickTaunt(){
        int[] pool={TAUNT_CROSS,TAUNT_BECKON,TAUNT_LAUGH,TAUNT_SHRUG,TAUNT_BACK,TAUNT_BECKON,TAUNT_CROSS};
        int g;do g=pool[random.nextInt(pool.length)];while(g==lastTaunt);
        return lastTaunt=g;
    }
    private void beginRise(ServerWorld w,PlayerEntity target){
        getNavigation().stop();setFlight(RISE);setNoGravity(true);dataTracker.set(TAUNT,0);
        riseFrom=getPos();floorY=getY();airCastsLeft=com.aetheria.util.FinalEncounterRules.airCasts(phase);cooldown=14;
        orbitAngle=Math.atan2(getZ()-target.getZ(),getX()-target.getX());orbitDir=random.nextBoolean()?1:-1;
        face(target);
        com.aetheria.registry.ModSounds.play(w,getPos(),"ominous_wake",SoundCategory.HOSTILE,1.3F,.6F);
        if(random.nextFloat()<.6F)mock(w,"rise",target);
    }
    /** A decolagem, oito ticks depois do início da subida: um anel de luz pelo chão e um empurrão que não machuca. */
    private void launch(ServerWorld w){
        for(int k=0;k<32;k++){double a=k*Math.PI*2/32;w.spawnParticles(ParticleTypes.END_ROD,getX(),getY()+.2,getZ(),0,Math.cos(a),.05,Math.sin(a),.55);}
        w.spawnParticles(ParticleTypes.FLASH,getX(),getY()+1,getZ(),1,0,0,0,0);
        w.spawnParticles(ParticleTypes.REVERSE_PORTAL,getX(),getY()+.5,getZ(),50,.8,.3,.8,.35);
        BossEffects.nova(w,getPos(),5,BossEffects.VOID);BossEffects.pillar(w,getPos(),1,7,BossEffects.VOID,0);
        com.aetheria.registry.ModSounds.play(w,getPos(),"arena_rise",SoundCategory.HOSTILE,1.6F,1.25F);
        com.aetheria.registry.ModSounds.play(w,getPos(),"boss_blink",SoundCategory.HOSTILE,1.4F,.6F);
        for(var p:w.getPlayers(p->eligible(p)&&p.squaredDistanceTo(this)<4.5*4.5)){Vec3d push=p.getPos().subtract(getPos()).multiply(1,0,1);if(push.lengthSquared()<1e-3)push=new Vec3d(0,0,1);p.setVelocity(push.normalize().multiply(.9).add(0,.3,0));p.velocityModified=true;}
    }
    private void beginFall(){
        if(!(getWorld() instanceof ServerWorld w))return;
        setFlight(FALL);fallFrom=getPos();Vec3d down=clearOfExitPortal(getPos());fallTo=new Vec3d(down.x,floorUnder(w,down),down.z);
    }
    private void touchdown(ServerWorld w){
        w.spawnParticles(ParticleTypes.CLOUD,getX(),getY()+.1,getZ(),18,1.1,.05,1.1,.03);
        w.spawnParticles(ParticleTypes.SOUL,getX(),getY()+.2,getZ(),10,.8,.1,.8,.02);
        com.aetheria.registry.ModSounds.play(w,getPos(),"earth_quake",SoundCategory.HOSTILE,.7F,1.3F);
        BossEffects.ripple(w,getPos(),6,BossEffects.VOID,0,10);
        gesture(random.nextBoolean()?TAUNT_CROSS:TAUNT_BECKON);
    }
    /** O servidor controla o voo dele: a posição é definida a cada tick e o cliente interpola, como na descida. */
    private void glide(ServerWorld w){
        int f=flight();if(f==GROUND)return;
        int t=(int)flightTicks(0);
        if(f==LANDING){getNavigation().stop();if(t>=com.aetheria.util.FinalEncounterRules.LANDING_TICKS)land(com.aetheria.util.FinalEncounterRules.groundWindow(phase)-60);return;}
        setVelocity(Vec3d.ZERO);fallDistance=0;
        if(f==RISE){
            if(t<8&&t%2==0)w.spawnParticles(ParticleTypes.REVERSE_PORTAL,getX(),getY()+.1,getZ(),12,.9,.05,.9,.2);
            if(t==8)launch(w);
            setPosition(riseFrom.x,floorY+com.aetheria.util.FinalEncounterRules.airHeight(phase)*com.aetheria.util.FinalEncounterRules.riseLift(t),riseFrom.z);
            if(t>8&&t%2==0)w.spawnParticles(ParticleTypes.END_ROD,getX(),getY()+.1,getZ(),3,.15,.25,.15,.02);
            if(t>=com.aetheria.util.FinalEncounterRules.RISE_TICKS)setFlight(AIR);
            return;
        }
        if(f==FALL){
            double k=com.aetheria.util.FinalEncounterRules.fallProgress(t);
            setPosition(MathHelper.lerp(k,fallFrom.x,fallTo.x),MathHelper.lerp(k,fallFrom.y,fallTo.y),MathHelper.lerp(k,fallFrom.z,fallTo.z));
            if(t%3==0)w.spawnParticles(ParticleTypes.SMOKE,getX(),getY()+.1,getZ(),2,.2,.05,.2,0);
            if(t>=com.aetheria.util.FinalEncounterRules.FALL_TICKS){land();touchdown(w);}
            return;
        }
        // AIR: plana em volta do alvo, no alto, com velocidade e taxa de giro constantes, para o olho poder acompanhá-lo;
        // quase parado enquanto prepara um lançamento, e bem parado para as faixas de feixe.
        var target=getTarget();
        double lead=attack()==2?0:attack()!=0?.05:.22,maxStep=attack()!=0?.1:.3;
        Vec3d want;
        if(target!=null){
            double now=Math.atan2(getZ()-target.getZ(),getX()-target.getX());
            double[] at=com.aetheria.util.Tactics.hoverPoint(target.getX(),target.getZ(),getX(),getZ(),com.aetheria.util.FinalEncounterRules.orbitRadius(phase),now+lead*orbitDir,.25);
            want=new Vec3d(at[0],floorY+com.aetheria.util.FinalEncounterRules.airHeight(phase)+Math.sin(t*.05)*.4,at[1]);
        }else want=new Vec3d(getX(),floorY+com.aetheria.util.FinalEncounterRules.airHeight(phase),getZ());
        Vec3d h=Vec3d.ofBottomCenter(home),off=want.subtract(h).multiply(1,0,1);
        if(off.length()>18){Vec3d in=h.add(off.normalize().multiply(18));want=new Vec3d(in.x,want.y,in.z);}
        want=clearOfExitPortal(want);
        double[] step=com.aetheria.util.Tactics.stepToward(getX(),getY(),getZ(),want.x,want.y,want.z,maxStep);
        // Suavizado: a velocidade de voo pende para o passo desejado, então partidas, paradas e o recuo fazem curva.
        airVel=airVel.lerp(new Vec3d(step[0]-getX(),step[1]-getY(),step[2]-getZ()),.18);
        Vec3d next=getPos().add(airVel);
        if(!w.isSpaceEmpty(this,getBoundingBox().offset(airVel))){
            // Algo no caminho: primeiro sobe por cima; só se isso falhar dá meia-volta, e não de novo por um tempo.
            Vec3d up=new Vec3d(airVel.x*.3,.25,airVel.z*.3);
            if(w.isSpaceEmpty(this,getBoundingBox().offset(up)))next=getPos().add(up);
            else{next=getPos();airVel=Vec3d.ZERO;if(flipCooldown<=0){orbitDir=-orbitDir;flipCooldown=40;}}
        }
        setPosition(next.x,next.y,next.z);
        if(target!=null)turnTo(target,attack()!=0?18:10);
        if(t%4==0)w.spawnParticles(ParticleTypes.END_ROD,getX(),getY()-.1,getZ(),1,.2,.1,.2,.01);
    }
    /** Cada lançamento feito do ar o empurra um pouco para trás: um impulso no voo, que depois o leva adiante. */
    private void recoil(ServerWorld w){
        var target=getTarget();if(target==null)return;
        Vec3d away=getPos().subtract(target.getPos()).multiply(1,0,1);if(away.lengthSquared()<1e-3)return;
        airVel=airVel.add(away.normalize().multiply(.32)).add(0,.08,0);
        w.spawnParticles(ParticleTypes.END_ROD,getX(),getY()+1.1,getZ(),10,.3,.4,.3,.12);
    }
    /** Desprezo, conforme a ocasião. {nome} é o jogador que ele está desdenhando. */
    private static final Map<String,String[]> MOCKERY=Map.of(
        "rise",new String[]{"Olhem para cima. É onde eu sempre estive.","Subo para enxergar melhor o quão pequenos vocês são.","De joelhos já seria um bom começo, {nome}.","O céu é meu. O chão, eu empresto."},
        "fall",new String[]{"Vou descer. Considerem isso caridade.","Venham. Eu deixo vocês tentarem.","Desço até vocês, já que vocês não sobem até mim.","Tomem fôlego. Vão precisar.","Vou ficar parado. Mesmo assim vão errar."},
        "air",new String[]{"Mirou no céu, {nome}? Ele não liga para você.","Isso fez cócegas no vento.","Aqui em cima, vocês não existem.","Desperdiçando golpes no vazio. Típico."},
        "ground",new String[]{"Bata, {nome}. Eu espero.","É isso que o mundo mandou contra mim?","Sete selos… e ainda assim, isso.","Seus ancestrais também tentaram. Eu lembro de todos. Eles não lembram de mim.","Você treme, {nome}. Eu sinto daqui.","Que arma bonita. Pena a mão.","Ainda dá tempo de correr, {nome}. Ninguém vai contar."},
        "hit",new String[]{"Isso foi um golpe ou um pedido de desculpas?","Hm. Quase senti.","De novo. Mais forte. Ou não, tanto faz.","Sujou meu ombro, {nome}. Só isso."},
        "weak",new String[]{"Tão pouca vida, {nome}. Tão pouca coragem.","Seu coração está acelerado. Que fofo.","Mais um golpe e você vira lembrança."},
        "kill",new String[]{"Mais um nome que o mundo vai esquecer.","{nome} caiu. Os outros também vão.","Levante, {nome}. Eu gostei de ver você cair."});
    private void mock(ServerWorld w,String kind,PlayerEntity target){
        String[] pool=MOCKERY.get(kind);if(pool==null)return;
        int last=lastLine.getOrDefault(kind,-1),i=random.nextInt(pool.length);if(i==last&&pool.length>1)i=(i+1)%pool.length;lastLine.put(kind,i);
        String line=pool[i].replace("{nome}",target.getName().getString());
        var text=Text.literal("Herobrine: ").formatted(net.minecraft.util.Formatting.DARK_RED).append(Text.literal(line).formatted(net.minecraft.util.Formatting.GRAY,net.minecraft.util.Formatting.ITALIC));
        boolean loud=kind.equals("kill")||kind.equals("fall")||kind.equals("rise");
        for(var p:w.getPlayers(this::eligible)){p.sendMessage(text,true);if(loud)p.sendMessage(text,false);}
        com.aetheria.registry.ModSounds.play(w,getPos(),"creature.herobrine.ambient",SoundCategory.HOSTILE,1.2F,kind.equals("kill")?.6F:.75F);
        mockCooldown=kind.equals("kill")?40:90;
    }
    /** Começa bem acima de {@code at}; o servidor controla a entrada toda, o cliente só lê ATTACK=10 e a barra. */
    public void beginDescent(Vec3d at){beginDescent(null,at);}
    /** Para o cume do pilar {@code from}: ele desce do céu sobre ele, fica ali enquanto a luz
     *  se concentra, agacha na borda e salta até {@code at}. */
    public void beginDescent(Vec3d from,Vec3d at){
        landing=at;perch=from;home=BlockPos.ofFloored(at);descent=DESCENT;musicEvent="aetheria:music.herobrine_descent";
        setNoGravity(true);setAiDisabled(true);setGlowing(true);dataTracker.set(PILLAR,from!=null);
        if(from!=null)refreshPositionAndAngles(from.x,from.y+PERCH_DROP,from.z,180,0);else refreshPositionAndAngles(at.x,at.y+DESCENT_HEIGHT,at.z,180,0);
        dataTracker.set(ATTACK,10);dataTracker.set(START,getWorld().getTime());
    }
    private static final int[] BOLTS={80,170,240,300,350,392,428,458,484,506,526,542,556,568,578,586,592};
    private void descend(ServerWorld w){
        int t=DESCENT-descent;float prog=t/(float)DESCENT;
        // Primeiro paira como uma silhueta distante, depois afunda suavemente, freando acima do chão.
        double s=prog<.18?prog/.18*.04:.04+.96*(1-Math.cos((prog-.18)/.82*Math.PI))/2;
        double y=landing.y+DESCENT_HEIGHT*(1-s),x=landing.x,z=landing.z;
        int arriveT=(int)(DESCENT*PERCH_ARRIVE),crouchT=(int)(DESCENT*PERCH_CROUCH),leapT=(int)(DESCENT*PERCH_LEAP);
        if(perch!=null){
            // Desce do céu até o cume (freando forte no fim), a revelação lá em cima, depois um salto:
            // um arco de verdade, direto da borda do pilar para dentro do santuário.
            Vec3d at;
            if(t<arriveT){double k=t/(double)arriveT;k=1-(1-k)*(1-k)*(1-k);at=perch.add(0,PERCH_DROP*(1-k),0);}
            else if(t<leapT)at=perch;
            else {double k=Math.min(1,(t-leapT)/(double)(DESCENT-leapT));at=perch.lerp(landing,k).add(0,20*k*(1-k),0);}
            x=at.x;y=at.y;z=at.z;
        }
        setVelocity(Vec3d.ZERO);
        var near=w.getClosestPlayer(landing.x,landing.y,landing.z,96,false);
        float yaw=near==null?getYaw():(float)(Math.toDegrees(Math.atan2(near.getZ()-z,near.getX()-x))-90);
        refreshPositionAndAngles(x,y,z,yaw,0);setHeadYaw(yaw);setBodyYaw(yaw);
        // Nome revelado: as letras assentam uma a uma enquanto o céu se abre.
        String name="Herobrine";int shown=Math.min(name.length(),(int)(prog*prog*(name.length()+1)));
        var title=Text.literal(name.substring(0,shown)).formatted(net.minecraft.util.Formatting.DARK_RED).append(Text.literal(name.substring(shown)).formatted(net.minecraft.util.Formatting.OBFUSCATED,net.minecraft.util.Formatting.DARK_GRAY));
        bar.setName(title);bar.setPercent(Math.clamp(prog,0,1));bar.setColor(BossBar.Color.RED);bar.setDarkenSky(true);bar.setThickenFog(prog>.5F);
        for(var p:w.getPlayers())if(p.squaredDistanceTo(landing)<160*160)bar.addPlayer(p);else bar.removePlayer(p);
        // Um pilar de luz marca onde ele vai descer (o cume ou o pouso); a cinza engrossa conforme ele se aproxima.
        Vec3d glow=perch!=null?perch:landing;
        if(t%3==0&&(perch==null||t<arriveT))for(double h=0;h<y-glow.y;h+=1.5)w.spawnParticles(ParticleTypes.END_ROD,glow.x,glow.y+h,glow.z,1,.05,.2,.05,.0);
        if(perch!=null)perchBeats(w,t,arriveT,crouchT,leapT);
        w.spawnParticles(ParticleTypes.REVERSE_PORTAL,getX(),getY()+1.2,getZ(),2+(int)(prog*10),.5+prog,1.2,.5+prog,.06);
        // Um halo de luz girando em volta dele, para a silhueta se destacar contra o céu negro lá de baixo.
        for(int k=0;k<8;k++){double a=t*.08+k*Math.PI/4,r=1.6+.4*Math.sin(t*.1);w.spawnParticles(ParticleTypes.END_ROD,getX()+Math.cos(a)*r,getY()+1.2+Math.sin(a*2)*.3,getZ()+Math.sin(a)*r,1,0,0,0,0);}
        if(t%4==0)w.spawnParticles(ParticleTypes.FLASH,getX(),getY()+1.2,getZ(),1,0,0,0,0);
        if(prog>.3F&&t%2==0)w.spawnParticles(ParticleTypes.LARGE_SMOKE,getX(),getY()+.2,getZ(),1+(int)(prog*4),.4,.2,.4,.01);
        if(t%10==0)w.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,landing.x,landing.y+.2,landing.z,6+(int)(prog*30),1.5+prog*3,.05,1.5+prog*3,.02);
        for(int bolt:BOLTS)if(t==bolt){
            var l=EntityType.LIGHTNING_BOLT.create(w);
            if(l!=null){double a=random.nextDouble()*Math.PI*2,r=6+random.nextDouble()*14;l.refreshPositionAfterTeleport(landing.x+Math.cos(a)*r,landing.y,landing.z+Math.sin(a)*r);l.setCosmetic(true);w.spawnEntity(l);}
        }
        if(t%20==0)for(var p:w.getPlayers(p->p.squaredDistanceTo(landing)<160*160))
            if(net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(p,com.aetheria.network.BossMusicPayload.ID)){net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p,new com.aetheria.network.BossMusicPayload(getUuid(),musicEvent,true));musicAudience.add(p.getUuid());}
        if(t==20)line(w,"",perch!=null?"Algo desce do céu sobre a pilastra.":"O céu do Fim se rasga.");
        if(t==(perch!=null?arriveT+12:200))line(w,"",perch!=null?"Ele pousa no topo. A luz obedece.":"Uma silhueta desce em silêncio.");
        if(t==(perch!=null?arriveT+150:380))line(w,"","Olhos sem pupila se abrem.");
        if(--descent>0)return;
        // Pouso: uma onda de choque que empurra sem machucar, o nome completo e o tema próprio da luta.
        refreshPositionAndAngles(landing.x,landing.y,landing.z,yaw,0);setNoGravity(false);setAiDisabled(false);setGlowing(false);
        dataTracker.set(ATTACK,0);musicEvent="aetheria:music.final_1";setFlight(LANDING);
        // A luz que ele trouxe na descida explode para fora pelo chão.
        for(int k=0;k<48;k++){double a=k*Math.PI*2/48;w.spawnParticles(ParticleTypes.END_ROD,getX()+Math.cos(a)*.6,getY()+.3,getZ()+Math.sin(a)*.6,0,Math.cos(a),.04,Math.sin(a),.9);}
        w.spawnParticles(ParticleTypes.FLASH,getX(),getY()+1,getZ(),3,.2,.2,.2,0);
        BossEffects.nova(w,getPos(),14,BossEffects.VOID);BossEffects.ripple(w,getPos(),14,BossEffects.VOID,0,12);
        w.spawnParticles(ParticleTypes.EXPLOSION_EMITTER,getX(),getY()+.5,getZ(),2,.5,.1,.5,0);
        w.spawnParticles(ParticleTypes.SOUL,getX(),getY()+.3,getZ(),80,4,.2,4,.08);
        com.aetheria.registry.ModSounds.play(w,getPos(),"arena_rise",SoundCategory.HOSTILE,3,.8F);
        com.aetheria.registry.ModSounds.play(w,getPos(),"boss_arena",SoundCategory.HOSTILE,3,.5F);
        for(var p:w.getPlayers(p->p.squaredDistanceTo(landing)<14*14)){Vec3d push=p.getPos().subtract(landing).multiply(1,0,1);if(push.lengthSquared()<1e-3)push=new Vec3d(0,0,1);p.setVelocity(push.normalize().multiply(1.2).add(0,.45,0));p.velocityModified=true;}
        bar.setDarkenSky(false);bar.setThickenFog(false);shakeNear(w,20,1.6F);
        for(var p:w.getPlayers(p->p.squaredDistanceTo(landing)<160*160)){
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket(5,70,25));
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(Text.translatable("entity.aetheria.herobrine").formatted(net.minecraft.util.Formatting.DARK_RED,net.minecraft.util.Formatting.BOLD)));
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.SubtitleS2CPacket(Text.translatable("message.aetheria.herobrine.return_subtitle")));
            p.sendMessage(Text.translatable("message.aetheria.herobrine.return_line",Text.translatable("entity.aetheria.herobrine").formatted(net.minecraft.util.Formatting.DARK_RED)));
        }
        com.aetheria.Aetheria.LOGGER.info("[EndDescent] landed at {}",getBlockPos());
    }
    /** Os tempos da entrada pelo pilar: o toque no cume, o agachamento acumulando força, o impulso do salto. */
    private void perchBeats(ServerWorld w,int t,int arriveT,int crouchT,int leapT){
        if(t==arriveT){
            for(int k=0;k<32;k++){double a=k*Math.PI*2/32;w.spawnParticles(ParticleTypes.END_ROD,perch.x,perch.y+.15,perch.z,0,Math.cos(a),.02,Math.sin(a),.35);}
            w.spawnParticles(ParticleTypes.CLOUD,perch.x,perch.y+.1,perch.z,24,1.2,.05,1.2,.04);
            w.spawnParticles(ParticleTypes.FLASH,perch.x,perch.y+1,perch.z,1,0,0,0,0);
            com.aetheria.registry.ModSounds.play(w,perch,"earth_quake",SoundCategory.HOSTILE,2.2F,.7F);
            com.aetheria.registry.ModSounds.play(w,perch,"boss_impact_void",SoundCategory.HOSTILE,2,.6F);
            shakeNear(w,16,1.3F);
        }
        if(t>crouchT&&t<leapT&&t%2==0)w.spawnParticles(ParticleTypes.REVERSE_PORTAL,perch.x,perch.y+.6,perch.z,8,1.4,.8,1.4,.12);
        if(t==crouchT)com.aetheria.registry.ModSounds.play(w,perch,"boss_charge_void",SoundCategory.HOSTILE,1.8F,.7F);
        if(t==leapT){
            w.spawnParticles(ParticleTypes.EXPLOSION,perch.x,perch.y+.3,perch.z,3,.6,.1,.6,0);
            for(int k=0;k<24;k++){double a=k*Math.PI*2/24;w.spawnParticles(ParticleTypes.END_ROD,perch.x,perch.y+.2,perch.z,0,Math.cos(a),-.1,Math.sin(a),.5);}
            com.aetheria.registry.ModSounds.play(w,perch,"arena_rise",SoundCategory.HOSTILE,2.2F,1.3F);
            com.aetheria.registry.ModSounds.play(w,perch,"boss_blink",SoundCategory.HOSTILE,1.8F,.6F);
            shakeNear(w,8,.8F);
        }
    }
    private void shakeNear(ServerWorld w,int ticks,float strength){
        for(var p:w.getPlayers(p->p.squaredDistanceTo(landing)<96*96)){float k=(float)Math.max(.3,1-Math.sqrt(p.squaredDistanceTo(landing))/96);com.aetheria.network.CameraShakePayload.send(p,ticks,strength*k);}
    }
    private void line(ServerWorld w,String title,String sub){
        for(var p:w.getPlayers(p->p.squaredDistanceTo(landing)<160*160)){
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket(15,50,20));
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(Text.literal(title)));
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.SubtitleS2CPacket(Text.literal(sub).formatted(net.minecraft.util.Formatting.GRAY,net.minecraft.util.Formatting.ITALIC)));
        }
    }
    private void begin(ServerWorld w,int chosen,LivingEntity target){
        dataTracker.set(ATTACK,chosen);dataTracker.set(START,w.getTime());elapsed=0;pattern=new BossEncounterRules.Pattern(Math.min(6,chosen),Math.min(3,phase));windup=finalBoss()?com.aetheria.util.FinalEncounterRules.warning(phase):pattern.warningTicks();
        mark=target.getPos().add(target.getVelocity().multiply(12,0,12));beam=target.getEyePos().subtract(getEyePos()).normalize();java.util.Arrays.fill(lanes,null);getNavigation().stop();
        cue(w,chosen);
        warning(w);
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.bossBattleQa"))com.aetheria.Aetheria.LOGGER.info("[BossQA] begin boss={} uuid={} attack={} phase={} hp={} warningTicks={} combatTicks={} players={}",getType(),getUuid(),chosen,phase,getHealth(),windup,combatTicks,participants);
    }
    private void warning(ServerWorld w){
        if(finalBoss()&&attack()==7){for(int i=0;i<4;i++){Vec3d dir=new Vec3d(Math.cos(i*Math.PI/2),0,Math.sin(i*Math.PI/2));BossEffects.lane(w,mark,mark.add(dir.multiply(14)),2,BossEffects.VOID,windup-elapsed);}BossEffects.sigil(w,mark,2.2,BossEffects.VOID,windup-elapsed);return;}
        if(finalBoss()&&attack()==8){BossEffects.sigil(w,mark,com.aetheria.util.FinalEncounterRules.silenceRadius(phase,seal(1)),BossEffects.VOID,Math.max(1,windup-elapsed));return;}
        if(attack()==1&&elapsed==0){
            // Um cometa por círculo marcado; cada um cai exatamente quando seu círculo se enche (o único de Herobrine sob o selo da Memória).
            for(int i=0;i<(finalBoss()&&seal(1)?1:pattern.meteorCount());i++){Vec3d at=mark.add(i==0?0:i==1?6:-6,0,0);BossEffects.comet(w,at.add(i==0?-4:i==1?3:-3,finalBoss()?22:16,i==0?3:-2),at,i==0?(finalBoss()?1.6:1.2):.9,fxPalette(),Math.max(0,windup-14),14);}
        }
        if(attack()==1){zone(w,mark,4.6,windup-elapsed);if(pattern.meteorCount()>=2&&(!finalBoss()||!seal(1)))zone(w,mark.add(6,0,0),3.2,windup-elapsed);if(pattern.meteorCount()>=3&&(!finalBoss()||!seal(1)))zone(w,mark.add(-6,0,0),3.2,windup-elapsed);}
        else if(attack()==2){if(!finalBoss())return;w.spawnParticles(ParticleTypes.REVERSE_PORTAL,getX(),getEyeY()-.4,getZ(),10,.9,.6,.9,-.4);for(int lane=-1;lane<=1;lane++){Vec3d from=getEyePos(),to=from.add(beam.rotateY(lane*.85F).multiply(30));var wall=w.raycast(new RaycastContext(from,to,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,this));BossEffects.laser(w,from,wall.getPos(),laserPalette(),windup-elapsed+(lane+1)*14);}}
        else if(attack()==5)BossEffects.wedge(w,floorPos(),floorPos().add(comboAim(0)),6,COMBO_HALF,fxPalette(),windup-elapsed);
        else zone(w,floorPos(),attack()==3?11:attack()==5?6:2,windup-elapsed);
    }
    private void release(ServerWorld w){
        if(finalBoss()&&airborne())recoil(w);
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.bossBattleQa"))com.aetheria.Aetheria.LOGGER.info("[BossQA] release boss={} attack={} phase={} combatTicks={}",getType(),attack(),pattern.phase(),combatTicks);
        switch(attack()){
            case 1->{impact(w,mark,4.6,8);if(pattern.meteorCount()>=2&&(!finalBoss()||!seal(1)))impact(w,mark.add(6,0,0),3.2,7);if(pattern.meteorCount()>=3&&(!finalBoss()||!seal(1)))impact(w,mark.add(-6,0,0),3.2,7);zone(w,mark,4.6,22);com.aetheria.registry.ModSounds.play(w,mark,impactSound(),SoundCategory.HOSTILE,1.6F,finalBoss()?.8F:1);}
            case 2->beam(w);
            case 3->{wave(w,false);zone(w,floorPos(),11,22);com.aetheria.registry.ModSounds.play(w,getPos(),impactSound(),SoundCategory.HOSTILE,1.6F,.8F);com.aetheria.registry.ModSounds.play(w,getPos(),"earth_quake",SoundCategory.HOSTILE,1.2F,1);}
            case 4->{com.aetheria.registry.ModSounds.play(w,getPos(),com.aetheria.registry.ModSounds.creature(fire()?"fire":element()==2?"frost":"arcane"),SoundCategory.HOSTILE,1.3F,.8F);for(int i=0;i<2;i++){var b=ModEntities.ECHO_BOLT.create(w);if(b!=null){b.setOwner(this);b.configureSchool(fire()?"fire":element()==2?"frost":"arcane");if(!finalBoss())b.setPalette(fxPalette());b.setPosition(getX()+(i==0?-3:3),getEyeY(),getZ());b.configureSeeker(getTarget().getUuid(),pattern.phase(),i*20);w.spawnEntity(b);owned.add(b);}}}
            case 5->{combo(w,0);
                // Todo arco seguinte do combo é avisado agora, cada um se enchendo até o próprio golpe.
                {int gap=pattern.phase()>=3?14:18;for(int i=1;i<pattern.comboHits();i++)BossEffects.wedge(w,floorPos(),floorPos().add(comboAim(i)),6,COMBO_HALF,fxPalette(),gap*i);}}
            case 6->{summon(w);com.aetheria.registry.ModSounds.play(w,getPos(),"summon_appear",SoundCategory.HOSTILE,1.4F,.7F);}
            case 7->{cross(w,false);for(int i=0;i<4;i++){Vec3d dir=new Vec3d(Math.cos(i*Math.PI/2),0,Math.sin(i*Math.PI/2));BossEffects.lane(w,mark,mark.add(dir.multiply(14)),2,BossEffects.VOID,20);}}
            case 8->{impact(w,mark,com.aetheria.util.FinalEncounterRules.silenceRadius(phase,seal(1)),com.aetheria.util.FinalEncounterRules.silenceDamage(phase),8);BossEffects.pillar(w,mark,1.2,9,BossEffects.VOID,0);BossEffects.sigil(w,mark,com.aetheria.util.FinalEncounterRules.silenceRadius(phase,seal(1)),BossEffects.VOID,com.aetheria.util.FinalEncounterRules.silenceGap(phase));com.aetheria.registry.ModSounds.play(w,mark,"sonic_wave",SoundCategory.HOSTILE,1.5F,.5F);com.aetheria.registry.ModSounds.play(w,mark,"boss_impact_void",SoundCategory.HOSTILE,1.6F,.8F);}

        }
    }
    /** Som de preparação distinto por padrão, para cada aviso ser legível pelo ouvido e também pela visão. */
    private void cue(ServerWorld w,int chosen){
        String sound=switch(chosen){
            case 1->"cue_meteor";case 2->"cue_beam";case 3->"cue_wave";case 4->"cue_mirror";
            case 5->"cue_gust";case 6->"cue_summon";case 7->"cue_curse";default->"cave_omen";
        };
        com.aetheria.registry.ModSounds.play(w,getPos(),sound,SoundCategory.HOSTILE,chosen==7?.8F:1.1F,fire()?.8F:finalBoss()?.7F:1F);
        com.aetheria.registry.ModSounds.play(w,getPos(),chosen==2?"boss_beam":com.aetheria.registry.ModSounds.bossCharge(finalBoss()?4:element()),SoundCategory.HOSTILE,1.4F,chosen==2?.6F:1);
    }
    /** Presságio de troca de fase: raio cosmético (sem fogo, sem dano), ambiência de caverna e uma explosão de partículas de portal. */
    private void phaseOmen(ServerWorld w){
        var bolt=EntityType.LIGHTNING_BOLT.create(w);if(bolt!=null){bolt.setCosmetic(true);bolt.refreshPositionAfterTeleport(getPos());w.spawnEntity(bolt);}
        com.aetheria.registry.ModSounds.play(w,getPos(),"cave_omen",SoundCategory.HOSTILE,1.6F,.7F);
        w.spawnParticles(ParticleTypes.REVERSE_PORTAL,getX(),getY()+1,getZ(),80,1.2,1.5,1.2,.15);
        if(finalBoss()){BossEffects.vortex(w,getPos(),9,BossEffects.VOID,0,40);BossEffects.pillar(w,getPos(),1.6,14,BossEffects.VOID,20);BossEffects.quake(w,getPos(),24,30,.8F);}
    }
    /** Pousa entre o jogador e Herobrine, a 4 blocos do jogador, em chão firme dentro da arena. */
    private boolean blinkSpot(ServerWorld w,LivingEntity target){
        Vec3d away=getPos().subtract(target.getPos()).multiply(1,0,1);if(away.lengthSquared()<1e-4||home==null)return false;
        Vec3d base=target.getPos().add(away.normalize().multiply(4));
        if(base.squaredDistanceTo(Vec3d.ofBottomCenter(home))>20*20)return false;
        for(int dy:new int[]{0,1,-1,2}){
            BlockPos at=BlockPos.ofFloored(base.x,target.getY()+dy,base.z);Vec3d to=new Vec3d(base.x,at.getY(),base.z);
            if(w.getBlockState(at.down()).isSideSolidFullSquare(w,at.down(),Direction.UP)&&w.isSpaceEmpty(this,getBoundingBox().offset(to.subtract(getPos())))&&clear(to.add(0,2,0),target.getEyePos())){blinkTo=to;return true;}
        }
        return false;
    }
    private void cross(ServerWorld w,boolean rebound){
        com.aetheria.registry.ModSounds.play(w,mark,"spark_zap",SoundCategory.HOSTILE,1.2F,rebound?1.2F:.9F);
        for(int i=0;i<4;i++){Vec3d dir=new Vec3d(Math.cos(i*Math.PI/2),0,Math.sin(i*Math.PI/2));BossEffects.lane(w,mark,mark.add(dir.multiply(14)),2,BossEffects.VOID,0);}
        BossEffects.nova(w,mark,3,BossEffects.VOID);BossEffects.quake(w,mark,16,8,rebound?.5F:.8F);
        for(var p:w.getPlayers(this::eligible)){var v=p.getPos().subtract(mark);boolean in=Math.abs(v.x)<2||Math.abs(v.z)<2;if(v.lengthSquared()<196&&in&&clear(mark.add(0,1,0),p.getEyePos()))hit(p,8,true);}
    }
    private void wave(ServerWorld w,boolean rebound){
        Vec3d base=floorPos();BossEffects.nova(w,base,11,fxPalette());if(finalBoss()){BossEffects.ripple(w,base,11,BossEffects.VOID,0,8);BossEffects.quake(w,base,18,10,rebound?.6F:1F);}BossEffects.shockwave(w,base,11,palette());
        if(rebound)com.aetheria.registry.ModSounds.play(w,base,impactSound(),SoundCategory.HOSTILE,1.3F,1.15F);
        for(var p:w.getPlayers(this::eligible))if(p.getPos().squaredDistanceTo(base)<121&&Math.abs(p.getY()-base.y)<3&&canSee(p)&&p.getY()<base.y+.65)hit(p,9,rebound);
    }
    public void impact(ServerWorld w,Vec3d at,double radius,float damage){impact(w,at,radius,damage,attack());}
    public void impact(ServerWorld w,Vec3d at,double radius,float damage,int cause){
        int previous=damagePattern;damagePattern=cause;
        BossEffects.nova(w,at,radius,fxPalette());w.spawnParticles(ParticleTypes.EXPLOSION,at.x,at.y+.2,at.z,1,0,0,0,0);if(finalBoss())BossEffects.quake(w,at,14,6,.7F);
        for(var p:w.getPlayers(p->eligible(p)&&p.getPos().squaredDistanceTo(at)<radius*radius&&Math.abs(p.getY()-at.y)<4&&clear(at.add(0,.5,0),p.getEyePos())))hit(p,damage,true);
        // Each element its own blast (it was the fire burst for all of them, Herobrine included).
        com.aetheria.registry.ModSounds.play(w,at,fire()?"fire_burst":com.aetheria.registry.ModSounds.bossImpact(finalBoss()?4:element()),SoundCategory.HOSTILE,1.1F,.75F);damagePattern=previous;
    }
    private boolean clear(Vec3d from,Vec3d to){return getWorld().raycast(new RaycastContext(from,to,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,this)).getType()==HitResult.Type.MISS;}
    private void beam(ServerWorld w){
        Vec3d axis=finalBoss()?beam.rotateY((elapsed==windup?-.85F:elapsed==windup+14?0:.85F)):java.util.Objects.requireNonNullElse(lanes[Math.clamp((elapsed-windup)/14,0,2)],beam);
        Vec3d from=getEyePos(),to=from.add(axis.multiply(30));
        HitResult wall=w.raycast(new RaycastContext(from,to,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,this));double length=from.distanceTo(wall.getPos());
        BossEffects.laser(w,from,wall.getPos(),laserPalette(),0);com.aetheria.registry.ModSounds.play(w,getPos(),"sonic_wave",SoundCategory.HOSTILE,.9F,fire()?.75F:1.25F);com.aetheria.registry.ModSounds.play(w,getPos(),"boss_beam",SoundCategory.HOSTILE,1.5F,fire()?.8F:1.1F);
        for(var p:w.getPlayers(this::eligible)){Vec3d v=p.getBoundingBox().getCenter().subtract(from);double t=v.dotProduct(axis);if(t>0&&t<length&&v.subtract(axis.multiply(t)).lengthSquared()<2.25&&canSee(p))hit(p,6,true);}
    }
    /** The guardians' beam lanes, one per pulse, each committed {@link BossEncounterRules#BEAM_LOCK} ticks before it fires. */
    private final Vec3d[] lanes=new Vec3d[3];
    private void lockBeam(ServerWorld w,int k){
        LivingEntity t=getTarget();
        lanes[k]=t!=null&&t.isAlive()?t.getEyePos().subtract(getEyePos()).normalize():k>0&&lanes[k-1]!=null?lanes[k-1]:beam;
        Vec3d from=getEyePos();var wall=w.raycast(new RaycastContext(from,from.add(lanes[k].multiply(30)),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,this));
        BossEffects.laser(w,from,wall.getPos(),laserPalette(),BossEncounterRules.BEAM_LOCK);
        com.aetheria.registry.ModSounds.play(w,getPos(),"cue_beam",SoundCategory.HOSTILE,.8F,1.2F+.12F*k);
    }
    private void combo(ServerWorld w,int index){
        Vec3d aim=comboAim(index);
        // Os arcos dos guardiões eram avisados como cunhas que giram sozinhas; Herobrine mantém sua linha.
        Vec3d base=floorPos();if(finalBoss()){w.spawnParticles(ParticleTypes.SWEEP_ATTACK,base.x+aim.x*2.5,base.y+1.2,base.z+aim.z*2.5,2,.6,.2,.6,0);BossEffects.quake(w,base,10,5,.35F);}
        for(var p:w.getPlayers(this::eligible)){Vec3d v=p.getPos().subtract(base);if(v.lengthSquared()<36&&Math.abs(v.y)<3&&v.normalize().dotProduct(aim)>.3&&canSee(p))hit(p,6,index==pattern.comboHits()-1);}
        com.aetheria.registry.ModSounds.play(w,getPos(),"cast_heavy",SoundCategory.HOSTILE,1.2F,.8F+index*.08F);
        if(index==pattern.comboHits()-1)com.aetheria.registry.ModSounds.play(w,getPos(),"hit_heavy",SoundCategory.HOSTILE,1.4F,.8F);
    }
    /** Arco {@code index} do combo: um golpe alternando de lado em relação à mira comprometida; acerta dentro de acos(.3) dela. */
    private Vec3d comboAim(int index){return beam.multiply(1,0,1).normalize().rotateY((float)((index*.9-.65)*(fire()?1:-1)));}
    private static final double COMBO_HALF=Math.acos(.3);
    private void summon(ServerWorld w){
        int live=(int)owned.stream().filter(e->e instanceof MobEntity&&e.isAlive()).count();
        for(int i=live;i<(finalBoss()&&seal(4)?1:Math.min(3,pattern.phase()+1));i++){
            // Só mobs vanilla existentes. Vex nunca altera o terreno e tem vida limitada.
            var mob=EntityType.VEX.create(w);if(mob==null)continue;double a=i*Math.PI*2/3;
            mob.setPosition(getX()+Math.cos(a)*2,getY()+1,getZ()+Math.sin(a)*2);mob.setOwner(this);mob.setBounds(home);mob.setLifeTicks(400);
            mob.setTarget(getTarget());mob.setPersistent();w.spawnEntity(mob);if(!finalBoss())BossEffects.pillar(w,mob.getPos().subtract(0,1,0),.9,3.5,fxPalette(),0);owned.add(mob);minionExpiry.put(mob.getUuid(),combatTicks+400);
        }
    }
    private void beginArena(ServerWorld w){
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.bossBattleQa"))com.aetheria.Aetheria.LOGGER.info("[BossQA] arena boss={} phase={} combatTicks={}",getType(),phase,combatTicks);
        arenaPhase=phase;arenaTicks=1;
        if(element()>=2){rootMarks.clear();tideAngle=shuffle.nextDouble()*Math.PI*2;
            // O poço de Vazio gira sob a arena inteira durante o padrão, fraco até o primeiro puxão.
            if(element()==BossEncounterRules.VOID)BossEffects.vortex(w,getPos(),18,BossEffects.VOID,30,BossEncounterRules.ELEMENT_ARENA_END);
            com.aetheria.registry.ModSounds.play(w,getPos(),new String[]{"","","cue_wave","thorn_crack","portal_rise"}[element()],SoundCategory.HOSTILE,element()==4?.9F:1.5F,.8F);return;}
        if(finalBoss()){double angle=finalCasts*1.7+arenaPhase;double offset=com.aetheria.util.FinalEncounterRules.refugeOffset(arenaPhase);safe=Vec3d.ofBottomCenter(home).add(Math.cos(angle)*offset,0,Math.sin(angle)*offset);com.aetheria.registry.ModSounds.play(w,getPos(),"ominous_wake",SoundCategory.HOSTILE,1.4F,.8F);BossEffects.refuge(w,safe,com.aetheria.util.FinalEncounterRules.safeRadius(phase,seal(3)),BossEffects.FROST,30);BossEffects.vortex(w,Vec3d.ofBottomCenter(home),20,BossEffects.VOID,30,112);return;}double a=shuffle.nextDouble()*Math.PI*2;safe=Vec3d.ofBottomCenter(home).add(Math.cos(a)*5,0,Math.sin(a)*5);
        // The Sentinela's refuge: a circle of 4 five blocks from the middle, somewhere new each time. It had lost its
        // place on 10/11 (left at 0,0,0), so her storm struck everyone within 18 blocks with nowhere to shelter.
        if(!fire()){double turn=shuffle.nextDouble()*Math.PI*2;safe=arenaCenter().add(Math.cos(turn)*5,0,Math.sin(turn)*5);}
        com.aetheria.registry.ModSounds.play(w,getPos(),"boss_arena",SoundCategory.HOSTILE,1.5F,fire()?.85F:1);
        arenaWarn(w,30);
    }
    /** Avisos de arena da Sentinela e do Arconte: o círculo de explosão do Arconte, ou o refúgio da Sentinela dentro de um círculo do tamanho do céu. */
    private void arenaWarn(ServerWorld w,int warning){
        Vec3d c=arenaCenter();
        if(fire()){BossEffects.sigil(w,c,7+arenaPhase,BossEffects.FIRE,warning);return;}
        BossEffects.refuge(w,safe,4,BossEffects.FROST,warning);BossEffects.sigil(w,c,18,BossEffects.STORM,warning);
    }
    private void arena(ServerWorld w){
        getNavigation().stop();int t=arenaTicks++;
        if(element()>=2){guardianArena(w,t);if(t>=BossEncounterRules.ELEMENT_ARENA_END){arenaTicks=0;nextArena=arenaAfter(combatTicks);rootMarks.clear();cooldown=Math.max(cooldown,24);}return;}
        if(finalBoss()){double radius=com.aetheria.util.FinalEncounterRules.safeRadius(arenaPhase,seal(3));if(t%6==0&&t<84)BossEffects.refuge(w,safe,radius,BossEffects.FROST,Math.max(0,(t<30?30:30+18*((t-30+17)/18))-t));if(t>=30&&t<=84&&(t-30)%18==0){
                // A explosão está em todo lugar menos no refúgio: um clarão de luz varrendo o santuário.
                Vec3d c=Vec3d.ofBottomCenter(home);BossEffects.nova(w,c,20,BossEffects.VOID);BossEffects.shockwave(w,c,20,0);BossEffects.quake(w,c,26,10,.9F);
                com.aetheria.registry.ModSounds.play(w,c,"boss_impact_void",SoundCategory.HOSTILE,2,.7F);
                for(var p:w.getPlayers(this::eligible))if(p.getPos().squaredDistanceTo(safe)>radius*radius&&canSee(p)){hit(p,seal(3)?7:9,true);w.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,p.getX(),p.getY()+1,p.getZ(),14,.35,.6,.35,.04);}
            }if(t>=112){arenaTicks=0;nextArena=BossEncounterRules.nextArenaTick(combatTicks);cooldown=24;}return;}
        // Cada pulso é avisado por si só: o círculo se enche de novo entre os pulsos em vez de piscar num ritmo fixo.
        int next=t<=30?30:30+18*((t-30+17)/18);
        if(t%6==0&&next>t&&next<=(fire()?66:102))arenaWarn(w,next-t);
        if(BossEncounterRules.arenaPulse(t,fire())){
            if(fire()){impact(w,arenaCenter(),7+arenaPhase,8);if(t<66)arenaWarn(w,18);}
            else {Vec3d c=arenaCenter();com.aetheria.registry.ModSounds.play(w,c,com.aetheria.registry.ModSounds.bossImpact(0),SoundCategory.HOSTILE,1.6F,.85F);BossEffects.nova(w,c,18,BossEffects.STORM);BossEffects.shockwave(w,c,18,0);if(next<102)arenaWarn(w,18);for(var p:w.getPlayers(this::eligible))if(p.getPos().squaredDistanceTo(c)<18*18&&p.getPos().squaredDistanceTo(safe)>16&&canSee(p))hit(p,8,true);}
        }
        if(t>=112){arenaTicks=0;nextArena=arenaAfter(combatTicks);cooldown=Math.max(cooldown,24);}
    }
    private void guardianArena(ServerWorld w,int t){
        Vec3d center=arenaCenter();
        switch(element()){
            case BossEncounterRules.TIDE->{
                // Maré Partida: uma fenda divide a arena; uma metade inunda duas vezes, depois a outra metade. Atravesse a fenda a tempo.
                Vec3d n=new Vec3d(Math.cos(tideAngle),0,Math.sin(tideAngle)),seam=new Vec3d(-n.z,0,n.x);
                int side=t<48?1:-1,next=t<30?30:t<48?48:t<66?66:84;
                // A metade que inunda é uma cunha de meio disco que se enche rumo à onda; a fenda seca é uma faixa clara atravessando-a.
                if(t%6==0&&t<=84&&next>t){BossEffects.lane(w,center.add(seam.multiply(-18)),center.add(seam.multiply(18)),.5,BossEffects.FROST,next-t);BossEffects.wedge(w,center.add(n.multiply(side*.5)),center.add(n.multiply(side*19)),19,Math.PI/2,BossEffects.TIDE,next-t);}
                int pulse=BossEncounterRules.tideSide(t);
                if(pulse!=0){
                    BossEffects.nova(w,center.add(n.multiply(9*pulse)),9,BossEffects.TIDE);
                    for(int g=0;g<4;g++){Vec3d at=center.add(n.multiply(pulse*(4+shuffle.nextDouble()*12))).add(seam.multiply((shuffle.nextDouble()-.5)*24));if(at.squaredDistanceTo(center)<18*18)BossEffects.pillar(w,at,1.3,6,BossEffects.TIDE,0);}com.aetheria.registry.ModSounds.play(w,center.add(n.multiply(9*pulse)),"boss_impact_tide",SoundCategory.HOSTILE,1.6F,1);
                    w.spawnParticles(ParticleTypes.SPLASH,center.x+n.x*9*pulse,center.y+.5,center.z+n.z*9*pulse,120,5,.4,5,.2);
                    for(var p:w.getPlayers(this::eligible)){var d=p.getPos().subtract(center);if(d.horizontalLengthSquared()<19*19&&BossEncounterRules.tideFlooded(d.x,d.z,tideAngle,pulse))hit(p,8,true);}
                }
            }
            case BossEncounterRules.ROOT->{
                // Raízes Famintas: a posição de cada jogador é comprometida, avisada por 26 ticks, e então raízes irrompem ali.
                // The arena's first tick is 1 (beginArena), so the marks count from there: the first volley at 0 never came.
                if(BossEncounterRules.rootMark(t-1))for(var p:w.getPlayers(this::eligible))if(p.squaredDistanceTo(center)<19*19){rootMarks.add(new RootMark(p.getPos(),t+BossEncounterRules.ROOT_DELAY));BossEffects.pillar(w,p.getPos(),BossEncounterRules.ROOT_RADIUS,4.5,BossEffects.SAP,BossEncounterRules.ROOT_DELAY);}
                for(var m:rootMarks){
                    if(t<m.erupt()&&(m.erupt()-t)%5==0)w.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK,net.minecraft.block.Blocks.ROOTED_DIRT.getDefaultState()),m.at().x,m.at().y+.1,m.at().z,6,.8,.05,.8,0);
                    if(t==m.erupt()){
                        BossEffects.nova(w,m.at(),BossEncounterRules.ROOT_RADIUS,BossEffects.SAP);com.aetheria.registry.ModSounds.play(w,m.at(),"boss_impact_root",SoundCategory.HOSTILE,1.5F,1.1F);
                        w.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK,net.minecraft.block.Blocks.MANGROVE_ROOTS.getDefaultState()),m.at().x,m.at().y+.8,m.at().z,40,.9,.8,.9,.1);
                        for(var p:w.getPlayers(this::eligible))if(p.getPos().squaredDistanceTo(m.at())<BossEncounterRules.ROOT_RADIUS*BossEncounterRules.ROOT_RADIUS&&Math.abs(p.getY()-m.at().y)<2.5)hit(p,7,true);
                    }
                }
            }
            default->{
                // Poço do Vazio: quatro puxões rumo ao núcleo; quem estiver dentro dele é atingido. Corra para fora entre os puxões.
                double core=BossEncounterRules.voidCore(arenaPhase);
                if(t%6==0&&t<=84){int strike=t<=48?48:84;if(strike>t)BossEffects.sigil(w,getPos(),core,BossEffects.VOID,strike-t);}
                if(BossEncounterRules.voidStrike(t))BossEffects.nova(w,getPos(),core,BossEffects.VOID);
                if(BossEncounterRules.voidPulse(t)){
                    com.aetheria.registry.ModSounds.play(w,getPos(),"boss_charge_void",SoundCategory.HOSTILE,1.5F,.9F);
                    w.spawnParticles(ParticleTypes.REVERSE_PORTAL,getX(),getY()+1,getZ(),60,6,1,6,.6);
                    for(var p:w.getPlayers(this::eligible)){
                        Vec3d d=getPos().subtract(p.getPos()).multiply(1,0,1);double pull=BossEncounterRules.voidPull(d.length());
                        if(pull>0){p.addVelocity(d.normalize().multiply(pull));p.velocityModified=true;}
                        if(BossEncounterRules.voidStrike(t)&&d.length()<core)hit(p,8,true);
                    }
                }
            }
        }
    }
    private void hit(PlayerEntity p,float base,boolean magic){
        float before=p.getHealth()+p.getAbsorptionAmount();
        float damage=Math.min(base*(finalBoss()?(float)((1+.12*(Math.clamp(participants,1,8)-1))*com.aetheria.util.FinalEncounterRules.enrage(combatTicks,seal(5))):BossEncounterRules.damageScale(participants,combatTicks)),p.getMaxHealth()*.45F);
        boolean took=p.damage(magic?getDamageSources().indirectMagic(this,this):getDamageSources().mobAttack(this),damage);
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.bossBattleQa")&&before>p.getHealth()+p.getAbsorptionAmount())com.aetheria.Aetheria.LOGGER.info("[BossLoop] hit boss={} attack={} hp={} loss={}",net.minecraft.registry.Registries.ENTITY_TYPE.getId(getType()).getPath(),damagePattern!=0?damagePattern:arenaTicks>0?(finalBoss()?9:7):attack(),p.getHealth(),before-p.getHealth()-p.getAbsorptionAmount());
        if(took&&(fire()||finalBoss()&&!seal(2))&&magic)p.setOnFireFor(2);
        // Efeitos extras de elemento são curtos e nunca passam do nível I: a água arrasta, as raízes prendem, o vazio escurece a vista.
        if(took&&magic&&element()>=2)p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(element()==4?net.minecraft.entity.effect.StatusEffects.DARKNESS:net.minecraft.entity.effect.StatusEffects.SLOWNESS,element()==4?60:40,0));
    }
    private void syncMusic(ServerWorld w){
        for(var p:w.getPlayers()){
            boolean active=engaged&&eligible(p);
            if(active||musicAudience.contains(p.getUuid())){
                if(net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(p,com.aetheria.network.BossMusicPayload.ID))net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p,new com.aetheria.network.BossMusicPayload(getUuid(),musicEvent,active));
                if(active)musicAudience.add(p.getUuid());else musicAudience.remove(p.getUuid());
            }
        }
    }
    private void cleanup(){for(var e:owned)e.discard();owned.clear();minionExpiry.clear();}
    private void resetEncounter(){if(finalBoss()){if(airborne())beginFall();if(taunt()!=0)dataTracker.set(TAUNT,0);airCastsLeft=0;}transition=0;blinkTicks=0;rootMarks.clear();dataTracker.set(ATTACK,0);arenaTicks=0;nextArena=BossEncounterRules.ARENA_COOLDOWN_TICKS;elapsed=0;cooldown=70;engaged=false;if(getWorld() instanceof ServerWorld sw)syncMusic(sw);musicAudience.clear();getNavigation().stop();cleanup();}
    @Override public boolean onKilledOther(ServerWorld w,LivingEntity other){
        if(finalBoss()&&other instanceof PlayerEntity p){mock(w,"kill",p);if(flight()==GROUND&&attack()==0)gesture(TAUNT_LAUGH);}
        return super.onKilledOther(w,other);
    }
    @Override public void onDeath(DamageSource s){if(!finalBoss()&&getWorld() instanceof ServerWorld sw)for(var p:sw.getPlayers(this::eligible))p.playSoundToPlayer(RealmBosses.VICTORY,SoundCategory.MUSIC,1,1);int count=transientCount();if(finalBoss()){com.aetheria.city.FinalConvergence.defeated(this);EndDescent.defeated(this);}resetEncounter();if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.bossBattleQa")&&getWorld() instanceof ServerWorld)com.aetheria.Aetheria.LOGGER.info("[BossQA] death boss={} combatTicks={} ownedBefore={} ownedAfter={} phase={}",getType(),combatTicks,count,transientCount(),phase);bar.clearPlayers();super.onDeath(s);}
    @Override protected void updatePostDeath(){
        super.updatePostDeath();
        if(!(getWorld() instanceof ServerWorld w))return;
        var particle=finalBoss()?ParticleTypes.SOUL:switch(element()){case 1->ParticleTypes.FLAME;case 2->ParticleTypes.SPLASH;case 3->ParticleTypes.COMPOSTER;case 4->ParticleTypes.REVERSE_PORTAL;default->ParticleTypes.END_ROD;};
        w.spawnParticles(particle,getX(),getY()+getHeight()*.5,getZ(),12,.5,getHeight()*.4,.5,.04);
        if(finalBoss())w.spawnParticles(ParticleTypes.LARGE_SMOKE,getX(),getY()+1,getZ(),6,.4,.8,.4,.02);
    }
    @Override public void remove(RemovalReason r){resetEncounter();bar.clearPlayers();super.remove(r);}
    @Override public void writeCustomDataToNbt(NbtCompound n){super.writeCustomDataToNbt(n);if(home!=null)n.putLong("RealmHome",home.asLong());n.putInt("RealmPhase",phase);n.putInt("RealmCasts",casts);n.putString("RealmMusic",musicEvent);if(descent>0){n.putInt("RealmDescent",descent);n.putDouble("RealmLandX",landing.x);n.putDouble("RealmLandY",landing.y);n.putDouble("RealmLandZ",landing.z);if(perch!=null){n.putDouble("RealmPerchX",perch.x);n.putDouble("RealmPerchY",perch.y);n.putDouble("RealmPerchZ",perch.z);}}}
    @Override public void readCustomDataFromNbt(NbtCompound n){super.readCustomDataFromNbt(n);home=n.contains("RealmHome")?BlockPos.fromLong(n.getLong("RealmHome")):null;phase=Math.max(1,n.getInt("RealmPhase"));casts=n.getInt("RealmCasts");String event=n.getString("RealmMusic");musicEvent=!event.isEmpty()&&net.minecraft.util.Identifier.tryParse(event)!=null?event:defaultMusic();resetEncounter();
        descent=n.getInt("RealmDescent");if(descent>0){landing=new Vec3d(n.getDouble("RealmLandX"),n.getDouble("RealmLandY"),n.getDouble("RealmLandZ"));dataTracker.set(ATTACK,10);if(n.contains("RealmPerchY")){perch=new Vec3d(n.getDouble("RealmPerchX"),n.getDouble("RealmPerchY"),n.getDouble("RealmPerchZ"));dataTracker.set(PILLAR,true);}}
        else if(finalBoss())setNoGravity(false);} // um save feito no meio do voo não pode deixá-lo flutuando no estado de chão
}
