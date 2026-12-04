package com.aetheria.atlantis;

import com.aetheria.Aetheria;
import com.aetheria.city.CityEntryTracker;
import com.aetheria.network.CityTitlePayload;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.networking.v1.*;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootPool;
import net.minecraft.loot.condition.RandomChanceLootCondition;
import net.minecraft.loot.entry.ItemEntry;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import java.util.*;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * Atlântida: uma cidade de cúpulas de vidro no fundo de um oceano profundo, uma por mundo (AtlantisSite escolhe onde). Ela é erguida
 * ao longo de um ou dois minutos (AtlantisBuilder) quando um jogador chega a 700 blocos ou pede por ela; chegar mostra seu título
 * e toca seu próprio tema (o payload de título e a música das cidades de terra), a primeira chegada traz a Bênção da Maré,
 * e perto da cidade todo nadador tem o poder do conduíte. O povo (AtlantisPeople) vive dentro das cúpulas.
 */
public final class Atlantis {
 public static final EntityType<AtlanteanEntity> ATLANTEAN=Registry.register(Registries.ENTITY_TYPE,Identifier.of(Aetheria.MOD_ID,"atlantean"),
  EntityType.Builder.create(AtlanteanEntity::new,SpawnGroup.MISC).dimensions(.6F,1.8F).eyeHeight(1.62F).maxTrackingRange(8).build());
 public static final Identifier MUSIC_ID=Identifier.of(Aetheria.MOD_ID,"music.city_atlantida");
 public static final SoundEvent MUSIC=Registry.register(Registries.SOUND_EVENT,MUSIC_ID,SoundEvent.of(MUSIC_ID));
 public static final String TITLE="Atlântida",SUBTITLE="A cidade sob as ondas, onde a maré guarda a luz do mundo antigo";
 private static AtlantisBuilder job;private static boolean forced;
 private static final Map<UUID,CityEntryTracker> entries=new HashMap<>();
 private static final Set<UUID> synced=new HashSet<>();
 private static final Map<UUID,Long> shrineCooldown=new HashMap<>();

 public static void init(){
  AtlantisItems.init();
  AtlantisDefense.init();
  FabricDefaultAttributeRegistry.register(ATLANTEAN,AtlanteanEntity.createAttributes());
  net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents.modifyEntriesEvent(net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.ITEM_GROUP,Identifier.of(Aetheria.MOD_ID,"general")))
   .register(e->{e.add(AtlantisItems.PEROLA_GUIA);e.add(AtlantisItems.AMULETO_DE_PEROLAS);e.add(AtlantisItems.CONCHA_DA_MARE);});
  PayloadTypeRegistry.playS2C().register(AtlantisSitePayload.ID,AtlantisSitePayload.CODEC);
  ServerLifecycleEvents.SERVER_STOPPED.register(s->{job=null;forced=false;retryAt=0;entries.clear();synced.clear();shrineCooldown.clear();AtlantisSite.reset();});
  ServerPlayConnectionEvents.DISCONNECT.register((h,s)->{entries.remove(h.player.getUuid());synced.remove(h.player.getUuid());shrineCooldown.remove(h.player.getUuid());});
  ServerTickEvents.END_SERVER_TICK.register(Atlantis::tick);
  // Interação com o Santuário do Coração: clicar com o botão direito no estrado do Coração ou no conduíte renova a Bênção da Maré de 10 minutos.
  net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player,world,hand,hit)->{
   if(world.isClient||hand!=net.minecraft.util.Hand.MAIN_HAND||!(player instanceof ServerPlayerEntity sp)||world.getRegistryKey()!=net.minecraft.world.World.OVERWORLD)return net.minecraft.util.ActionResult.PASS;
   var st=AtlantisState.get(sp.getServer().getOverworld());
   if(!st.built||st.center==null)return net.minecraft.util.ActionResult.PASS;
   BlockPos p=hit.getBlockPos();
   int dx=Math.abs(p.getX()-st.center.getX()),dz=Math.abs(p.getZ()-st.center.getZ()),dy=p.getY()-st.center.getY();
   if(dx<=3&&dz<=3&&dy>=1&&dy<=9&&(world.getBlockState(p).isOf(net.minecraft.block.Blocks.CONDUIT)||world.getBlockState(p).isOf(net.minecraft.block.Blocks.CHISELED_QUARTZ_BLOCK)||world.getBlockState(p).isOf(net.minecraft.block.Blocks.QUARTZ_PILLAR))){
    shrineBlessing(sp);return net.minecraft.util.ActionResult.SUCCESS;
   }
   return net.minecraft.util.ActionResult.PASS;
  });
  // As pedras da cidade seguram o mar: um jogador no sobrevivência não consegue quebrá-las (sobretudo portas e casco).
  PlayerBlockBreakEvents.BEFORE.register((world,player,pos,state,be)->{
   if(!(world instanceof ServerWorld w)||player.isCreative()||!AtlantisState.get(w.getServer().getOverworld()).built||!AtlantisSite.inside(w,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5))return true;
   player.sendMessage(Text.translatable("message.aetheria.atlantis.protected").formatted(Formatting.AQUA),true);return false;
  });
  // Pérolas-guia aparecem em naufrágios, tesouros afundados e ruínas oceânicas.
  var chances=Map.of("chests/shipwreck_map",.45F,"chests/shipwreck_treasure",.3F,"chests/buried_treasure",.35F,"chests/underwater_ruin_big",.25F,"chests/underwater_ruin_small",.12F);
  LootTableEvents.MODIFY.register((key,builder,source,registries)->{
   var id=key.getValue();if(!source.isBuiltin()||!id.getNamespace().equals("minecraft"))return;
   var chance=chances.get(id.getPath());if(chance!=null)builder.pool(LootPool.builder().conditionally(RandomChanceLootCondition.builder(chance)).with(ItemEntry.builder(AtlantisItems.PEROLA_GUIA)));
  });
  CommandRegistrationCallback.EVENT.register((dispatcher,registry,environment)->dispatcher.register(literal("aetheria").requires(s->s.hasPermissionLevel(2)).then(literal("atlantis")
   .then(literal("locate").executes(c->locateCommand(c.getSource())))
   .then(literal("tp").executes(c->teleport(c.getSource())))
   .then(literal("rebuild").executes(c->{var w=c.getSource().getServer().getOverworld();if(AtlantisSite.locate(w.getServer())==null)return 0;forced=true;return start(w,true)?1:0;}))
   .then(literal("defense").executes(c->AtlantisDefense.start(c.getSource().getPlayerOrThrow())?1:0))
   .then(literal("status").executes(c->status(c.getSource()))))));
  Aetheria.LOGGER.info("[Atlantis] registrada: cidade submersa, atlantes, pérolas e música.");
 }

 // ---------------------------------------------------------------- tick do servidor
 private static void tick(MinecraftServer s){
  var w=s.getOverworld();
  AtlantisSite.tick(s);
  var st=AtlantisState.get(w);if(st.center==null)return;
  // Um servidor parado no meio da construção recomeça as passadas (cada passada é idempotente).
  if(job==null&&st.building)job=new AtlantisBuilder(w,st.center);
  if(job!=null&&(forced||!com.aetheria.city.CityGenerator.busy(w)))try{
   if(job.step()){
    AtlantisPeople.boats(w,st.center);int born=AtlantisPeople.maintain(w,st.center);
    st.built=true;st.building=false;st.version=AtlantisState.VERSION;st.markDirty();w.getPersistentStateManager().save();
    Aetheria.LOGGER.info("[Atlantis] complete center={} ticks={} changed={} leaks={} waits={} people={}",st.center,w.getTime()-job.startedTick,job.changed,job.leaks,job.waits,born);
    lastLeaks=job.leaks;job=null;forced=false;
    for(var p:s.getPlayerManager().getPlayerList())if(synced.contains(p.getUuid()))sync(p,st);
   }
  }catch(Exception e){Aetheria.LOGGER.error("[Atlantis] build failed",e);job=null;st.building=false;st.markDirty();retryAt=s.getTicks()+6000;}
  if(s.getTicks()%20==0)presence(s,w,st);
  if(st.built&&s.getTicks()%200==37&&anyoneNear(w,st.center,128)&&w.isChunkLoaded(st.center.getX()>>4,st.center.getZ()>>4))AtlantisPeople.maintain(w,st.center);
  if(st.built&&s.getTicks()%100==53&&anyoneNear(w,st.center,160))purge(w,st.center);
 }
 private static long lastLeaks;private static int retryAt;
 static boolean start(ServerWorld w,boolean rebuild){
  var st=AtlantisState.get(w);if(st.center==null||job!=null)return false;
  if(st.built&&!rebuild&&st.version>=AtlantisState.VERSION)return false;
  st.building=true;st.built=false;st.markDirty();job=new AtlantisBuilder(w,st.center);
  Aetheria.LOGGER.info("[Atlantis] start center={} depth={} rebuild={}",st.center,st.depth,rebuild);return true;
 }
 private static boolean anyoneNear(ServerWorld w,BlockPos c,double r){for(var p:w.getPlayers())if(p.squaredDistanceTo(c.getX(),p.getY(),c.getZ())<r*r)return true;return false;}
 /** Afogados e guardiões selvagens não ficam na cidade: a luz dos conduítes os desfaz (nunca tocando ondas de Defesa ativas). */
 private static void purge(ServerWorld w,BlockPos c){
  int R=AtlantisLayout.PLATFORM;
  for(var e:w.getEntitiesByClass(HostileEntity.class,new Box(c.getX()-R,c.getY()-4,c.getZ()-R,c.getX()+R,w.getSeaLevel()+2,c.getZ()+R),e->!e.isPersistent()&&!e.hasCustomName()&&!e.getCommandTags().contains(AtlantisDefense.ENTITY_TAG))){
   w.spawnParticles(ParticleTypes.GLOW,e.getX(),e.getBodyY(.5),e.getZ(),8,.3,.5,.3,0);e.discard();
  }
 }
 /** Garante, de forma idempotente, que a Pedra de Passagem Atlante exista no raio norte da Cúpula Central (também em mundos já existentes). */
 private static void ensureWaystone(ServerWorld w,BlockPos c){
  BlockPos pos=c.add(0,1,-14);
  if(!w.isChunkLoaded(pos))return;
  if(!w.getBlockState(pos).isOf(com.aetheria.registry.ModBlocks.CITY_WAYSTONE)&&w.getBlockState(pos).isAir()){
   w.setBlockState(pos,com.aetheria.registry.ModBlocks.CITY_WAYSTONE.getDefaultState(),net.minecraft.block.Block.NOTIFY_ALL);
  }
 }
 /** Interação com o Santuário do Coração: concede a Bênção da Maré de 10 minutos, com recarga de 2 minutos por jogador. */
 public static boolean shrineBlessing(ServerPlayerEntity p){
  ServerWorld w=p.getServerWorld();long now=w.getTime();
  long next=shrineCooldown.getOrDefault(p.getUuid(),0L);
  if(now<next&&!p.isCreative()){
   long secs=Math.max(1L,(next-now+19L)/20L);
   p.sendMessage(Text.translatable("message.aetheria.atlantis.shrine_cooldown",secs).formatted(Formatting.GRAY),true);
   return false;
  }
  shrineCooldown.put(p.getUuid(),now+2400L);
  p.addStatusEffect(new StatusEffectInstance(StatusEffects.CONDUIT_POWER,12000,0,true,false,true));
  p.addStatusEffect(new StatusEffectInstance(StatusEffects.DOLPHINS_GRACE,12000,0,true,false,true));
  p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION,12000,0,true,false,true));
  p.addStatusEffect(new StatusEffectInstance(StatusEffects.WATER_BREATHING,12000,0,true,false,true));
  w.playSound(null,p.getBlockPos(),SoundEvents.BLOCK_CONDUIT_ACTIVATE,SoundCategory.PLAYERS,0.9F,1.2F);
  w.spawnParticles(ParticleTypes.NAUTILUS,p.getX(),p.getY()+1.1,p.getZ(),32,0.8,0.8,0.8,0.3);
  w.spawnParticles(ParticleTypes.GLOW,p.getX(),p.getY()+1.0,p.getZ(),20,0.6,0.7,0.6,0.03);
  p.sendMessage(Text.translatable("message.aetheria.atlantis.shrine_blessed").formatted(Formatting.AQUA),false);
  return true;
 }
 private static void presence(MinecraftServer s,ServerWorld w,AtlantisState st){
  var c=st.center;long time=w.getTime();
  if(st.built&&anyoneNear(w,c,128))ensureWaystone(w,c);
  for(var p:s.getPlayerManager().getPlayerList()){
   if(p.getServerWorld()!=w||p.isSpectator())continue;
   double dx=p.getX()-c.getX(),dz=p.getZ()-c.getZ(),d2=dx*dx+dz*dz;
   if(!st.built&&job==null&&d2<700*700&&s.getTicks()>=retryAt)start(w,false);
   if(d2<200*200){if(synced.add(p.getUuid())||job!=null&&s.getTicks()%200==0)sync(p,st);}else synced.remove(p.getUuid());
   if(!st.built)continue;
   double aura=AtlantisLayout.PLATFORM+40;
   if(d2<aura*aura&&p.getY()<w.getSeaLevel()+2){var e=p.getStatusEffect(StatusEffects.CONDUIT_POWER);if(e==null||e.getDuration()<120)p.addStatusEffect(new StatusEffectInstance(StatusEffects.CONDUIT_POWER,300,0,true,false,true));}
   boolean in=AtlantisSite.inside(w,p.getX(),p.getY(),p.getZ());
   if(in)com.aetheria.city.CityDiscovery.discover(p,"atlantida",false);
   if(entries.computeIfAbsent(p.getUuid(),k->new CityEntryTracker()).enter(in?"atlantida":"",time)&&in){
    ServerPlayNetworking.send(p,new CityTitlePayload("atlantida",TITLE,SUBTITLE));
    Aetheria.LOGGER.info("[Atlantis] title player={} tick={}",p.getUuid(),time);
   }
   if(in&&st.blessed.add(p.getUuid())){st.markDirty();bless(p);}
  }
 }
 static void sync(ServerPlayerEntity p,AtlantisState st){
  if(st.center!=null)ServerPlayNetworking.send(p,new AtlantisSitePayload(st.center,st.built,job==null?(st.built?1:0):(float)job.progress(),job==null?lastLeaks:job.leaks));
 }
 /** A primeira chegada: a Bênção da Maré, uma voz na água e uma concha para guardá-la. */
 private static void bless(ServerPlayerEntity p){
  p.addStatusEffect(new StatusEffectInstance(StatusEffects.CONDUIT_POWER,6000,0));p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION,6000,0));
  p.addStatusEffect(new StatusEffectInstance(StatusEffects.DOLPHINS_GRACE,1200,0));p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION,200,0));
  var w=p.getServerWorld();
  w.playSound(null,p.getBlockPos(),SoundEvents.BLOCK_CONDUIT_ACTIVATE,SoundCategory.PLAYERS,1F,.9F);
  w.playSound(null,p.getBlockPos(),SoundEvents.BLOCK_BEACON_POWER_SELECT,SoundCategory.PLAYERS,.7F,1.3F);
  w.spawnParticles(ParticleTypes.NAUTILUS,p.getX(),p.getY()+1.2,p.getZ(),80,1.2,1.2,1.2,.6);
  w.spawnParticles(ParticleTypes.GLOW,p.getX(),p.getY()+1,p.getZ(),40,1,1,1,.05);
  p.sendMessage(Text.translatable("message.aetheria.atlantis.blessing_title").formatted(Formatting.AQUA,Formatting.BOLD),false);
  p.sendMessage(Text.translatable("message.aetheria.atlantis.blessing").formatted(Formatting.DARK_AQUA,Formatting.ITALIC),false);
  var shell=new ItemStack(AtlantisItems.CONCHA_DA_MARE);if(!p.giveItemStack(shell))p.dropItem(shell,false);
  Aetheria.LOGGER.info("[Atlantis] blessing player={}",p.getUuid());
 }
 /** A tarefa da oráculo: seis cristais de prismarinho acendem uma nova estrela no Coração; o amuleto é a resposta dela. */
 static void oracleErrand(ServerPlayerEntity p){
  var st=AtlantisState.get(p.getServer().getOverworld());int stage=st.oracle.getOrDefault(p.getUuid(),0);
  if(stage>=2)return;
  if(stage==0){st.oracle.put(p.getUuid(),1);st.markDirty();}
  if(p.getInventory().count(Items.PRISMARINE_CRYSTALS)<6)return;
  int left=6;for(int i=0;i<p.getInventory().size()&&left>0;i++){var s=p.getInventory().getStack(i);if(s.isOf(Items.PRISMARINE_CRYSTALS)){int n=Math.min(left,s.getCount());s.decrement(n);left-=n;}}
  st.oracle.put(p.getUuid(),2);st.markDirty();
  for(var gift:List.of(new ItemStack(AtlantisItems.AMULETO_DE_PEROLAS),new ItemStack(AtlantisItems.CONCHA_DA_MARE,2)))if(!p.giveItemStack(gift))p.dropItem(gift,false);
  p.addStatusEffect(new StatusEffectInstance(StatusEffects.CONDUIT_POWER,24000,0));p.addStatusEffect(new StatusEffectInstance(StatusEffects.LUCK,24000,0));
  var w=p.getServerWorld();var c=st.center;
  if(c!=null)w.spawnParticles(ParticleTypes.END_ROD,c.getX()+.5,c.getY()+7.5,c.getZ()+.5,60,1.2,1.2,1.2,.08);
  w.playSound(null,p.getBlockPos(),SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,SoundCategory.PLAYERS,.8F,1.2F);
  p.sendMessage(Text.translatable("message.aetheria.atlantis.oracle_gift").formatted(Formatting.AQUA),false);
  com.aetheria.city.CityReputation.award(w,"atlantida",p,30);
  Aetheria.LOGGER.info("[Atlantis] oracle errand done player={}",p.getUuid());
 }
 /** Concluída a tarefa, a rainha entrega seu tridente. */
 static void royalGift(ServerPlayerEntity p){
  var st=AtlantisState.get(p.getServer().getOverworld());
  if(st.oracle.getOrDefault(p.getUuid(),0)<2||!st.royalGift.add(p.getUuid()))return;st.markDirty();
  var trident=AtlantisShops.trident(p.getServerWorld(),"Tridente de Nerissa","Presente da Rainha de Atlântida.",new Object[]{
   net.minecraft.enchantment.Enchantments.LOYALTY,3,net.minecraft.enchantment.Enchantments.IMPALING,5,net.minecraft.enchantment.Enchantments.CHANNELING,1,net.minecraft.enchantment.Enchantments.UNBREAKING,3,net.minecraft.enchantment.Enchantments.MENDING,1});
  trident.set(net.minecraft.component.DataComponentTypes.RARITY,net.minecraft.util.Rarity.EPIC);
  if(!p.giveItemStack(trident))p.dropItem(trident,false);
  p.sendMessage(Text.translatable("message.aetheria.atlantis.queen_gift").formatted(Formatting.AQUA),false);
  p.getServerWorld().playSound(null,p.getBlockPos(),SoundEvents.ITEM_TRIDENT_THUNDER.value(),SoundCategory.PLAYERS,.5F,1.4F);
 }

 // ---------------------------------------------------------------- commands
 private static int locateCommand(ServerCommandSource src){
  var c=AtlantisSite.locate(src.getServer());
  if(c==null){src.sendFeedback(()->Text.translatable("command.aetheria.atlantis.none").formatted(Formatting.RED),false);return 0;}
  var st=AtlantisState.get(src.getServer().getOverworld());var at=BlockPos.ofFloored(src.getPosition());
  Text state=st.built?Text.translatable("command.aetheria.atlantis.state.built"):job!=null?Text.translatable("command.aetheria.atlantis.state.rising",(int)(job.progress()*100)):Text.translatable("command.aetheria.atlantis.state.asleep");
  src.sendFeedback(()->Text.translatable("command.aetheria.atlantis.where",c.getX(),c.getY(),c.getZ(),AtlantisSite.bearingText(at,c),String.valueOf(st.depth),state).formatted(Formatting.AQUA),false);
  if(src.getPlayer()!=null)sync(src.getPlayer(),st);
  return 1;
 }
 private static int status(ServerCommandSource src){
  var st=AtlantisState.get(src.getServer().getOverworld());
  src.sendFeedback(()->Text.literal("Atlântida: centro="+st.center+" construída="+st.built+" obra="+(job==null?"-":String.format(Locale.ROOT,"passo %d %.0f%% blocos=%d vazamentos=%d",job.pass,job.progress()*100,job.changed,job.leaks))+" abençoados="+st.blessed.size()),false);
  if(src.getPlayer()!=null)sync(src.getPlayer(),st);
  return st.built?2:job!=null?1:0;
 }
 private static int teleport(ServerCommandSource src)throws com.mojang.brigadier.exceptions.CommandSyntaxException{
  var p=src.getPlayerOrThrow();var w=src.getServer().getOverworld();var c=AtlantisSite.locate(src.getServer());if(c==null)return 0;
  var st=AtlantisState.get(w);
  if(!st.built){forced=true;start(w,false);p.teleport(w,c.getX()+.5,w.getSeaLevel()+3,c.getZ()-100.5,Set.of(),0,30);sync(p,st);return 1;}
  // Dentro da cúpula do palácio, junto à porta norte, olhando para o Coração.
  p.teleport(w,c.getX()+.5,c.getY()+1,c.getZ()-22.5,Set.of(),0,0);sync(p,st);return 2;
 }
 private Atlantis(){}
}
