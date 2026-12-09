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
 * Moradores da cidade (city/CityStreetLife mantém cada cidade povoada e diz a eles para onde ir). Guardas fazem a vigia - um portão, as
 * rondas internas ou externas, a praça, ou descanso na estalagem - e trocam de turno ao amanhecer e ao anoitecer; lutam juntos (arqueiros
 * ficam atrás, espadachins contornam pelos flancos, os feridos recuam para se curar), defendem o povo e o jogador, e
 * se voltam contra um jogador que insiste em golpear os moradores até uma multa ser paga ou o tempo perdoar. Moradores e mercadores vivem
 * conforme o dia (city/CitizenSchedule): trabalho, almoço, a praça, o templo, em casa atrás de uma porta fechada à noite; fogem
 * de monstros em direção aos guardas, cumprimentam o jogador, conversam entre si e anunciam suas mercadorias. Jogadores não podem feri-los.
 * O raciocínio roda em mobTick, então util/AiActivation o deixa cochilar quando ninguém está olhando; toda checagem é escalonada.
 */
public final class CitizenEntity extends PathAwareEntity {
    public static final String[] KINDS={"guard","merchant","townsfolk_a","townsfolk_b","townsfolk_c","townsfolk_d"};
    private static final TrackedData<Integer> KIND=DataTracker.registerData(CitizenEntity.class,TrackedDataHandlerRegistry.INTEGER);
    /** Índice em CitizenLooks: pele, acessórios, voz e o que carregam; -1 até ser escolhido. */
    private static final TrackedData<Integer> VARIANT=DataTracker.registerData(CitizenEntity.class,TrackedDataHandlerRegistry.INTEGER);
    private String city="";private BlockPos home,door;
    /** A loja de que este lojista cuida (city/Shops), ou null: lojistas ficam atrás do balcão e negociam com uma palavra. */
    private String shop;private int leg,wait,talkTicks,slot=-1;
    // O momento, não salvo: para onde estão indo, como vai a caminhada, com quem conversam, de quem fogem ou contra quem lutam.
    /** F12: on the road between two cities (city/CityTravellers), instead of the day in a town. */
    private com.aetheria.city.CityTravellers.Trip trip;
    private BlockPos dest;private double lastX,lastZ;private int stuck,tries,chatTicks,chatWith=-1,fleeTicks,retreatTicks;
    private String reply;private boolean replyLoud;private java.util.UUID greeted;
    private long greetedAt=-99999,shoutAt,cryAt,homeSearchAt;private CitizenSchedule.Persona persona;
    /** A torre de uma sentinela (city/CityDefense): onde fica em repouso, qual torre, seu centro na plataforma e seu raio. */
    private BlockPos post,towerCentre;private int tower=-1,towerRad=2;private SentinelWatch watch;
    // Convivência: uma breve espera por alguém vindo no sentido contrário, a próxima conversa fiada, onde um trecho foi abandonado
    // pela última vez (duas vezes no mesmo ponto significa que o corpo está entalado), uma corrida até um portão em alarme, e um inimigo deixado para quem consegue alcançá-lo.
    private int yieldTicks,chatUpIn=-1,wedged;private double wedgeX,wedgeZ;private boolean hurry;
    /** Inimigos inalcançáveis ignorados temporariamente por este guarda (UUID do inimigo -> tick de expiração no overworld), permitindo vários ao mesmo tempo. */
    private final java.util.Map<java.util.UUID,Long> shunned=new java.util.HashMap<>();

    public CitizenEntity(EntityType<? extends PathAwareEntity> type,World world){super(type,world);setPersistent();
        // Através de portas: em casa à noite, e um monstro que entrou escondido numa casa continua dentro das muralhas.
        if(getNavigation() instanceof net.minecraft.entity.ai.pathing.MobNavigation nav){nav.setCanPathThroughDoors(true);nav.setCanEnterOpenDoors(true);}
        // Contornando as fontes e ao longo dos cais, não por dentro deles.
        setPathfindingPenalty(PathNodeType.WATER,16);setPathfindingPenalty(PathNodeType.WATER_BORDER,4);}
    public static DefaultAttributeContainer.Builder createAttributes(){
        return MobEntity.createMobAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH,40).add(EntityAttributes.GENERIC_MOVEMENT_SPEED,.5)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE,7).add(EntityAttributes.GENERIC_FOLLOW_RANGE,32);
    }
    @Override protected void initDataTracker(DataTracker.Builder b){super.initDataTracker(b);b.add(KIND,2);b.add(VARIANT,-1);}
    @Override protected void initGoals(){
        goalSelector.add(0,new SwimGoal(this));
        goalSelector.add(1,new CitizenGoals.GuardCombat(this));
        // Todos abrem portas agora (vão para casa à noite) e as fecham atrás de si - atrás do último que passou, para que a
        // porta não seja batida na cara de quem vem atrás (CitizenGoals.Doorway).
        goalSelector.add(2,new CitizenGoals.Doorway(this));
        goalSelector.add(5,new LookAtEntityGoal(this,PlayerEntity.class,8){@Override public boolean canStart(){return chatTicks<=0&&super.canStart();}});
        goalSelector.add(6,new LookAroundGoal(this){@Override public boolean canStart(){return chatTicks<=0&&super.canStart();}});
        // Atingido por um monstro, um guarda responde; o resto da escolha de alvo é CityStreetLife.pickTarget (mobTick).
        targetSelector.add(1,new RevengeGoal(this){@Override public boolean canStart(){return guard()&&!(getAttacker() instanceof PlayerEntity)&&!(getAttacker() instanceof CitizenEntity)&&super.canStart();}});
    }

    public int kind(){return Math.floorMod(dataTracker.get(KIND),KINDS.length);}
    public String kindId(){return KINDS[kind()];}
    public boolean guard(){return kind()==0;}
    public boolean merchant(){return kind()==1;}
    public String city(){return city;}
    /** O lugar de um guarda na escala da vigia (CitizenSchedule.guard); guardas antigos tiram um do seu UUID. */
    public int slot(){return slot>=0?slot:Math.floorMod(getUuid().hashCode(),8);}
    public void setSlot(int slot){this.slot=slot;var v=looks();
        equipStack(EquipmentSlot.MAINHAND,archer()?new ItemStack(Items.BOW):v.main()!=null?new ItemStack(net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of(v.main()))):ItemStack.EMPTY);}
    /** Três guardas em cada oito carregam arco e lutam à distância; assim como toda sentinela numa torre. */
    public boolean archer(){int s=Math.floorMod(slot(),8);return guard()&&(post!=null||s==3||s==5||s==7);}
    /** Um arqueiro posicionado na plataforma de uma torre de vigia (city/CityDefense): fica lá em cima e atira no que chega perto das muralhas. */
    public boolean sentinel(){return post!=null&&guard();}
    public BlockPos post(){return post;}
    public int towerIndex(){return tower;}
    public BlockPos towerCentre(){return towerCentre;}
    public int towerRadius(){return towerRad;}
    /** Posiciona este guarda numa torre: sem repulsão (ninguém é empurrado do adarve), o título da torre, um arco. */
    public void station(BlockPos post,int tower,BlockPos centre,int rad){
        this.post=post.toImmutable();this.tower=tower;this.towerCentre=centre.toImmutable();this.towerRad=rad;addCommandTag(com.aetheria.city.CityDefense.SENTINEL_TAG);
        var kb=getAttributeInstance(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE);if(kb!=null)kb.setBaseValue(1);
        equipStack(EquipmentSlot.MAINHAND,new ItemStack(Items.BOW));name();
    }
    /** A torre se foi: de volta à vigia comum. */
    public void relieve(){post=null;towerCentre=null;tower=-1;watch=null;removeCommandTag(com.aetheria.city.CityDefense.SENTINEL_TAG);name();}
    private void name(){
        var v=looks();var keeper=shop==null?null:com.aetheria.city.Shops.Kind.of(shop);
        var reg=shop==null?null:com.aetheria.city.RegionalShops.Kind.of(shop);
        if(sentinel()){setCustomName(Text.literal(CityStreetLife.name(getUuid(),kind(),female())+" · ").append(Text.translatable(female()?"citizen.aetheria.sentinel.female":"citizen.aetheria.sentinel.male",CityStreetLife.cityText(city))));return;}
        if(reg!=null){setCustomName(Text.literal(CityStreetLife.name(getUuid(),kind(),female())+" · ").append(Text.translatable(female()?reg.womanKey:reg.manKey,CityStreetLife.cityText(city))));return;}
        if(com.aetheria.city.CityServices.INNKEEPER_SHOP.equals(shop)){setCustomName(Text.literal(CityStreetLife.name(getUuid(),kind(),female())+" · ").append(Text.translatable(female()?"role.aetheria.innkeeper.f":"role.aetheria.innkeeper.m",CityStreetLife.cityText(city))));return;}
        if(com.aetheria.city.CityServices.BLACKSMITH_SHOP.equals(shop)){setCustomName(Text.literal(CityStreetLife.name(getUuid(),kind(),female())+" · ").append(Text.translatable(female()?"role.aetheria.blacksmith.f":"role.aetheria.blacksmith.m",CityStreetLife.cityText(city))));return;}
        setCustomName(Text.literal(CityStreetLife.name(getUuid(),kind(),female())+" · ").append(keeper!=null?Text.translatable(keeper.key(female()),CityStreetLife.cityText(city)):CityStreetLife.title(kind(),city,female(),CitizenLooks.trade(v))));
    }
    public CitizenSchedule.Persona persona(){if(persona==null)persona=CitizenSchedule.Persona.of(getUuid().getLeastSignificantBits()^getUuid().getMostSignificantBits());return persona;}
    public String trade(){return CitizenLooks.trade(looks());}
    public boolean talking(){return talkTicks>0;}
    public boolean retreating(){return retreatTicks>0;}
    /**
     * Tarefas que não esperam alguém estar olhando (util/AiActivation nunca as deixa cochilar): fugir de um
     * monstro, recuar ferido, correr até um portão cujo sino toca, um escudo erguido ou um arco puxado, uma conversa em andamento.
     */
    public boolean urgent(){return fleeTicks>0||retreatTicks>0||hurry||chatTicks>0||talkTicks>0||isUsingItem();}
    /** Um inimigo que este guarda não conseguiu alcançar (CitizenGoals.GuardCombat): deixado para os outros por um tempo, a menos que golpeie o guarda. */
    void shun(LivingEntity foe,int ticks){
        long now=getWorld().getTime();
        if(shunned.size()>=16)shunned.entrySet().removeIf(e->now>=e.getValue());
        shunned.put(foe.getUuid(),now+ticks);
    }
    /**
     * A variante registrada; até ela chegar (ou se um save apontar além da tabela) um substituto do mesmo papel, escolhido
     * pelo UUID - nunca null, para que o renderer sempre tenha uma pele real para o modelo de jogador.
     */
    public CitizenLooks.Variant looks(){var v=CitizenLooks.get(dataTracker.get(VARIANT));return v!=null?v:CitizenLooks.pick(role(),city,getUuid().getLeastSignificantBits()^getUuid().getMostSignificantBits());}
    /** True quando a aparência registrada falta ou pertence a outro papel (uma tabela regenerada sob um save antigo). */
    private boolean undressed(){var v=CitizenLooks.get(dataTracker.get(VARIANT));if(v==null||!v.role().equals(role()))return true;
        // Um guarda com as cores de outra cidade, a menos que esta cidade não tenha as próprias (a capital as empresta).
        return v.city()!=null&&!v.city().equals(city)&&CitizenLooks.all().stream().anyMatch(o->o.role().equals(v.role())&&city.equals(o.city()));}
    public boolean female(){var v=looks();return v!=null&&v.female();}
    private String role(){return guard()?"guard":merchant()?"merchant":"townsfolk";}
    /** Escolhe a aparência deste cidadão (uma vez) e o veste: nada de armadura emprestada, o brasão da cidade no escudo de um guarda. */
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
    /** Entrando numa luta: a lanterna noturna sai e o escudo volta. */
    void armUp(){if(getOffHandStack().isOf(Items.LANTERN)&&"shield".equals(looks().off()))equipStack(EquipmentSlot.OFFHAND,shield());}
    /** Nas rondas noturnas um guarda carrega uma lanterna; de dia, em repouso e em combate, o escudo. */
    private void gear(ServerWorld w){
        if(!"shield".equals(looks().off()))return;
        var d=CityStreetLife.duty(w,this);
        boolean lamp=CitizenSchedule.night(w.getTimeOfDay())&&getTarget()==null&&(d==Duty.PATROL_INNER||d==Duty.PATROL_OUTER);
        if(lamp&&!getOffHandStack().isOf(Items.LANTERN))equipStack(EquipmentSlot.OFFHAND,new ItemStack(Items.LANTERN));
        else if(!lamp&&!getOffHandStack().isOf(Items.SHIELD))equipStack(EquipmentSlot.OFFHAND,shield());
    }
    public BlockPos home(){return home;}
    public String shop(){return shop;}
    /** A porta da frente da casa em que este cidadão dorme (CityStreetLife.homeSpot a encontra), ou null. */
    public BlockPos homeDoor(){return door;}
    public void setHomeDoor(BlockPos door){this.door=door;}
    /** Quando a próxima busca por uma casa pode rodar: uma cidade sem casas não é varrida a cada trecho. */
    public long homeSearchAt(){return homeSearchAt;}
    public void searchHomeLater(long at){homeSearchAt=at;}
    public void keepShop(String shop){this.shop=shop;addCommandTag("aetheria_shop_"+shop);dress();}
    public void setup(int kind,String city,BlockPos home){
        dataTracker.set(KIND,kind);this.city=city;this.home=home;addCommandTag("aetheria_citizen_"+(kind<2?kindId():"townsfolk"));
        setCustomNameVisible(false);dress();
    }

    @Override public boolean isInvulnerableTo(DamageSource s){
        if(s.isOf(net.minecraft.entity.damage.DamageTypes.GENERIC_KILL)||s.isOf(net.minecraft.entity.damage.DamageTypes.OUT_OF_WORLD))return false;
        if(s.getAttacker() instanceof CitizenEntity)return true; // uma flecha perdida da vigia
        // Guardas podem ser feridos por monstros (e se curam entre lutas); ninguém mais pode ser ferido.
        return !guard()||s.getAttacker() instanceof PlayerEntity||super.isInvulnerableTo(s);
    }
    /** O golpe de um jogador não fere ninguém, mas a cidade se lembra dele (CityStreetLife.crime: avisos, depois os guardas). */
    @Override public boolean damage(DamageSource s,float amount){
        if(s.getAttacker() instanceof LivingEntity attacker)shunned.remove(attacker.getUuid());
        if(getWorld() instanceof ServerWorld&&isAlive()&&s.getAttacker() instanceof ServerPlayerEntity p&&!p.isSpectator())CityStreetLife.crime(p,this);
        return super.damage(s,amount);
    }
    @Override public boolean canImmediatelyDespawn(double d){return false;}
    // As vozes próprias deles (tools/generate_creature_voices.py): a de um guarda, de um homem ou de uma mulher; um murmúrio suave de vez em quando.
    private String voice(){return guard()?"guard":female()?"citizen_woman":"citizen_man";}
    @Override protected net.minecraft.sound.SoundEvent getAmbientSound(){return talkTicks>0||chatTicks>0||random.nextInt(3)>0||asleep()?null:com.aetheria.registry.ModSounds.creature(voice(),"ambient");}
    @Override protected net.minecraft.sound.SoundEvent getHurtSound(DamageSource s){return com.aetheria.registry.ModSounds.creature(voice(),"hurt");}
    @Override protected net.minecraft.sound.SoundEvent getDeathSound(){return com.aetheria.registry.ModSounds.creature(voice(),"death");}
    @Override public int getMinAmbientSoundDelay(){return 600;}
    @Override protected float getSoundVolume(){return .55F;}
    @Override public float getSoundPitch(){return super.getSoundPitch()*(.92F+Math.floorMod(getUuid().hashCode(),17)/100F);}
    /** Uma fala dita em voz alta: a voz que acompanha as palavras na tela. */
    public void speak(float volume){var s=com.aetheria.registry.ModSounds.creature(voice(),"ambient");if(s!=null)playSound(s,volume,getSoundPitch());}
    /** Na cama durante a noite: em casa, atrás da porta, numa hora de dormir. */
    private boolean asleep(){
        if(guard()||door==null||!(getWorld() instanceof ServerWorld w))return false;
        var a=CityStreetLife.activity(w,this);return (a==Activity.SLEEP||a==Activity.HOME)&&door.getSquaredDistance(getPos())<9;
    }

    @Override public ActionResult interactMob(PlayerEntity player,Hand hand){
        if(hand!=Hand.MAIN_HAND)return ActionResult.PASS;
        if(player instanceof ServerPlayerEntity p){
            // Um jogador procurado não recebe nada do povo; um guarda escuta (Shift+clique direito de mãos vazias paga a fiança na hora).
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
        // Cidadãos de antes das novas aparências recebem a sua no primeiro tick; guardas que viraram arqueiros recebem seus arcos.
        if(age%20==1){if(undressed())dress();else if(archer()&&!getMainHandStack().isOf(Items.BOW))equipStack(EquipmentSlot.MAINHAND,new ItemStack(Items.BOW));}
        if(talkTicks>0){talkTicks--;getNavigation().stop();var l=w.getClosestPlayer(this,6);if(l!=null)getLookControl().lookAt(l,30,30);}
        // Guardas se recuperam entre lutas, mais rápido quando recuaram para isso.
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
        // Todo teste de fase aqui é num múltiplo de quatro (ou se divide bem, como as dezenas): um cidadão cochilando só pensa
        // quando phase%4==0 (util/AiActivation), e um teste como phase%100==50 então nunca seria verdadeiro.
        if(phase%20==0)unstick(w);
        if(phase%20==0&&greet(w))return;
        if(phase%100==0&&(merchant()||shop!=null))cry(w);
        if(chatUpIn<0)chatUpIn=1+Math.floorMod(getId()*37,100);
        if(--chatUpIn<=0){chatUpIn=100;if(!guard())chatUp(w);}
        if(trip!=null)travel(w);else walk(w);
    }

    // ---------------------------------------------------------------- a vigia do guarda

    /** True enquanto luta ou recua (nada mais a fazer neste tick). */
    private boolean guardThink(ServerWorld w,int phase){
        var t=getTarget();
        if(t!=null&&!CitizenGoals.valid(this,t)){setTarget(null);t=null;}
        if(retreatTicks>0){
            retreatTicks--;if(getHealth()>=getMaxHealth()*.7F)retreatTicks=0;
            else{if(phase%40==0||getNavigation().isIdle())fallBack(w);return true;}
        }
        if(phase%10==0){
            // Inimigos que este guarda não conseguiu alcançar recentemente são ignorados para que ameaças alcançáveis nunca fiquem escondidas atrás deles.
            long now=w.getTime();
            if(!shunned.isEmpty())shunned.entrySet().removeIf(e->now>=e.getValue());
            var best=CityStreetLife.pickTarget(w,this,shunned.keySet());
            // Um inimigo novo, ou um que está atacando alguém enquanto o atual não está.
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
    /** Muito ferido: bebe, grita por cobertura e recua para o companheiro mais próximo (CitizenGoals.GuardCombat o chama). */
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
    /** Um guarda de portão com monstros do lado de fora: segura a passagem atrás do escudo, de frente para eles, em vez de sair correndo. */
    private void holdGate(ServerWorld w){
        if(CityStreetLife.duty(w,this)!=Duty.GATE||!getNavigation().isIdle())return;
        var m=CityStreetLife.nearThreat(w,this,12);
        if(m!=null){face(m.getX(),m.getZ());if(getOffHandStack().isOf(Items.SHIELD)&&!isUsingItem())setCurrentHand(Hand.OFF_HAND);}
        else if(isUsingItem())clearActiveItem();
    }

    // ---------------------------------------------------------------- o dia do povo

    /** Monstros (ou um jogador procurado) por perto: corre - até um guarda, para dentro de casa, ou só para longe. True quando está fugindo. */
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
        if(to==null&&trip==null){var in=CityStreetLife.homeSpot(w,this,true);
            if(in!=null&&in.getSquaredDistance(getPos())<28*28&&in.getSquaredDistance(from.getPos())>squaredDistanceTo(from))to=in;}
        // Só para longe, mas para um chão que existe: não para fora de um cais, de um adarve ou para dentro do fosso.
        for(int i=0;i<3&&to==null;i++){var v=net.minecraft.entity.ai.NoPenaltyTargeting.findFrom(this,12,5,from.getPos());
            if(v!=null&&com.aetheria.util.MobSense.footing(w,v.x,v.y,v.z,2,true)!=null)to=BlockPos.ofFloored(v);}
        if(to!=null)getNavigation().startMovingTo(to.getX()+.5,to.getY(),to.getZ()+.5,.75);
    }
    /** Um jogador por perto, não cumprimentado há pouco: para, vira e diz olá (um guarda presta continência). */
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
    /** Um mercador na barraca anuncia as mercadorias quando alguém passa. */
    private void cry(ServerWorld w){
        long now=w.getTime();if(now<cryAt||CityStreetLife.activity(w,this)!=Activity.WORK)return;
        if(home!=null&&home.getSquaredDistance(getPos())>36||w.getClosestPlayer(this,12)==null)return;
        cryAt=now+400+random.nextInt(400);
        if(CityStreetLife.say(w,this,CitizenTalk.merchantCall(city,now+getId()),12,false))swingHand(Hand.MAIN_HAND);
    }
    /** Dois moradores ociosos lado a lado puxam uma conversinha (só onde alguém poderia ouvir). */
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
        if(chatTicks%25==0&&random.nextInt(3)==0)swingHand(Hand.MAIN_HAND); // conversando com as mãos
        if(chatTicks<=0)wait=20+random.nextInt(40);
    }

    // ---------------------------------------------------------------- caminhada

    public void travel(com.aetheria.city.CityTravellers.Trip trip){this.trip=trip;}
    public boolean traveller(){return trip!=null;}
    /** A traveller is not kept with the world: the road brings others. */
    @Override public boolean shouldSave(){return trip==null&&super.shouldSave();}
    /** On along the road, a dozen blocks at a time; at its end (a city's gate), gone once nobody is close. */
    private void travel(ServerWorld w){
        if(!getNavigation().isIdle())return;
        if(wait>0){wait--;return;}
        var next=trip.next(w,getPos());
        if(next==null){if(trip.camping()){wait=60;return;}if(!com.aetheria.city.CityTravellers.watched(w,this,24))discard();return;}
        dest=next;tries=0;stuck=0;go(w,next,.5);
    }

    private void walk(ServerWorld w){
        if(!getNavigation().isIdle())return;
        boolean alarm=guard()&&CityStreetLife.alarmed(w,this);hurry=alarm;
        // Deixando alguém passar num caminho estreito (readWay): uma breve pausa, depois segue.
        if(yieldTicks>0){yieldTicks--;return;}
        // Um caminho que ficou curto (longe demais para planejar de uma vez, uma porta no caminho): continua antes de pausar.
        if(dest!=null&&tries<4&&dest.getSquaredDistance(getPos())>9){tries++;go(w,dest,speed(w,alarm));return;}
        if(wait>0&&!alarm){wait--;settle(w);return;}
        var next=CityStreetLife.next(w,this,leg++);
        if(next==null)return;
        // Dentro de casa pela própria porta (a noite, um sino): quem divide uma casa pega cada um um canto do cômodo, não
        // a única célula atrás da porta, onde antes se amontoavam e bloqueavam a passagem.
        if(!guard()&&door!=null&&next.getSquaredDistance(door)<=9&&w.isChunkLoaded(next)&&!w.isSkyVisible(next))next=restCell(w,next);
        dest=next;tries=0;stuck=0;go(w,next,speed(w,alarm));
        var a=guard()?null:CityStreetLife.activity(w,this);
        // Uma pausa entre trechos: um posto é mantido, uma ronda tem paradas curtas; moradores se demoram, mercadores cuidam da barraca.
        wait=guard()?switch(CityStreetLife.duty(w,this)){case GATE->120+random.nextInt(120);case PLAZA->60+random.nextInt(80);case REST->80+random.nextInt(160);default->30+random.nextInt(40);}
            :a==Activity.SLEEP||a==Activity.HOME?200:merchant()&&a==Activity.WORK?60+random.nextInt(120):40+random.nextInt(160);
    }
    private double speed(ServerWorld w,boolean alarm){
        if(alarm)return .85;if(guard())return .55;
        var a=CityStreetLife.activity(w,this);return a==Activity.ERRAND||a==Activity.HOME&&CitizenSchedule.night(w.getTimeOfDay())?.52:.45;
    }
    private void go(ServerWorld w,BlockPos to,double speed){
        if(isUsingItem())clearActiveItem(); // o escudo abaixa para andar
        // Longe e ninguém olhando: estar lá, em vez de planejar um caminho longo que ninguém vai ver percorrido.
        if(to.getSquaredDistance(getPos())>40*40&&w.isChunkLoaded(to)&&unseen(w)){requestTeleport(to.getX()+.5,to.getY(),to.getZ()+.5);return;}
        if(to.getSquaredDistance(getPos())>2.25)getNavigation().startMovingTo(to.getX()+.5,to.getY(),to.getZ()+.5,speed);
    }
    /** Parado por aí: abre espaço quando está cheio, um guarda de portão olha para fora, o povo na praça à noite olha para o meio dela. */
    private void settle(ServerWorld w){
        if((age+getId())%40!=0)return;
        // Ninguém fica parado numa porta: a porta seria fechada em cima dele e o próximo não conseguiria passar.
        if(doorAt(w,getBlockPos())&&leaveDoorway(w))return;
        var crowd=w.getEntitiesByClass(CitizenEntity.class,getBoundingBox().expand(.5,0,.5),o->o!=this&&o.chatTicks<=0);
        if(!crowd.isEmpty()){var o=crowd.get(0);double dx=getX()-o.getX(),dz=getZ()-o.getZ(),d=Math.hypot(dx,dz);
            if(d<.05){dx=random.nextGaussian();dz=random.nextGaussian();d=Math.max(.1,Math.hypot(dx,dz));}
            // Abrindo espaço, mas não recuando para dentro da porta.
            if(doorAt(w,BlockPos.ofFloored(getX()+dx/d*1.8,getY(),getZ()+dz/d*1.8))){double t=dx;dx=-dz;dz=t;}
            getNavigation().startMovingTo(getX()+dx/d*1.8,getY(),getZ()+dz/d*1.8,.4);return;}
        var c=CityStreetLife.plaza(w,this);if(c==null||random.nextInt(2)==0)return;
        if(guard()){if(CityStreetLife.duty(w,this)==Duty.GATE&&!isUsingItem())face(2*getX()-c.getX(),2*getZ()-c.getZ());}
        else{var a=CityStreetLife.activity(w,this);if((a==Activity.EVENING||a==Activity.FESTA)&&c.getSquaredDistance(getPos())<16*16)face(c.getX()+.5,c.getZ()+.5);}
    }
    private void face(double x,double z){float yaw=(float)(Math.atan2(z-getZ(),x-getX())*180/Math.PI)-90;setYaw(yaw);setBodyYaw(yaw);setHeadYaw(yaw);}
    private static boolean doorAt(ServerWorld w,BlockPos p){return w.getBlockState(p).getBlock() instanceof net.minecraft.block.DoorBlock;}
    /** Uma célula para ficar de pé: dois blocos de espaço sobre um piso sólido, não uma porta. */
    private static boolean standable(ServerWorld w,BlockPos p){
        return w.isChunkLoaded(p)&&w.getBlockState(p).getCollisionShape(w,p).isEmpty()&&w.getBlockState(p.up()).getCollisionShape(w,p.up()).isEmpty()
            &&!w.getBlockState(p.down()).getCollisionShape(w,p.down()).isEmpty()&&w.getFluidState(p).isEmpty()&&!doorAt(w,p);
    }
    /** Sai da porta para a célula ao lado que fica na direção para onde este cidadão ia (ou qualquer uma livre). */
    private boolean leaveDoorway(ServerWorld w){
        BlockPos here=getBlockPos(),best=null;double bd=Double.MAX_VALUE;
        for(var d:net.minecraft.util.math.Direction.Type.HORIZONTAL){
            var q=here.offset(d);if(!standable(w,q))continue;
            double score=dest==null?0:q.getSquaredDistance(dest);if(best==null||score<bd){best=q;bd=score;}
        }
        return best!=null&&getNavigation().startMovingTo(best.getX()+.5,best.getY(),best.getZ()+.5,.45);
    }
    /**
     * O lugar próprio deste cidadão no cômodo atrás da sua porta: o piso livre alcançado a partir de {@code in} sem sair de
     * baixo do teto (no máximo três blocos de distância), ordenado do mesmo jeito para todos, e uma célula dele escolhida pelo UUID, a
     * próxima livre se alguém já estiver ali. As células encostadas na própria porta ficam livres como entrada.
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
     * Uma vez por segundo em movimento (GuardTactics.wedge): no primeiro segundo sem progresso o caminho é lido (alguém vindo
     * no sentido contrário, um degrau para pular, algo para contornar); depois o trecho é replanejado; ainda preso sem ninguém
     * olhando, um passo até o objetivo; sendo observado, o trecho é abandonado depois de oito segundos em vez de forçar contra a parede.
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
    /** O que está no caminho de um cidadão que parou de progredir, e a resposta simples para isso. */
    private void readWay(ServerWorld w){
        var path=getNavigation().getCurrentPath();
        Vec3d to=path!=null&&!path.isFinished()?path.getNodePosition(this):Vec3d.ofBottomCenter(dest);
        double dx=to.x-getX(),dz=to.z-getZ(),l=Math.hypot(dx,dz);
        if(l<.05){dx=dest.getX()+.5-getX();dz=dest.getZ()+.5-getZ();l=Math.max(.05,Math.hypot(dx,dz));}
        final double fx=dx/l,fz=dz/l;double pace=guard()?.6:.5;int side=(getId()&1)==0?1:-1;
        // Alguém da cidade logo à frente: contorna quem está parado; cara a cara com alguém que está andando, o
        // de id maior espera um momento e deixa o outro passar.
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
    /** O trecho é abandonado. Duas vezes no mesmo ponto significa que o próprio corpo está entalado (um canto de escada, atrás de um parapeito): ele é posto no piso livre mais próximo a um passo de distância. */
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
    /** Nenhum jogador perto, nem olhando para cá: um salto até o objetivo não é visto. */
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
        // O id vence o índice: os índices mudam sempre que tools/generate_citizens.py adiciona variantes.
        var look=CitizenLooks.byId(n.getString("CitizenLook"));
        if(look!=null)dataTracker.set(VARIANT,look.index());else if(n.contains("CitizenVariant"))dataTracker.set(VARIANT,n.getInt("CitizenVariant"));
        shop=n.contains("CitizenShop")?n.getString("CitizenShop"):null;
        slot=n.contains("CitizenSlot")?n.getInt("CitizenSlot"):-1;door=n.contains("CitizenDoor")?BlockPos.fromLong(n.getLong("CitizenDoor")):null;
        if(n.contains("SentinelPost")){post=BlockPos.fromLong(n.getLong("SentinelPost"));tower=n.getInt("SentinelTower");towerCentre=BlockPos.fromLong(n.getLong("SentinelCentre"));towerRad=n.getInt("SentinelRadius");}}
}
