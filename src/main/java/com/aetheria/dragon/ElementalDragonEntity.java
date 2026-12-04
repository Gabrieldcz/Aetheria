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
 * Um dragão elemental. Selvagem: fica empoleirado no ninho e de vez em quando patrulha o céu acima dele; alça voo quando um
 * jogador se aproxima (ou entra no ninho), circula acima dele longe do terreno e escolhe o movimento conforme a situação: um
 * sopro pairando, um mergulho, uma rasante ao longo de uma faixa avisada, ou pousa para lutar a pé quando a presa se esconde sob
 * abrigo. Muito ferido uma vez, ele se afasta para se recompor antes de voltar. Levado ao último fôlego, não morre: pousa, abaixa a cabeça e espera
 * o vencedor escolher (poupá-lo como aliado ou dar o golpe final). Domado: segue o dono a pé ou voando (veja
 * tickAlly), o defende, espera sob comando e voa com o dono nas costas, guiado pela direção em que o cavaleiro olha.
 */
public final class ElementalDragonEntity extends PathAwareEntity {
    public static final String[] ELEMENTS={"frost","fire","bone","bog","storm","tide","crystal","shadow","verdant","sand"};
    public static final String[] NAMES={"Dragão do Gelo","Dragão de Fogo","Dragão de Ossos","Dragão do Charco","Dragão da Tempestade","Dragão das Marés","Dragão de Cristal","Dragão das Sombras","Dragão da Floresta","Dragão das Areias"};
    private static final TrackedData<Integer> ELEMENT=DataTracker.registerData(ElementalDragonEntity.class,TrackedDataHandlerRegistry.INTEGER);
    /** 0 selvagem, 1 subjugado (esperando a escolha), 2 aliado. */
    private static final TrackedData<Integer> STATE=DataTracker.registerData(ElementalDragonEntity.class,TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> FLYING=DataTracker.registerData(ElementalDragonEntity.class,TrackedDataHandlerRegistry.BOOLEAN);
    /** 0 nenhum, 1 sopro, 2 mergulho. */
    private static final TrackedData<Integer> ATTACK=DataTracker.registerData(ElementalDragonEntity.class,TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Long> ATTACK_START=DataTracker.registerData(ElementalDragonEntity.class,TrackedDataHandlerRegistry.LONG);
    private static final TrackedData<Boolean> SADDLED=DataTracker.registerData(ElementalDragonEntity.class,TrackedDataHandlerRegistry.BOOLEAN);
    /** 0 nenhuma, 1 ferro, 2 ouro, 3 diamante: a armadura de cavalo que o dono colocou. */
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

    /** Último fôlego: pousa onde está, se curva e espera. */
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
        com.aetheria.wildlife.FieldJournal.observe(p,"dragon_"+elementId(),true); // poupar conta como vitória no bestiário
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
            // tira a armadura primeiro, depois a sela
            if(armorTier()>0){dropStack(new net.minecraft.item.ItemStack(ARMOR_ITEMS[armorTier()]));setArmorTier(0);playSound(net.minecraft.sound.SoundEvents.ENTITY_HORSE_ARMOR,1,.8F);return ActionResult.SUCCESS;}
            if(saddled()){dropStack(new net.minecraft.item.ItemStack(net.minecraft.item.Items.SADDLE));dataTracker.set(SADDLED,false);playSound(net.minecraft.sound.SoundEvents.ENTITY_HORSE_SADDLE,1,.8F);return ActionResult.SUCCESS;}
        }
        if(ally()&&player.getUuid().equals(owner)&&!player.isSneaking()){
            var held=player.getStackInHand(hand);
            // Um graveto é o único comando que ele conhece: espere aqui, ou venha comigo de novo.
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

    // ---------------------------------------------------------------- montaria
    @Override public LivingEntity getControllingPassenger(){return ally()&&getFirstPassenger() instanceof PlayerEntity p?p:null;}
    /** Escala de renderização do rig; o assento da sela abaixo é medido nos pixels do modelo. */
    public static final float MODEL_SCALE=1.2F;
    /** Assento da sela relativo ao pivô do corpo (pixels do modelo, y para baixo, -z para a frente); o pivô do corpo fica 2 px abaixo da origem do rig. */
    private static final double SEAT_Y=-12.5,SEAT_Z=-6,BODY_PIVOT_Y=2;
    private float tilt,prevTilt,bank,prevBank,lastBankYaw;
    private boolean bankYawInit;
    /** Inclinação do corpo em voo (nariz para cima é negativo), suavizada para que o renderer, o assento e a inclinação do cavaleiro concordem. */
    public float tilt(float delta){return MathHelper.lerp(delta,prevTilt,tilt);}
    /** Rolagem do corpo (inclinação lateral) ao fazer curvas em voo, em radianos. */
    public float bank(float delta){return MathHelper.lerp(delta,prevBank,bank);}
    /** Balanço vertical do corpo em pixels do modelo: a batida de asas em voo, a respiração no chão. */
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
    /** O cavaleiro senta na sela onde quer que o corpo a coloque: girado com a inclinação do voo e erguido com o balanço. */
    @Override protected Vec3d getPassengerAttachmentPos(Entity passenger,EntityDimensions dims,float scale){
        double c=Math.cos(tilt),s=Math.sin(tilt),k=MODEL_SCALE/16.0;
        double y=BODY_PIVOT_Y+bodyBob(age)+SEAT_Y*c-SEAT_Z*s,z=SEAT_Y*s+SEAT_Z*c;
        return new Vec3d(0,(24-y)*k,-z*k);
    }
    /** Senta reto na sela, virado para onde o dragão está virado, em vez de torcer junto com o olhar. */
    @Override protected void updatePassengerPosition(Entity passenger,PositionUpdater updater){
        super.updatePassengerPosition(passenger,updater);
        if(passenger instanceof LivingEntity l){l.bodyYaw=bodyYaw;l.prevBodyYaw=prevBodyYaw;}
    }
    /** Blocos de ar livre sob a barriga, até {@code max} (mais que isso conta como max+1). */
    private double clearanceBelow(int max){
        var w=getWorld();var box=getBoundingBox();
        for(int k=1;k<=max;k++)if(!w.isSpaceEmpty(this,box.offset(0,-k,0)))return k-1;
        return max+1;
    }
    @Override public void travel(Vec3d input){
        if(getControllingPassenger() instanceof PlayerEntity rider){
            float forward=rider.forwardSpeed,side=rider.sidewaysSpeed;
            // O corpo vira para onde o cavaleiro olha no ritmo de um dragão (uma curva aberta em velocidade, rápida ao pairar,
            // mais rápida a pé) em vez de pular para o mouse; a cabeça do próprio cavaleiro e o sopro continuam livres.
            setYaw(com.aetheria.util.DragonFlight.turn(getYaw(),rider.getYaw(),flying(),getVelocity().horizontalLength()));bodyYaw=headYaw=getYaw();setPitch(rider.getPitch()*.5F);
            if(!flying()&&com.aetheria.util.DragonFlight.wantsUp(rider.getPitch(),forward)){setFlying(true);addVelocity(0,.6,0);}
            if(flying()){
                // O impulso segue a direção do próprio dragão com a inclinação do cavaleiro, então uma curva é voada como um arco; sem
                // comando ele plana e desce devagar, e segurar para trás o faz pairar.
                Vec3d look=Vec3d.fromPolar(rider.getPitch(),getYaw());
                Vec3d want=look.multiply(Math.max(0,forward)*1.1).add(Vec3d.fromPolar(0,getYaw()-90).multiply(-side*.4));
                Vec3d v=getVelocity().multiply(.9).add(want.multiply(.12)).add(0,forward==0?-.012:0,0);
                // Ao descer, ele abre as asas nos últimos quatro blocos em vez de encontrar o chão na velocidade do mergulho.
                if(v.y<-.1)v=new Vec3d(v.x,com.aetheria.util.DragonFlight.flare(v.y,clearanceBelow(4)),v.z);
                setVelocity(v);
                move(MovementType.SELF,getVelocity());
                // As asas se dobram ao tocar o chão com o nariz para baixo ou as rédeas soltas (o servidor aplica a mesma regra).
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

    // ---------------------------------------------------------------- cérebro
    @Override public void tick(){
        super.tick();
        updateTilt();
        if(!(getWorld() instanceof ServerWorld w))return;
        if(!isAlive()){bar.clearPlayers();return;}
        // Um dragão montado é movido pelo cliente do cavaleiro; o servidor precisa concordar que ele voa (sem gravidade), senão a
        // checagem anti-voo vanilla expulsaria o cavaleiro por "veículo flutuando".
        if(getControllingPassenger() instanceof PlayerEntity rider){
            if(!flying()&&com.aetheria.util.DragonFlight.takesOff(isOnGround(),rider.getPitch(),rider.forwardSpeed))setFlying(true);
            else if(flying()&&com.aetheria.util.DragonFlight.lands(isOnGround(),rider.getPitch(),rider.forwardSpeed))setFlying(false);
        }
        // Um dragão a pé que se vê debaixo d'água (ou em lava contra a qual não é imune) alça voo em vez de
        // andar pelo fundo até se afogar. O dragão da maré está em casa ali.
        else if(!flying()&&!subdued()&&!hasPassengers()&&(isSubmergedInWater()&&element()!=5||isInLava()&&!isFireImmune())){
            setFlying(true);addVelocity(0,.7,0);getNavigation().stop();if(move==4)endMove();
        }
        if(age%20==0){bar.setName(getName());bar.setColor(BAR_COLORS[element()]);}bar.setPercent(getHealth()/getMaxHealth());
        for(var p:w.getPlayers())if(wild()&&getTarget()==p&&p.squaredDistanceTo(this)<72*72)bar.addPlayer(p);else bar.removePlayer(p);
        if(subdued()){setVelocity(getVelocity().multiply(.5,1,.5));if(age%40==0)w.spawnParticles(particle(),getX(),getY()+1.2,getZ(),3,.8,.4,.8,.01);return;}
        if(ally()){tickAlly(w);return;}
        tickWild(w);
    }

    /** O dono nas costas pediu um sopro: ele atende assim que o último tiver esfriado (15% mais rápido com sinergia elemental). */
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
    /** Chamado pelo Berrante de Vínculo para trazer um dragão aliado com segurança para o lado do dono. */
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

    // ---------------------------------------------------------------- o dragão domado
    private LivingEntity foe;private boolean guardBreath,stay,waiting,settling;private int guardCooldown,biteReady,teleportRetry,noLand;private Vec3d landSpot,waitFrom,flightGoal;
    private long ownerSeenAt=Long.MIN_VALUE/2,riddenAt=Long.MIN_VALUE/2;
    private final com.aetheria.util.Tactics.Stuck walkStuck=new com.aetheria.util.Tactics.Stuck(),fightStuck=new com.aetheria.util.Tactics.Stuck();
    private final com.aetheria.util.DragonFlight.Stall flightStall=new com.aetheria.util.DragonFlight.Stall();
    public boolean staying(){return stay;}
    /** Chão seco e firme com espaço para o corpo ao lado do dono (um dos lados primeiro, depois atrás, depois à frente, depois
     *  mais longe), ou null: ele não desce na água, numa copa de árvore pequena demais nem na cabeça do dono. */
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
     * Levado até o dono do jeito seguro: para chão seco com espaço para o corpo perto dele, senão para o ar livre acima do
     * terreno sobre ele. Nunca para dentro da rocha (antes era largado seis blocos acima da cabeça do dono, houvesse o que houvesse,
     * e sufocava em tetos de caverna), nunca na água. False quando não há lugar: aí ele nem é movido.
     * {@code openAir} false pede só o chão ao lado dele.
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
     * Um aliado ao lado do dono (sem ordem de esperar, sem carregar ninguém) vai com ele quando ele troca de mundo. Um
     * que estava sendo montado há pouco é deixado em paz: um dragão que voou por um portal já está sendo movido, com cavaleiro e
     * tudo, pelo próprio jogo, e movê-lo uma segunda vez daqui deixaria dois dele.
     */
    boolean followsAcross(ServerPlayerEntity p){
        long now=getWorld().getTime();
        return isAlive()&&!isRemoved()&&ally()&&p.getUuid().equals(owner)&&!stay&&!hasPassengers()&&!hasVehicle()&&now-ownerSeenAt<=40&&now-riddenAt>20;
    }
    /** Segue o dono para outro mundo, para um lugar seguro ao lado dele; se não achar nenhum, fica onde está. */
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
     * Sem cavaleiro, ele fica junto do dono: anda quando está perto, alça voo quando o dono está longe, no alto, planando ou
     * quando seu caminho não leva a lugar nenhum, voa logo atrás dele longe de árvores e penhascos, e pousa ao lado dele em vez de em
     * cima. Ele se volta contra o que ferir o dono ou avançar sobre ele (nunca contra jogadores), com um sopro e sua mordida. Um graveto
     * manda que ele espere onde está, ou que volte a seguir.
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
        // Descendo porque o ar não levava a lugar nenhum: direto para o chão abaixo dele, e só então ele pensa de novo.
        if(settling){
            if(!flying()){settling=false;waiting=true;}
            else if(land(w))return;
            else settling=false; // afinal não há nada embaixo para pisar: ele continua no ar
        }
        // Assentado assim, ele espera ali em vez de decolar contra o mesmo teto, até o dono voltar para debaixo do
        // céu, ir para outro lugar ou vir até ele.
        if(waiting&&com.aetheria.util.DragonFlight.stopsWaiting(w.isSkyVisible(o.getBlockPos().up()),waitFrom==null?99:Math.hypot(o.getX()-waitFrom.x,o.getZ()-waitFrom.z),d)){waiting=false;flightStall.reset();walkStuck.reset();}
        if(age%5==0){
            walkStuck.sample(getX(),getZ(),!flying()&&d>7,99);
            // Avanço no ar, em três dimensões: ficar parado no fim do voo com o dono ainda longe conta como nenhum.
            flightStall.sample(getX(),getY(),getZ(),flying()&&(d>12||flightGoal!=null&&flightGoal.squaredDistanceTo(getPos())>9),Integer.MAX_VALUE);
            // Escolhido uma vez e mantido enquanto ele fica perto do dono, para não perseguir o ponto em volta quando o dono vira a cabeça.
            if(flying()&&d<14&&(landSpot==null||landSpot.squaredDistanceTo(o.getPos())>8*8))landSpot=findLanding(w,o);
        }
        if(!flying()||d>=14)landSpot=null;
        switch(com.aetheria.util.DragonFlight.follow(d,o.getY()-getY(),flying(),ownerAir,walkStuck.samples(),flightStall.samples(),landSpot!=null,waiting)){
            case TELEPORT -> {
                // Já sobre a cabeça do dono (ele está sob um teto, ou bem abaixo): o ar livre o trouxe o mais
                // perto possível, então só um lugar no chão ao lado dele vale um teleporte.
                boolean overhead=Math.hypot(o.getX()-getX(),o.getZ()-getZ())<10;
                if(teleportRetry<=0&&teleportNear(w,o,!overhead))break;
                // Ainda não há lugar seguro ao lado dele: procura de novo em cinco segundos. Enquanto isso continua atrás dele voando,
                // ou desce e espera onde está quando o ar não leva a lugar nenhum.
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
                // Nada de pousar ao lado de um dono que está sob um teto (um túnel, uma casa): ele não consegue chegar até lá, então desce
                // onde está e espera ali em vez de bater as asas sobre o telhado o dia todo.
                if(!w.isSkyVisible(o.getBlockPos().up())&&w.getDimension().hasSkyLight()&&!w.getDimension().hasCeiling()){settle(w,o);break;}
                // Nada em que pisar perto dele a céu aberto (água, uma copa de árvore, um pináculo): fica no ar ao lado dele, baixo e devagar.
                Vec3d at=o.getPos().add(Vec3d.fromPolar(0,o.getYaw()+90).multiply(5)).add(0,4,0);
                if(at.squaredDistanceTo(getPos())>4)flyToward(at,.4);else setVelocity(getVelocity().multiply(.8));
            }
            case SETTLE -> settle(w,o);
            case WALK -> {flightGoal=null;follow.chase(this,o,1.1);}
            case STAY -> {flightGoal=null;getNavigation().stop();}
        }
    }
    /** Segue voando: logo atrás do dono, longe do terreno a céu aberto, na mesma altura dele sob um teto. */
    private void flyAfter(ServerWorld w,PlayerEntity o,double d,boolean ownerAir){
        if(!flying()){setFlying(true);addVelocity(0,.6,0);}
        walkStuck.reset();follow.reset();waiting=settling=false;
        Vec3d at=o.getPos().add(Vec3d.fromPolar(0,o.getYaw()).multiply(-6)).add(0,ownerAir?2:5,0);
        flightGoal=new Vec3d(at.x,cruiseY(w,at,o.getPos(),3),at.z);
        // Dono a céu aberto e o dragão sob uma copa ou uma saliência: primeiro sai pela abertura mais próxima.
        if(w.isSkyVisible(o.getBlockPos().up()))flyOpen(w,flightGoal,d>30?1:.6);else flyToward(flightGoal,d>30?1:.6);
    }
    /** O ar não leva a lugar nenhum: ele desce onde está (veja {@code settling} em tickAlly) e espera o dono ali. */
    private void settle(ServerWorld w,PlayerEntity o){
        waitFrom=o.getPos();flightGoal=null;flightStall.reset();getNavigation().stop();
        if(flying())settling=true;else waiting=true;
    }
    /**
     * Altura de voo rumo a um ponto. A céu aberto, a própria altura do ponto mantida {@code clearance} acima do terreno
     * ali. Sob um teto (uma caverna, um salão, o Nether inteiro) o heightmap é o próprio teto, e mirar acima dele prendia
     * o dragão no teto: ali ele mantém a altura desejada entre o piso e o teto medidos em
     * {@code anchor}, um lugar sabidamente livre (o dono, a presa, o ninho).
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
     * Sob uma copa ou uma saliência com o céu aberto em algum lugar perto: o lugar mais próximo no mesmo nível onde o corpo
     * cabe e não há nada em cima, para ele sair voando de debaixo do teto em vez de se espremer contra as folhas. Null
     * quando ele já está sob o céu, numa dimensão com teto, ou não há saída em doze blocos. Procurado
     * no máximo uma vez por segundo.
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
    /** {@link #flyToward}, passando pela abertura mais próxima no teto quando está sob um e o céu fica para onde ele vai. */
    private void flyOpen(ServerWorld w,Vec3d at,double speed){
        Vec3d exit=skyExit(w);
        flyToward(exit==null?at:exit.add(0,1,0),speed);
    }
    /** Blocos de ar livre logo acima de um ponto (0 quando o próprio ponto está na rocha), até {@code max}. */
    private static int roomAbove(ServerWorld w,double x,double y,double z,int max){
        var p=new net.minecraft.util.math.BlockPos.Mutable(MathHelper.floor(x),MathHelper.floor(y),MathHelper.floor(z));
        for(int i=0;i<max;i++){if(!w.getBlockState(p).getCollisionShape(w,p).isEmpty())return i;p.move(0,1,0);}
        return max;
    }
    /** Quem feriu o dono, qualquer coisa contra a qual o dono luta e que revida, ou um monstro avançando sobre ele. */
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
        // Dentes não atravessam parede: a mordida precisa de uma linha até o inimigo.
        if(d<4.5+getWidth()*.3&&biteReady<=0&&sees){
            f.damage(getDamageSources().mobAttack(this),10);rider(f);com.aetheria.expansion.BossEffects.nova(w,f.getPos(),2,fxPalette());
            playSound(voice("ambient"),2,1.3F);biteReady=30;
        }
        if(flying()){
            Vec3d at=f.getPos().add(flat(getPos().subtract(f.getPos())).multiply(5)).add(0,f.isOnGround()?3:2,0);
            flyToward(at,.7);fightStuck.reset();
            if(noLand<=0&&f.isOnGround()&&d<7&&getY()-f.getY()<3)land(w);
        }else{
            // A pé e sem sair do lugar por dois segundos (uma ravina, uma parede, uma saliência): alça voo em vez de forçar
            // para sempre, e fica no alto alguns segundos antes de tentar o chão de novo.
            boolean stuck=age%5==0&&fightStuck.sample(getX(),getZ(),d>5,com.aetheria.util.Tactics.STUCK_SAMPLES*2);
            if(d>16||f.getY()-getY()>4||stuck){setFlying(true);addVelocity(0,.5,0);fightStuck.reset();if(stuck)noLand=60;}
            else follow.chase(this,f,1.25);
        }
    }
    /**
     * Fogo, dentes e garras não atravessam pedra: true quando uma linha livre vai da boca (ou do olho, quando
     * a boca está encostada numa parede) até a cabeça, o meio ou os pés da vítima. Todo movimento que causa dano pergunta.
     */
    private boolean reaches(Vec3d from,LivingEntity v){
        var w=getWorld();Vec3d eye=getEyePos();
        Vec3d[] marks={v.getEyePos(),v.getPos().add(0,v.getHeight()*.5,0),v.getPos().add(0,.2,0)};
        for(Vec3d origin:from.squaredDistanceTo(eye)<1e-4?new Vec3d[]{eye}:new Vec3d[]{from,eye})
            for(Vec3d mark:marks)if(w.raycast(new net.minecraft.world.RaycastContext(origin,mark,net.minecraft.world.RaycastContext.ShapeType.COLLIDER,net.minecraft.world.RaycastContext.FluidHandling.NONE,this)).getType()==net.minecraft.util.hit.HitResult.Type.MISS)return true;
        return false;
    }
    /** O sopro do aliado: mirado no inimigo durante a preparação, depois comprometido, e só queima o que é hostil ao dono. */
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
     * Desce no chão firme que está de fato embaixo dele. O teste antigo lia o heightmap, que é o teto onde quer que
     * haja um (uma caverna, um salão, o Nether: ele dobrava as asas no meio do ar) e a superfície do mar sobre águas abertas
     * (dobrava ali também, afundava e andava pelo fundo até se afogar). False quando não há nada em que pisar
     * ao alcance: então ele fica no ar.
     */
    private boolean land(ServerWorld w){
        double floor=floorBelow(w,24);
        if(Double.isNaN(floor)){setVelocity(getVelocity().multiply(.8));return false;}
        // A barriga numa saliência conta como no chão mesmo quando a coluna sob o meio dele continua descendo.
        if(getY()-floor>1.5&&!isOnGround())setVelocity(getVelocity().multiply(.8).add(0,-.12,0));else setFlying(false);
        return true;
    }
    /** Topo do primeiro bloco sólido sob o corpo dentro de {@code depth} blocos, ou infinito negativo quando ele simplesmente está
     *  mais alto que isso (continua descendo e olha de novo). NaN quando não há onde pousar: lava primeiro
     *  (a não ser que seja imune ao fogo), mais de um bloco de água primeiro (o dragão da maré pousa no mar como sempre
     *  fez: para ele a superfície da água é o chão), ou uma coluna vazia sobre o vazio. */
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
     * Guia o voo rumo a um ponto. A cada terceiro tick o caminho à frente é lido com a própria caixa do corpo
     * ({@link com.aetheria.util.MobSense#flightSteer}): por cima de um obstáculo enquanto há céu acima dele, senão pelo lado
     * mais livre, senão por baixo, senão de volta por onde veio. Antes ele só sabia uma resposta, subir, e assim encalhava
     * em todo teto de caverna, saliência e copa que encontrava.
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
        // Ainda roçando em algo sem desvio escolhido: desliza para cima, mas só enquanto há espaço acima.
        if(horizontalCollision&&steerTicks<=0&&com.aetheria.util.MobSense.flightRoom(this,getPos().add(0,1.5,0)))v=new Vec3d(v.x*.6,Math.max(v.y,.28),v.z*.6);
        setVelocity(v);
        float yaw=(float)(MathHelper.atan2(aim.z,aim.x)*180/Math.PI)-90;setYaw(MathHelper.stepUnwrappedAngleTowards(getYaw(),yaw,6));bodyYaw=headYaw=getYaw();
    }
    private static Vec3d flat(Vec3d v){Vec3d f=v.multiply(1,0,1);return f.lengthSquared()<1e-6?new Vec3d(0,0,1):f.normalize();}

    // ---------------------------------------------------------------- o dragão selvagem
    /** Onde ele foi encontrado: fica empoleirado aqui, patrulha o céu acima e o defende. */
    private net.minecraft.util.math.BlockPos nest;
    private boolean patrolling,fled;private int restTicks=300,move,lastMove,airTicks,fleeTicks,biteT,groundSince;private double patrolAngle,orbitDir=1;private float groundHp;
    private final com.aetheria.util.Tactics.Stillness still=new com.aetheria.util.Tactics.Stillness();
    private final com.aetheria.util.Tactics.Stuck groundStuck=new com.aetheria.util.Tactics.Stuck();
    /** Ticks sem linha até a presa: circulando, durante um sopro, no chão. */
    private int blind,breathBlind,groundBlind;
    /** Enquanto positivo, o último pouso não achou nada para morder: ele não pousa de novo só para ficar em cima de um teto. */
    private int futile;
    /** O sopro que ele dá do chão numa presa que vê mas não alcança (-1: nenhum em andamento), e sua recarga. */
    private int groundBreathT=-1,groundBreathReady;private boolean groundEngaged;
    private double orbitLift;
    private final com.aetheria.util.DragonFlight.Stall orbitStall=new com.aetheria.util.DragonFlight.Stall();
    /** Encerra o movimento e retoma o círculo a partir de onde está agora, em vez de cortar caminho até onde o
     *  relógio do círculo tinha chegado enquanto ele mergulhava ou estava no chão. */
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
            // Desperta para qualquer um que se aproxime, e para intrusos no ninho mesmo enquanto está em patrulha.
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
        // Circula a presa alto e aberto, longe do terreno (e, sob um teto ou no Nether, do teto: o
        // heightmap ali é o teto, e mirar sete blocos acima dele prendia o dragão na rocha). Uma presa até a qual ele
        // não tem linha é circulada mais baixo e mais perto, para olhar debaixo do que a esconde.
        boolean sees=getVisibilityCache().canSee(p);blind=sees?0:blind+1;
        orbit+=.025*orbitDir;
        double radius=com.aetheria.util.DragonFlight.orbitRadius(blind);
        Vec3d at=new Vec3d(p.getX()+Math.cos(orbit)*radius,p.getY()+com.aetheria.util.DragonFlight.orbitHeight(blind)+Math.sin(orbit*2)*2+orbitLift,p.getZ()+Math.sin(orbit)*radius);
        flyOpen(w,new Vec3d(at.x,cruiseY(w,at,p.getPos(),7),at.z),.75);
        if(horizontalCollision&&age%20==0)orbitDir=-orbitDir;
        // Preso por dois segundos (um vale estreito, a borda de uma saliência): gira para o outro lado e sobe para sair dali.
        if(age%5==0&&orbitStall.sample(getX(),getY(),getZ(),true,8)){orbitStall.reset();orbitDir=-orbitDir;orbitLift=8;}
        if(orbitLift>0)orbitLift=Math.max(0,orbitLift-.05);
        getLookControl().lookAt(p,30,30);
        if(--cooldown<=0){
            int floor=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,p.getBlockX(),p.getBlockZ());
            boolean grounded=p.isOnGround()||p.getY()-floor<2.5;
            // "Sem céu aberto acima deles" só significa abrigo onde existe céu: no Nether (e no End) isso vale para
            // todo mundo sempre, e o dragão ali nunca usava o sopro nem a rasante, só os pés.
            boolean sky=w.getDimension().hasSkyLight()&&!w.getDimension().hasCeiling();
            boolean sheltered=!sees||sky&&!w.isSkyVisible(p.getBlockPos().up());
            int m=com.aetheria.util.Tactics.dragonAttack(Math.hypot(p.getX()-getX(),p.getZ()-getZ()),getY()-p.getY(),grounded,sheltered,hp,airTicks,lastMove,random.nextDouble());
            // Ele não pousa duas vezes seguidas no teto do mesmo buraco, nem em água que teria que atravessar a pé.
            m=com.aetheria.util.DragonFlight.wildMove(m,futile>0,sees,dryLanding(w,p));
            // Quem fica parado embaixo dele recebe a próxima passada mais cedo.
            cooldown=(hp<.5F?50:70)+random.nextInt(40)-(camp>=com.aetheria.util.Tactics.CAMPING?25:0);
            if(m==0){cooldown=30;return;} // nada que valha a pena fazer daqui: continua circulando, mais baixo e mais perto
            move=lastMove=m;attackTicks=0;breathBlind=0;
            switch(m){case 2->{begin(2);diveFrom=getPos();}case 4->{begin(0);groundHp=getHealth();groundStuck.reset();groundBlind=0;groundEngaged=false;groundBreathT=-1;}default->begin(1);}
            attackTicks=0;
        }
    }
    /** Onde ele desceria para lutar a pé é chão, não água aberta (o dragão da maré não se importa). */
    private boolean dryLanding(ServerWorld w,PlayerEntity p){
        if(element()==5||w.getDimension().hasCeiling())return true;
        Vec3d spot=p.getPos().add(flat(getPos().subtract(p.getPos())).multiply(5));
        var top=new net.minecraft.util.math.BlockPos(MathHelper.floor(spot.x),w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,MathHelper.floor(spot.x),MathHelper.floor(spot.z))-1,MathHelper.floor(spot.z));
        return w.getFluidState(top).isEmpty();
    }
    /** Fora de combate: empoleirado no ninho se curando, de vez em quando uma longa patrulha circulando o céu acima do território. */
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
    /** Muito ferido uma vez, ele se afasta: alto e longe, do outro lado da presa, recuperando forças, e depois volta. */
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
    /** Uma rasante: ele se alinha, a faixa através da presa é avisada no chão, e então ele a varre baixo,
     *  soprando para baixo. A faixa é fixada quando a rasante começa; a chama só queima dentro dela, logo atrás da boca. */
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
                    // A chama desce da boca: um teto sobre a faixa protege quem estiver debaixo dele.
                    if(a>=0&&a<=RUN_LEN&&side<RUN_HALF&&a>along-3&&a<along+7&&Math.abs(v.getY()-runFloor)<4&&reaches(mouth,v)){v.damage(getDamageSources().mobAttack(this),5);rider(v);}
                }
            }
            if(t%10==0)com.aetheria.registry.ModSounds.play(w,mouth,BREATH_SOUNDS[element()],SoundCategory.HOSTILE,2,.8F);
            return;
        }
        if(t>=RUN_END)endMove();
    }
    /** A presa se esconde sob abrigo ou fica no chão: ele pousa ao lado dela e luta a pé, com uma mordida avisada,
     *  até ela fugir, subir fora de alcance, feri-lo o bastante, ou ele ter ficado no chão tempo suficiente. */
    private void groundFight(ServerWorld w,PlayerEntity p){
        int t=attackTicks++;
        if(flying()){
            Vec3d spot=p.getPos().add(flat(getPos().subtract(p.getPos())).multiply(5));
            // A céu aberto, ele desce na superfície perto da presa. Onde o heightmap é um teto (o Nether), o
            // piso é procurado no próprio nível da presa: antes ele "chegava" ao teto na hora e caía do ar.
            double gy;
            if(w.getDimension().hasCeiling()){var f=com.aetheria.util.MobSense.footing(w,spot.x,p.getY()+2,spot.z,6);gy=f==null?p.getY():f.getY();}
            else gy=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,MathHelper.floor(spot.x),MathHelper.floor(spot.z));
            // Ele chega um pouco acima do ponto e depois desce direto sobre o que está de fato embaixo, então uma saliência
            // ou um declive ao lado do ponto não o deixa mais pairando ali "sem como descer".
            double out=Math.hypot(spot.x-getX(),spot.z-getZ());boolean down=isOnGround();
            if(out>4)flyToward(new Vec3d(spot.x,gy+3,spot.z),.6);
            else if(!down){
                double floor=floorBelow(w,16);
                if(Double.isNaN(floor)){if(t>60){futile=400;endMove();}return;} // água, lava ou nada sob o ponto
                if(getY()-floor>1.5)setVelocity(getVelocity().multiply(.8).add(0,-.14,0));else down=true;
            }
            if(down){setFlying(false);setVelocity(getVelocity().multiply(.3,0,.3));groundSince=t;groundBlind=0;w.spawnParticles(ParticleTypes.CLOUD,getX(),getY()+.2,getZ(),20,1.4,.1,1.4,.03);playSound(voice("ambient"),3,.9F);}
            else if(t>140){futile=400;endMove();} // sem como descer: não tenta de novo na hora
            return;
        }
        getLookControl().lookAt(p,30,30);if(biteReady>0)biteReady--;
        double d=Math.hypot(p.getX()-getX(),p.getZ()-getZ());
        // Um sopro do chão, numa presa bem à vista que ele não alcança (veja abaixo).
        if(groundBreathT>=0){
            getNavigation().stop();
            if(breathStep(w,p,groundBreathT++,true)!=0){groundBreathT=-1;groundBreathReady=120;dataTracker.set(ATTACK,0);}
            return;
        }
        if(biteT>0){
            int k=biteT++;getNavigation().stop();
            if(k==1){breathDir=flat(p.getPos().subtract(getPos()));com.aetheria.expansion.BossEffects.wedge(w,getPos(),getPos().add(breathDir),6.5,Math.acos(.4),fxPalette(),12);
                // a mandíbula abre no cliente 1,6 s depois do início de um "mergulho": antecipa para a mordida acertar quando a mandíbula fecha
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
        // Uma presa bem à vista num buraco pequeno demais para um dragão não está segura ali: leva um sopro dado do chão,
        // com o mesmo cone avisado e do qual dá para fugir correndo que no ar (e a mesma exigência de uma linha livre).
        if(com.aetheria.util.DragonFlight.groundBreath(d,sees,groundBreathReady,groundStuck.samples())){
            groundBreathT=0;groundEngaged=true;breathBlind=0;getNavigation().stop();
            dataTracker.set(ATTACK,1);dataTracker.set(ATTACK_START,w.getTime());return;
        }
        // Ele também vai embora quando fica três segundos sem vê-la: não fica sentado no teto do buraco
        // esperando levar tiro, e se lembra de que o pouso foi à toa.
        if(com.aetheria.util.DragonFlight.leavesGround(t-groundSince,d,p.getY()-getY()>4&&!p.isOnGround(),getHealth()<groundHp-getMaxHealth()*.12F,stuck,groundBlind)){
            if(!groundEngaged)futile=400;
            setFlying(true);addVelocity(0,.9,0);velocityModified=true;endMove();return;
        }
        if(d<6&&biteReady<=0&&sees){biteT=1;groundEngaged=true;}
        else follow.chase(this,p,1.25);
    }

    /** Paleta de feitiço (BossEffects) por elemento: gelo, fogo, osso, pântano, tempestade, maré, cristal, sombra, verdejante, areia. */
    private static final int[] FX={5,1,7,3,6,2,0,4,3,7};
    public int fxPalette(){return FX[element()];}
    private Vec3d breathDir=Vec3d.ZERO;
    private static final double BREATH_COS=.86,BREATH_REACH=16;
    /** Um cone do elemento do dragão, anunciado por um rugido, a mandíbula aberta e uma linha tremeluzente até a presa; o dragão
     *  fica parado no ar enquanto sopra. O cone é mirado quando o sopro começa e depois só acompanha a presa aos poucos,
     *  mais devagar do que um jogador corre, então dá para escapar dele. */
    private void breath(ServerWorld w,PlayerEntity p){
        int done=breathStep(w,p,attackTicks++,false);
        if(done==0)return;
        endMove();
        // Interrompido porque a presa pôs pedra entre os dois: ele não espera a pausa de sempre, pensa de novo.
        if(done==2)cooldown=Math.min(cooldown,25);
    }
    /**
     * Um tick do sopro, {@code t} ticks depois do início; no ar ele fica parado, no chão fica de pé. Retorna 0 enquanto
     * continua, 1 quando terminou, 2 quando foi interrompido: o sopro precisa de uma linha livre (antes ele queimava
     * direto através de paredes e tetos), e depois de {@link com.aetheria.util.DragonFlight#BREATH_BLIND} ticks sem
     * ela o dragão para de gastar fogo numa parede.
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

    /** O mesmo cone do sopro selvagem, mirado para onde o cavaleiro olha, e só queima o que é hostil. */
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
            case 8->v.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,40,3)); // as raízes prendem o alvo no lugar
            default->{v.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS,40,0));v.addStatusEffect(new StatusEffectInstance(StatusEffects.HUNGER,100,1));}
        }
    }

    /** Sobe, depois um mergulho íngreme no alvo e uma mordida; em seguida o dragão sobe para longe. */
    private void dive(ServerWorld w,PlayerEntity p){
        int t=attackTicks++;
        if(t<14){setVelocity(getVelocity().multiply(.8).add(0,.08,0));if(t==0)playSound(voice("ambient"),4,1.2F);return;}
        if(t<44){
            flyToward(p.getPos().add(0,1,0),1.6);
            // A mordida precisa de uma linha até a presa: um mergulho em alguém sob um teto termina contra o teto, não através dele.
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

    /** Cada elemento tem sua própria voz (creature.dragon_<element>.*); a voz compartilhada de dragão é só um fallback. */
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
        // aliados poupados antes de existirem selas continuam montáveis: a sela deles era implícita
        dataTracker.set(SADDLED,n.contains("DragonSaddled")?n.getBoolean("DragonSaddled"):n.getInt("DragonState")==2);setArmorTier(Math.clamp(n.getInt("DragonArmor"),0,3));owner=n.containsUuid("DragonOwner")?n.getUuid("DragonOwner"):null;stay=n.getBoolean("DragonStay");nest=n.contains("DragonNest")?net.minecraft.util.math.BlockPos.fromLong(n.getLong("DragonNest")):null;}
}
